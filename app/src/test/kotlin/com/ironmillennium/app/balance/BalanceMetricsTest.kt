package com.ironmillennium.app.balance

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.StepBreakdown
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BalanceMetricsTest {

    private fun row(turn: Int, stability: Double = 60.0, unemployment: Double = 5.0, g: Double = 0.0, defcon: Int = 5, unclamped: Double = 50.0,
        terms: Map<String, Double> = mapOf("po_growth" to 0.0, "fiscalPush" to 0.0), oilDeficit: Double = 0.0, enemy: String = "") =
        TurnRow(
            turn = turn, stabilityOpen = stability, opinionOpen = 50.0, crisisId = "", choiceId = "", dStabilityCrisis = 0.0,
            dOpinionCrisis = 0.0, stability = stability, opinion = 50.0,
            breakdown = StepBreakdown(terms, unclamped),
            gMonthly = g, gdp = 1e12, unemployment = unemployment, naturalUnemployment = 5.0, inflation = 0.02, techTier = 1,
            defcon = defcon, coercion = "", oilDeficit = oilDeficit, electronicsShortage = 0.0, moneyBillions = 1.0, debtRatio = 0.5,
            politicalPower = 50.0, deterrence = 1.0, atWar = enemy.isNotEmpty(), warEnemy = enemy
        )

    private fun run(rows: List<TurnRow>, grade: String = "B") =
        RunResult("KOR", 1L, rows, grade, 700.0, mapOf("economy" to 100.0))

    @Test
    fun spammerIsJudgedAgainstAutoOnPinningLiftCollapseAndBudget() {
        val auto = listOf(run((1..120).map { row(it, stability = 60.0) }, grade = "B"))
        fun spam(stability: (Int) -> Double, applied: Int = 1) =
            listOf(run((1..120).map { row(it, stability = stability(it)).copy(directivesApplied = applied) }, grade = "A"))

        val mild = BalanceMetrics.evaluateSpammer(spam({ 65.0 }), auto).associateBy { it.name }
        assertTrue(mild.values.filter { !it.info }.all { it.pass == true }, mild.values.joinToString("\n"))
        assertTrue(mild.getValue("Spammer: grade distribution (spammer vs auto)").value.startsWith("S 0.0% / A 100.0%"))

        val pinned = BalanceMetrics.evaluateSpammer(spam({ if (it > 100) 100.0 else 67.0 }), auto).associateBy { it.name }
        assertEquals(false, pinned.getValue("Spammer: turns with stability >= ${BalanceMetrics.PINNED_STABILITY}").pass)
        assertEquals(false, pinned.getValue("Spammer: Act 4 median stability minus auto").pass)
        assertEquals(true, pinned.getValue("Spammer: Act 1 median stability minus auto").pass, "+7 is inside the +8 allowance")

        val broken = BalanceMetrics.evaluateSpammer(spam({ if (it == 50) 0.0 else 60.0 }, applied = 2), auto).associateBy { it.name }
        assertEquals(false, broken.getValue("Spammer: runs with regime collapse").pass)
        assertEquals(false, broken.getValue("Spammer: directives applied per turn (max / mean)").pass)
    }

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
    fun difficultyTargetsMoveOnlyTheirOwnBounds() {
        // A 2.0% recession year passes EASY's softer GFC bound but not NORMAL's; HARD keeps NORMAL's growth bounds.
        val rows = (1..120).map { row(it, stability = if (it > 104) 33.0 else 57.0, g = if (it in 109..120) 0.00165 else 0.004) }
        fun byName(d: Difficulty) = BalanceMetrics.evaluate(listOf(run(rows)), difficulty = d).associateBy { it.name }
        assertEquals(false, byName(Difficulty.NORMAL).getValue("Nations with 2009 growth <= 0%").pass)
        assertEquals(true, byName(Difficulty.EASY).getValue("Nations with 2009 growth <= 2%").pass)
        assertEquals(false, byName(Difficulty.HARD).getValue("Nations with 2009 growth <= 0%").pass)
        // Act 1 at 57 and Act 4 at 33 sit below NORMAL's floors but inside HARD's.
        assertEquals(false, byName(Difficulty.NORMAL).getValue("Act 1 median stability").pass)
        assertEquals(true, byName(Difficulty.HARD).getValue("Act 1 median stability").pass)
        assertEquals(true, byName(Difficulty.HARD).getValue("Act 4 median stability").pass)
        assertEquals("every run >= 15", byName(Difficulty.EASY).getValue("Per-run stability range (min / median)").target)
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
    fun oilShortageMetricsSplitShockWindowsFromCalmMonthsAndSkipSelfSufficientNations() {
        fun oilRun(nation: String, importShare: Double, shortTurns: Set<Int>) = RunResult(
            nation, 1L, (1..120).map { row(it, oilDeficit = if (it in shortTurns) 0.05 else 0.0) }, "B", 700.0,
            mapOf("economy" to 100.0), importShare
        )
        val runs = listOf(
            oilRun("KOR", 1.0, setOf(50, 80)),
            oilRun("JPN", 1.0, setOf(84) + (90..96)),
            oilRun("DEU", 0.9, setOf(55)),
            oilRun("RUS", 0.2, setOf(40))
        )
        val byName = BalanceMetrics.evaluate(runs).associateBy { it.name }
        val inShock = byName.getValue("Import-dependent nations with oil shortage in shock windows")
        assertEquals("3 of 3 (KOR,JPN,DEU)", inShock.value)
        assertEquals(true, inShock.pass)
        val calm = byName.getValue("Max oil-shortage turns outside shock windows per run")
        assertEquals("7 (JPN seed 1)", calm.value)
        assertEquals(false, calm.pass)
    }

    @Test
    fun aiWarSpansSplitOnTruceAndOnANewEnemy() {
        val enemies = listOf("", "RUS", "RUS", "", "RUS", "CHN", "CHN")
        val spans = BalanceMetrics.aiWars(run(enemies.mapIndexed { i, e -> row(i + 1, enemy = e) }))
        assertEquals(listOf(2..3, 5..5, 6..7), spans)
    }

    @Test
    fun aiWarMetricsCountRunsDurationsAndCollapsesAfterTheDeclaration() {
        val war = run((1..12).map { row(it, enemy = if (it in 4..6) "RUS" else "", stability = if (it == 12) 0.0 else 40.0) })
        val collapsedBeforeWar = run((1..12).map { row(it, enemy = if (it == 12) "RUS" else "", stability = if (it == 3) 0.0 else 40.0) })
        val peace = (1..8).map { run((1..12).map { t -> row(t) }) }
        val byName = BalanceMetrics.evaluate(listOf(war, collapsedBeforeWar) + peace).associateBy { it.name }
        assertEquals(true, byName.getValue("Runs with an AI war against the player").pass) // 2 of 10
        assertTrue(byName.getValue("Median AI war duration (turns)").value.startsWith("2.0 (2 wars, 1 still on"))
        val collapses = byName.getValue("Collapses during or after an AI war")
        assertTrue(collapses.value.startsWith("1 of 2"))
        assertEquals(false, collapses.pass)
        val hard = BalanceMetrics.evaluate(listOf(war, collapsedBeforeWar) + peace, difficulty = Difficulty.HARD)
        assertEquals(null, hard.single { it.name == "Collapses during or after an AI war" }.pass)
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
