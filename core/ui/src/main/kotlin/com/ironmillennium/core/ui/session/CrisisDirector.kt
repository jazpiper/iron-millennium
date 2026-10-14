package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventRecurrence
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.ui.model.TurnClock
import com.ironmillennium.core.ui.wireframe.CrisisModalPresenter
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** Outcome of [CrisisDirector.resolve]. */
sealed interface CrisisResolution {
    data class Applied(val event: HistoricalEvent, val choice: EventChoice) : CrisisResolution
    data object NoActiveCrisis : CrisisResolution
    data object AlreadyResolved : CrisisResolution
    data object UnknownChoice : CrisisResolution
    data object Unaffordable : CrisisResolution
}

/**
 * Crisis event selection and resolution: owns the campaign's event flags, resolved event ids and the turn each
 * event was last resolved, and applies choice state modifiers to the live [SimulationState]. Events leave here
 * already scaled by [nationGdp] (`money_gdp_share`), the [governmentIdeology]'s leaning ([leaningScaled]) and
 * [difficulty], so the modal, affordability and the applied deltas all see the same numbers.
 */
class CrisisDirector(
    private val eventRepository: EventRepository,
    private val nationGdp: () -> Double = { 0.0 },
    private val governmentIdeology: () -> Double = { 0.5 },
    private val difficulty: () -> Difficulty = { Difficulty.NORMAL }
) {

    private val flags = mutableSetOf<String>()
    private val resolved = mutableSetOf<String>()
    private val lastResolved = mutableMapOf<String, Int>()

    /** The crisis selected for the current turn; null once resolved or when none triggered. */
    var currentEvent: HistoricalEvent? = null
        private set

    val eventFlags: Set<String> get() = flags.toSet()
    val resolvedEventIds: Set<String> get() = resolved.toSet()
    val lastResolvedTurns: Map<String, Int> get() = lastResolved.toMap()

    fun restore(
        eventFlags: Collection<String>,
        resolvedIds: Collection<String>,
        current: HistoricalEvent? = null,
        lastResolvedTurns: Map<String, Int> = emptyMap()
    ) {
        flags.clear()
        flags.addAll(eventFlags)
        resolved.clear()
        resolved.addAll(resolvedIds)
        lastResolved.clear()
        lastResolved.putAll(lastResolvedTurns)
        currentEvent = current
    }

    /** Installs [event] as this turn's open crisis (a saved turn's, or a follow-up), re-armed so [resolve] accepts it again. */
    fun restoreCurrent(event: HistoricalEvent?) {
        event?.let { resolved.remove(it.id) }
        currentEvent = event
    }

    fun eventById(id: String): HistoricalEvent? = eventRepository.getEventById(id)?.let(::scaled)

    /** [id] was resolved less than its recurrence cooldown before [turn] (the rule every recurring crisis keeps). */
    fun recentlyResolved(id: String, turn: Int): Boolean {
        val last = lastResolved[id] ?: return false
        val cooldown = eventRepository.getEventById(id)?.recurrence?.cooldownTurns ?: EventRecurrence.DEFAULT_COOLDOWN_TURNS
        return turn - last < cooldown
    }

    /** Follow-up [id] (N3) scaled like any crisis, its description opened by the aftermath [lead] line. */
    fun followup(id: String, lead: String): HistoricalEvent? =
        eventRepository.getEventById(id)?.let { scaled(it.copy(description = "$lead\n${it.description}")) }

    fun addFlags(newFlags: Collection<String>): Boolean = flags.addAll(newFlags)

    /**
     * Picks this turn's crisis among events whose triggers match [triggerFlags]: the highest tier wins
     * (nation-specific, then scheduled historical, then generic), and a (gameSeed, turn) draw picks within the tier.
     * In the campaign every event fires once and extended-only templates are skipped. In the [extended] reign
     * generic events recur once their cooldown has passed since they were last resolved, [PHASE_EXTENDED_FLAG]
     * is active, a month passes quietly with 1 − [EXTENDED_CRISIS_CHANCE], and the draw is weighted toward events
     * whose state flags match ([selectionWeight]); extended-only templates start after [EXTENDED_GRACE_TURNS].
     */
    fun selectEvent(turn: Int, nationId: String, triggerFlags: Set<String>, gameSeed: Long, extended: Boolean = false): HistoricalEvent? {
        val (year, month) = TurnClock.yearMonth(turn)
        val tiers = eventRepository.getEventsMatchingTriggers(
            year = year,
            month = month,
            nationId = nationId,
            activeFlags = if (extended) triggerFlags + PHASE_EXTENDED_FLAG else triggerFlags
        ).filter { if (extended) isEligibleExtended(it, turn) else it.id !in resolved && it.recurrence?.extendedOnly != true }
            .groupBy { ev ->
                when {
                    ev.trigger.targetCountry?.equals(nationId, ignoreCase = true) == true -> 3
                    ev.trigger.year != null -> 2
                    else -> 1
                }
            }
        // Sorted by id so the draw does not depend on repository iteration order.
        val candidates = tiers.maxByOrNull { it.key }?.value?.sortedBy { it.id }.orEmpty()
        val rng = DeterministicRng.fromSeed(gameSeed, CRISIS_STREAM_KEY, turn.toLong())
        val picked = when {
            candidates.isEmpty() -> null
            !extended -> candidates[rng.nextInt(candidates.size)]
            rng.nextDouble() >= EXTENDED_CRISIS_CHANCE -> null
            else -> weightedPick(candidates, rng)
        }
        // A recurring event is re-armed so resolve() accepts it again.
        picked?.let { resolved.remove(it.id) }
        currentEvent = picked?.let(::scaled)
        return currentEvent
    }

    private fun isEligibleExtended(event: HistoricalEvent, turn: Int): Boolean {
        if (event.recurrence?.extendedOnly == true && turn <= TurnClock.CAMPAIGN_TURNS + EXTENDED_GRACE_TURNS) return false
        val recurs = event.trigger.year == null && event.trigger.targetCountry == null
        if (!recurs) return event.id !in resolved
        // No record (saves written before recurrence) means the event is due.
        val last = lastResolved[event.id] ?: return true
        val cooldown = event.recurrence?.cooldownTurns ?: EventRecurrence.DEFAULT_COOLDOWN_TURNS
        return turn - last >= cooldown
    }

    private fun weightedPick(candidates: List<HistoricalEvent>, rng: DeterministicRng): HistoricalEvent {
        var roll = rng.nextInt(candidates.sumOf(::selectionWeight))
        for (ev in candidates) {
            roll -= selectionWeight(ev)
            if (roll < 0) return ev
        }
        return candidates.last()
    }

    private fun scaled(event: HistoricalEvent): HistoricalEvent {
        val mul = difficulty().eventSeverityMul
        val leaning = Leaning.of(governmentIdeology())
        if (mul == 1.0 && leaning == Leaning.CENTRIST && event.choices.none { MONEY_GDP_SHARE in it.stateModifiers }) return event
        return event.copy(choices = event.choices.map { c ->
            val mods = leaningScaled(withGdpMoney(c.stateModifiers), leaning)
            c.copy(stateModifiers = if (mul == 1.0) mods else scaleHarmful(mods, mul))
        })
    }

    /** Replaces `money_gdp_share` (fraction of annual GDP) with `money_delta`, rounded to $1M, in the same position. */
    private fun withGdpMoney(modifiers: Map<String, Any>): Map<String, Any> {
        if (MONEY_GDP_SHARE !in modifiers) return modifiers
        return modifiers.entries.associate { (key, value) ->
            if (key != MONEY_GDP_SHARE) key to value
            else "money_delta" to ((value as Number).toDouble() * nationGdp() / 1e6).roundToLong() * 1e6
        }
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
        lastResolved[event.id] = state.turn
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
        val struggle = (modifiers[POWER_STRUGGLE_TURNS_KEY] as? Number)?.toInt() ?: 0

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
        if (struggle > 0) state.powerStruggleTurns = max(state.powerStruggleTurns, struggle)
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
        // Only extended-only templates require these three, so campaign selection is unaffected.
        if (state.unemployment >= state.naturalUnemployment + 1.0) dynamic.add("state_unemployment_high")
        if (state.money < state.gdp * 0.02) dynamic.add("state_treasury_low")
        if (state.opposition >= 15.0) dynamic.add("state_opposition_high")
        // Non-democracy under its power-struggle threshold (POLITICS_PLAN §3.1); the extended power-struggle template needs it.
        if (state.powerStruggleRisk) dynamic.add(POWER_STRUGGLE_FLAG)
        return dynamic
    }

    companion object {
        /** Active on every extended-reign turn; templates that fit any situation require only this flag. */
        const val PHASE_EXTENDED_FLAG = "phase_extended"
        const val POWER_STRUGGLE_FLAG = "state_power_struggle"
        /** Choice modifier starting a power struggle of that many months (WORLD_AI §3.5). */
        const val POWER_STRUGGLE_TURNS_KEY = "power_struggle_turns"
        /** Extended-reign monthly crisis odds, the campaign's measured crisis-turn share (~64%); without it every month has one. */
        const val EXTENDED_CRISIS_CHANCE = 0.65
        /** T121-126: the new government's honeymoon has no procedural crises, so the T120 trough can recover first. */
        const val EXTENDED_GRACE_TURNS = 6
        private const val MONEY_GDP_SHARE = "money_gdp_share"
        private const val PP_OFFSET_LIMIT = 100.0
        // Distinct from the engine's pressure/cycle/shock stream keys on the same game seed.
        private const val CRISIS_STREAM_KEY = 0x43524953L

        /** Extended-reign draw weight: 1, plus 2 per matched state flag, so situational crises outweigh baseline ones. */
        fun selectionWeight(event: HistoricalEvent): Int = 1 + 2 * event.trigger.requiredFlags.count { it != PHASE_EXTENDED_FLAG }

        /** Keys whose harmful sign is scaled: falls in stability/opinion/treasury, rises in opposition. */
        private val HARMFUL_SIGN = mapOf("stability_delta" to -1, "opinion_delta" to -1, "money_delta" to -1, "opposition_delta" to 1)

        /** Multiplies only the harmful side of each listed delta by [mul]; gains and other keys pass through. */
        fun scaleHarmful(modifiers: Map<String, Any>, mul: Double): Map<String, Any> = modifiers.mapValues { (key, value) ->
            val sign = HARMFUL_SIGN[key]
            val v = (value as? Number)?.toDouble()
            if (sign == null || v == null || v * sign <= 0.0) value else v * mul
        }

        /**
         * A choice's side: military readiness sign, else political power sign. Asserting state power (PP gain, readiness
         * up) reads hawkish, spending it on concessions (PP cost, readiness down) dovish; neither is centrist.
         */
        fun choiceLeaning(modifiers: Map<String, Any>): Leaning {
            val readiness = (modifiers["military_readiness_delta"] as? Number)?.toDouble() ?: 0.0
            val side = if (readiness != 0.0) readiness else (modifiers["political_power_delta"] as? Number)?.toDouble() ?: 0.0
            return when {
                side > 0.0 -> Leaning.HAWKISH
                side < 0.0 -> Leaning.DOVISH
                else -> Leaning.CENTRIST
            }
        }

        /** POLITICS_PLAN P3: an opposition cost on the [government]'s side ×0.7, on the other side ×1.3; centrist either way ×1. */
        fun leaningScaled(modifiers: Map<String, Any>, government: Leaning): Map<String, Any> {
            val cost = (modifiers["opposition_delta"] as? Number)?.toDouble() ?: return modifiers
            val side = choiceLeaning(modifiers)
            if (cost <= 0.0 || government == Leaning.CENTRIST || side == Leaning.CENTRIST) return modifiers
            val mul = if (side == government) SimulationConstants.OPPOSITION_ALIGNED_MUL else SimulationConstants.OPPOSITION_OPPOSED_MUL
            return modifiers + ("opposition_delta" to cost * mul)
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
