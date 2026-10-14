package com.ironmillennium.core.engine.world.agent

import com.ironmillennium.core.engine.nation.NationJsonParser
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.math.DeterministicRng
import java.io.File
import kotlin.math.exp

enum class GovernmentSystem(val isDemocracy: Boolean) {
    PRESIDENTIAL(true),
    PARLIAMENTARY(true),
    DOMINANT_PARTY(false),
    SINGLE_PARTY(false)
}

/** Per-nation succession rule loaded from `data/leaders/succession.json`. */
data class SuccessionRule(
    val nation: NationId,
    val system: GovernmentSystem,
    val termMonths: Int,
    val termJitterMonths: Int,
    /** 0 = no term limit. */
    val maxTerms: Int,
    val firstElectionTurn: Int,
    val ideologyMin: Double,
    val ideologyMax: Double,
    val ideologyDrift: Double,
    val goals: List<StrategicGoal>,
    /** Fictional names only; real politicians never appear past the 2009 timeline. */
    val names: List<String>,
    /** Fictional cast pool (NARRATIVE_PLAN §3.1), disjoint from [names] so cast draws never shift leader names. */
    val castNames: List<String> = emptyList()
)

/** Ruling NPC leader in the extended reign (T121+), persisted in `WorldState.leaderTerms`. */
data class LeaderTerm(
    val name: String,
    /** 0 = dovish/multilateral, 1 = hawkish/nationalist; the personality vector is derived from it. */
    val ideology: Double,
    /** Position in the nation's seeded name order; each new leader takes the next one. */
    val generation: Int,
    val termsServed: Int,
    val nextElectionTurn: Int
)

data class LeaderChange(val nation: NationId, val previous: String, val successor: String, val cause: String)

/** How the player's extended term ended (POLITICS_PLAN P3). */
enum class PlayerSuccessionKind {
    RE_ELECTED,
    RULING_SUCCESSOR,
    OPPOSITION_WIN,
    RECONFIRMED,
    DESIGNATED_SUCCESSOR,
    POWER_STRUGGLE
}

/** One term-end of the player's government; [rulingVoteShare] (percent) and [keepProbability] are set for elections only. */
data class PlayerSuccession(
    val kind: PlayerSuccessionKind,
    val previous: LeaderTerm,
    val next: LeaderTerm,
    val opinion: Double,
    val keepProbability: Double? = null,
    val rulingVoteShare: Double? = null
) {
    /** An orderly new government opens with the honeymoon; a power struggle does not. */
    val honeymoon: Boolean
        get() = kind == PlayerSuccessionKind.RULING_SUCCESSOR || kind == PlayerSuccessionKind.OPPOSITION_WIN ||
            kind == PlayerSuccessionKind.DESIGNATED_SUCCESSOR
}

/**
 * Leader succession after the 2009 timeline (EXTENDED_RULE_PLAN §3.2): at T121 each major's government (the player's
 * included, POLITICS_PLAN §3.2) is handed to a fictional leader of the same leaning, then NPC elections/successions roll at
 * term end from (gameSeed, nation, turn), stability and mean relations. The player's term is held by [holdPlayerTerm].
 */
object LeaderSuccession {

    const val CAMPAIGN_TURNS = 120
    const val HANDOVER_CAUSE = "대체 역사 개시: 정부 인계"
    const val SCHEDULED_CAUSE = "역사 일정에 따른 정권 교체"
    private const val SALT_LEADER = 4L
    private const val DEFAULT_STABILITY = 75.0
    const val ELECTION_SLOPE = 0.08
    const val ELECTION_NEUTRAL_OPINION = 45.0
    /** Ruling vote share = 50 ± 15 × (P(keep) − roll), so a landslide needs both a lopsided P and roll. */
    private const val VOTE_SHARE_SPREAD = 15.0

    private val SEARCH_PATHS = listOf("data/leaders", "../data/leaders", "../../data/leaders", "../../../data/leaders")

