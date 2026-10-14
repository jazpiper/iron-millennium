package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.GameData
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticMessage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Outlet stance toward the month's topic. */
enum class Stance(val labelKo: String) { SUPPORT("지지"), CRITICAL("비판"), NEUTRAL("관망") }

/** What the month's press leads with, in priority order. */
enum class TopicKind { WAR_START, WAR_END, GOVERNMENT, DECISION, CAST, ECONOMY, OUTLOOK }

/** Letter kinds in delivery priority order (NARRATIVE_PLAN §3.6). */
enum class LetterKind { WAR, CEASEFIRE, THREAT, COERCION, OFFER, AID }

data class Outlet(val id: String, val name: String, val leaning: Leaning, val tone: String)

data class PressData(
    val thirdOutletChance: Double,
    val exclusiveChance: Double,
    val exclusiveLoyalty: Double,
    val outlets: List<Outlet>,
    val headlines: Map<TopicKind, Map<Stance, List<String>>>,
    val editorials: Map<Leaning, Map<Stance, List<String>>>,
    val ministerExclusives: List<String>,
    val oppositionExclusives: List<String>,
    val exclusiveBodies: List<String>
)

data class AdvisorData(
    val maxAdvisors: Int,
    val reasons: Map<Leaning, List<String>>,
    val forms: Map<String, String>,
    val defaultForm: String,
    val followedLine: String,
    val ignoredLine: String
)

data class LetterKindData(val title: String, val tone: String, val bodies: List<String>)

data class LetterAction(val kind: LetterKind, val label: String)

/** Leaders' answers to the player's messages (N5): bodies by action and outcome (true = accepted), outside [LetterData.maxLetters]. */
data class ReplyData(val title: String, val tones: Map<Boolean, String>, val outcomes: Map<Boolean, String>, val bodies: Map<DiplomaticMessage, Map<Boolean, List<String>>>)

data class LetterData(val maxLetters: Int, val kinds: Map<LetterKind, LetterKindData>, val actions: Map<String, LetterAction>, val replies: ReplyData)

/**
 * `data/narrative/{press,advisors,letters}.json` (N4). Each file loads on its own: a missing or malformed one turns only
 * its feature off and names the cause in [failures], like [com.ironmillennium.core.engine.cast.CastRules.loadFailure].
 */
