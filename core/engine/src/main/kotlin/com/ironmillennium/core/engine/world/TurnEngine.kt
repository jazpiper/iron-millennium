package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.model.WarTarget
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.state.WorldState

/**
 * Result combining single-nation domestic TurnSnapshot and multilateral WorldPhaseResult.
 */
data class TurnEngineResult(
    val snapshot: TurnSnapshot,
    val worldPhaseResult: WorldPhaseResult
)

/** Phase 6 entry point; swappable so callers (and tests) can observe a failing world phase. */
fun interface WorldPhaseRunner {
    fun run(
        worldState: WorldState,
        playerOrders: PlayerOrders,
        gameSeed: Long,
        playerNation: NationId,
        playerGdp: Double
    ): WorldPhaseResult
}

/**
 * TurnEngine: Integrated 120-turn master simulation engine combining
 * single-nation domestic simulation (Phases 1-5 & 7) and multi-actor World AI (Phase 6).
 */
class TurnEngine(
    val playerEngine: IronMillenniumEngine = IronMillenniumEngine(),
    var worldState: WorldState = WorldState.initial(playerEngine.state.turn),
    val gameSeed: Long = 42L,
    val playerNation: NationId = NationId.KOR,
    private val worldPhase: WorldPhaseRunner = WorldPhaseRunner(WorldAiEngine::runWorldPhase)
) {
    val turn: Int get() = playerEngine.state.turn

    // Values written by the last world → domestic coupling; the domestic step's drift from them flows back to the world.
    private var coupledAlly: NationId? = null
    private var coupledRelation: Double = 0.0
    private var coupledAlliesCount: Int = 0

    init {
        require(worldState.turn == playerEngine.state.turn) {
            "World turn ${worldState.turn} != domestic turn ${playerEngine.state.turn}"
        }
        coupleWorldIntoDomestic()
    }

    /**
     * Executes one complete monthly turn across domestic and multilateral world pipelines.
     * The world phase is computed first (pure), so a failure there leaves both turn counters untouched.
     */
    fun step(
        policy: PolicyControls,
        playerOrders: PlayerOrders = PlayerOrders(),
        activeWarTarget: WarTarget? = null
    ): TurnEngineResult {
        check(worldState.turn == playerEngine.state.turn) {
            "World turn ${worldState.turn} != domestic turn ${playerEngine.state.turn}"
        }

        // Multilateral World AI Simulation Tick (Phase 6), computed on the current state without committing
        val worldResult = worldPhase.run(worldState, playerOrders, gameSeed, playerNation, playerEngine.state.gdp)

        // Domestic Simulation Tick (Phases 1-5 & 7)
        val snapshot = playerEngine.step(policy, activeWarTarget)

        worldState = applyDomesticFeedback(worldResult.updatedWorldState)
        coupleWorldIntoDomestic()

        return TurnEngineResult(
            snapshot = snapshot,
            worldPhaseResult = worldResult
        )
    }

    /**
     * Domestic → world: relation drift since the last coupling moves the main-ally relation (both directions), and
     * each ally lost to ALLIANCE_ABANDONMENT removes one defense partner, weakest first.
     */
    private fun applyDomesticFeedback(world: WorldState): WorldState {
        val domestic = playerEngine.state
        var relations = world.relations
        val ally = coupledAlly
        val relationDelta = domestic.bilateralRelations - coupledRelation
        if (ally != null && relationDelta != 0.0) {
            relations = relations + mapOf(
                (ally to playerNation) to (world.getRelation(ally, playerNation) + relationDelta).coerceIn(-100.0, 100.0),
                (playerNation to ally) to (world.getRelation(playerNation, ally) + relationDelta).coerceIn(-100.0, 100.0)
            )
        }

        var treaties = world.activeTreaties
        repeat(coupledAlliesCount - domestic.alliesCount) {
            treaties = dropWeakestPartner(treaties, relations, world.turn)
        }

        return if (relations === world.relations && treaties === world.activeTreaties) world
        else world.copy(relations = relations, activeTreaties = treaties)
    }

    /**
     * Removes exactly one defense partner (lowest relation, then name): every active pact linking it to the player goes.
     * From a multilateral pact the player leaves, keeping bilateral pacts with its other parties.
     */
    private fun dropWeakestPartner(treaties: List<Treaty>, relations: Map<Pair<NationId, NationId>, Double>, turn: Int): List<Treaty> {
        fun isPlayerPact(t: Treaty) = t.type == TreatyType.DEFENSE_PACT && t.involves(playerNation) && !t.isExpired(turn)
        val dropped = treaties.filter(::isPlayerPact).flatMap { it.parties - playerNation }.distinct()
            .minWithOrNull(compareBy<NationId>({ relations[it to playerNation] ?: relations[playerNation to it] ?: 0.0 }, { it.name }))
            ?: return treaties
        return treaties.flatMap { treaty ->
            when {
                !isPlayerPact(treaty) || dropped !in treaty.parties -> listOf(treaty)
                treaty.parties.size == 2 -> emptyList()
                else -> listOf(treaty.copy(parties = treaty.parties - playerNation)) +
                    (treaty.parties - playerNation - dropped).map { partner ->
                        treaty.copy(id = "${treaty.id}_${playerNation.name}_${partner.name}", parties = setOf(playerNation, partner))
                    }
            }
        }
    }

    /** Feeds alliance structure into the domestic deterrence model: main-ally relation and defense-pact count. */
    private fun coupleWorldIntoDomestic() {
        val domestic = playerEngine.state
        val mainAlly = worldState.mainAlly(playerNation)
        if (mainAlly != null) {
            domestic.bilateralRelations = worldState.getRelation(mainAlly, playerNation)
        }
        domestic.alliesCount = worldState.defensePactPartners(playerNation).size
        coupledAlly = mainAlly
        coupledRelation = domestic.bilateralRelations
        coupledAlliesCount = domestic.alliesCount
    }
}
