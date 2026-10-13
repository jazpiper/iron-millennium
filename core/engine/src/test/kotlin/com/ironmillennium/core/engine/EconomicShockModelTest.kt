package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** BALANCE_PLAN.md B3: tech term above the start tier, exposure-scaled GFC, potential GDP, shock-month supply caps. */
class EconomicShockModelTest {

    // R&D below the auto-research threshold so no research draws on the stockpiles.
    private fun policy(oilImport: Double = 5_000.0) = PolicyControls(
        defenseShare = 0.25,
        infraShare = 0.25,
        rdShare = 0.10,
        socialShare = SimulationConstants.DEFAULT_SOCIAL_SHARE,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = oilImport,
        steelImportTarget = 5_000.0
    )

    private fun term(engine: IronMillenniumEngine, key: String): Double =
        requireNotNull(engine.lastStepBreakdown).terms.getValue(key)

    private fun growth(techTiersGained: Int, potentialGdp: Double = 570e9) = SimulationFormulas.calculateMonthlyGdpGrowth(
        basePotentialAnnual = 0.045,
        techTiersGained = techTiersGained,
        stability = SimulationConstants.OPINION_NEUTRAL,
        tradeBalanceRatio = 0.0,
        currentGdp = 570e9,
        potentialGdp = potentialGdp
    )

    @Test
    fun `tech term is zero at the start tier and counts only tiers gained`() {
        val withoutTech = growth(techTiersGained = 0)
        assertEquals((0.045 / 12.0) * 0.9, withoutTech, 1e-12, "only damped base growth at the start tier")
        assertEquals(2 * SimulationConstants.TECH_GROWTH_PER_TIER_MONTHLY, growth(techTiersGained = 2) - withoutTech, 1e-12)
    }

    @Test
    fun `factory start tier is the tier the engine reaches on turn 1`() {
        for (iso in listOf("KOR", "DEU", "RUS", "USA")) {
            val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso))
            engine.step(policy())
            assertEquals(engine.state.startTechTier, engine.state.techTier, "$iso gains no tier credit on turn 1")
        }
    }

    @Test
    fun `GFC growth surprise scales linearly with trade exposure`() {
        // Turn 106 is inside the GFC window and before the G20 relief; five allies keep coercion out of the comparison.
        fun surpriseAt(exposure: Double): Double {
            val engine = IronMillenniumEngine(SimulationState(turn = 106, tradeExposure = exposure, alliesCount = 5, bilateralRelations = 100.0))
            assertEquals("", engine.step(policy()).coercionEvent)
            return term(engine, "growthSurprise")
        }
        val half = surpriseAt(0.5)
        val full = surpriseAt(1.0)
        assertTrue(full <= -SimulationConstants.SHOCK_GFC_MONTHLY * 1200.0, "surprise $full must carry the full GFC drag")
        assertEquals(2.0, full / half, 1e-9)
    }

    @Test
    fun `potential GDP starts at the multiplier and grows at base growth, damping GDP above it`() {
        val state = NationStateFactory.createSimulationState("KOR")
        assertEquals(state.gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER, state.potentialGdp, 1.0)
        val engine = IronMillenniumEngine(state)
        val before = state.potentialGdp
        engine.step(policy())
        assertEquals(before * (1.0 + state.baseGrowth / 12.0), state.potentialGdp, 1e-3)

        // Capacity ratio 1.5 damps base growth to 0.65 versus 0.9 at ratio 1.0.
        assertEquals((0.045 / 12.0) * 0.25, growth(0, potentialGdp = 570e9) - growth(0, potentialGdp = 380e9), 1e-12)
    }

    @Test
    fun `oil shock caps deliverable imports so an empty stockpile runs short`() {
        fun oilShortageAt(turn: Int): Double {
            val state = SimulationState(turn = turn, forces = mutableMapOf(), alliesCount = 5, bilateralRelations = 100.0)
            state.stockpiles["oil"] = 0.0
            state.baseProduction["oil"] = 0.0
            val demand = 0.12 * (state.gdp / 12.0 / 1e9)
            return IronMillenniumEngine(state).step(policy(oilImport = demand)).oilDeficitRatio
        }
        assertEquals(0.0, oilShortageAt(16), 1e-9, "calm month: imports cover demand")
        // Turn 75 has oilShockFactor 0.5: imports arrive at 1 − 0.5·0.5 = 75%.
        assertEquals(SimulationConstants.OIL_SHOCK_IMPORT_CUT * 0.5, oilShortageAt(75), 1e-9)
    }

    @Test
    fun `shock months cap rare earth and electronics purchases so their shortages fire`() {
        fun shortagesAt(turn: Int): Pair<Double, Double> {
            // Tier 3 keeps civilian demand above the 1-unit floor of the shortage ratio's denominator.
            val state = SimulationState(
                turn = turn, techTier = 3, startTechTier = 3, forces = mutableMapOf(), alliesCount = 5, bilateralRelations = 100.0
            )
            for (key in listOf("rare_earth", "electronics")) {
                state.stockpiles[key] = 0.0
                state.baseProduction[key] = 0.0
            }
            val engine = IronMillenniumEngine(state)
            engine.step(policy())
            return term(engine, "rareShortage") to state.electronicsShortage
        }
        assertEquals(0.0 to 0.0, shortagesAt(16))
        val expected = 1.0 - SimulationConstants.SHOCK_WORLD_MARKET_PURCHASE_SHARE
        val (rare, elec) = shortagesAt(106)
        assertEquals(expected, rare, 1e-9)
        assertEquals(expected, elec, 1e-9)
    }
}
