package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.ui.model.TurnClock
import com.ironmillennium.core.ui.wireframe.CrisisModalPresenter
import kotlin.math.max
import kotlin.math.min

/** Outcome of [CrisisDirector.resolve]. */
sealed interface CrisisResolution {
    data class Applied(val event: HistoricalEvent, val choice: EventChoice) : CrisisResolution
    data object NoActiveCrisis : CrisisResolution
    data object AlreadyResolved : CrisisResolution
    data object UnknownChoice : CrisisResolution
    data object Unaffordable : CrisisResolution
}

/**
 * Crisis event selection and resolution: owns the campaign's event flags and resolved event ids,
 * and applies choice state modifiers to the live [SimulationState]. Events leave here already scaled by
 * [difficulty], so the modal, affordability and the applied deltas all see the same numbers.
 */
class CrisisDirector(
    private val eventRepository: EventRepository,
    private val difficulty: () -> Difficulty = { Difficulty.NORMAL }
) {

    private val flags = mutableSetOf<String>()
    private val resolved = mutableSetOf<String>()

    /** The crisis selected for the current turn; null once resolved or when none triggered. */
    var currentEvent: HistoricalEvent? = null
        private set

    val eventFlags: Set<String> get() = flags.toSet()
    val resolvedEventIds: Set<String> get() = resolved.toSet()

    fun restore(eventFlags: Collection<String>, resolvedIds: Collection<String>, current: HistoricalEvent? = null) {
        flags.clear()
        flags.addAll(eventFlags)
        resolved.clear()
        resolved.addAll(resolvedIds)
        currentEvent = current
    }

    /** Re-installs a saved turn's still-pending crisis instead of selecting again. */
    fun restoreCurrent(event: HistoricalEvent?) {
        currentEvent = event
    }

    fun eventById(id: String): HistoricalEvent? = eventRepository.getEventById(id)?.let(::scaled)

    fun addFlags(newFlags: Collection<String>): Boolean = flags.addAll(newFlags)

    /**
     * Picks this turn's crisis among unresolved events whose triggers match [triggerFlags]: the highest tier wins
     * (nation-specific, then scheduled historical, then generic), and a (gameSeed, turn) draw picks within the tier.
     */
    fun selectEvent(turn: Int, nationId: String, triggerFlags: Set<String>, gameSeed: Long): HistoricalEvent? {
        val (year, month) = TurnClock.yearMonth(turn)
        val tiers = eventRepository.getEventsMatchingTriggers(
            year = year,
            month = month,
            nationId = nationId,
            activeFlags = triggerFlags
        ).filter { it.id !in resolved }
            .groupBy { ev ->
                when {
                    ev.trigger.targetCountry?.equals(nationId, ignoreCase = true) == true -> 3
                    ev.trigger.year != null -> 2
                    else -> 1
                }
            }
        // Sorted by id so the draw does not depend on repository iteration order.
        val candidates = tiers.maxByOrNull { it.key }?.value?.sortedBy { it.id }.orEmpty()
        currentEvent = candidates.takeIf { it.isNotEmpty() }
            ?.let { it[DeterministicRng.fromSeed(gameSeed, CRISIS_STREAM_KEY, turn.toLong()).nextInt(it.size)] }
            ?.let(::scaled)
        return currentEvent
    }

    private fun scaled(event: HistoricalEvent): HistoricalEvent {
        val d = difficulty()
        if (d.eventSeverityMul == 1.0) return event
        return event.copy(choices = event.choices.map { it.copy(stateModifiers = scaleHarmful(it.stateModifiers, d.eventSeverityMul)) })
    }

    fun scheduledEvent(turn: Int): HistoricalEvent? {
        val (year, month) = TurnClock.yearMonth(turn)
        return eventRepository.getEventsForTurn(year, month).firstOrNull()
    }

    /**
     * Applies [choiceId] of the current crisis once. An unaffordable choice is refused without any state change
     * while another choice is affordable; when none is, any choice applies (shortfall deficit-financed, see
     * [applyStateModifiers]) so the turn can never lock up.
     */
    fun resolve(choiceId: String, state: SimulationState): CrisisResolution {
        val event = currentEvent ?: return CrisisResolution.NoActiveCrisis
        if (event.id in resolved) return CrisisResolution.AlreadyResolved
        val choice = event.choices.firstOrNull { it.choiceId.equals(choiceId, ignoreCase = true) }
            ?: return CrisisResolution.UnknownChoice
        if (!CrisisModalPresenter.isAffordable(choice.stateModifiers, state) && anyAffordable(event, state)) {
            return CrisisResolution.Unaffordable
        }

        resolved.add(event.id)
        applyStateModifiers(choice.stateModifiers, state)
        currentEvent = null
        return CrisisResolution.Applied(event, choice)
    }

    /** Treasury shortfall goes to debt, as in the engine's fiscal step; PP may go below the choice's cost. */
    fun applyStateModifiers(modifiers: Map<String, Any>, state: SimulationState) {
        val stab = (modifiers["stability_delta"] as? Number)?.toDouble() ?: 0.0
        val money = (modifiers["money_delta"] as? Number)?.toDouble() ?: 0.0
        val pp = (modifiers["political_power_delta"] as? Number)?.toDouble() ?: 0.0
        val op = (modifiers["opinion_delta"] as? Number)?.toDouble() ?: 0.0
        val opposition = (modifiers["opposition_delta"] as? Number)?.toDouble() ?: 0.0
        val readiness = (modifiers["military_readiness_delta"] as? Number)?.toDouble() ?: 0.0
        val flag = modifiers["add_flag"] as? String

        if (stab != 0.0) state.stability = max(0.0, min(100.0, state.stability + stab))
        if (money != 0.0) {
            val next = state.money + money
            if (next < 0.0) state.debt += -next
            state.money = max(0.0, next)
        }
        if (pp != 0.0) adjustPoliticalPower(state, pp)
        if (op != 0.0) state.publicOpinion = max(0.0, min(100.0, state.publicOpinion + op))
        if (opposition != 0.0) state.opposition = max(0.0, state.opposition + opposition)
        if (readiness != 0.0) state.supplyLevel = max(0.0, min(100.0, state.supplyLevel + readiness))
        if (!flag.isNullOrBlank()) flags.add(flag)
    }

    fun deriveDynamicStateFlags(state: SimulationState, defcon: Int): Set<String> {
        val dynamic = mutableSetOf<String>()
        if (state.stability < 40.0) dynamic.add("state_stability_low")
        if (defcon <= 3) dynamic.add("state_defcon_le_3")
        if (state.inflation > 0.06) dynamic.add("state_inflation_high")
        if (state.gdp > 0 && (state.debt / state.gdp) > 0.60) dynamic.add("state_debt_ratio_high")
        if (state.publicOpinion < 35.0 || state.riotsCount > 0) dynamic.add("state_unrest_high")
        if (state.politicalPower < 30.0) dynamic.add("state_pp_low")
        if (state.bilateralRelations < 30.0) dynamic.add("state_relation_crisis")
        if (state.borderProvocations > 0 || state.isAtWar) dynamic.add("state_border_tension_high")
        if (state.coercionEvents > 0) dynamic.add("state_intel_exposed")
        if (state.techTier >= 2) dynamic.add("state_covert_active")
        return dynamic
    }

    companion object {
        private const val PP_OFFSET_LIMIT = 100.0
        // Distinct from the engine's pressure/cycle/shock stream keys on the same game seed.
        private const val CRISIS_STREAM_KEY = 0x43524953L

        /** Keys whose harmful sign is scaled: falls in stability/opinion/treasury, rises in opposition. */
        private val HARMFUL_SIGN = mapOf("stability_delta" to -1, "opinion_delta" to -1, "money_delta" to -1, "opposition_delta" to 1)

        /** Multiplies only the harmful side of each listed delta by [mul]; gains and other keys pass through. */
        fun scaleHarmful(modifiers: Map<String, Any>, mul: Double): Map<String, Any> = modifiers.mapValues { (key, value) ->
            val sign = HARMFUL_SIGN[key]
            val v = (value as? Number)?.toDouble()
            if (sign == null || v == null || v * sign <= 0.0) value else v * mul
        }

        fun anyAffordable(event: HistoricalEvent, state: SimulationState): Boolean =
            event.choices.any { CrisisModalPresenter.isAffordable(it.stateModifiers, state) }

        /** The choice a player most likely takes: first affordable, else the least negative money delta. */
        fun likelyChoice(event: HistoricalEvent, state: SimulationState): EventChoice? =
            event.choices.firstOrNull { CrisisModalPresenter.isAffordable(it.stateModifiers, state) }
                ?: event.choices.maxByOrNull { (it.stateModifiers["money_delta"] as? Number)?.toDouble() ?: 0.0 }

        /** Political power is stability/opinion-derived plus an offset; decisions move only the offset. */
        fun adjustPoliticalPower(state: SimulationState, delta: Double) {
            state.politicalPowerOffset = (state.politicalPowerOffset + delta).coerceIn(-PP_OFFSET_LIMIT, PP_OFFSET_LIMIT)
        }
    }
}
