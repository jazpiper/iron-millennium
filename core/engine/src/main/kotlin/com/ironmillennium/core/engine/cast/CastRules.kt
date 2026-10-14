package com.ironmillennium.core.engine.cast

import com.ironmillennium.core.engine.GameData
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.nation.JsonObject
import com.ironmillennium.core.engine.nation.NationJsonParser
import com.ironmillennium.core.engine.world.NationId
import java.io.File

data class CastRoleRule(
    val title: String,
    /** Two-syllable label for the 30-token [CAST] prompt block. */
    val short: String,
    /** Crisis categories this role owns (the "domain" minister); matched as substrings of the event category. */
    val categories: List<String>,
    val leaningWeights: Map<Leaning, Int>,
    val speech: List<String>,
    val careers: List<String>,
    val quotes: Map<Leaning, String>
)

data class CastEventRule(val modifiers: Map<String, Double>, val notice: String)

/** Loyalty and influence rules of `data/cast/cast.json`; see the file for the meaning of each value. */
data class CastLoyaltyRule(
    val start: ClosedFloatingPointRange<Double>,
    val influence: ClosedFloatingPointRange<Double>,
    val reversion: Double,
    val alignedChoice: Double,
    val opposedChoice: Double,
    val domainMultiplier: Double,
    val warStart: Map<Leaning, Double>,
    val warEnd: Map<Leaning, Double>,
    val scandalKeywords: List<String>,
    val scandalInfluence: Double,
    val scandalOppositionInfluence: Double,
    val reporterOpinion: Double,
    val followRate: Double,
    val governmentBias: Int,
    /** Loyalty change of a minister whose crisis advice the player took / passed over (N4); 0 when the file has none. */
    val adviceFollowed: Double = 0.0,
    val adviceIgnored: Double = 0.0
)

data class CastThresholds(
    val unrest: Double,
    val betrayalLoyalty: Double,
    val betrayalInfluence: Double,
    val resignInfluence: Double,
    val chance: Double,
    val returnAfterTurns: Int,
    val returnChance: Double,
    val returnLoyalty: Double,
    val formerKept: Int
)

