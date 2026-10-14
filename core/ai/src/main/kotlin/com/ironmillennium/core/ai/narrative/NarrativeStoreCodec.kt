package com.ironmillennium.core.ai.narrative

import org.json.JSONArray
import org.json.JSONObject

/** JSON form of [NarrativeStore] inside `session_extras_json` (key "narrative"). */
object NarrativeStoreCodec {
    const val VERSION = 1

    fun encode(store: NarrativeStore): JSONObject = JSONObject()
        .put("v", VERSION)
        .put("entries", JSONArray(store.entries.map { e ->
            JSONObject().put("turn", e.turn).put("kind", e.kind.name).put("key", e.key).put("source", e.source.name).put("text", e.text)
        }))
        .apply { if (store.misses.isNotEmpty()) put("misses", JSONObject(store.misses.mapKeys { it.key.name })) }

    /**
     * Absent or from a newer codec → empty store. An entry with an unknown kind or source or a missing field is
     * skipped, so one bad entry never costs the rest of the save.
     */
    fun decode(json: JSONObject?, policy: NarrativePolicy = NarrativePolicy.DEFAULT): NarrativeStore {
        if (json == null || json.optInt("v", VERSION) > VERSION) return NarrativeStore.empty(policy)
        val array = json.optJSONArray("entries")
        val entries = if (array == null) emptyList() else (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let(::entryOf) }
        val misses = buildMap {
            val counts = json.optJSONObject("misses") ?: return@buildMap
            for (name in counts.keySet()) {
                val kind = kindOf(name) ?: continue
                counts.optInt(name, 0).takeIf { it > 0 }?.let { put(kind, it) }
            }
        }
        return NarrativeStore.restore(entries, misses, policy)
    }

    private fun entryOf(o: JSONObject): NarrativeEntry? {
        val kind = kindOf(o.optString("kind")) ?: return null
        val source = NarrativeSource.entries.firstOrNull { it.name == o.optString("source") } ?: return null
        val turn = o.optInt("turn", 0).takeIf { it > 0 } ?: return null
        if (!o.has("text")) return null
        return NarrativeEntry(turn, kind, o.optString("key", ""), o.optString("text"), source)
    }

    private fun kindOf(name: String): NarrativeKind? = NarrativeKind.entries.firstOrNull { it.name == name }
}
