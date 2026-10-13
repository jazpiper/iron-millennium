package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.WarTarget
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.state.WorldState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TurnEngineCouplingTest {

    private val policy = PolicyControls(
        defenseShare = 0.28,
        infraShare = 0.15,
        rdShare = 0.12,
        socialShare = 0.25,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 100.0,
        steelImportTarget = 20.0
    )

    private fun playerPactCount(world: WorldState, partner: NationId): Int =
        world.activeTreaties.count { it.type == TreatyType.DEFENSE_PACT && it.parties == setOf(NationId.KOR, partner) }

    @Test
    fun securityDilemmaDriftPersistsInWorldRelations() {
        val worldOnly = mutableListOf<WorldState>()
        val engine = TurnEngine(gameSeed = 42L, worldPhase = WorldPhaseRunner { w, o, s, p, g ->
            WorldAiEngine.runWorldPhase(w, o, s, p, g).also { worldOnly.add(it.updatedWorldState) }
        })
        // Deterrence ratio far above 3.5: the full -0.5 security-dilemma drift every turn, and no coercion.
        engine.playerEngine.state.bonusDeterrence = 10.0

        repeat(12) {
            engine.step(policy)
            val phaseOutput = worldOnly.last()
            assertEquals(phaseOutput.getRelation(NationId.USA, NationId.KOR) - 0.5, engine.worldState.getRelation(NationId.USA, NationId.KOR), 1e-9)
            assertEquals(phaseOutput.getRelation(NationId.KOR, NationId.USA) - 0.5, engine.worldState.getRelation(NationId.KOR, NationId.USA), 1e-9)
            assertEquals(engine.worldState.getRelation(NationId.USA, NationId.KOR), engine.playerEngine.state.bilateralRelations, 1e-9)
        }
    }

    // First turn whose game-seed (42) pressure draws fire a coercion event of the abandonment type at max pressure.
    private val abandonmentTurn = (1..120).first { t ->
        val rng = IronMillenniumEngine.pressureRng(42L, t)
        rng.nextDouble() < SimulationConstants.COERCION_P_MAX && rng.nextDouble() >= 0.80
    }

    private fun abandonmentEngine(world: WorldState, player: NationId = NationId.KOR): TurnEngine {
        val domestic = SimulationState(turn = abandonmentTurn, nationIso = player.name).apply {
            bonusDeterrence = -100.0
            deterrenceGapMonths = 11
        }
        return TurnEngine(playerEngine = IronMillenniumEngine(domestic), worldState = world, gameSeed = 42L, playerNation = player)
    }

    @Test
    fun allianceAbandonmentDissolvesPactAndStaysReduced() {
        val engine = abandonmentEngine(WorldState.initial(abandonmentTurn))
        assertEquals(1, engine.playerEngine.state.alliesCount)
        val otherTreaties = engine.worldState.activeTreaties.filter { !it.involves(NationId.KOR) }

        val result = engine.step(policy)
        assertEquals("ALLIANCE_ABANDONMENT", result.snapshot.coercionEvent)
        assertEquals(0, playerPactCount(engine.worldState, NationId.USA))
        assertTrue(engine.worldState.defensePactPartners(NationId.KOR).isEmpty())
        assertEquals(0, engine.playerEngine.state.alliesCount)
        assertTrue(engine.worldState.activeTreaties.containsAll(otherTreaties), "pacts not involving the player are untouched")

        engine.step(policy)
        assertEquals(0, engine.playerEngine.state.alliesCount, "abandonment must not be undone by the next coupling")
        assertTrue(engine.worldState.defensePactPartners(NationId.KOR).isEmpty())
    }

    @Test
    fun abandonmentInsideMultilateralPactLosesExactlyOneAlly() {
        val engine = abandonmentEngine(WorldState.initial(abandonmentTurn), NationId.GBR)
        assertEquals(3, engine.playerEngine.state.alliesCount)

        assertEquals("ALLIANCE_ABANDONMENT", engine.step(policy).snapshot.coercionEvent)
        assertEquals(2, engine.worldState.defensePactPartners(NationId.GBR).size)
        assertEquals(2, engine.playerEngine.state.alliesCount)
        val nato = engine.worldState.activeTreaties.single { it.id == "TRT_NATO_ALLIANCE" }
        assertEquals(setOf(NationId.USA, NationId.FRA, NationId.DEU), nato.parties, "the pact survives among the other members")

        engine.step(policy)
        assertTrue(engine.playerEngine.state.alliesCount <= 2, "abandonment must not be undone by the next coupling")
    }

    @Test
    fun abandonedPartnerInTwoPactsIsRemovedFromBoth() {
        val initial = WorldState.initial(abandonmentTurn)
        val world = initial.copy(
            activeTreaties = initial.activeTreaties +
                Treaty("TRT_TEST_TRILATERAL", TreatyType.DEFENSE_PACT, setOf(NationId.KOR, NationId.USA, NationId.JPN), 1),
            // USA becomes the weakest partner, and it is also linked through the bilateral US–KOR pact.
            relations = initial.relations + mapOf(
                (NationId.USA to NationId.KOR) to -50.0, (NationId.KOR to NationId.USA) to -50.0,
                (NationId.JPN to NationId.KOR) to 40.0, (NationId.KOR to NationId.JPN) to 40.0
            )
        )
        val engine = abandonmentEngine(world)
        assertEquals(2, engine.playerEngine.state.alliesCount)

        assertEquals("ALLIANCE_ABANDONMENT", engine.step(policy).snapshot.coercionEvent)
        assertEquals(setOf(NationId.JPN), engine.worldState.defensePactPartners(NationId.KOR))
        assertEquals(1, engine.playerEngine.state.alliesCount)
        assertEquals(1, playerPactCount(engine.worldState, NationId.JPN))
    }

    // First seed-42 turn whose pressure draws fire a coercion event at max pressure.
    private val coercionTurn = (1..120).first { t -> IronMillenniumEngine.pressureRng(42L, t).nextDouble() < SimulationConstants.COERCION_P_MAX }

    @Test
    fun playerAlliedWithEveryMajorHasNoRival() {
        val initial = WorldState.initial(coercionTurn)
        val pact = Treaty("TRT_TEST_GRAND_ALLIANCE", TreatyType.DEFENSE_PACT, NationId.MAJOR_NATIONS.toSet(), 1)
        val world = initial.copy(activeTreaties = initial.activeTreaties + pact)
        assertNull(world.rivalOf(NationId.KOR))

        // The world phase keeps the grand alliance, so every step runs the no-rival paths.
        val engine = TurnEngine(
            playerEngine = IronMillenniumEngine(SimulationState(turn = coercionTurn).apply { bonusDeterrence = -100.0 }),
            worldState = world,
            gameSeed = 42L,
            worldPhase = WorldPhaseRunner { w, o, s, p, g ->
                WorldAiEngine.runWorldPhase(w, o, s, p, g).let { r ->
                    val treaties = r.updatedWorldState.activeTreaties
                    r.copy(updatedWorldState = r.updatedWorldState.copy(activeTreaties = if (pact in treaties) treaties else treaties + pact))
                }
            }
        )
        assertEquals(0.0, engine.playerEngine.state.rivalRelation, 0.0)
        val first = engine.step(policy)
        assertTrue(first.snapshot.coercionEvent.isNotEmpty(), "coercion turn must fire")
        assertNull(first.declaredWar)
        assertNull(engine.worldState.rivalOf(NationId.KOR))
        assertEquals(0.0, engine.playerEngine.state.rivalRelation, 0.0)
        assertEquals(0, engine.worldState.playerWarCrisisTurns)
        repeat(3) { assertNull(engine.step(policy).declaredWar) }
    }

    @Test
    fun coercionInTheArmisticeTurnSurvivesTheTruceLift() {
        val initial = WorldState.initial(coercionTurn)
        // RUS is the rival and sits above the truce floor, so the truce lift must start from the coerced value.
        val others = NationId.MAJOR_NATIONS.filter { it != NationId.KOR && it != NationId.RUS }
        val world = initial.copy(
            relations = initial.relations +
                others.flatMap { listOf((it to NationId.KOR) to 20.0, (NationId.KOR to it) to 20.0) } +
                mapOf((NationId.RUS to NationId.KOR) to -25.0, (NationId.KOR to NationId.RUS) to -25.0)
        )
        val phaseOutputs = mutableListOf<WorldState>()
        val engine = TurnEngine(
            playerEngine = IronMillenniumEngine(SimulationState(turn = coercionTurn).apply { bonusDeterrence = -100.0 }),
            worldState = world,
            gameSeed = 42L,
            worldPhase = WorldPhaseRunner { w, o, s, p, g ->
                WorldAiEngine.runWorldPhase(w, o, s, p, g).also { phaseOutputs.add(it.updatedWorldState) }
            }
        )

        val result = engine.step(policy, activeWarTarget = WarTarget(forcePeace = true, targetNationId = "RUS"))
        assertFalse(result.snapshot.isAtWar)
        assertTrue(result.snapshot.coercionEvent.isNotEmpty(), "coercion turn must fire")
        val phase = phaseOutputs.single()
        assertEquals(NationId.RUS, phase.rivalOf(NationId.KOR))
        val expected = maxOf(
            phase.getRelation(NationId.RUS, NationId.KOR) + SimulationConstants.COERCION_RIVAL_RELATION_DELTA,
            SimulationConstants.TRUCE_RIVAL_RELATION
        )
        assertTrue(expected < phase.getRelation(NationId.RUS, NationId.KOR), "fixture must leave room for the coercion hit")
        assertEquals(expected, engine.worldState.getRelation(NationId.RUS, NationId.KOR), 1e-9)
        assertEquals(expected, engine.worldState.getRelation(NationId.KOR, NationId.RUS), 1e-9)
    }

    @Test
    fun acceptedDefensePactProposalCreatesSingleTreaty() {
        val initial = WorldState.initial(1)
        val world = initial.copy(
            relations = initial.relations + mapOf((NationId.KOR to NationId.GBR) to 100.0, (NationId.GBR to NationId.KOR) to 100.0)
        )
        val engine = TurnEngine(worldState = world, gameSeed = 42L)
        assertEquals(1, engine.playerEngine.state.alliesCount)
        val orders = PlayerOrders(diplomaticProposals = listOf(CandidateAction(ActionKey.DEFENSE_PACT, NationId.GBR, ppCost = 80)))

        val first = engine.step(policy, orders)
        assertTrue(first.worldPhaseResult.executedActions.single { it.actionKey == ActionKey.DEFENSE_PACT }.isSuccess)
        val pact = engine.worldState.activeTreaties.single { it.type == TreatyType.DEFENSE_PACT && it.parties == setOf(NationId.KOR, NationId.GBR) }
        assertEquals(1, pact.signedTurn)
        assertFalse(pact.isHistoricalBaseline)
        assertEquals(setOf(NationId.USA, NationId.GBR), engine.worldState.defensePactPartners(NationId.KOR))
        assertEquals(2, engine.playerEngine.state.alliesCount)

        val second = engine.step(policy, orders)
        assertTrue(second.worldPhaseResult.executedActions.single { it.actionKey == ActionKey.DEFENSE_PACT }.isSuccess)
        assertEquals(1, playerPactCount(engine.worldState, NationId.GBR), "a re-accepted pact must not duplicate the treaty")
        assertEquals(2, engine.playerEngine.state.alliesCount)
    }

    @Test
    fun twentyFourTurnRunIsDeterministic() {
        fun run(): Triple<List<Any>, WorldState, SimulationState> {
            val engine = TurnEngine(gameSeed = 1234L)
            val snapshots = (1..24).map { t ->
                val orders = if (t == 2) {
                    PlayerOrders(diplomaticProposals = listOf(CandidateAction(ActionKey.DEFENSE_PACT, NationId.JPN, ppCost = 80)))
                } else PlayerOrders()
                engine.step(policy, orders).snapshot
            }
            return Triple(snapshots, engine.worldState, engine.playerEngine.state)
        }

        val (snapshots1, world1, domestic1) = run()
        val (snapshots2, world2, domestic2) = run()
        assertEquals(snapshots1, snapshots2)
        assertEquals(world1, world2)
        assertEquals(domestic1, domestic2)
        assertEquals(25, world1.turn)
    }
}
