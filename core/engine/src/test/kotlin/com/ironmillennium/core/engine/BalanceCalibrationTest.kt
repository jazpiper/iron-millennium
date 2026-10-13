package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.model.UnitRegistry
import com.ironmillennium.core.engine.nation.NationStateFactory
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.max

/** BALANCE_PLAN B6: section 3 targets locked on engine-only 120-turn runs (opening policy, no crisis choices, fixed pressure seed). */
class BalanceCalibrationTest {

    private class Run(val nation: String, val snaps: List<TurnSnapshot>, val naturalUnemployment: Double) {
        fun actMedian(act: Int): Double = median(snaps.filter { actOf(it.turn) == act }.map { it.stability })
        fun growth(year: Int): Double = snaps.filter { it.year == year }.fold(1.0) { acc, s -> acc * (1.0 + s.gdpGrowthMonthly) } - 1.0
    }

    companion object {
        private val NATIONS = listOf("KOR", "USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA")
        private val ACT_BANDS = mapOf(1 to 60.0..75.0, 2 to 55.0..72.0, 3 to 50.0..70.0, 4 to 40.0..65.0)
        private const val TOLERANCE = 2.0

        // Same act split and budget shares as the app harness (BalanceMetrics.actOf, DefaultPolicy); imports stay at T1 net
        // demand here, while the app re-plans them monthly (BALANCE_PLAN T1).
        private fun actOf(turn: Int): Int = when {
            turn <= 36 -> 1
            turn <= 72 -> 2
            turn <= 104 -> 3
            else -> 4
        }

        private fun median(values: List<Double>): Double {
            val sorted = values.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
        }

        private fun openingPolicy(engine: IronMillenniumEngine): PolicyControls {
            val s = engine.state
            val monthlyGdpB = (s.gdp / 12.0) / 1e9
            var milOil = 0.0
            var milSteel = 0.0
            for ((code, count) in s.forces) {
                val unit = UnitRegistry.REGISTRY[code] ?: continue
                milOil += unit.oilUpkeep * count
                milSteel += unit.steelUpkeep * count
            }
            return PolicyControls(
                defenseShare = 0.25, infraShare = 0.20, rdShare = 0.15, socialShare = 0.20, targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = max(0.0, 0.12 * monthlyGdpB + milOil - s.baseProduction.getOrDefault("oil", 0.0)),
                steelImportTarget = max(35.0, (0.08 * s.industrialTier * monthlyGdpB + milSteel - s.baseProduction.getOrDefault("steel", 0.0)) * 1.1)
            )
        }

        private val runs: List<Run> by lazy {
            NATIONS.map { nation ->
                val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(nation))
                val policy = openingPolicy(engine)
                Run(nation, List(120) { engine.step(policy) }, engine.state.naturalUnemployment)
            }
        }
    }

    @Test
    fun `act stability medians stay in the plan bands`() {
        for (act in 1..4) {
            val band = ACT_BANDS.getValue(act)
            val pooled = median(runs.flatMap { r -> r.snaps.filter { actOf(it.turn) == act }.map { it.stability } })
            assertTrue(pooled in (band.start - TOLERANCE)..(band.endInclusive + TOLERANCE), "Act $act pooled median $pooled outside $band")
        }
        // Act 4 is the 2009 trough, where single nations sit far below the pooled band; earlier acts must hold per nation.
        for (r in runs) for (act in 1..3) {
            val band = ACT_BANDS.getValue(act)
            val m = r.actMedian(act)
            assertTrue(m in (band.start - TOLERANCE)..(band.endInclusive + TOLERANCE), "${r.nation} Act $act median $m outside $band")
        }
    }

    @Test
    fun `stability never pins at the ceiling and no regime collapses`() {
        for (r in runs) {
            val pinned = r.snaps.count { it.stability >= 99.5 }
            assertTrue(pinned <= 0.05 * r.snaps.size, "${r.nation} pinned $pinned turns")
            val low = r.snaps.minOf { it.stability }
            assertTrue(low > 0.0, "${r.nation} collapsed (min stability $low)")
            val range = r.snaps.maxOf { it.stability } - low
            assertTrue(range >= 20.0, "${r.nation} stability range $range < 20")
        }
    }

    @Test
    fun `unemployment tracks the natural rate and never sits on the floor`() {
        for (r in runs) {
            val offset = median(r.snaps.map { it.unemployment }) - r.naturalUnemployment
            assertTrue(abs(offset) <= 1.5, "${r.nation} median unemployment off natural by $offset pp")
            var dwell = 0
            var current = 0
            for (s in r.snaps) {
                current = if (s.unemployment <= 1.5 + 1e-9) current + 1 else 0
                dwell = max(dwell, current)
            }
            assertTrue(dwell <= 6, "${r.nation} sat $dwell consecutive turns on the 1.5% floor")
        }
    }

    @Test
    fun `2009 brings a recession to the trade-exposed economies`() {
        // Nations with a 2009 contraction in the B3 harness; CHN, IND and BRA only slow down.
        for (nation in listOf("KOR", "RUS", "JPN", "DEU", "GBR", "FRA")) {
            val g = runs.single { it.nation == nation }.growth(2009)
            assertTrue(g <= 0.0, "$nation 2009 growth $g")
        }
        val contracted = runs.count { it.growth(2009) <= 0.0 }
        assertTrue(contracted >= 6, "only $contracted of ${runs.size} nations contract in 2009")
        for (r in runs) assertTrue(r.actMedian(4) < r.actMedian(3), "${r.nation} stability does not dip in the 2009 trough")
    }
}
