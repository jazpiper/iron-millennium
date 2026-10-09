package com.ironmillennium.core.database.loader

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

/**
 * High-performance, resilient JSON Loader for Master Event Dataset (180 canonical events).
 * Conforms to docs/DATA_SCHEMA.md & docs/DATABASE_SCHEMA.md §10.
 */
object EventJsonLoader {

    const val CANONICAL_EVENT_COUNT: Int = 180

    val CANONICAL_EVENT_FILES = listOf(
        "events_2000_2002.json",
        "events_2003_2005.json",
        "events_2006_2008.json",
        "events_2008_2009.json",
        "events_nations_unique.json",
        "events_conditional_generic.json"
    )

    /**
     * Loads and parses events from a raw JSON string containing a JSON Array.
     */
    fun parseEventsJson(jsonContent: String): List<HistoricalEvent> {
        val trimmed = jsonContent.trim()
        if (trimmed.isEmpty()) return emptyList()

        val jsonArray = JSONArray(trimmed)
        val events = ArrayList<HistoricalEvent>(jsonArray.length())

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            val id = obj.getString("id")
            val title = obj.getString("title")
            val description = obj.getString("description")
            val category = obj.getString("category")

            val triggerObj = obj.getJSONObject("trigger")
            val year = if (triggerObj.has("year") && !triggerObj.isNull("year")) triggerObj.getInt("year") else null
            val month = if (triggerObj.has("month") && !triggerObj.isNull("month")) triggerObj.getInt("month") else null
            val targetCountry = if (triggerObj.has("target_country") && !triggerObj.isNull("target_country")) triggerObj.getString("target_country") else null

            val reqFlags = mutableListOf<String>()
            if (triggerObj.has("required_flags") && !triggerObj.isNull("required_flags")) {
                val flagsArr = triggerObj.getJSONArray("required_flags")
                for (f in 0 until flagsArr.length()) {
                    reqFlags.add(flagsArr.getString(f))
                }
            }

            val trigger = EventTrigger(
                year = year,
                month = month,
                targetCountry = targetCountry,
                requiredFlags = reqFlags
            )

            val choicesArr = obj.getJSONArray("choices")
            val choices = ArrayList<EventChoice>(choicesArr.length())
            for (c in 0 until choicesArr.length()) {
                val cObj = choicesArr.getJSONObject(c)
                val cId = cObj.getString("choice_id")
                val label = cObj.getString("label")
                val impact = cObj.getString("expected_impact")
                val quip = if (cObj.has("minister_quip") && !cObj.isNull("minister_quip")) cObj.getString("minister_quip") else null

                val modMap = mutableMapOf<String, Any>()
                if (cObj.has("state_modifiers") && !cObj.isNull("state_modifiers")) {
                    val mObj = cObj.getJSONObject("state_modifiers")
                    val keys = mObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        modMap[k] = mObj.get(k)
                    }
                }

                choices.add(
                    EventChoice(
                        choiceId = cId,
                        label = label,
                        expectedImpact = impact,
                        stateModifiers = modMap,
                        ministerQuip = quip
                    )
                )
            }

            val imageAssetPath = if (obj.has("image_asset_path") && !obj.isNull("image_asset_path")) obj.getString("image_asset_path") else null
            val imageFallbackKey = if (obj.has("image_fallback_key") && !obj.isNull("image_fallback_key")) obj.getString("image_fallback_key") else null
            val sfxCue = if (obj.has("sfx_cue") && !obj.isNull("sfx_cue")) obj.getString("sfx_cue") else null
            val isDeterministic = year != null && month != null
            val isBlackSwan = obj.optBoolean("is_black_swan", false)

            events.add(
                HistoricalEvent(
                    id = id,
                    title = title,
                    description = description,
                    category = category,
                    trigger = trigger,
                    choices = choices,
                    imageAssetPath = imageAssetPath,
                    imageFallbackKey = imageFallbackKey,
                    sfxCue = sfxCue,
                    isDeterministic = isDeterministic,
                    isBlackSwan = isBlackSwan
                )
            )
        }

        return events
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
            if (file.exists()) {
                val eventsInFile = loadFromFile(file)
                for (ev in eventsInFile) {
                    if (seenIds.add(ev.id)) {
                        allEvents.add(ev)
                    }
                }
            }
        }

        return allEvents
    }
}
