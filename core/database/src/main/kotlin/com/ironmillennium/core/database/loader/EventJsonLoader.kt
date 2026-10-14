package com.ironmillennium.core.database.loader

import com.ironmillennium.core.database.model.AftermathRule
import com.ironmillennium.core.database.model.EventJsonCodec
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.engine.world.NationId
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

/**
 * High-performance, resilient JSON Loader for Master Event Dataset (180 campaign events + 33 extended-reign
 * procedural templates). Conforms to docs/DATA_SCHEMA.md & docs/DATABASE_SCHEMA.md §10.
 */
object EventJsonLoader {

    const val CANONICAL_EVENT_COUNT: Int = 213

    val CANONICAL_EVENT_FILES = listOf(
        "events_2000_2002.json",
        "events_2003_2005.json",
        "events_2006_2008.json",
        "events_2008_2009.json",
        "events_nations_unique.json",
        "events_conditional_generic.json",
        "events_extended_procedural.json"
    )

    /**
     * Loads and parses events from a raw JSON string containing a JSON Array.
     */
    fun parseEventsJson(jsonContent: String): List<HistoricalEvent> {
        val trimmed = jsonContent.trim()
        if (trimmed.isEmpty()) return emptyList()

        val jsonArray = JSONArray(trimmed)
        return (0 until jsonArray.length()).map { EventJsonCodec.parseEvent(jsonArray.getJSONObject(it)) }
    }

    /**
     * Loads events from a File.
     */
    fun loadFromFile(file: File): List<HistoricalEvent> {
        return parseEventsJson(file.readText(Charsets.UTF_8))
    }

    /**
     * Loads events from an InputStream.
     */
    fun loadFromStream(stream: InputStream): List<HistoricalEvent> {
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseEventsJson(text)
    }

    /**
     * Hand-written aftermath files (NARRATIVE_PLAN N3), kept apart from the generated event files so a rebuild keeps them:
     * `choices` attach rules to an event's choice, `procedural` attaches a category's rules to the extended-only
     * templates of that category, and `followups` are event entries that only aftermath rules fire.
     */
    val AFTERMATH_FILES = listOf(
        "events_aftermath_2000_2004.json",
        "events_aftermath_2005_2009.json",
        "events_aftermath_procedural.json"
    )

    /**
     * Loads all canonical events from the data/events directory, then the follow-up events and aftermath rules of
     * [AFTERMATH_FILES] ([CANONICAL_EVENT_COUNT] canonical events plus the follow-ups).
     */
    fun loadAllFromDirectory(eventsDir: File): List<HistoricalEvent> {
        require(eventsDir.exists() && eventsDir.isDirectory) {
            "Events directory does not exist or is not a directory: ${eventsDir.absolutePath}"
        }

        val allEvents = mutableListOf<HistoricalEvent>()
        val seenIds = mutableSetOf<String>()

        for (fileName in CANONICAL_EVENT_FILES) {
            val file = File(eventsDir, fileName)
            require(file.exists()) { "Missing canonical event file: $fileName" }
            for (ev in loadFromFile(file)) {
                if (seenIds.add(ev.id)) {
                    allEvents.add(ev)
                }
            }
        }

        val overlays = AFTERMATH_FILES.map { fileName ->
            val file = File(eventsDir, fileName)
            require(file.exists()) { "Missing aftermath event file: $fileName" }
            JSONObject(file.readText(Charsets.UTF_8))
        }
        return withAftermath(allEvents, overlays)
    }

    /** Adds the follow-ups of [overlays] to [events] and attaches their rules; unknown targets or follow-up ids fail the load. */
    fun withAftermath(events: List<HistoricalEvent>, overlays: List<JSONObject>): List<HistoricalEvent> {
        val followups = overlays.flatMap { o -> objects(o.optJSONArray("followups")).map { EventJsonCodec.parseEvent(it).copy(isFollowup = true) } }
        val byChoice = mutableMapOf<Pair<String, String>, List<AftermathRule>>()
        val byCategory = mutableMapOf<String, List<AftermathRule>>()
        for (o in overlays) {
            for (e in objects(o.optJSONArray("choices"))) {
                val key = e.getString("event_id") to e.getString("choice_id")
                byChoice[key] = byChoice[key].orEmpty() + EventJsonCodec.parseAftermath(e.getJSONArray("aftermath"))
            }
            for (e in objects(o.optJSONArray("procedural"))) {
                val category = e.getString("category")
                byCategory[category] = byCategory[category].orEmpty() + EventJsonCodec.parseAftermath(e.getJSONArray("aftermath"))
            }
        }
        val proceduralCategories = events.filter { it.recurrence?.extendedOnly == true }.map { it.category }.toSet()
        byCategory.keys.firstOrNull { it !in proceduralCategories }
            ?.let { throw IllegalArgumentException("Aftermath targets unknown procedural category '$it' (known: $proceduralCategories)") }
        val canonicalIds = events.map { it.id }.toSet()
        followups.firstOrNull { it.id in canonicalIds }?.let { throw IllegalArgumentException("Follow-up id ${it.id} is a canonical event id") }
        val attached = events.map { ev ->
            val categoryRules = if (ev.recurrence?.extendedOnly == true) byCategory[ev.category].orEmpty() else emptyList()
            val keyed = ev.choices.any { (ev.id to it.choiceId) in byChoice }
            if (!keyed && categoryRules.isEmpty()) ev
            else ev.copy(choices = ev.choices.map { c -> c.copy(aftermath = (c.aftermath + byChoice[ev.id to c.choiceId].orEmpty()).ifEmpty { categoryRules }) })
        }
        val known = attached.flatMap { ev -> ev.choices.map { ev.id to it.choiceId } }.toSet()
        byChoice.keys.firstOrNull { it !in known }?.let { throw IllegalArgumentException("Aftermath targets unknown choice ${it.first}/${it.second}") }
        val all = attached + followups
        for (ev in all) for (c in ev.choices) for (rule in c.aftermath) {
            val nation = rule.condition?.nation ?: continue
            requireNotNull(NationId.fromString(nation)) { "Aftermath condition on ${ev.id}/${c.choiceId} has unknown nation '$nation'" }
        }
        val followupIds = followups.map { it.id }.toSet()
        all.flatMap { ev -> ev.choices.flatMap { it.aftermath } }.firstOrNull { it.followupId !in followupIds }
            ?.let { throw IllegalArgumentException("Aftermath references unknown follow-up ${it.followupId}") }
        return all
    }

    private fun objects(arr: JSONArray?): List<JSONObject> = if (arr == null) emptyList() else (0 until arr.length()).map(arr::getJSONObject)
}