    @Volatile
    private var cachedRules: Map<NationId, SuccessionRule>? = null

    fun resetCache() {
        cachedRules = null
    }

    /** Missing or broken data leaves incumbents in office (the pre-succession behavior) instead of failing the turn. */
    val RULES: Map<NationId, SuccessionRule>
        get() = cachedRules ?: load().also { cachedRules = it }

    data class Outcome(val leaders: Map<NationId, String>, val terms: Map<NationId, LeaderTerm>, val changes: List<LeaderChange>)

    fun load(dir: File? = null): Map<NationId, SuccessionRule> {
        val overrideDir = com.ironmillennium.core.engine.GameData.root?.let { File(it, "leaders") }
        val searchDirs = listOfNotNull(dir, overrideDir) + SEARCH_PATHS.map(::File) + SEARCH_PATHS.map { File(System.getProperty("user.dir"), it) }
        val file = searchDirs
            .map { File(it, "succession.json") }
            .firstOrNull { it.isFile } ?: return emptyMap()
        return runCatching { parse(file.readText(Charsets.UTF_8)) }.getOrDefault(emptyMap())
    }

    fun parse(json: String): Map<NationId, SuccessionRule> {
        val nations = NationJsonParser.parseObject(json).getObject("nations") ?: return emptyMap()
        return nations.values.mapNotNull { (iso, raw) ->
            val nation = NationId.fromString(iso)?.takeIf { it.isMajor } ?: return@mapNotNull null
            val o = raw.asObject() ?: return@mapNotNull null
            val system = GovernmentSystem.entries.firstOrNull { it.name == o.getString("system") } ?: return@mapNotNull null
            val names = o.getStringList("names").filter { it.isNotBlank() }
            val termMonths = o.getInt("termMonths")
            val ideologyMin = o.getDouble("ideologyMin").coerceIn(0.0, 1.0)
            val ideologyMax = o.getDouble("ideologyMax", 1.0).coerceIn(0.0, 1.0)
            if (names.isEmpty() || termMonths <= 0 || ideologyMin > ideologyMax) return@mapNotNull null
            nation to SuccessionRule(
                nation = nation,
                system = system,
                termMonths = termMonths,
                termJitterMonths = o.getInt("termJitterMonths").coerceIn(0, termMonths - 1),
                maxTerms = o.getInt("maxTerms").coerceAtLeast(0),
                firstElectionTurn = o.getInt("firstElectionTurn", CAMPAIGN_TURNS + 1),
                ideologyMin = ideologyMin,
                ideologyMax = ideologyMax,
                ideologyDrift = o.getDouble("ideologyDrift", 0.2).coerceIn(0.0, 1.0),
                goals = o.getStringList("goals").mapNotNull { g -> StrategicGoal.entries.firstOrNull { it.name == g } },
                names = names,
                castNames = o.getStringList("castNames").filter { it.isNotBlank() && it !in names }
            )
        }.toMap()
    }

    /**
     * Rolls one extended turn. Nations without a term (T121, or saves from before succession existed) are handed over from
     * the incumbent; terms due this turn hold their election/succession.
     */
    fun advance(
        leaders: Map<NationId, String>,
        terms: Map<NationId, LeaderTerm>,
        turn: Int,
        playerNation: NationId,
        gameSeed: Long,
        stability: (NationId) -> Double?,
        meanRelation: (NationId) -> Double,
        rules: Map<NationId, SuccessionRule> = RULES
    ): Outcome {
        val nextLeaders = leaders.toMutableMap()
        val nextTerms = terms.toMutableMap()
        val changes = mutableListOf<LeaderChange>()
        for (nation in NationId.MAJOR_NATIONS) {
            val rule = rules[nation] ?: continue
            val incumbent = leaders[nation] ?: LeaderProfileCatalog.getProfile(nation, CAMPAIGN_TURNS).name
            var term = terms[nation] ?: handover(rule, incumbent, turn, gameSeed).also {
                if (it.name != incumbent) changes += LeaderChange(nation, incumbent, it.name, HANDOVER_CAUSE)
            }
            // The player's term ends in TurnEngine (holdPlayerTerm), which reads the player's opinion and stability.
            if (nation != playerNation && turn >= term.nextElectionTurn) {
                val rng = DeterministicRng.fromSeed(gameSeed, SALT_LEADER, turn.toLong(), nation.ordinal.toLong())
                val (next, cause) = hold(rule, term, turn, rng, stability(nation) ?: DEFAULT_STABILITY, meanRelation(nation), gameSeed)
                if (cause != null) changes += LeaderChange(nation, term.name, next.name, cause)
                term = next
            }
            nextTerms[nation] = term
            nextLeaders[nation] = term.name
        }
        return Outcome(nextLeaders, nextTerms, changes)
    }