data class NarrativeDeskData(
    val press: PressData?,
    val advisors: AdvisorData?,
    val letters: LetterData?,
    val failures: Map<String, String> = emptyMap()
) {
    companion object {
        private val SEARCH_PATHS = listOf("data/narrative", "../data/narrative", "../../data/narrative", "../../../data/narrative")

        private data class Cached(val root: File?, val data: NarrativeDeskData)

        @Volatile
        private var cached: Cached? = null

        /** Reloaded when [GameData.root] changes (core:engine cannot reset a core:ui cache). */
        val CURRENT: NarrativeDeskData
            get() {
                val root = GameData.root
                cached?.takeIf { it.root == root }?.let { return it.data }
                return load().also { cached = Cached(root, it) }
            }

        fun load(dir: File? = null): NarrativeDeskData {
            val overrideDir = GameData.root?.let { File(it, "narrative") }
            val dirs = listOfNotNull(dir, overrideDir) + SEARCH_PATHS.map(::File) + SEARCH_PATHS.map { File(System.getProperty("user.dir"), it) }
            val failures = linkedMapOf<String, String>()
            fun <T> read(name: String, parse: (JSONObject) -> T): T? {
                val file = dirs.map { File(it, name) }.firstOrNull { it.isFile } ?: return null.also { failures[name] = "파일 없음" }
                return runCatching { parse(JSONObject(file.readText(Charsets.UTF_8))) }
                    .onFailure { failures[name] = "${file.path}: ${it.message ?: it::class.simpleName}" }
                    .getOrNull()
            }
            return NarrativeDeskData(read("press.json", ::parsePress), read("advisors.json", ::parseAdvisors), read("letters.json", ::parseLetters), failures)
        }

        fun parsePress(o: JSONObject): PressData {
            val outlets = objects(o.getJSONArray("outlets")).map {
                Outlet(it.getString("id"), it.getString("name"), leaning(it.getString("leaning")), it.getString("tone"))
            }
            require(Leaning.entries.all { l -> outlets.any { it.leaning == l } }) { "every leaning needs an outlet" }
            val headlines = o.getJSONObject("headlines").let { h -> TopicKind.entries.associateWith { stances(h.getJSONObject(it.name)) } }
            val editorials = o.getJSONObject("editorials").let { e -> Leaning.entries.associateWith { stances(e.getJSONObject(it.name)) } }
            val exclusives = o.getJSONObject("exclusives")
            return PressData(
                thirdOutletChance = o.getDouble("thirdOutletChance"),
                exclusiveChance = o.getDouble("exclusiveChance"),
                exclusiveLoyalty = o.getDouble("exclusiveLoyalty"),
                outlets = outlets,
                headlines = headlines,
                editorials = editorials,
                ministerExclusives = strings(exclusives.getJSONArray("MINISTER")),
                oppositionExclusives = strings(exclusives.getJSONArray("OPPOSITION")),
                exclusiveBodies = strings(o.getJSONArray("exclusiveBodies"))
            )
        }

        fun parseAdvisors(o: JSONObject): AdvisorData {
            val reasons = o.getJSONObject("reasons").let { r -> Leaning.entries.associateWith { strings(r.getJSONArray(it.name)) } }
            val forms = o.getJSONObject("forms").let { f -> f.keySet().associateWith { f.getString(it) } }
            val record = o.getJSONObject("record")
            return AdvisorData(o.getInt("maxAdvisors").coerceIn(2, 4), reasons, forms, o.getString("defaultForm"), record.getString("followed"), record.getString("ignored"))
        }

        fun parseLetters(o: JSONObject): LetterData {
            val kinds = o.getJSONObject("kinds").let { k ->
                LetterKind.entries.associateWith { kind ->
                    k.getJSONObject(kind.name).let { LetterKindData(it.getString("title"), it.getString("tone"), strings(it.getJSONArray("bodies"))) }
                }
            }
            val actions = o.getJSONObject("actions").let { a ->
                a.keySet().associateWith { key -> a.getJSONObject(key).let { LetterAction(LetterKind.valueOf(it.getString("kind")), it.getString("label")) } }
            }
            return LetterData(o.getInt("maxLetters").coerceAtLeast(1), kinds, actions, parseReplies(o.getJSONObject("replies")))
        }

        private fun parseReplies(o: JSONObject): ReplyData {
            fun outcomes(m: JSONObject): Map<Boolean, String> = mapOf(true to m.getString("ACCEPT"), false to m.getString("REJECT"))
            val bodies = o.getJSONObject("bodies").let { b ->
                DiplomaticMessage.entries.associateWith { action ->
                    b.getJSONObject(action.name).let { mapOf(true to strings(it.getJSONArray("ACCEPT")), false to strings(it.getJSONArray("REJECT"))) }
                }
            }
            return ReplyData(o.getString("title"), outcomes(o.getJSONObject("tones")), outcomes(o.getJSONObject("outcomes")), bodies)
        }

        private fun stances(o: JSONObject): Map<Stance, List<String>> = Stance.entries.associateWith { strings(o.getJSONArray(it.name)) }

        private fun leaning(code: String): Leaning = Leaning.entries.firstOrNull { it.name == code } ?: throw IllegalArgumentException("unknown leaning $code")

        /** A non-empty list of non-blank strings; anything else is a malformed file. */
        private fun strings(a: JSONArray): List<String> =
            (0 until a.length()).map { a.getString(it) }.also { list -> require(list.isNotEmpty() && list.none(String::isBlank)) { "empty template list" } }

        private fun objects(a: JSONArray): List<JSONObject> = (0 until a.length()).map { a.getJSONObject(it) }
    }
}
