package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.model.WarTarget
import com.ironmillennium.core.engine.world.state.WorldState

/**
 * Result combining single-nation domestic TurnSnapshot and multilateral WorldPhaseResult.
 */
data class TurnEngineResult(
    val snapshot: TurnSnapshot,
    val worldPhaseResult: WorldPhaseResult
)

/**
 * TurnEngine: Integrated 120-turn master simulation engine combining
 * single-nation domestic simulation (Phases 1-5 & 7) and multi-actor World AI (Phase 6).
 */
class TurnEngine(
    val playerEngine: IronMillenniumEngine = IronMillenniumEngine(),
    var worldState: WorldState = WorldState.initial(playerEngine.state.turn),
    val gameSeed: Long = 42L,
    val playerNation: NationId = NationId.KOR
) {
    val turn: Int get() = playerEngine.state.turn

    /**
     * Executes one complete monthly turn across domestic and multilateral world pipelines.
     */
    fun step(
        policy: PolicyControls,
        playerOrders: PlayerOrders = PlayerOrders(),
        activeWarTarget: WarTarget? = null
    ): TurnEngineResult {
        // Domestic Simulation Tick (Phases 1-5 & 7)
        val snapshot = playerEngine.step(policy, activeWarTarget)

        // Multilateral World AI Simulation Tick (Phase 6)
        val worldResult = WorldAiEngine.runWorldPhase(
            worldState = worldState,
            playerOrders = playerOrders,
            gameSeed = gameSeed,
            playerNation = playerNation
        )
        worldState = worldResult.updatedWorldState

        return TurnEngineResult(
            snapshot = snapshot,
            worldPhaseResult = worldResult
        )
    }
}
