package com.ironmillennium.core.engine.world.script

import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.NationId

/**
 * Nuclear program lifecycle stages for minor actors (e.g. PRK, IRN, PAK).
 */
enum class NuclearStage {
    NONE,
    SUSPECTED,
    ENRICHING,
    TESTED,
    ARSENAL
}

/**
 * State representation for scripted minor actors (PRK, TWN, PAK, IRQ, IRN, GEO).
 */
data class MinorActorState(
    val id: NationId,
    val stateName: String,
    val currentState: String,
    val militaryStrength: Double,
    val stability: Double,
    val nuclearStatus: NuclearStage,
    val eventFlags: Set<String> = emptySet(),
    val turnsInCurrentState: Int = 0,
    val quoteSeed: String = "[SEED:P1_CYNIC]"
) {
    fun withState(newState: String): MinorActorState {
        return if (newState == currentState) {
            copy(turnsInCurrentState = turnsInCurrentState + 1)
        } else {
            copy(currentState = newState, turnsInCurrentState = 1)
        }
    }

    fun hasFlag(flag: String): Boolean = eventFlags.contains(flag)
    fun addFlag(flag: String): MinorActorState = copy(eventFlags = eventFlags + flag)
    fun removeFlag(flag: String): MinorActorState = copy(eventFlags = eventFlags - flag)
}

/**
 * Candidate probabilistic action defined for a state machine state.
 */
data class MinorActionCandidate(
    val actionId: String,
    val description: String,
    val baseProbability: Double,
    val isHistoricalAnchorEvent: Boolean = false,
    val target: NationId? = null,
    val actionKey: ActionKey
)
