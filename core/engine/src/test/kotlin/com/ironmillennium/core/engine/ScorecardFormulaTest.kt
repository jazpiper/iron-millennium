package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationFormulas
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import kotlin.math.ln

/** BALANCE_PLAN.md B5: sub-scores measured against each nation's own trend, start tier and stability band. */
class ScorecardFormulaTest {

    private fun economy(gdp: Double, potential: Double, money: Double = 0.0, debtRise: Double = 0.0) =
        SimulationFormulas.economyScore(gdp, potential, money, initialDebtRatio = 0.20, finalDebtRatio = 0.20 + debtRise)

    @Test
    fun `economy scores output against the nation's own potential path, not absolute growth`() {
        assertEquals(150.0, economy(gdp = 1_000.0, potential = 1_000.0), 1e-9, "on trend")
        // A slow and a fast grower that both end on their own trend score the same.
        assertEquals(economy(1.18e12, 1.18e12), economy(2.18e12, 2.18e12), 1e-9)
        assertEquals(150.0 + 200.0 * ln(0.8), economy(gdp = 800.0, potential = 1_000.0), 1e-9, "20% below trend")
        assertEquals(200.0, economy(gdp = 1_500.0, potential = 1_000.0), 1e-9, "growth part caps at 200")
        assertEquals(0.0, economy(gdp = 100.0, potential = 1_000.0), 1e-9, "deep slump floors at 0")
    }

    @Test
    fun `economy reserves count as a share of GDP and debt growth is penalised`() {
        val onTrend = economy(1_000.0, 1_000.0)
        assertEquals(onTrend + 25.0, economy(1_000.0, 1_000.0, money = 250.0), 1e-9, "reserves at 25% of GDP = half credit")
        assertEquals(onTrend + 50.0, economy(1_000.0, 1_000.0, money = 900.0), 1e-9, "reserves cap at 50% of GDP")
        // Same 25% ratio at ten times the size earns the same reserve credit.
        assertEquals(economy(1_000.0, 1_000.0, money = 250.0), economy(10_000.0, 10_000.0, money = 2_500.0), 1e-9)
        assertEquals(onTrend - 25.0, economy(1_000.0, 1_000.0, debtRise = 0.25), 1e-9)
    }

    @Test
    fun `tech scores tiers above the start tier, so an advanced starter earns less for the same end tier`() {
        assertEquals(0.0, SimulationFormulas.techScore(tiersGained = 0, techsResearched = 0), 1e-9)
        val fromTier1 = SimulationFormulas.techScore(tiersGained = 3 - 1, techsResearched = 14)
        val fromTier2 = SimulationFormulas.techScore(tiersGained = 3 - 2, techsResearched = 14)
        assertEquals(114.0, fromTier1, 1e-9)
        assertEquals(64.0, fromTier2, 1e-9)
        assertEquals(150.0, SimulationFormulas.techScore(tiersGained = 3, techsResearched = 20), 1e-9, "cap")
    }

    @Test
    fun `stability scores time in the 50-85 band instead of the average`() {
        val calm = List(120) { 62.0 }
        assertEquals(250.0, SimulationFormulas.stabilityScore(calm), 1e-9)
        // Pinned at 100 is above the band: half credit, so the clamp no longer maxes the score.
        assertEquals(125.0, SimulationFormulas.stabilityScore(List(120) { 100.0 }), 1e-9)
        assertEquals(62.5, SimulationFormulas.stabilityScore(List(120) { 40.0 }), 1e-9, "35-50 = quarter credit")
        assertEquals(0.0, SimulationFormulas.stabilityScore(List(120) { 30.0 }), 1e-9, "below 35 is a penalty, floored at 0")
    }

    @Test
    fun `riot turns cost a bounded amount instead of 30 points each`() {
        val calm = List(111) { 62.0 }
        val endsInTrough = calm + List(9) { 20.0 }
        // 9 riot turns: (111 - 9) / 120 × 250 = 212.5 — the old −30/turn rule removed 270 points.
        assertEquals(212.5, SimulationFormulas.stabilityScore(endsInTrough), 1e-9)
        val sustainedUnrest = List(60) { 62.0 } + List(60) { 20.0 }
        assertEquals(0.0, SimulationFormulas.stabilityScore(sustainedUnrest), 1e-9, "half a campaign of riots wipes the score")
        // Where the riots fall does not matter, only how many turns.
        assertEquals(SimulationFormulas.stabilityScore(endsInTrough), SimulationFormulas.stabilityScore(List(9) { 20.0 } + calm), 1e-9)
    }

    @Test
    fun `military scores the share of turns with credible deterrence`() {
        val alwaysDeterred = SimulationFormulas.militaryScore(deterredShare = 1.0, avgSupply = 100.0, victories = 0, defeats = 0)
        val quarterDeterred = SimulationFormulas.militaryScore(deterredShare = 0.25, avgSupply = 100.0, victories = 0, defeats = 0)
        assertEquals(175.0, alwaysDeterred, 1e-9)
        assertEquals(81.25, quarterDeterred, 1e-9)
        assertEquals(200.0, SimulationFormulas.militaryScore(1.0, 100.0, victories = 2, defeats = 0), 1e-9, "cap")
        assertEquals(0.0, SimulationFormulas.militaryScore(0.25, 100.0, victories = 0, defeats = 1), 1e-9, "a lost war erases it")
    }

    @Test
    fun `grade thresholds are unchanged`() {
        fun gradeFor(stability: Double, tiersGained: Int) = SimulationFormulas.calculateEndingScorecard(
            finalGdp = 1_000.0, finalPotentialGdp = 1_000.0, finalMoney = 500.0, initialDebtRatio = 0.2, finalDebtRatio = 0.2,
            victories = 0, defeats = 0, avgSupply = 100.0, deterredShare = 1.0, stabilityHistory = List(120) { stability },
            alliesCount = 5, avgRelations = 100.0, tiersGained = tiersGained, techsResearched = 0
        )
        // Everything maxed but tech: 200 + 175 + 250 + 150 + 100 = 875.
        val nearMax = gradeFor(62.0, tiersGained = 2)
        assertEquals(875.0, nearMax.totalScore, 1e-9)
        assertEquals(HistoryGrade.A, nearMax.grade)
        assertEquals(HistoryGrade.S, gradeFor(62.0, tiersGained = 3).grade)
        assertEquals(5, nearMax.subScores.size)
    }

    @Test
    fun `engine scorecard reads tiers from the saved start tier and research beyond the starting techs`() {
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState("DEU"))
        assertEquals(2, engine.state.startTechTier)
        engine.state.techTier = 3
        val card = engine.getEndingScorecard()
        assertEquals(SimulationFormulas.techScore(tiersGained = 1, techsResearched = 0), card.subScores.getValue("tech"), 1e-9)
    }
}
