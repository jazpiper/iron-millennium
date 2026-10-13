package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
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

    // ---- EXTENDED_RULE_PLAN A6: "최근 10년 통치 평가" past T120 ----

    private val policy = PolicyControls(
        defenseShare = 0.22, infraShare = 0.22, rdShare = 0.18, socialShare = 0.24,
        targetDoctrine = TacticalDoctrine.MANEUVER, oilImportTarget = 125.0, steelImportTarget = 25.0
    )

    private fun engineAt(turns: Int, beforeStep: (IronMillenniumEngine) -> Unit = {}): IronMillenniumEngine =
        IronMillenniumEngine(NationStateFactory.createSimulationState("KOR")).apply {
            repeat(turns) { beforeStep(this); step(policy) }
        }

    @Test
    fun `economy compares against the trend ratio at the scored period's start`() {
        val start = SimulationFormulas.trendRatio(gdp = 900.0, potentialGdp = 1_000.0)
        val window = { gdp: Double -> SimulationFormulas.economyScore(gdp, 2_000.0, 0.0, 0.2, 0.2, startTrendRatio = start) }
        assertEquals(150.0, window(1_800.0), 1e-9, "holding the window-start gap to trend is 'on trend'")
        assertEquals(150.0 + 200.0 * ln(2_000.0 / 1_800.0), window(2_000.0), 1e-9, "closing the gap scores like growth")
        assertEquals(economy(1_000.0, 1_000.0), SimulationFormulas.economyScore(1_000.0, 1_000.0, 0.0, 0.2, 0.2, 1.0), 0.0)
    }

    @Test
    fun `repeatable research levels add five points each up to 100 without lifting tech past 150`() {
        assertEquals(0.0, SimulationFormulas.techScore(0, 0, repeatableLevels = 0), 0.0)
        assertEquals(35.0, SimulationFormulas.techScore(0, 0, repeatableLevels = 7), 1e-9)
        assertEquals(100.0, SimulationFormulas.techScore(0, 0, repeatableLevels = 40), 1e-9, "level credit caps at 100")
        assertEquals(150.0, SimulationFormulas.techScore(1, 10, repeatableLevels = 40), 1e-9)
    }

    @Test
    fun `within the campaign the card is the official whole-run card`() {
        val engine = engineAt(120)
        val s = engine.state
        val expected = SimulationFormulas.calculateEndingScorecard(
            finalGdp = s.gdp, finalPotentialGdp = s.potentialGdp, finalMoney = s.money,
            initialDebtRatio = s.initialDebtRatio, finalDebtRatio = s.debt / s.gdp,
            victories = s.victories, defeats = s.defeats,
            avgSupply = engine.history.map { it.supplyLevel }.average(),
            deterredShare = engine.history.count { it.deterrenceRatio >= 1.0 }.toDouble() / engine.history.size,
            stabilityHistory = engine.history.map { it.stability },
            alliesCount = s.alliesCount, avgRelations = s.bilateralRelations,
            tiersGained = s.techTier - s.startTechTier,
            techsResearched = (engine.research.completedTechs - IronMillenniumEngine.initialTechsFor("KOR")).size
        )
        assertEquals(expected, engine.getEndingScorecard())
    }

    @Test
    fun `past the campaign the card scores changes since the window's first snapshot`() {
        val engine = engineAt(240)
        val s = engine.state
        val base = engine.history.first()
        assertEquals(121, base.turn)
        val expected = SimulationFormulas.calculateEndingScorecard(
            finalGdp = s.gdp, finalPotentialGdp = s.potentialGdp, finalMoney = s.money,
            initialDebtRatio = base.debt / base.gdp, finalDebtRatio = s.debt / s.gdp,
            victories = s.victories - base.victories, defeats = s.defeats - base.defeats,
            avgSupply = engine.history.map { it.supplyLevel }.average(),
            deterredShare = engine.history.count { it.deterrenceRatio >= 1.0 }.toDouble() / engine.history.size,
            stabilityHistory = engine.history.map { it.stability },
            alliesCount = s.alliesCount, avgRelations = s.bilateralRelations,
            tiersGained = s.techTier - base.techTier,
            techsResearched = engine.history.last().techsResearched - base.techsResearched,
            startTrendRatio = SimulationFormulas.trendRatio(base.gdp, base.potentialGdp),
            repeatableLevels = engine.history.last().repeatableLevels - base.repeatableLevels
        )
        assertEquals(expected, engine.getEndingScorecard())
        assertTrue(engine.getEndingScorecard().subScores.getValue("tech") < 150.0, "campaign tiers are not re-credited")
    }

    @Test
    fun `a window starting before the T121 potential reset compares against the post-reset ratio 1`() {
        val engine = engineAt(200)
        val s = engine.state
        val base = engine.history.first()
        assertEquals(81, base.turn)
        assertNotEquals(1.0, SimulationFormulas.trendRatio(base.gdp, base.potentialGdp), "the campaign baseline sits off its trend")
        val economy = { start: Double ->
            SimulationFormulas.economyScore(s.gdp, s.potentialGdp, s.money, base.debt / base.gdp, s.debt / s.gdp, startTrendRatio = start)
        }
        assertEquals(economy(1.0), engine.getEndingScorecard().subScores.getValue("economy"), 1e-9)
        assertNotEquals(economy(1.0), economy(SimulationFormulas.trendRatio(base.gdp, base.potentialGdp)), "the fix changes this window")
    }

    @Test
    fun `repeatable research levels gained inside the window lift the window tech score`() {
        val engine = engineAt(360)
        val base = engine.history.first()
        val total = engine.research.repeatableLevels.values.sum()
        assertEquals(total, engine.history.last().repeatableLevels, "snapshots carry the running total")
        val gained = total - base.repeatableLevels
        assertTrue(gained > 0, "auto-research reaches repeatable tracks by T360")
        val tiers = engine.state.techTier - base.techTier
        val techs = engine.history.last().techsResearched - base.techsResearched
        val tech = engine.getEndingScorecard().subScores.getValue("tech")
        assertEquals(SimulationFormulas.techScore(tiers, techs, repeatableLevels = gained), tech, 1e-9)
        assertTrue(tech > SimulationFormulas.techScore(tiers, techs), "levels from before the window are not re-credited, new ones are")
    }

    @Test
    fun `wins and defeats before the window do not count in the recent-decade card`() {
        val plain = engineAt(240)
        val veteran = engineAt(240) { if (it.state.turn == 60) { it.state.victories += 2; it.state.defeats += 1 } }
        assertEquals(plain.getEndingScorecard(), veteran.getEndingScorecard())

        val late = engineAt(240) { if (it.state.turn == 200) it.state.victories += 1 }
        assertEquals(
            minOf(200.0, plain.getEndingScorecard().subScores.getValue("military") + 50.0),
            late.getEndingScorecard().subScores.getValue("military"), 1e-9
        )
    }

    @Test
    fun `snapshots from pre-A6 saves are skipped as the window baseline`() {
        val engine = engineAt(240)
        val old = engine.history.take(50).map { it.copy(potentialGdp = -1.0, victories = -1, defeats = -1, techTier = -1, techsResearched = -1) }
        val fromFiftyOne = engineAt(240).also { e -> e.history.subList(0, 50).clear() }
        engine.history.subList(0, 50).clear()
        engine.history.addAll(0, old)

        val card = engine.getEndingScorecard()
        val reference = fromFiftyOne.getEndingScorecard()
        // Baselines come from the first full snapshot; averages still span the whole stored history.
        assertEquals(reference.subScores.getValue("economy"), card.subScores.getValue("economy"), 1e-9)
        assertEquals(reference.subScores.getValue("tech"), card.subScores.getValue("tech"), 1e-9)
    }
}