    /** The campaign leader taking office at [turn] on the historical schedule (KOR: T38, T98); null when nobody does. */
    fun scheduledChange(nation: NationId, turn: Int): LeaderChange? {
        if (turn !in 2..CAMPAIGN_TURNS) return null
        val previous = LeaderProfileCatalog.historicalProfile(nation, turn - 1) ?: return null
        val next = LeaderProfileCatalog.historicalProfile(nation, turn) ?: return null
        return if (previous.name == next.name) null else LeaderChange(nation, previous.name, next.name, SCHEDULED_CAUSE)
    }

    /** P(ruling camp holds) = σ(0.08 × (PO − 45)) for the player's elections (WORLD_AI_DIPLOMACY_INTEL §3.5). */
    fun keepProbability(opinion: Double): Double = 1.0 / (1.0 + exp(-ELECTION_SLOPE * (opinion - ELECTION_NEUTRAL_OPINION)))

    /**
     * The player's term end at [turn] on the NPC stream of (gameSeed, nation, turn): [democracy] holds an election on
     * [opinion], other governments follow the A3 succession, a power struggle when P1's [powerStruggle] flag is set.
     * An opposition win seats [oppositionLeader] (the cast's, NARRATIVE_PLAN §3.1) when given, else the next pool name.
     */
    fun holdPlayerTerm(
        rule: SuccessionRule,
        term: LeaderTerm,
        turn: Int,
        gameSeed: Long,
        democracy: Boolean,
        opinion: Double,
        powerStruggle: Boolean,
        meanRelation: Double,
        oppositionLeader: String? = null
    ): PlayerSuccession {
        val (nextElection, roll, swing) = termEndDraws(rule, turn, gameSeed)
        val drift = rule.ideologyDrift
        val eligible = rule.maxTerms == 0 || term.termsServed < rule.maxTerms
        val stays = term.copy(termsServed = term.termsServed + 1, nextElectionTurn = nextElection)
        fun successor(ideology: Double) = successorTerm(rule, term, ideology, nextElection, gameSeed)

        if (democracy) {
            val p = keepProbability(opinion)
            val holds = roll < p
            // The roll's distance from the threshold sets the margin, so the share always agrees with the outcome.
            val share = (50.0 + VOTE_SHARE_SPREAD * (p - roll)).let { if (holds) it.coerceAtLeast(50.1) else it.coerceAtMost(49.9) }
            val (kind, next) = when {
                holds && eligible -> PlayerSuccessionKind.RE_ELECTED to stays
                holds -> PlayerSuccessionKind.RULING_SUCCESSOR to successor(term.ideology + (swing * 2.0 - 1.0) * drift * 0.3)
                else -> PlayerSuccessionKind.OPPOSITION_WIN to successor(opposingIdeology(rule, term, swing))
                    .let { next -> oppositionLeader?.let { next.copy(name = it) } ?: next }
            }
            return PlayerSuccession(kind, term, next, opinion, p, share)
        }
        val (kind, next) = when {
            powerStruggle -> PlayerSuccessionKind.POWER_STRUGGLE to successor(term.ideology + (swing * 2.0 - 1.0) * drift)
            eligible -> PlayerSuccessionKind.RECONFIRMED to stays
            else -> PlayerSuccessionKind.DESIGNATED_SUCCESSOR to
                successor(term.ideology + ((swing * 2.0 - 1.0) * 0.5 - meanRelation / 200.0) * drift)
        }
        return PlayerSuccession(kind, term, next, opinion)
    }

