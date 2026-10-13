package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.rules.SimulationConstants
import kotlin.math.min

/**
 * DEFCON level derivation per docs/UI_UX_SPEC.md §4.3 and BALANCE_PLAN.md B4: the lower of the stability band
 * (5 at >= 70, 4 at 50-69, 3 at 35-49, 2 at 20-34, 1 below 20) and the threat band; 1 while at war.
 */
object DefconCalculator {

    fun of(
        stability: Double,
        isAtWar: Boolean,
        deterrenceRatio: Double = 1.0,
        rivalRelation: Double = 0.0,
        regionalWar: Boolean = false
    ): Int = if (isAtWar) 1 else min(stabilityBand(stability), threatBand(deterrenceRatio, rivalRelation, regionalWar))

    fun of(state: SimulationState): Int =
        of(state.stability, state.isAtWar, state.deterrenceRatio, state.rivalRelation, state.regionalWar)

    fun stabilityBand(stability: Double): Int = when {
        stability >= 70.0 -> 5
        stability >= 50.0 -> 4
        stability >= 35.0 -> 3
        stability >= 20.0 -> 2
        else -> 1
    }

    /** Deterrence ratio < 1.0 → 4, < 0.7 → 3; a regional world war or rival relation <= -70 (WAR_CRISIS) → 2. */
    fun threatBand(deterrenceRatio: Double, rivalRelation: Double, regionalWar: Boolean): Int = when {
        regionalWar || rivalRelation <= SimulationConstants.WAR_CRISIS_RELATION -> 2
        deterrenceRatio < 0.7 -> 3
        deterrenceRatio < 1.0 -> 4
        else -> 5
    }
}
