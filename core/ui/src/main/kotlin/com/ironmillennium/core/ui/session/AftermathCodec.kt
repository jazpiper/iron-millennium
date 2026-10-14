package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.AftermathCondition
import com.ironmillennium.core.database.model.AftermathConditionType
import com.ironmillennium.core.database.model.AftermathRule
import com.ironmillennium.core.engine.model.Government
import org.json.JSONArray
import org.json.JSONObject

/** JSON of the aftermath state (`session_extras_json.aftermath`), NARRATIVE_PLAN N3. */
object AftermathCodec {

    fun encode(state: AftermathState): JSONObject = JSONObject()
        .put("nextSeq", state.nextSeq)
        .put("pending", JSONArray(state.pending.map(::encodeRecord)))
        .apply { state.current?.let { put("current", JSONObject().put("turn", it.turn).put("record", encodeRecord(it.record))) } }

    /** Absent → empty; an unreadable value throws, so the extras reader falls back to empty and names the field. */
    fun decode(json: JSONObject?): AftermathState {
        json ?: return AftermathState()
        val pending = json.getJSONArray("pending").let { a -> (0 until a.length()).map { decodeRecord(a.getJSONObject(it)) } }
        val current = json.optJSONObject("current")?.let { AftermathFiring(it.getInt("turn"), decodeRecord(it.getJSONObject("record"))) }
        return AftermathState(json.getInt("nextSeq"), pending, current)
    }

    private fun encodeRecord(r: PendingAftermath): JSONObject = JSONObject()
        .put("seq", r.seq)
        .put("event", r.sourceEventId)
        .put("title", r.sourceTitle)
        .put("choice", r.choiceId)
        .put("label", r.choiceLabel)
        .put("decided", r.decisionTurn)
        .put("due", r.dueTurn)
        .put("followup", r.rule.followupId)
        .put("delay", JSONArray(listOf(r.rule.delayMin, r.rule.delayMax)))
        .put("probability", r.rule.probability)
        .apply {
            r.rule.condition?.let { c ->
                put("condition", JSONObject().put("type", c.type.code).put("value", c.value).apply { c.nation?.let { put("nation", it) } })
            }
        }
        .put("leader", r.leader)
        .put("government", r.government.name)
        .apply { if (r.ready) put("ready", true) }

    private fun decodeRecord(o: JSONObject): PendingAftermath {
        val delay = o.getJSONArray("delay")
        val condition = o.optJSONObject("condition")?.let { c ->
            AftermathCondition(
                requireNotNull(AftermathConditionType.parse(c.getString("type"))) { "unknown aftermath condition ${c.getString("type")}" },
                c.getDouble("value"),
                if (c.has("nation")) c.getString("nation") else null
            )
        }
        return PendingAftermath(
            seq = o.getInt("seq"),
            sourceEventId = o.getString("event"),
            sourceTitle = o.getString("title"),
            choiceId = o.getString("choice"),
            choiceLabel = o.getString("label"),
            decisionTurn = o.getInt("decided"),
            dueTurn = o.getInt("due"),
            rule = AftermathRule(o.getString("followup"), delay.getInt(0), delay.getInt(1), o.getDouble("probability"), condition),
            leader = o.getString("leader"),
            government = Government.valueOf(o.getString("government")),
            ready = o.optBoolean("ready", false)
        )
    }
}