    /** A fictional leader taking power outside the term cycle (POLITICS_PLAN §3.3): the next pool name, a fresh term from [turn]. */
    fun seize(
        nation: NationId,
        current: LeaderTerm?,
        ideology: Double,
        turn: Int,
        gameSeed: Long,
        rules: Map<NationId, SuccessionRule> = RULES
    ): LeaderTerm? {
        val rule = rules[nation] ?: return null
        val generation = (current?.generation ?: -1) + 1
        return LeaderTerm(nameAt(rule, gameSeed, generation), clamp(rule, ideology), generation, 1, turn + rule.termMonths)
    }

    /** Fictional profile of an extended-reign leader: personality from ideology, goals and regime from the nation's rule. */
    fun profile(nation: NationId, term: LeaderTerm, rule: SuccessionRule): LeaderProfile {
        val x = term.ideology.coerceIn(0.0, 1.0)
        return LeaderProfile(
            nation = nation,
            name = term.name,
            turnRange = IntRange.EMPTY, // not on the historical timeline
            personality = PersonalityVector(
                aggression = 0.10 + 0.70 * x,
                riskTolerance = 0.20 + 0.50 * x,
                multilateralism = 0.85 - 0.55 * x,
                econPriority = 0.90 - 0.40 * x,
                treatyFidelity = 0.85 - 0.40 * x,
                opportunism = 0.20 + 0.50 * x,
                prestige = 0.45 + 0.40 * x
            ),
            goals = rule.goals,
            personaSeed = when {
                x >= 0.6 -> "[SEED:P2_HAWK]"
                x <= 0.3 -> "[SEED:P3_DIPLOMAT]"
                else -> "[SEED:P5_TECHNOCRAT]"
            },
            isDemocracy = rule.system.isDemocracy
        )
    }

    /** Inverse of [profile]'s aggression mapping, used to keep the T120 government's leaning at the handover. */
    fun ideologyOf(personality: PersonalityVector): Double = ((personality.aggression - 0.10) / 0.70).coerceIn(0.0, 1.0)

    /** The seeded name at [generation]; walks a per-campaign permutation of the pool so names repeat only after a full cycle. */
    fun nameAt(rule: SuccessionRule, gameSeed: Long, generation: Int): String {
        val rng = DeterministicRng.fromSeed(gameSeed, SALT_LEADER, rule.nation.ordinal.toLong())
        val order = rule.names.indices.toMutableList()
        for (i in order.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            order[i] = order[j].also { order[j] = order[i] }
        }
        return rule.names[order[generation % order.size]]
    }

    private fun handover(rule: SuccessionRule, incumbent: String, turn: Int, gameSeed: Long): LeaderTerm {
        val base = LeaderProfileCatalog.PROFILES.firstOrNull { it.nation == rule.nation && it.name == incumbent }
            ?: LeaderProfileCatalog.getProfile(rule.nation, CAMPAIGN_TURNS)
        var election = rule.firstElectionTurn
        while (election <= turn) election += rule.termMonths
        return LeaderTerm(
            name = nameAt(rule, gameSeed, 0),
            ideology = clamp(rule, ideologyOf(base.personality)),
            generation = 0,
            termsServed = 1,
            nextElectionTurn = election
        )
    }

