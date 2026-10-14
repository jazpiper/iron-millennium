package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.ImmediateModifiers
import kotlin.math.pow
import kotlin.math.roundToInt

/** One budgeted model-interpreted action: its turn and category (ministry for directives, counterpart for diplomacy). */
data class DirectiveUse(val turn: Int, val category: String)

/**
 * Limits on model-interpreted player actions (docs/AI_PROMPT_ENGINEERING.md §9.5): [PER_TURN] per turn, capped
 * immediate effects, a PP cost, and positive effects halved per prior use of the same category within [WINDOW_MONTHS].
 */
class DirectiveLimiter {

    /** Uses still inside the window; persisted in the session extras (old saves: empty). */
    var uses: List<DirectiveUse> = emptyList()
        private set

    fun restore(saved: List<DirectiveUse>) {
        uses = saved
    }

    fun remaining(turn: Int): Int = (PER_TURN - uses.count { it.turn == turn }).coerceAtLeast(0)

    /** Prior uses of [category] in the [WINDOW_MONTHS] ending at [turn]. */
    fun priorUses(category: String, turn: Int): Int = uses.count { it.category == category && it.turn > turn - WINDOW_MONTHS && it.turn <= turn }

    /**
     * Records the use and returns what to apply: [interpreted] capped (money to [MONEY_GDP_SHARE] of [annualGdp]),
     * positive parts scaled by 0.5^k, minus the disposition's PP cost. Fixed-cost dispositions pass through unchanged.
     */
    fun admit(interpreted: ImmediateModifiers, disposition: CommandDisposition, category: String, turn: Int, annualGdp: Double): ImmediateModifiers {
        val factor = take(category, turn)
        if (RealismFilter.fixedCost(disposition) != null) return interpreted
        val moneyCap = MONEY_GDP_SHARE * annualGdp
        val money = interpreted.moneyDelta.coerceIn(-moneyCap, moneyCap)
        return ImmediateModifiers(
            stabilityDelta = diminish(interpreted.stabilityDelta.coerceIn(-STABILITY_CAP, STABILITY_CAP), factor),
            moneyDelta = if (money > 0.0) money * factor else money,
            politicalPowerDelta = diminish(interpreted.politicalPowerDelta.coerceIn(-POLITICAL_POWER_CAP, POLITICAL_POWER_CAP), factor) -
                ppCost(disposition)
        )
    }

    /** Records a use of [category] on [turn] and returns its diminishing factor, 0.5^(prior uses in the window). */
    fun take(category: String, turn: Int): Double {
        val factor = 0.5.pow(priorUses(category, turn))
        uses = uses.filter { it.turn > turn - WINDOW_MONTHS } + DirectiveUse(turn, category)
        return factor
    }

    private fun diminish(value: Int, factor: Double): Int = if (value > 0) (value * factor).roundToInt() else value

    companion object {
        const val PER_TURN: Int = 1
        const val WINDOW_MONTHS: Int = 12
        /** With rounding, 2 or 3 still left a 5-ministry rotation +1 every month (spammer Grade A over 20%); 1 decays to 0. */
        const val STABILITY_CAP: Int = 1
        const val POLITICAL_POWER_CAP: Int = 10

        /** Of annual GDP: KOR T1 about $1.1B, a third of its monthly treasury growth in auto play. */
        const val MONEY_GDP_SHARE: Double = 0.002

        const val BASE_PP_COST: Int = 5

        /** Executed dispositions pay the review cost; a project conversion pays less because the project bills monthly. */
        fun ppCost(disposition: CommandDisposition): Int = when (disposition) {
            CommandDisposition.APPROVED_DIRECT, CommandDisposition.COUNTER_EFFECT -> BASE_PP_COST
            CommandDisposition.ADAPTED_PROJECT -> 3
            CommandDisposition.REJECTED_IMPOSSIBLE, CommandDisposition.POLICY_PROHIBITED -> 0
        }
    }
}
