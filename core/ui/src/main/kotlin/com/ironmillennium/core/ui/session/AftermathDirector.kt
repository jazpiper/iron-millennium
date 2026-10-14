package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.AftermathConditionType
import com.ironmillennium.core.database.model.AftermathRule
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.world.math.DeterministicRng

/**
 * A follow-up scheduled by a crisis decision (NARRATIVE_PLAN §3.3). It is rolled once at [dueTurn]; a passing roll makes it
 * [ready] and it then waits for a free crisis slot. [leader] and [government] are the decision's, for `same_government`.
 */
data class PendingAftermath(
    val seq: Int,
    val sourceEventId: String,
    val sourceTitle: String,
    val choiceId: String,
    val choiceLabel: String,
    val decisionTurn: Int,
    val dueTurn: Int,
    val rule: AftermathRule,
    val leader: String,
    val government: Government,
    val ready: Boolean = false
)

/** [record]'s follow-up installed as the crisis of [turn]. */
data class AftermathFiring(val turn: Int, val record: PendingAftermath) {
    val months: Int get() = turn - record.decisionTurn

    /** The deterministic line the follow-up's description opens with. */
    val lead: String get() = "${months}개월 전 '${record.sourceTitle}' 사안에서 내린 '${record.choiceLabel}' 결정의 여파입니다."

    /** Chronicle body; the source title is left out because campaign titles can name real people (A7). */
    fun chronicleBody(followupTitle: String): String = "${months}개월 전 '${record.choiceLabel}' 결정의 후폭풍: $followupTitle"

    val memo: String get() = "${CastCoordinator.clip(record.choiceLabel, 6)} 후폭풍"
}

/** Everything saved: the counter that keys the rolls, the scheduled records and the latest firing. */
data class AftermathState(
    val nextSeq: Int = 0,
    val pending: List<PendingAftermath> = emptyList(),
    val current: AftermathFiring? = null
) {
    val isEmpty: Boolean get() = nextSeq == 0 && pending.isEmpty() && current == null
}

/**
 * What aftermath conditions read at the due turn; [relation] is null for the player's own nation or an unknown code.
 * [recent] is true for a follow-up resolved within its cooldown, which then never shows again so soon.
 */
class AftermathContext(
    val leader: String,
    val government: Government,
    val atWar: Boolean,
    val stability: Double,
    val relation: (String) -> Double?,
    val recent: (String) -> Boolean = { false }
)

/**
 * Decision aftermath (NARRATIVE_PLAN N3): schedules a crisis choice's [AftermathRule]s, rolls them at their due turn on
 * a seeded stream of their own, and hands out one ready follow-up per free crisis slot, oldest due first. The engine
 * decides everything here; the session only installs the follow-up and narrates it.
 */
class AftermathDirector {

    var state: AftermathState = AftermathState()
        private set

    fun restore(saved: AftermathState) {
        state = saved
    }

    /** Schedules [choice]'s rules, each delay drawn from its range. */
    fun schedule(event: HistoricalEvent, choice: EventChoice, turn: Int, context: AftermathContext, gameSeed: Long) {
        if (choice.aftermath.isEmpty()) return
        var seq = state.nextSeq
        val added = choice.aftermath.map { rule ->
            val rng = DeterministicRng.fromSeed(gameSeed, STREAM_KEY, DELAY_KEY, seq.toLong())
            val delay = rule.delayMin + rng.nextInt(rule.delayMax - rule.delayMin + 1)
            PendingAftermath(seq++, event.id, event.title, choice.choiceId, choice.label, turn, turn + delay, rule, context.leader, context.government)
        }
        state = state.copy(nextSeq = seq, pending = state.pending + added)
    }

    /** The T121 handover is no change of government in game terms: records decided under [from] now track [to]. */
    fun reseatLeader(from: String, to: String) {
        state = state.copy(pending = state.pending.map { if (it.leader == from) it.copy(leader = to) else it })
    }

    /**
     * Rolls the records due by [turn] (probability, then condition): passing ones become ready, failing ones are dropped,
     * as are due ones whose follow-up is [AftermathContext.recent]. When [slotFree], the oldest ready one whose condition
     * still holds becomes [turn]'s firing (staler ones are dropped); otherwise ready ones keep waiting.
     */
    fun next(turn: Int, context: AftermathContext, gameSeed: Long, slotFree: Boolean): AftermathFiring? {
        val rolled = state.pending.mapNotNull { r ->
            when {
                r.dueTurn > turn -> r
                context.recent(r.rule.followupId) -> null
                r.ready -> r
                passes(r, context, gameSeed) -> r.copy(ready = true)
                else -> null
            }
        }
        val queue = if (slotFree) rolled.filter { it.ready }.sortedWith(compareBy({ it.dueTurn }, { it.seq })) else emptyList()
        val stale = queue.takeWhile { !holds(it, context) }
        val fired = queue.getOrNull(stale.size)
        state = if (fired == null) state.copy(pending = rolled - stale.toSet()) else state.copy(pending = rolled - stale.toSet() - fired, current = AftermathFiring(turn, fired))
        return state.current?.takeIf { fired != null }
    }

    /** The firing that installed [eventId] as [turn]'s crisis, if any (a same-turn load re-decorates it). */
    fun firing(turn: Int, eventId: String): AftermathFiring? =
        state.current?.takeIf { it.turn == turn && it.record.rule.followupId == eventId }

    private fun passes(r: PendingAftermath, context: AftermathContext, gameSeed: Long): Boolean {
        val roll = DeterministicRng.fromSeed(gameSeed, STREAM_KEY, ROLL_KEY, r.seq.toLong()).nextDouble()
        return roll < r.rule.probability && holds(r, context)
    }

    private fun holds(r: PendingAftermath, context: AftermathContext): Boolean {
        val c = r.rule.condition ?: return true
        return when (c.type) {
            AftermathConditionType.SAME_GOVERNMENT -> context.leader == r.leader && context.government == r.government
            AftermathConditionType.AT_WAR -> context.atWar
            AftermathConditionType.NOT_AT_WAR -> !context.atWar
            AftermathConditionType.STABILITY_BELOW -> context.stability < c.value
            AftermathConditionType.STABILITY_ABOVE -> context.stability > c.value
            AftermathConditionType.RELATION_BELOW -> c.nation?.let(context.relation)?.let { it < c.value } == true
            AftermathConditionType.RELATION_ABOVE -> c.nation?.let(context.relation)?.let { it > c.value } == true
        }
    }

    companion object {
        // Distinct from the crisis, cast and engine stream keys on the same game seed.
        private const val STREAM_KEY = 0x41465445L
        private const val DELAY_KEY = 1L
        private const val ROLL_KEY = 2L
    }
}