/** `data/cast/cast.json`: roles, tags, loyalty rules and the threshold events (NARRATIVE_PLAN §3.1). */
data class CastRules(
    val rivals: Map<NationId, NationId>,
    val speechStyles: Map<String, String>,
    val background: String,
    val roles: Map<CastRole, CastRoleRule>,
    val loyalty: CastLoyaltyRule,
    val thresholds: CastThresholds,
    val events: Map<CastEventKind, CastEventRule>
) {
    fun role(role: CastRole): CastRoleRule = roles.getValue(role)

    companion object {
        private val SEARCH_PATHS = listOf("data/cast", "../data/cast", "../../data/cast", "../../../data/cast")
        private val THRESHOLD_EVENTS = listOf(CastEventKind.RESIGNATION, CastEventKind.DISMISSAL, CastEventKind.BETRAYAL, CastEventKind.RETURN)

        @Volatile
        private var cached: CastRules? = null

        @Volatile
        private var loaded = false

        /** Why the last [load] found a cast.json but could not read it (null when it read fine or found none). */
        @Volatile
        var loadFailure: String? = null
            private set

        /** Null when the file is missing or broken: the session then runs without a cast, as before N2. */
        val CURRENT: CastRules?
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

        /** Like [LeaderSuccession.load], a malformed file turns the feature off instead of failing every session; see [loadFailure]. */
        fun load(dir: File? = null): CastRules? {
            val overrideDir = GameData.root?.let { File(it, "cast") }
            val searchDirs = listOfNotNull(dir, overrideDir) + SEARCH_PATHS.map(::File) + SEARCH_PATHS.map { File(System.getProperty("user.dir"), it) }
            val file = searchDirs.map { File(it, "cast.json") }.firstOrNull { it.isFile } ?: return null
            val result = runCatching { parse(file.readText(Charsets.UTF_8)) }
            loadFailure = result.exceptionOrNull()?.let { "${file.path}: ${it.message ?: it::class.simpleName}" }
                ?: if (result.getOrNull() == null) "${file.path}: 필수 항목 누락" else null
            return result.getOrNull()
        }

        /** Null when a role, a threshold event or a required section is missing; malformed JSON throws. */
        fun parse(json: String): CastRules? {
            val root = NationJsonParser.parseObject(json)
            val roles = root.getObject("roles")?.values.orEmpty().mapNotNull { (code, raw) ->
                val role = CastRole.parse(code) ?: return@mapNotNull null
                raw.asObject()?.let { role to roleRule(it) }
            }.toMap()
            val events = root.getObject("events")?.values.orEmpty().mapNotNull { (code, raw) ->
                val kind = CastEventKind.parse(code) ?: return@mapNotNull null
                val o = raw.asObject() ?: return@mapNotNull null
                kind to CastEventRule(o.getDoubleMap("modifiers"), o.getString("notice"))
            }.toMap()
            val l = root.getObject("loyalty") ?: return null
            val t = root.getObject("thresholds") ?: return null
            val start = range(l, "start") ?: return null
            val influence = range(l, "influence") ?: return null
            if (roles.keys != CastRole.entries.toSet() || !events.keys.containsAll(THRESHOLD_EVENTS)) return null
            if (roles.values.any { it.speech.isEmpty() || it.careers.isEmpty() || it.leaningWeights.values.sum() <= 0 }) return null
            return CastRules(
                rivals = root.getObject("rivals")?.values.orEmpty().mapNotNull { (from, to) ->
                    val a = NationId.fromString(from) ?: return@mapNotNull null
                    val b = to.asString()?.let(NationId::fromString) ?: return@mapNotNull null
                    a to b
                }.toMap(),
                speechStyles = root.getObject("speechStyles")?.values.orEmpty().mapNotNull { (k, v) -> v.asString()?.let { k to it } }.toMap(),
                background = root.getString("background"),
                roles = roles,
                loyalty = CastLoyaltyRule(
                    start = start,
                    influence = influence,
                    reversion = l.getDouble("reversion"),
                    alignedChoice = l.getDouble("alignedChoice"),
                    opposedChoice = l.getDouble("opposedChoice"),
                    domainMultiplier = l.getDouble("domainMultiplier", 1.0),
                    warStart = leaningMap(l.getDoubleMap("warStart")),
                    warEnd = leaningMap(l.getDoubleMap("warEnd")),
                    scandalKeywords = l.getStringList("scandalKeywords"),
                    scandalInfluence = l.getDouble("scandalInfluence"),
                    scandalOppositionInfluence = l.getDouble("scandalOppositionInfluence"),
                    reporterOpinion = l.getDouble("reporterOpinion"),
                    followRate = l.getDouble("followRate"),
                    governmentBias = l.getInt("governmentBias"),
                    adviceFollowed = l.getDouble("adviceFollowed", 0.0),
                    adviceIgnored = l.getDouble("adviceIgnored", 0.0)
                ),
                thresholds = CastThresholds(
                    unrest = t.getDouble("unrest"),
                    betrayalLoyalty = t.getDouble("betrayalLoyalty"),
                    betrayalInfluence = t.getDouble("betrayalInfluence"),
                    resignInfluence = t.getDouble("resignInfluence"),
                    chance = t.getDouble("chance"),
                    returnAfterTurns = t.getInt("returnAfterTurns"),
                    returnChance = t.getDouble("returnChance"),
                    returnLoyalty = t.getDouble("returnLoyalty"),
                    formerKept = t.getInt("formerKept").coerceAtLeast(0)
                ),
                events = events
            )
        }

        private fun roleRule(o: JsonObject) = CastRoleRule(
            title = o.getString("title"),
            short = o.getString("short"),
            categories = o.getStringList("categories"),
            leaningWeights = leaningMap(o.getDoubleMap("leaningWeights")).mapValues { it.value.toInt().coerceAtLeast(0) },
            speech = o.getStringList("speech"),
            careers = o.getStringList("careers"),
            quotes = o.getObject("quotes")?.values.orEmpty().mapNotNull { (k, v) ->
                val leaning = Leaning.entries.firstOrNull { it.name == k } ?: return@mapNotNull null
                v.asString()?.let { leaning to it }
            }.toMap()
        )

        private fun leaningMap(raw: Map<String, Double>): Map<Leaning, Double> =
            raw.mapNotNull { (k, v) -> Leaning.entries.firstOrNull { it.name == k }?.let { it to v } }.toMap()

        private fun range(o: JsonObject, key: String): ClosedFloatingPointRange<Double>? {
            val values = o.getArray(key)?.elements?.mapNotNull { it.asDouble() }.orEmpty()
            return if (values.size == 2 && values[0] <= values[1]) values[0]..values[1] else null
        }
    }
}
