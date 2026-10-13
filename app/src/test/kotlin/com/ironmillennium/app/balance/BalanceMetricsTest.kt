package com.ironmillennium.app.balance

import com.ironmillennium.core.engine.model.StepBreakdown
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BalanceMetricsTest {

    private fun row(turn: Int, stability: Double = 60.0, unemployment: Double = 5.0, g: Double = 0.0, defcon: Int = 5, unclamped: Double = 50.0,
        terms: Map<String, Double> = mapOf("po_growth" to 0.0, "fiscalPush" to 0.0)) =
        TurnRow(
            turn = turn, stabilityOpen = stability, opinionOpen = 50.0, crisisId = "", choiceId = "", dStabilityCrisis = 0.0,
            dOpinionCrisis = 0.0, stability = stability, opinion = 50.0,
            breakdown = StepBreakdown(terms, unclamped),
            gMonthly = g, gdp = 1e12, unemployment = unemployment, naturalUnemployment = 5.0, inflation = 0.02, techTier = 1,
            defcon = defcon, coercion = "", oilDeficit = 0.0, electronicsShortage = 0.0, moneyBillions = 1.0, debtRatio = 0.5,
            politicalPower = 50.0, deterrence = 1.0, atWar = false
        )

    private fun run(rows: List<TurnRow>, grade: String = "B") =
        RunResult("KOR", 1L, rows, grade, 700.0, mapOf("economy" to 100.0))

    @Test
    fun floorDwellCountsOnlyConsecutiveTurnsAtTheFloor() {
        val rows = listOf(1.5, 1.5, 3.0, 1.5, 1.5, 1.5, 4.0).mapIndexed { i, u -> row(i + 1, unemployment = u) }
        assertEquals(3, BalanceMetrics.maxFloorDwell(run(rows)))
    }

    @Test
    fun annualGrowthCompoundsOnlyFullCalendarYears() {
        val rows = (1..18).map { row(it, g = 0.01) }
        val growth = BalanceMetrics.annualGrowth(run(rows))
        assertEquals(setOf(2000), growth.keys)
        assertEquals(Math.pow(1.01, 12.0) - 1.0, growth.getValue(2000), 1e-12)
    }

    @Test
    fun pinnedStabilityAndClampingFailTheirTargets() {
        val rows = (1..20).map { row(it, stability = if (it > 2) 100.0 else 60.0, unclamped = if (it > 2) 130.0 else 50.0) }
        val byName = BalanceMetrics.evaluate(listOf(run(rows))).associateBy { it.name }
        assertEquals(false, byName.getValue("Turns with stability >= ${BalanceMetrics.PINNED_STABILITY}").pass)
        assertEquals(false, byName.getValue("Turns with opinion clamped").pass)
        assertEquals(3, BalanceMetrics.firstPinnedTurn(run(rows)))
    }

    @Test
    fun metricsNeedingMissingYearsReportNotApplicable() {
        val byName = BalanceMetrics.evaluate(listOf(run((1..12).map { row(it) }))).associateBy { it.name }
        assertEquals(null, byName.getValue("Nations with 2009 growth <= 0%").pass)
        assertEquals(null, byName.getValue("KOR 2003-06 average growth").pass)
        assertEquals(null, byName.getValue("Act 4 median stability").pass)
    }

    @Test
    fun chinaIsExemptFromTheSlowYearMetric() {
        val fast = (1..24).map { row(it, g = 0.008) }
        val slow = (1..24).map { row(it, g = 0.0) }
        val runs = listOf(RunResult("CHN", 1L, fast, "B", 700.0, mapOf("economy" to 100.0)), run(slow))
        val metric = BalanceMetrics.evaluate(runs).single { it.name.startsWith("Nations with a year of growth") }
        assertEquals("1 of 1", metric.value)
        assertEquals(true, metric.pass)
    }

    @Test
    fun collapseIsHardInAutoModeButAllowedInFivePercentOfWorstModeRuns() {
        val collapsed = run((1..12).map { row(it, stability = if (it == 12) 0.0 else 40.0) })
        val healthy = (1..19).map { run((1..12).map { t -> row(t) }) }
        fun collapse(runs: List<RunResult>, mode: AutoPlayerMode) =
            BalanceMetrics.evaluate(runs, mode).single { it.name.startsWith("Runs with regime collapse") }.pass
        assertEquals(false, collapse(listOf(collapsed) + healthy, AutoPlayerMode.AUTO))
        assertEquals(true, collapse(listOf(collapsed) + healthy, AutoPlayerMode.WORST_STABILITY))
        assertEquals(false, collapse(listOf(collapsed, collapsed) + healthy, AutoPlayerMode.WORST_STABILITY))
    }

    @Test
    fun seedVarianceJudgesScoreStdevAndOffModalGradeShare() {
        fun seeded(nation: String, seed: Long, score: Double, grade: String) =
            RunResult(nation, seed, (1..12).map { row(it) }, grade, score, mapOf("economy" to 100.0))
        // KOR: scores 650/700/750 (population sd 40.8), one B among A's; USA: fixed 700/B. Median sd = 20.4, off-modal 1 of 6.
        val runs = listOf(seeded("KOR", 1, 650.0, "A"), seeded("KOR", 2, 700.0, "A"), seeded("KOR", 3, 750.0, "B")) +
            (1L..3L).map { seeded("USA", it, 700.0, "B") }
        val byName = BalanceMetrics.evaluate(runs).associateBy { it.name }
        assertEquals(true, byName.getValue("Per-nation total-score stdev across seeds (median)").pass)
        assertEquals(true, byName.getValue("Runs off their nation's most common grade").pass)
        assertTrue(byName.getValue("Nations whose grade differs across seeds").value.startsWith("1 of 2 KOR"))

        val single = BalanceMetrics.evaluate(listOf(seeded("KOR", 1, 650.0, "A"))).associateBy { it.name }
        assertEquals(null, single.getValue("Per-nation total-score stdev across seeds (median)").pass)
    }

    @Test
    fun csvHasOneLinePerTurnPlusHeader() {
        val csv = BalanceMetrics.renderCsv(run((1..3).map { row(it) })).trim().lines()
        assertEquals(4, csv.size)
        assertTrue(csv[0].contains("fiscalPush"))
        assertFalse(csv[1].contains("NaN"))
    }

    @Test
    fun newEngineTermsBecomeColumnsAndReservedOnesDefaultToZero() {
        val extra = (1..2).map { row(it, terms = mapOf("po_growth" to 1.0, "po_opposition" to -2.0)) }
        val lines = BalanceMetrics.renderCsv(run(extra)).trim().lines()
        val header = lines[0].split(",")
        val first = lines[1].split(",")
        assertEquals("-2.0000", first[header.indexOf("po_opposition")])
        assertEquals("0.0000", first[header.indexOf("growthSurprise")])
        assertEquals("0.0000", first[header.indexOf("opposition")])
        assertEquals(header.size, first.size)
    }
}
