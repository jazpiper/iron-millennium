package com.ironmillennium.core.engine.world.diplomacy

import com.ironmillennium.core.engine.GameData
import com.ironmillennium.core.engine.nation.JsonObject
import com.ironmillennium.core.engine.nation.NationJsonParser
import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.CandidateAction
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.WorldAiEngine
import com.ironmillennium.core.engine.world.agent.MajorNationAgent
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.state.WorldState
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The closed set a player's free-text message to a foreign leader is read as (NARRATIVE_PLAN §3.7). */
enum class DiplomaticMessage {
    IMPROVE_RELATIONS, TRADE_OFFER, ALLIANCE_PROBE, WARNING, APOLOGY;

    companion object {
        fun parse(code: String): DiplomaticMessage? = entries.firstOrNull { it.name == code.trim().uppercase() }
    }
}

/**
 * One outcome's change to existing state: the relation (both directions), the player's credibility, the target's
 * grievance toward the player (relief > 0 lowers it) and one-off export earnings as a share of the player's annual GDP.
 */
data class MessageEffect(
    val relation: Double = 0.0,
    val credibility: Double = 0.0,
    val grievanceRelief: Double = 0.0,
    val tradeGdpShare: Double = 0.0
) {
    /** Positive parts scaled by [factor] (repeat diminishing); costs stay whole. */
    fun diminished(factor: Double): MessageEffect = MessageEffect(
        relation = if (relation > 0.0) relation * factor else relation,
        credibility = if (credibility > 0.0) credibility * factor else credibility,
        grievanceRelief = grievanceRelief * factor,
        tradeGdpShare = tradeGdpShare * factor
    )

    fun capped(caps: MessageCaps): MessageEffect = MessageEffect(
        relation = relation.coerceIn(-caps.relation, caps.relation),
        credibility = credibility.coerceIn(-caps.credibility, caps.credibility),
        grievanceRelief = grievanceRelief.coerceIn(0.0, caps.grievanceRelief),
        tradeGdpShare = tradeGdpShare.coerceIn(0.0, caps.tradeGdpShare)
    )
}

/** Hard per-message caps, applied after diminishing. */
data class MessageCaps(val relation: Double, val credibility: Double, val grievanceRelief: Double, val tradeGdpShare: Double)

/** [scoredAs]: the catalog proposal the target scores the message as ([DiplomacyResolver]); null for WARNING (fear vs aggression). */
data class MessageRule(
    val message: DiplomaticMessage,
    val label: String,
    val scoredAs: ActionKey?,
    val netValue: Double,
    val accept: MessageEffect,
    val reject: MessageEffect,
    val keywords: List<String>
)

/** The engine's verdict: [effect] is what to apply (already diminished and capped). */
data class MessageVerdict(
    val message: DiplomaticMessage,
    val accepted: Boolean,
    val score: Double,
    val threshold: Double,
    val effect: MessageEffect
)

/**
 * `data/diplomacy/messages.json`: what each message action is scored as, its effects, caps and the keyword fallback.
 * The CMD limits (one message a turn, PP cost, 12-month halving) are the session's directive-limiter constants.
 */
