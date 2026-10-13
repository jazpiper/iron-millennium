package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.diplomacy.WarState
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.engine.world.state.WorldStateCodec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T2: NPC-vs-NPC wars fill WorldState.activeWars (§2.9 war gate, §5.7 call to arms) and feed the regional-war input. */
class NpcWarTest {

    private fun phases(start: WorldState, seed: Long = 42L, player: NationId = NationId.KOR): Sequence<WorldPhaseResult> =
        generateSequence(WorldAiEngine.runWorldPhase(start, gameSeed = seed, playerNation = player)) {
            WorldAiEngine.runWorldPhase(it.updatedWorldState, gameSeed = seed, playerNation = player)
        }

    @Test
    fun iraqAnchorOpensAWarThatEndsByArmistice() {
        val results = phases(WorldState.initial(38)).take(60).toList()
        val opened = results.first()
        val war = opened.updatedWorldState.activeWars.single()
        assertEquals("WAR_T38_USA_IRQ", war.warId)
        assertEquals(setOf(NationId.IRQ), war.defenders)
        assertEquals(Region.MIDDLE_EAST, war.theater)
        assertTrue(opened.executedActions.any { it.actor == NationId.USA && it.actionKey == ActionKey.DECLARE_WAR && it.target == NationId.IRQ })
        assertTrue(opened.updatedWorldState.activeAnchors.single { it.id == "ANC_2003_03_IRAQ_INVASION" }.isExecuted)
        assertTrue(opened.worldDigest.records.any { it.actor == "USA" && it.actionType == "DECLARE_WAR" && it.target == "IRQ" })

        // APS rises every month without casualties; the war leaves activeWars once it reaches 100.
        val ongoing = results.takeWhile { it.updatedWorldState.activeWars.isNotEmpty() }.map { it.updatedWorldState.activeWars.single() }
        assertEquals(ongoing.map { it.armisticePressure }.sorted(), ongoing.map { it.armisticePressure })
        val endTurn = 38 + ongoing.size
        assertTrue(endTurn in 50..80, "armistice at T$endTurn")
        assertTrue(results[ongoing.size].updatedWorldState.activeWars.isEmpty())
        // Fought in the Middle East, so no playable region sees a regional world war.
        assertFalse(results.any { r -> (Region.entries - Region.MIDDLE_EAST).any(r.updatedWorldState::hasRegionalWorldWar) })
    }

    @Test
    fun alliedDefenderMakesARegionalWorldWarInItsTheater() {
        // A USA–GEO pact with a warm relation: the Georgia anchor still passes RUS's gate and the USA honors the call to arms.
        val base = WorldState.initial(103)
        val world = base.copy(
            activeTreaties = base.activeTreaties + Treaty("TRT_TEST_USA_GEO", TreatyType.DEFENSE_PACT, setOf(NationId.USA, NationId.GEO), 1),
            relations = base.relations + mapOf((NationId.USA to NationId.GEO) to 80.0, (NationId.GEO to NationId.USA) to 80.0)
        )
        val after = WorldAiEngine.runWorldPhase(world, playerNation = NationId.KOR).updatedWorldState
        val war = after.activeWars.single { NationId.GEO in it.defenders }
        assertEquals(setOf(NationId.RUS), war.aggressors)
        assertEquals(listOf(NationId.GEO, NationId.USA), war.defenders.toList())
        assertEquals(Region.EUROPE, war.theater)
        assertTrue(after.hasRegionalWorldWar(Region.EUROPE))
        assertFalse(after.hasRegionalWorldWar(Region.AMERICAS))
    }

    @Test
    fun regionalWorldWarRaisesTheThreatInputOfAPlayerInItsRegion() {
        val world = WorldState.initial(1).copy(
            activeWars = listOf(WarState("WAR_TEST", setOf(NationId.RUS), setOf(NationId.GEO, NationId.USA), 1, Region.EUROPE))
        )
        val policy = PolicyControls(
            defenseShare = 0.28, infraShare = 0.15, rdShare = 0.12, socialShare = 0.25,
            targetDoctrine = TacticalDoctrine.MANEUVER, oilImportTarget = 100.0, steelImportTarget = 20.0
        )
        val european = TurnEngine(IronMillenniumEngine(), world, playerNation = NationId.DEU)
        european.step(policy)
        assertTrue(european.playerEngine.state.regionalWar)
        val asian = TurnEngine(IronMillenniumEngine(), world, playerNation = NationId.KOR)
        asian.step(policy)
        assertFalse(asian.playerEngine.state.regionalWar)
    }

    @Test
    fun crisisCounterOpensTheGateAfterThreeTurns() {
        // USA–IRQ starts at −70 (WAR_CRISIS); the counter climbs each turn while the relation stays there.
        val states = phases(WorldState.initial(2)).take(3).map { it.updatedWorldState }.toList()
        assertEquals(listOf(1, 2, 3), states.map { it.npcWarCrisisTurns[NationId.USA to NationId.IRQ] })
        // KOR–PRK sits under the armistice regime and never counts.
        val armistice = WorldState.initial(2).let { it.copy(relations = it.relations + mapOf((NationId.KOR to NationId.PRK) to -90.0, (NationId.PRK to NationId.KOR) to -90.0)) }
        assertEquals(null, WorldAiEngine.runWorldPhase(armistice, playerNation = NationId.USA).updatedWorldState.npcWarCrisisTurns[NationId.KOR to NationId.PRK])
    }

    @Test
    fun npcWarsAreDeterministicPerSeedAndSurviveSaveLoad() {
        val a = phases(WorldState.initial(1), seed = 7L).take(43).last().updatedWorldState
        val b = phases(WorldState.initial(1), seed = 7L).take(43).last().updatedWorldState
        assertEquals(44, a.turn)
        assertEquals(a.activeWars, b.activeWars)
        val war = a.activeWars.single()
        assertTrue(war.armisticePressure > 0.0)
        assertTrue(a.npcWarCrisisTurns.isNotEmpty())
        val decoded = WorldStateCodec.decode(WorldStateCodec.encode(a))
        assertEquals(a, decoded)
        assertEquals(war, decoded.activeWars.single())
        // Reloaded and uninterrupted worlds keep stepping identically.
        assertEquals(
            WorldAiEngine.runWorldPhase(a, gameSeed = 7L).updatedWorldState,
            WorldAiEngine.runWorldPhase(decoded, gameSeed = 7L).updatedWorldState
        )
    }

    @Test
    fun truceFloorLeavesTheNextCrisisTwoCoercionsAway() {
        // The ladder tuned in T2: two coercions from peace (+10) or from the truce floor reach WAR_CRISIS, one does not.
        val one = SimulationConstants.TRUCE_RIVAL_RELATION + SimulationConstants.COERCION_RIVAL_RELATION_DELTA
        assertTrue(one > SimulationConstants.WAR_CRISIS_RELATION)
        assertTrue(one + SimulationConstants.COERCION_RIVAL_RELATION_DELTA <= SimulationConstants.WAR_CRISIS_RELATION)
        assertTrue(10.0 + SimulationConstants.COERCION_RIVAL_RELATION_DELTA > SimulationConstants.WAR_CRISIS_RELATION)
    }
}
