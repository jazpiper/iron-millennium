package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.narrative.NarrativePolicy
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.ui.model.ChronicleRecord
import com.ironmillennium.core.ui.model.ChronicleType
import com.ironmillennium.core.ui.model.EraDigest
import com.ironmillennium.core.ui.model.EraFact
import com.ironmillennium.core.ui.model.EraMetrics
import com.ironmillennium.core.ui.model.EraState
import com.ironmillennium.core.ui.model.TurnClock
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-period digests of the chronicle (NARRATIVE_PLAN §3.8). Every record is folded into the open period's digest as it
 * is written, so the 48-record chronicle cap never costs a chapter its facts; a period closes every 120 turns or when the
 * session ends, and its chapter is written from the closed digest ([EraChapters]).
 */
class EraChronicle {

    var state: EraState = EraState()
        private set

    val open: EraDigest get() = state.open
    val closed: List<EraDigest> get() = state.closed

    fun reset() {
        state = EraState()
    }

    /** A loaded session's digests, or a turn's start state after a failed step. */
    fun restore(saved: EraState) {
        state = saved
    }

    /** A record always lands in the open period (one written after its period closed, like the T120 handover, opens the next). */
    fun fold(record: ChronicleRecord) {
        state = state.copy(open = with(state.open, record))
    }

    /** Closes the open period with [metrics] (its last turn) and opens the next one. */
    fun close(metrics: EraMetrics) {
        val done = state.open.copy(metrics = metrics)
        state = EraState(EraDigest(done.chapter + 1, metrics.turn + 1), (state.closed + done).takeLast(NarrativePolicy.ERA_MAX_CHAPTERS))
    }

    /**
     * An older save without digests: whole 120-turn periods up to [completed] are closed with [metrics] (digest, last turn),
     * the rest is the open period. Facts come from the records still kept; [partial] when some may have been dropped.
     */
    fun rebuild(records: List<ChronicleRecord>, completed: Int, partial: Boolean, metrics: (EraDigest, Int) -> EraMetrics) {
        val sorted = records.sortedBy { it.seq }
        // As live: the T120 handover and what follows it are written after chapter 1 closed, so they open chapter 2.
        val handover = sorted.firstOrNull { it.turn == PERIOD_TURNS && it.type == ChronicleType.GOVERNMENT && it.memo.startsWith(HANDOVER_MEMO) }?.seq
        fun turnOf(r: ChronicleRecord): Int = if (handover != null && r.turn == PERIOD_TURNS && r.seq >= handover) PERIOD_TURNS + 1 else r.turn
        val closed = mutableListOf<EraDigest>()
        var digest = EraDigest(1, 1, partial = partial)
        while (digest.fromTurn + PERIOD_TURNS - 1 <= completed) {
            val end = digest.fromTurn + PERIOD_TURNS - 1
            val full = sorted.filter { turnOf(it) in digest.fromTurn..end }.fold(digest, ::with)
            closed += full.copy(metrics = metrics(full, end))
            digest = EraDigest(digest.chapter + 1, end + 1, partial = partial)
        }
        val open = sorted.filter { turnOf(it) >= digest.fromTurn }.fold(digest, ::with)
        state = EraState(open, closed.takeLast(NarrativePolicy.ERA_MAX_CHAPTERS))
    }

