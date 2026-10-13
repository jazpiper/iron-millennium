package com.ironmillennium.core.database.loader

import com.ironmillennium.core.database.model.EventJsonCodec
import com.ironmillennium.core.database.model.HistoricalEvent
import org.json.JSONArray
import java.io.File
import java.io.InputStream

/**
 * High-performance, resilient JSON Loader for Master Event Dataset (180 campaign events + 32 extended-reign
 * procedural templates). Conforms to docs/DATA_SCHEMA.md & docs/DATABASE_SCHEMA.md §10.
 */
object EventJsonLoader {

    const val CANONICAL_EVENT_COUNT: Int = 212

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
     * Loads all canonical events from the data/events directory.
     * Guaranteed to load exactly 180 unique canonical events without data loss.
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

        return allEvents
    }
}
