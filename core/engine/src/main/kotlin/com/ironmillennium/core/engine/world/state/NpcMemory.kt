package com.ironmillennium.core.engine.world.state

import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.NationId
import kotlin.math.max
import kotlin.math.min

data class ObservedAction(
    val turn: Int,
    val actor: NationId,
    val actionKey: ActionKey,
    val target: NationId?,
    val isHostile: Boolean,
    val detected: Boolean = true
)

/**
 * Historical memory maintained per NPC nation.
 * Tracks Grievance, Goodwill, and observed actions over the last [FATIGUE_WINDOW] turns
 * (reaction slots only look at the last 3 of those, §2.6).
 */
data class NpcMemory(
    val grievance: Map<NationId, Double> = emptyMap(),
    val goodwill: Map<NationId, Double> = emptyMap(),
    val observed: List<ObservedAction> = emptyList()
) {
    fun getGrievance(target: NationId): Double = grievance[target] ?: 0.0
    fun getGoodwill(target: NationId): Double = goodwill[target] ?: 0.0

    /**
     * Decays Grievance and Goodwill by 5% each month and drops actions outside the fatigue window.
     */
    fun decayAndPrune(currentTurn: Int): NpcMemory {
        val newGr = grievance.mapValues { (_, v) -> (v * 0.95).coerceAtLeast(0.0) }
            .filterValues { it >= 0.5 }
        val newGw = goodwill.mapValues { (_, v) -> (v * 0.95).coerceAtLeast(0.0) }
            .filterValues { it >= 0.5 }
        val recentActions = observed.filter { currentTurn - it.turn < FATIGUE_WINDOW }
        return copy(grievance = newGr, goodwill = newGw, observed = recentActions)
    }

    /** §5.1 fatigue: each repeat of the same action by [actor] within 12 turns halves the next shock. */
    fun fatigueMultiplier(actor: NationId, key: ActionKey, currentTurn: Int): Double {
        val repeats = observed.count { it.actor == actor && it.actionKey == key && currentTurn - it.turn < FATIGUE_WINDOW }
        return Math.pow(0.5, repeats.toDouble())
    }

    companion object {
        const val FATIGUE_WINDOW: Int = 12
    }

    fun recordAction(
        turn: Int,
        actor: NationId,
        key: ActionKey,
        target: NationId?,
        isHostile: Boolean
    ): NpcMemory {
        val newActions = observed + ObservedAction(turn, actor, key, target, isHostile)
        val grDelta = when (key) {
            ActionKey.SANCTIONS_TARGETED -> 15.0
            ActionKey.SANCTIONS_COMPREHENSIVE -> 30.0
            ActionKey.DENOUNCE -> 5.0
            ActionKey.EXPEL_DIPLOMATS -> 10.0
            ActionKey.WITHDRAW_TREATY -> 40.0
            else -> when {
                !isHostile -> 0.0
                key.isCovert -> 20.0 // exposed covert op (§2.6)
                else -> 10.0
            }
        }
        val gwDelta = when (key) {
            ActionKey.ECONOMIC_AID -> 10.0
            ActionKey.EXPEDITIONARY_CONTRIBUTION -> 25.0
            ActionKey.UN_VOTE -> 5.0
            ActionKey.SUMMIT -> 8.0
            ActionKey.CURRENCY_SWAP -> 15.0
            else -> if (!isHostile) 5.0 else 0.0
        }

        val updatedGr = if (grDelta > 0.0) {
            grievance + (actor to min(100.0, getGrievance(actor) + grDelta))
        } else grievance

        val updatedGw = if (gwDelta > 0.0) {
            goodwill + (actor to min(100.0, getGoodwill(actor) + gwDelta))
        } else goodwill

        return copy(grievance = updatedGr, goodwill = updatedGw, observed = newActions)
    }
}