    companion object {
        /** One chapter per ten years. */
        const val PERIOD_TURNS: Int = TurnClock.CAMPAIGN_TURNS
        /** Memo prefix of the T120 government handover record ("continue"). */
        const val HANDOVER_MEMO = "정부 인계"
        private const val BODY_CHARS = 100

        private enum class Group(val cap: Int) { WAR(4), POLITICS(4), CRISIS(2), DIPLOMACY(2) }

        private fun group(type: ChronicleType): Group? = when (type) {
            ChronicleType.WAR_START, ChronicleType.WAR_END -> Group.WAR
            ChronicleType.GOVERNMENT, ChronicleType.ELECTION, ChronicleType.REGIME -> Group.POLITICS
            ChronicleType.CRISIS -> Group.CRISIS
            ChronicleType.DIPLOMACY -> Group.DIPLOMACY
            ChronicleType.CABINET, ChronicleType.CAST, ChronicleType.AFTERMATH -> null
        }

        /** Counts every record; keeps the first facts of each group, and for crises the weightiest (earliest among equals). */
        private fun with(d: EraDigest, r: ChronicleRecord): EraDigest {
            val counts = d.counts + (r.type to d.count(r.type) + 1)
            val category = r.category?.takeIf { r.type == ChronicleType.CRISIS }
            val categories = if (category == null) d.categories else d.categories + (category to (d.categories[category] ?: 0) + 1)
            val fact = EraFact(r.turn, r.type, r.importance, CastCoordinator.clip(r.body, BODY_CHARS), r.memo)
            val g = group(r.type) ?: return d.copy(counts = counts, categories = categories)
            val same = d.facts.filter { group(it.type) == g }
            val facts = when {
                same.size < g.cap -> d.facts + fact
                g != Group.CRISIS -> d.facts
                else -> {
                    val weakest = same.minWith(compareBy<EraFact> { it.importance }.thenByDescending { it.turn })
                    if (fact.importance > weakest.importance) d.facts - weakest + fact else d.facts
                }
            }
            return d.copy(counts = counts, categories = categories, facts = facts)
        }

        fun encode(s: EraState): JSONObject = JSONObject().put("open", encode(s.open)).put("closed", JSONArray(s.closed.map(::encode)))

        /** Throws on a malformed object (the caller's per-field fallback names it and rebuilds). */
        fun decode(o: JSONObject): EraState {
            val closed = o.getJSONArray("closed")
            return EraState(decodeDigest(o.getJSONObject("open")), (0 until closed.length()).map { decodeDigest(closed.getJSONObject(it)) })
        }

        private fun encode(d: EraDigest): JSONObject = JSONObject()
            .put("chapter", d.chapter)
            .put("from", d.fromTurn)
            .put("counts", JSONObject(d.counts.mapKeys { it.key.name }))
            .put("categories", JSONObject(d.categories))
            .put("facts", JSONArray(d.facts.map { f ->
                JSONObject().put("turn", f.turn).put("type", f.type.name).put("importance", f.importance).put("body", f.body).put("memo", f.memo)
            }))
            .apply { if (d.partial) put("partial", true) }
            .apply { d.metrics?.let { put("metrics", encode(it)) } }

        private fun encode(m: EraMetrics): JSONObject = JSONObject()
            .put("turn", m.turn)
            .apply {
                m.gdpStart?.let { put("gdpStart", it) }
                m.gdpEnd?.let { put("gdpEnd", it) }
                m.stabilityStart?.let { put("stabilityStart", it) }
                m.stabilityEnd?.let { put("stabilityEnd", it) }
                m.approval?.let { put("approval", it) }
                m.peaceMonths?.let { put("peaceMonths", it) }
                m.grade?.let { put("grade", it.name) }
                m.gradeTitle?.let { put("gradeTitle", it) }
                m.gradeScore?.let { put("gradeScore", it) }
            }

        private fun decodeDigest(o: JSONObject): EraDigest {
            val counts = o.getJSONObject("counts").let { c -> c.keySet().associate { requireNotNull(ChronicleType.parse(it)) { "type $it" } to c.getInt(it) } }
            val categories = o.getJSONObject("categories").let { c -> c.keySet().associateWith { c.getInt(it) } }
            val facts = o.getJSONArray("facts").let { a ->
                (0 until a.length()).map { i ->
                    val f = a.getJSONObject(i)
                    EraFact(f.getInt("turn"), requireNotNull(ChronicleType.parse(f.getString("type"))), f.getInt("importance"), f.getString("body"), f.getString("memo"))
                }
            }
            val metrics = o.optJSONObject("metrics")?.let { m ->
                fun double(key: String) = if (m.has(key)) m.getDouble(key) else null
                EraMetrics(
                    turn = m.getInt("turn"),
                    gdpStart = double("gdpStart"),
                    gdpEnd = double("gdpEnd"),
                    stabilityStart = double("stabilityStart"),
                    stabilityEnd = double("stabilityEnd"),
                    approval = double("approval"),
                    peaceMonths = if (m.has("peaceMonths")) m.getInt("peaceMonths") else null,
                    grade = if (m.has("grade")) HistoryGrade.valueOf(m.getString("grade")) else null,
                    gradeTitle = if (m.has("gradeTitle")) m.getString("gradeTitle") else null,
                    gradeScore = double("gradeScore")
                )
            }
            return EraDigest(o.getInt("chapter"), o.getInt("from"), counts, categories, facts, o.optBoolean("partial", false), metrics)
        }
    }
}
