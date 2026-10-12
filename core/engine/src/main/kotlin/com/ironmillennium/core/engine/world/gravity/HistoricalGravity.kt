package com.ironmillennium.core.engine.world.gravity

import com.ironmillennium.core.engine.world.GravityBand
import com.ironmillennium.core.engine.world.Region
import kotlin.math.exp
import kotlin.math.min

/**
 * Historical Gravity Coefficient (G) calculator and monotonic damping engine.
 *
 * Formula:
 * G_raw(r, t) = G_floor + (G_max - G_floor) * exp(-lambda * D_tilde_{r,t})
 * Constants: G_max = 1.00, G_floor = 0.10, lambda = 3.00
 *
 * Monotonic recovery rate limiter:
 * G_{r,t} = min(G_raw(r, t), G_{r,t-1} + 0.02)
 * Ensures historical credibility drops rapidly upon divergence, but recovers at most +0.02 per month.
 */
object HistoricalGravity {

    const val G_MAX: Double = 1.00
    const val G_FLOOR: Double = 0.10
    const val LAMBDA: Double = 3.00
    const val MAX_MONTHLY_RECOVERY: Double = 0.02

    /**
     * Computes raw gravity from regional divergence D_tilde in [0.0, 1.0].
     */
    fun computeRawGravity(regionalDivergence: Double): Double {
        val d = regionalDivergence.coerceIn(0.0, 1.0)
        val g = G_FLOOR + (G_MAX - G_FLOOR) * exp(-LAMBDA * d)
        return g.coerceIn(G_FLOOR, G_MAX)
    }

    /**
     * Applies monotonic damping against previous turn gravity:
     * Drops are immediate, recoveries are capped at +0.02/month.
     */
    fun applyMonotonicDamping(rawGravity: Double, previousGravity: Double): Double {
        val maxAllowed = previousGravity + MAX_MONTHLY_RECOVERY
        return min(rawGravity, maxAllowed).coerceIn(G_FLOOR, G_MAX)
    }

    /**
     * Maps gravity coefficient G to GravityBand:
     * - HISTORICAL: G >= 0.60
     * - DRIFTING: 0.30 <= G < 0.60
     * - DIVERGED: G < 0.30
     */
    fun getGravityBand(gravity: Double): GravityBand {
        return when {
            gravity >= 0.60 -> GravityBand.HISTORICAL
            gravity >= 0.30 -> GravityBand.DRIFTING
            else -> GravityBand.DIVERGED
        }
    }
}