    /** One election/succession; the cause is null when the incumbent stays in office. */
    private fun hold(
        rule: SuccessionRule,
        term: LeaderTerm,
        turn: Int,
        rng: DeterministicRng,
        stability: Double,
        meanRelation: Double,
        gameSeed: Long
    ): Pair<LeaderTerm, String?> {
        val nextElection = nextElectionTurn(rule, turn, rng)
        val eligible = rule.maxTerms == 0 || term.termsServed < rule.maxTerms
        val roll = rng.nextDouble()
        val swing = rng.nextDouble()
        val drift = rule.ideologyDrift

        fun stays() = term.copy(termsServed = term.termsServed + 1, nextElectionTurn = nextElection) to null
        fun successor(ideology: Double, cause: String) = successorTerm(rule, term, ideology, nextElection, gameSeed) to cause

        if (rule.system.isDemocracy) {
            // Ruling camp holds with σ(stability, mean relations, incumbent fatigue) (WORLD_AI_DIPLOMACY_INTEL §3.5).
            val logit = 0.06 * (stability - DEFAULT_STABILITY) + 0.02 * meanRelation - 0.4 * (term.termsServed - 1)
            val holds = roll < 1.0 / (1.0 + exp(-logit))
            return when {
                holds && eligible -> stays()
                holds -> successor(term.ideology + (swing * 2.0 - 1.0) * drift * 0.3, "여당 후보 당선")
                else -> successor(opposingIdeology(rule, term, swing), "선거로 정권 교체")
            }
        }
        return when {
            stability < 40.0 -> successor(term.ideology + (swing * 2.0 - 1.0) * drift, "권력 투쟁 끝에 교체")
            eligible -> stays()
            // Designated successor: a hostile environment (negative mean relation) pushes the pick hawkish.
            else -> successor(term.ideology + ((swing * 2.0 - 1.0) * 0.5 - meanRelation / 200.0) * drift, "지명 후계자 승계")
        }
    }

    /** Term end plus seeded jitter; draws first on [rng] (when the rule has jitter) so the outcome rolls keep their order. */
    private fun nextElectionTurn(rule: SuccessionRule, turn: Int, rng: DeterministicRng): Int {
        val jitter = rule.termJitterMonths
        return turn + rule.termMonths + if (jitter > 0) rng.nextInt(2 * jitter + 1) - jitter else 0
    }

    private fun successorTerm(rule: SuccessionRule, term: LeaderTerm, ideology: Double, nextElection: Int, gameSeed: Long) = LeaderTerm(
        name = nameAt(rule, gameSeed, term.generation + 1),
        ideology = clamp(rule, ideology),
        generation = term.generation + 1,
        termsServed = 1,
        nextElectionTurn = nextElection
    )

    /**
     * The ideology an opposition win at [term]'s next election would govern with: the same seeded draws as
     * [holdPlayerTerm] at that turn, so the cast's opposition leader can carry the matching leaning beforehand.
     */
    fun challengerIdeology(rule: SuccessionRule, term: LeaderTerm, gameSeed: Long): Double =
        clamp(rule, opposingIdeology(rule, term, termEndDraws(rule, term.nextElectionTurn, gameSeed).third))

    /** The player's term-end draws at [turn] in their fixed order: next election turn, election roll, ideology swing. */
    private fun termEndDraws(rule: SuccessionRule, turn: Int, gameSeed: Long): Triple<Int, Double, Double> {
        val rng = DeterministicRng.fromSeed(gameSeed, SALT_LEADER, turn.toLong(), rule.nation.ordinal.toLong())
        val nextElection = nextElectionTurn(rule, turn, rng)
        val roll = rng.nextDouble()
        return Triple(nextElection, roll, rng.nextDouble())
    }

    /** An opposition win moves the leaning 0.5-1.0 × drift toward the other side of the nation's range. */
    private fun opposingIdeology(rule: SuccessionRule, term: LeaderTerm, swing: Double): Double {
        val otherSide = if (term.ideology >= (rule.ideologyMin + rule.ideologyMax) / 2.0) -1.0 else 1.0
        return term.ideology + otherSide * (0.5 + 0.5 * swing) * rule.ideologyDrift
    }

    private fun clamp(rule: SuccessionRule, ideology: Double): Double = ideology.coerceIn(rule.ideologyMin, rule.ideologyMax)
}