data class PlayerDiplomacyRules(
    /** In keyword-tie priority order. */
    val rules: List<MessageRule>,
    val fallback: DiplomaticMessage,
    val caps: MessageCaps,
    /** Half-width of the seeded acceptance noise (score points). */
    val noise: Double,
    /** A WARNING is heeded when the target's threat from the player reaches base + perAggression × its aggression. */
    val warningBase: Double,
    val warningPerAggression: Double,
    val maxChars: Int
) {
    fun rule(message: DiplomaticMessage): MessageRule = rules.first { it.message == message }

    /** The action with the most keyword hits (ties: file order); [fallback] when nothing matches. */
    fun classify(text: String): DiplomaticMessage {
        val hits = rules.map { r -> r to r.keywords.count { it in text } }
        return hits.filter { it.second > 0 }.maxByOrNull { it.second }?.first?.message ?: fallback
    }

    companion object {
        private val SEARCH_PATHS = listOf("data/diplomacy", "../data/diplomacy", "../../data/diplomacy", "../../../data/diplomacy")

        @Volatile
        private var cached: PlayerDiplomacyRules? = null

        @Volatile
        private var loaded = false

        /** Why the last [load] could not provide rules (missing or unreadable file); null when it read fine. */
        @Volatile
        var loadFailure: String? = null
            private set

        /** Null when the file is missing or broken: the session then refuses messages and names the cause. */
        val CURRENT: PlayerDiplomacyRules?
            get() {
                if (!loaded) {
                    cached = load()
                    loaded = true
                }
                return cached
            }

        fun resetCache() {
            cached = null
            loaded = false
            loadFailure = null
        }

        fun load(dir: File? = null): PlayerDiplomacyRules? {
            val overrideDir = GameData.root?.let { File(it, "diplomacy") }
            val searchDirs = listOfNotNull(dir, overrideDir) + SEARCH_PATHS.map(::File) + SEARCH_PATHS.map { File(System.getProperty("user.dir"), it) }
            val file = searchDirs.map { File(it, "messages.json") }.firstOrNull { it.isFile }
            if (file == null) {
                loadFailure = "messages.json: 파일 없음"
                return null
            }
            val result = runCatching { parse(file.readText(Charsets.UTF_8)) }
            loadFailure = result.exceptionOrNull()?.let { "${file.path}: ${it.message ?: it::class.simpleName}" }
            return result.getOrNull()
        }

        /** Throws on a malformed file: every action needs a rule, keywords and a catalog key (WARNING excepted). */
        fun parse(json: String): PlayerDiplomacyRules {
            val root = NationJsonParser.parseObject(json)
            val rules = root.getArray("actions")?.elements.orEmpty().map { raw ->
                val o = requireNotNull(raw.asObject()) { "action entry is not an object" }
                val message = requireNotNull(DiplomaticMessage.parse(o.getString("id"))) { "unknown action ${o.getString("id")}" }
                val scoredAs = o.getString("scoredAs").takeIf { it.isNotEmpty() }?.let { code ->
                    ActionKey.entries.firstOrNull { it.name == code }?.takeIf { it in DiplomaticActionCatalog.CATALOG } ?: throw IllegalArgumentException("unknown scoredAs $code")
                }
                require(scoredAs != null || message == DiplomaticMessage.WARNING) { "$message needs scoredAs" }
                val keywords = o.getStringList("keywords")
                require(keywords.isNotEmpty() && keywords.none(String::isBlank)) { "$message needs keywords" }
                MessageRule(
                    message, o.getString("label").ifBlank { message.name }, scoredAs, o.getDouble("netValue", 0.5),
                    effect(o.getObject("accept")), effect(o.getObject("reject")), keywords
                )
            }
            require(rules.map { it.message }.toSet() == DiplomaticMessage.entries.toSet() && rules.size == DiplomaticMessage.entries.size) { "every action exactly once" }
            val caps = requireNotNull(root.getObject("caps")) { "caps missing" }
            val warning = requireNotNull(root.getObject("warning")) { "warning missing" }
            return PlayerDiplomacyRules(
                rules = rules,
                fallback = requireNotNull(DiplomaticMessage.parse(root.getString("fallback"))) { "fallback missing" },
                caps = MessageCaps(caps.getDouble("relation"), caps.getDouble("credibility"), caps.getDouble("grievanceRelief"), caps.getDouble("tradeGdpShare")),
                noise = root.getDouble("noise").coerceAtLeast(0.0),
                warningBase = warning.getDouble("base"),
                warningPerAggression = warning.getDouble("perAggression"),
                maxChars = root.getInt("maxChars").also { require(it > 0) { "maxChars missing" } }
            )
        }

        private fun effect(o: JsonObject?): MessageEffect = if (o == null) MessageEffect() else MessageEffect(
            o.getDouble("relation"), o.getDouble("credibility"), o.getDouble("grievanceRelief"), o.getDouble("tradeGdpShare")
        )
    }
}

