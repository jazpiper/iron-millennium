package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import kotlin.math.pow

/** BALANCE_PLAN.md B1: growth surprise, neutral resting point, opposition stock and the fiscal-push cap. */
class DomesticStabilityModelTest {

    // Default social share, R&D below the auto-research threshold, imports well above any nation's demand.
    private val calmPolicy = PolicyControls(
        defenseShare = 0.25,
        infraShare = 0.25,
        rdShare = 0.10,
        socialShare = SimulationConstants.DEFAULT_SOCIAL_SHARE,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 5_000.0,
        steelImportTarget = 5_000.0
    )

    // Turns 15..20 carry no scripted shock (dot-com ends at 14, 9/11 is turn 21).
    private val calmTurns = 15..20

    private fun term(engine: IronMillenniumEngine, key: String): Double =
        requireNotNull(engine.lastStepBreakdown).terms.getValue(key)

    @Test
    fun `calm state at neutral stays at OPINION_NEUTRAL`() {
        val neutral = SimulationConstants.OPINION_NEUTRAL
        val engine = IronMillenniumEngine(
            SimulationState(turn = calmTurns.first, publicOpinion = neutral, stability = neutral, inflation = 0.025)
        )
        for (turn in calmTurns) {
            val snap = engine.step(calmPolicy)
            assertEquals("", snap.coercionEvent, "turn $turn must be calm")
            assertEquals(neutral, snap.publicOpinion, 1e-9, "opinion at turn $turn")
            assertEquals(neutral, snap.stability, 1e-9, "stability at turn $turn")
            assertEquals(engine.state.naturalUnemployment, snap.unemployment, 1e-9, "unemployment at turn $turn")
        }
    }

    @Test
    fun `opinion off neutral reverts at k_O per month in a calm state`() {
        val engine = IronMillenniumEngine(
            SimulationState(turn = calmTurns.first, publicOpinion = 88.0, stability = 75.0, inflation = 0.025)
        )
        engine.step(calmPolicy)
        val expected = 88.0 - SimulationConstants.OPINION_MEAN_REVERSION * (88.0 - SimulationConstants.OPINION_NEUTRAL)
        assertEquals(expected, engine.state.publicOpinion, 1e-9)
    }

    @Test
    fun `growth surprise is zero without shocks`() {
        val engine = IronMillenniumEngine(SimulationState(turn = calmTurns.first, stability = 80.0))
        for (turn in calmTurns) {
            engine.step(calmPolicy)
            assertEquals(0.0, term(engine, "growthSurprise"), 1e-12, "KOR surprise at turn $turn")
        }
    }

    @Test
    fun `growth surprise is zero for a nation pinned on the growth cap`() {
        val state = NationStateFactory.createSimulationState("CHN").apply {
            turn = calmTurns.first
            bonusGrowthAnnual = 0.05 // forces raw growth well above the 0.8%/month clamp
        }
        val engine = IronMillenniumEngine(state)
        for (turn in calmTurns) {
            val snap = engine.step(calmPolicy)
            assertEquals(0.008, snap.gdpGrowthMonthly, 1e-12, "CHN must sit on the growth cap at turn $turn")
            assertEquals(0.0, term(engine, "growthSurprise"), 1e-12, "CHN surprise at turn $turn")
        }
    }

    @Test
    fun `GFC shock shows up as a negative growth surprise`() {
        val engine = IronMillenniumEngine(SimulationState(turn = 105, stability = 62.0, publicOpinion = 62.0))
        engine.step(calmPolicy)
        // At exposure 1.0 the monthly GFC drag annualizes to -14.4pp; the GFC trade hit adds a little through the trade term.
        assertEquals(-SimulationConstants.SHOCK_GFC_MONTHLY * 1200.0, term(engine, "growthSurprise"), 0.05)
        assertEquals(SimulationConstants.OPINION_GROWTH_SURPRISE_COEF * term(engine, "growthSurprise"), term(engine, "po_growth"), 1e-12)
    }

    @Test
    fun `opposition stock decays five percent a month and drags stability`() {
        val engine = IronMillenniumEngine(SimulationState(turn = calmTurns.first, opposition = 20.0))
        for ((i, _) in calmTurns.withIndex()) {
            engine.step(calmPolicy)
            val expected = 20.0 * (1.0 - SimulationConstants.OPPOSITION_DECAY_MONTHLY).pow(i + 1)
            assertEquals(expected, engine.state.opposition, 1e-9)
            assertEquals(-SimulationConstants.OPPOSITION_STABILITY_COEF * expected, term(engine, "st_opposition"), 1e-9)
        }
    }

    @Test
    fun `war feeds the opposition stock instead of a constant`() {
        val engine = IronMillenniumEngine(SimulationState(turn = calmTurns.first))
        engine.step(calmPolicy, WarTarget(enemyCp = 100.0))
        assertEquals(SimulationConstants.OPPOSITION_WAR_INFLOW, engine.state.opposition, 1e-12)
        engine.step(calmPolicy)
        assertEquals(SimulationConstants.OPPOSITION_WAR_INFLOW * (1.0 - SimulationConstants.OPPOSITION_DECAY_MONTHLY), engine.state.opposition, 1e-12)
    }

    @Test
    fun `fiscal push is capped`() {
        assertEquals(0.0, SimulationFormulas.fiscalPush(-0.5), 0.0)
        assertEquals(0.015, SimulationFormulas.fiscalPush(0.10), 1e-12)
        assertEquals(SimulationConstants.FISCAL_PUSH_CAP, SimulationFormulas.fiscalPush(0.50), 0.0)
        assertEquals(SimulationConstants.FISCAL_PUSH_CAP, SimulationFormulas.fiscalPush(5.0), 0.0)
        val inflation = SimulationFormulas.calculateInflation(
            currentUnemployment = 3.5, naturalUnemployment = 3.5, deficitRatio = 1.0, oilDeficitRatio = 0.0
        )
        assertEquals(0.025 + SimulationConstants.FISCAL_PUSH_CAP, inflation, 1e-12)
    }

    @Test
    fun `unemployment only moves on growth surprise and reverts to the natural rate`() {
        assertEquals(3.5, SimulationFormulas.calculateUnemployment(3.5, 0.0, 3.5), 1e-12)
        val reverted = SimulationFormulas.calculateUnemployment(5.5, 0.0, 3.5)
        assertEquals(5.5 - SimulationConstants.UNEMPLOYMENT_MEAN_REVERSION * 2.0 / 12.0, reverted, 1e-12)
        assertTrue(SimulationFormulas.calculateUnemployment(3.5, -0.072, 3.5) > 3.5, "a negative surprise raises unemployment")
    }
}
