package com.ironmillennium.core.engine.tech

import kotlin.math.max
import kotlin.math.min

/**
 * Pure mathematical functions and constants governing Crash Program Acceleration Dynamics.
 */
object CrashProgram {

    const val TREASURY_COST_SURGE_MULTIPLIER: Double = 3.0 // 300%
    const val RESOURCE_COST_SURGE_MULTIPLIER: Double = 2.0 // 200%
    const val STABILITY_DECAY_PER_PROJECT: Double = 1.0 // -1.0 stability per accelerated project
    const val CROWDING_OUT_DRAG: Double = -0.001 // -0.1%p potential GDP growth drag
    const val CIRCUIT_BREAKER_TREASURY_RATIO: Double = 1.5 // money < 1.5 * accelerated monthly cost
    const val PROGRESS_LOSS_ON_BURNOUT_MONTHS: Double = 2.0 // loses 2 months progress on failure
    const val MAX_BURNOUT_PROBABILITY: Double = 0.25

    /**
     * Calculates diminishing returns speed bonus based on consecutive accelerated months (m).
     *
     * - Month 1: +30% (+0.30)
     * - Month 2: +25% (+0.25)
     * - Month 3+: +15% (+0.15)
     */
    fun calculateSpeedBonus(consecutiveMonths: Int): Double {
        return when {
            consecutiveMonths <= 0 -> 0.0
            consecutiveMonths == 1 -> 0.30
            consecutiveMonths == 2 -> 0.25
            else -> 0.15
        }
    }

    /**
     * Calculates burnout failure risk probability.
     *
     * - Month 1~2: 0%
     * - Month >= 3: min(0.25, 0.05 * (m - 2))
     *   (Month 3: 5%, Month 4: 10%, Month 5: 15%, Month 6: 20%, Month 7+: 25%)
     */
    fun calculateBurnoutProbability(consecutiveMonths: Int): Double {
        if (consecutiveMonths < 3) return 0.0
        return min(MAX_BURNOUT_PROBABILITY, 0.05 * (consecutiveMonths - 2))
    }

    /**
     * Rolls for burnout failure given an RNG roll in [0.0, 1.0).
     */
    fun isBurnoutFailure(consecutiveMonths: Int, roll: Double): Boolean {
        val probability = calculateBurnoutProbability(consecutiveMonths)
        return probability > 0.0 && roll < probability
    }

    /**
     * Applies progress loss on burnout failure, clamping to 0.0.
     */
    fun applyBurnoutProgressLoss(currentProgressMonths: Double): Double {
        return max(0.0, currentProgressMonths - PROGRESS_LOSS_ON_BURNOUT_MONTHS)
    }

    /**
     * Calculates crowding out drag on potential GDP growth.
     *
     * If >= 2 accelerated slots OR consecutive months >= 6, drag = -0.001 (-0.1%p).
     * Otherwise 0.0.
     */
    fun calculateCrowdingOutDrag(
        activeAcceleratedSlotCount: Int,
        maxConsecutiveMonths: Int
    ): Double {
        return if (activeAcceleratedSlotCount >= 2 || maxConsecutiveMonths >= 6) {
            CROWDING_OUT_DRAG
        } else {
            0.0
        }
    }

    /**
     * Evaluates emergency circuit breaker condition.
     *
     * If money < 1.5 * accelerated monthly cost, immediately force-cancels acceleration.
     */
    fun shouldTriggerCircuitBreaker(
        currentMoney: Double,
        acceleratedMonthlyCost: Double
    ): Boolean {
        if (acceleratedMonthlyCost <= 0.0) return false
        return currentMoney < CIRCUIT_BREAKER_TREASURY_RATIO * acceleratedMonthlyCost
    }
}