/**
 * Accept/reject of a player's message by the target's ruling leader (NARRATIVE_PLAN §3.7): the catalog acceptance score
 * ([DiplomacyResolver.calculateAcceptanceScore]) with the target's grievance and goodwill toward the player, or for a
 * WARNING the threat it perceives against its aggression, plus seeded noise on its own stream. Text never enters here.
 */
object PlayerMessageResolver {

    /** "DIPL": separate from the world, cast, aftermath and desk streams. */
    private const val STREAM_KEY = 0x4449504CL

    /** [priorUses]: earlier messages to [target] inside the window; each halves the positive effect and adds catalog fatigue. */
    fun judge(
        world: WorldState,
        player: NationId,
        target: NationId,
        message: DiplomaticMessage,
        rules: PlayerDiplomacyRules,
        priorUses: Int,
        gameSeed: Long
    ): MessageVerdict {
        val rule = rules.rule(message)
        val turn = world.turn
        val leader = WorldAiEngine.profileFor(target, world.leaders, turn, world.leaderTerms)
        val relation = world.getRelation(target, player)
        val memory = world.memories[target]
        val (score, threshold) = when (val key = rule.scoredAs) {
            null -> {
                val fear = MajorNationAgent(target).calculateThreat(
                    target = player,
                    msSelf = world.militaryStrengths[target] ?: 0.0,
                    msTarget = world.militaryStrengths[player] ?: 0.0,
                    relation = relation,
                    infamyTarget = world.infamy[player] ?: 0.0,
                    sameRegion = target.region == player.region,
                    hasDefensePact = player in world.defensePactPartners(target)
                )
                fear to rules.warningBase + rules.warningPerAggression * leader.personality.aggression
            }
            else -> DiplomacyResolver.calculateAcceptanceScore(
                responder = target,
                proposer = player,
                deal = CandidateAction(key, player),
                bilateralRelation = relation,
                netValueV = rule.netValue,
                trust = world.credibility[player] ?: 70.0,
                rivalPenalty = (memory?.getGrievance(player) ?: 0.0) / 100.0,
                pullFactor = (memory?.getGoodwill(player) ?: 0.0) / 100.0,
                fatigueCount = priorUses,
                turn = turn,
                leader = leader
            ) to (DiplomaticActionCatalog.CATALOG[key]?.defaultThreshold ?: 0.0)
        }
        val rng = DeterministicRng.fromSeed(gameSeed, STREAM_KEY, turn.toLong(), target.ordinal.toLong(), message.ordinal.toLong(), priorUses.toLong())
        val noisy = score + (rng.nextDouble() * 2.0 - 1.0) * rules.noise
        val accepted = noisy >= threshold
        val effect = (if (accepted) rule.accept else rule.reject).diminished(0.5.pow(priorUses)).capped(rules.caps)
        return MessageVerdict(message, accepted, noisy, threshold, effect)
    }

    /** The relation change after the §9.3 damping of gains, (1 − max(0, R)/150), as world-AI shocks have it. */
    fun dampedRelation(world: WorldState, player: NationId, target: NationId, delta: Double): Double =
        if (delta > 0.0) delta * (1.0 - max(0.0, world.getRelation(target, player)) / 150.0) else delta

    /** Credibility (0..100) and the target's grievance toward the player; relations go through the turn engine. */
    fun applyStanding(world: WorldState, player: NationId, target: NationId, effect: MessageEffect): WorldState {
        val credibility = if (effect.credibility == 0.0) world.credibility
        else world.credibility + (player to ((world.credibility[player] ?: 70.0) + effect.credibility).coerceIn(0.0, 100.0))
        val memory = world.memories[target]
        val memories = if (effect.grievanceRelief <= 0.0 || memory == null || memory.getGrievance(player) <= 0.0) world.memories
        else world.memories + (target to memory.copy(grievance = memory.grievance + (player to max(0.0, min(100.0, memory.getGrievance(player) - effect.grievanceRelief)))))
        return if (credibility === world.credibility && memories === world.memories) world else world.copy(credibility = credibility, memories = memories)
    }
}
