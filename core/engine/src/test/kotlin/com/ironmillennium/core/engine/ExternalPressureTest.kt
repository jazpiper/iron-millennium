package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.WarTarget
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.TurnEngine
import com.ironmillennium.core.engine.world.state.WorldState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** BALANCE_PLAN.md B4: war weariness bound, per-nation rival threat, seeded pressure and the rival's WAR_CRISIS war. */
class ExternalPressureTest {

    private val policy = com.ironmillennium.core.engine.model.PolicyControls(
        defenseShare = 0.25, infraShare = 0.20, rdShare = 0.15, socialShare = 0.20,
        oilImportTarget = 150.0, steelImportTarget = 35.0, targetDoctrine = TacticalDoctrine.MANEUVER
    )

    @Test
    fun `war weariness is capped`() {
        val engine = IronMillenniumEngine(SimulationState(warMonths = 30))
        engine.step(policy, WarTarget())
        assertEquals(-SimulationConstants.WAR_WEARINESS_CAP, engine.lastStepBreakdown!!.terms.getValue("po_war"), 1e-9)
    }

    @Test
    fun `rival threat starts at 0_9 of each nation's starting combat power and grows`() {
        val bases = listOf("KOR", "USA", "BRA").associateWith { iso ->
            val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso))
            assertEquals(0.9 * engine.calculateCombatPower(TacticalDoctrine.MANEUVER), engine.state.rivalThreatBase, 1e-6)
            engine.state.rivalThreatBase
        }
        assertTrue(bases.getValue("USA") > bases.getValue("KOR") && bases.getValue("KOR") > bases.getValue("BRA"), "$bases")
        val base = bases.getValue("KOR")
        assertEquals(base, SimulationFormulas.calculateRivalThreatIndex(1, base), 1e-9)
        assertTrue(SimulationFormulas.calculateRivalThreatIndex(100, base) > 1.3 * base)
    }

    @Test
    fun `coercion damping ramps from half at stability 25 to none at 35 without a cliff`() {
        assertEquals(0.5, SimulationFormulas.coercionDamping(0.0), 1e-12)
        assertEquals(0.5, SimulationFormulas.coercionDamping(25.0), 1e-12)
        assertEquals(0.75, SimulationFormulas.coercionDamping(30.0), 1e-12)
        assertEquals(1.0, SimulationFormulas.coercionDamping(35.0), 1e-12)
        assertEquals(1.0, SimulationFormulas.coercionDamping(80.0), 1e-12)
        // Crossing 30 by under a point no longer doubles the chance (the old cliff went 0.5 → 1.0).
        assertTrue(SimulationFormulas.coercionDamping(30.71) - SimulationFormulas.coercionDamping(29.97) < 0.05)
    }

    @Test
    fun `pressure dice follow the game seed and repeat for the same seed`() {
        fun coercionTurns(seed: Long): List<Int> {
            val engine = TurnEngine(IronMillenniumEngine(SimulationState().apply { bonusDeterrence = -100.0 }), gameSeed = seed)
            return (1..24).mapNotNull { engine.step(policy).snapshot.takeIf { it.coercionEvent.isNotEmpty() }?.turn }
        }
        assertEquals(coercionTurns(7L), coercionTurns(7L))
        assertNotEquals(coercionTurns(7L), coercionTurns(8L))
    }

    private fun crisisEngine(player: NationId, rival: NationId): TurnEngine {
        val initial = WorldState.initial()
        val world = initial.copy(relations = initial.relations + mapOf((rival to player) to -95.0, (player to rival) to -95.0))
        val domestic = NationStateFactory.createSimulationState(player.name).apply { bonusDeterrence = -100.0 }
        return TurnEngine(IronMillenniumEngine(domestic), world, gameSeed = 42L, playerNation = player)
    }

    @Test
    fun `rival declares war after three WAR_CRISIS turns on an undeterred non-nuclear player`() {
        val engine = crisisEngine(NationId.KOR, NationId.CHN)
        assertEquals(NationId.CHN, engine.worldState.rivalOf(NationId.KOR))
        assertTrue(engine.playerEngine.state.rivalRelation <= SimulationConstants.WAR_CRISIS_RELATION)

        val declared = (1..3).map { engine.step(policy).declaredWar }
        assertNull(declared[0])
        assertNull(declared[1])
        val war = requireNotNull(declared[2]) { "no war declared on turn 3" }
        assertEquals("CHN", war.targetNationId)
        assertTrue(war.enemyCp > 0.0)
        assertEquals(0, engine.worldState.playerWarCrisisTurns)
    }

    @Test
    fun `no declaration while the player hovers between the armistice line and the declaration floor`() {
        val engine = crisisEngine(NationId.KOR, NationId.CHN)
        engine.playerEngine.state.apply { stability = 30.5; publicOpinion = 30.5 }
        repeat(8) {
            val declared = engine.step(policy).declaredWar
            if (declared != null) {
                assertTrue(engine.playerEngine.state.stability >= SimulationConstants.WAR_DECLARATION_MIN_STABILITY)
                return
            }
            assertTrue(engine.worldState.playerWarCrisisTurns >= 1)
        }
    }

    @Test
    fun `nuclear deterrence keeps the crisis a standoff`() {
        val engine = crisisEngine(NationId.USA, NationId.RUS)
        assertTrue((1..6).all { engine.step(policy).declaredWar == null })
        assertTrue(engine.worldState.playerWarCrisisTurns >= SimulationConstants.WAR_CRISIS_TURNS)
    }

    @Test
    fun `armistice lifts the former enemy out of WAR_CRISIS`() {
        val engine = crisisEngine(NationId.KOR, NationId.CHN)
        val result = engine.step(policy, activeWarTarget = WarTarget(forcePeace = true, targetNationId = "CHN"))
        assertTrue(!result.snapshot.isAtWar)
        assertTrue(engine.worldState.getRelation(NationId.CHN, NationId.KOR) >= SimulationConstants.TRUCE_RIVAL_RELATION)
        assertNull(result.declaredWar)
    }

    @Test
    fun `rivals are limited to historical rivalries`() {
        val initial = WorldState.initial()
        // BRA sits lowest with KOR, but only CHN has a rivalry with KOR; BRA has no plausible rival at all.
        val world = initial.copy(relations = initial.relations + mapOf((NationId.BRA to NationId.KOR) to -90.0, (NationId.KOR to NationId.BRA) to -90.0))
        assertEquals(NationId.CHN, world.rivalOf(NationId.KOR))
        assertNull(world.rivalOf(NationId.BRA))
        // DEU's only rivalry is RUS, so its NATO partners never count.
        assertEquals(NationId.RUS, world.rivalOf(NationId.DEU))
    }
}
