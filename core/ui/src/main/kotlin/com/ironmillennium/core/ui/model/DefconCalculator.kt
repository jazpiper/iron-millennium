package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.SimulationState

/**
 * DEFCON level derivation per docs/UI_UX_SPEC.md §4.3:
 * 5 at stability >= 70, 4 at 50-69, 3 at 35-49, 2 at 20-34, 1 below 20 or while at war.
 */
object DefconCalculator {

    fun of(stability: Double, isAtWar: Boolean): Int = when {
        isAtWar -> 1
        stability >= 70.0 -> 5
        stability >= 50.0 -> 4
        stability >= 35.0 -> 3
        stability >= 20.0 -> 2
        else -> 1
    }

    fun of(state: SimulationState): Int = of(state.stability, state.isAtWar)
}
