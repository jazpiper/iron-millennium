package com.ironmillennium.core.database.model

import com.ironmillennium.core.database.sqlite.FlagsJson
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shared JSON <-> model mapping for events, used by the canonical file loader and the SQLite event table.
 */
internal object EventJsonCodec {

    /** Parses one event object of the canonical data/events JSON format. */
    fun parseEvent(obj: JSONObject): HistoricalEvent {
        val triggerObj = obj.getJSONObject("trigger")
        val year = triggerObj.optIntOrNull("year")
        val month = triggerObj.optIntOrNull("month")
        val targetCountry = triggerObj.optStringOrNull("target_country")
        val requiredFlags = if (triggerObj.has("required_flags") && !triggerObj.isNull("required_flags")) {
            FlagsJson.fromArray(triggerObj.getJSONArray("required_flags"))
        } else {
            emptyList()
        }

        val choicesArr = obj.getJSONArray("choices")
        val choices = (0 until choicesArr.length()).map { parseChoice(choicesArr.getJSONObject(it)) }

        return HistoricalEvent(
            id = obj.getString("id"),
            title = obj.getString("title"),
            description = obj.getString("description"),
            category = obj.getString("category"),
            trigger = EventTrigger(year, month, targetCountry, requiredFlags),
            choices = choices,
            imageAssetPath = obj.optStringOrNull("image_asset_path"),
            imageFallbackKey = obj.optStringOrNull("image_fallback_key"),
            sfxCue = obj.optStringOrNull("sfx_cue"),
            isDeterministic = year != null && month != null,
            isBlackSwan = obj.optBoolean("is_black_swan", false),
            recurrence = obj.optJSONObject("recurrence")?.let(::parseRecurrence)
        )
    }

    private fun parseRecurrence(obj: JSONObject): EventRecurrence = EventRecurrence(
        cooldownTurns = obj.optInt("cooldown_turns", EventRecurrence.DEFAULT_COOLDOWN_TURNS),
        extendedOnly = obj.optBoolean("extended_only", false)
    )

    fun parseChoice(obj: JSONObject): EventChoice {
        val modifiers = mutableMapOf<String, Any>()
        if (obj.has("state_modifiers") && !obj.isNull("state_modifiers")) {
            val mObj = obj.getJSONObject("state_modifiers")
            for (key in mObj.keys()) modifiers[key] = mObj.get(key)
        }
        return EventChoice(
            choiceId = obj.getString("choice_id"),
            label = obj.getString("label"),
            expectedImpact = obj.getString("expected_impact"),
            stateModifiers = modifiers,
            ministerQuip = obj.optStringOrNull("minister_quip")
        )
    }

    fun choicesToJson(choices: List<EventChoice>): String {
        val arr = JSONArray()
        for (c in choices) {
            val obj = JSONObject()
            obj.put("choice_id", c.choiceId)
            obj.put("label", c.label)
            obj.put("expected_impact", c.expectedImpact)
            obj.put("state_modifiers", JSONObject(c.stateModifiers))
            if (c.ministerQuip != null) obj.put("minister_quip", c.ministerQuip)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun choicesFromJson(json: String?): List<EventChoice> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = JSONArray(json)
        return (0 until arr.length()).map { parseChoice(arr.getJSONObject(it)) }
    }

    /** Encodes required flags / black-swan marker / recurrence into the `precondition_expression` column (null when none). */
    fun preconditionToJson(event: HistoricalEvent): String? {
        val recurrence = event.recurrence
        if (event.trigger.requiredFlags.isEmpty() && !event.isBlackSwan && recurrence == null) return null
        return JSONObject().apply {
            if (event.trigger.requiredFlags.isNotEmpty()) put("required_flags", JSONArray(event.trigger.requiredFlags))
            if (event.isBlackSwan) put("is_black_swan", true)
            if (recurrence != null) {
                put("recurrence", JSONObject().put("cooldown_turns", recurrence.cooldownTurns).put("extended_only", recurrence.extendedOnly))
            }
        }.toString()
    }

    /** Lenient decode of `precondition_expression`: object form, legacy bare-array form, or garbage (ignored). */
    fun preconditionFromJson(expr: String?): Precondition {
        if (expr.isNullOrBlank()) return Precondition()
        val trimmed = expr.trim()
        return runCatching {
            when {
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    Precondition(
                        requiredFlags = if (obj.has("required_flags")) FlagsJson.fromArray(obj.getJSONArray("required_flags")) else emptyList(),
                        isBlackSwan = obj.optBoolean("is_black_swan", false),
                        recurrence = obj.optJSONObject("recurrence")?.let(::parseRecurrence)
                    )
                }
                trimmed.startsWith("[") -> Precondition(requiredFlags = FlagsJson.fromArray(JSONArray(trimmed)))
                else -> Precondition()
            }
        }.getOrDefault(Precondition())
    }

    data class Precondition(
        val requiredFlags: List<String> = emptyList(),
        val isBlackSwan: Boolean = false,
        val recurrence: EventRecurrence? = null
    )

    private fun JSONObject.optIntOrNull(key: String): Int? = if (has(key) && !isNull(key)) getInt(key) else null

    private fun JSONObject.optStringOrNull(key: String): String? = if (has(key) && !isNull(key)) getString(key) else null
}
