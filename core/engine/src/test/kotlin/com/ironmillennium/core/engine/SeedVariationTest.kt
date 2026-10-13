package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.sqrt

/** BALANCE_PLAN.md §7 T3: seed-driven business cycle and shock sizes are deterministic per (seed, nation, turn). */
class SeedVariationTest {

    @Test
    fun `business cycle is a pure function of seed, nation and turn`() {
        assertEquals(
            IronMillenniumEngine.businessCycleAnnual(7L, "KOR", 60),
            IronMillenniumEngine.businessCycleAnnual(7L, "kor", 60)
        )
        assertNotEquals(IronMillenniumEngine.businessCycleAnnual(7L, "KOR", 60), IronMillenniumEngine.businessCycleAnnual(8L, "KOR", 60))
        assertNotEquals(IronMillenniumEngine.businessCycleAnnual(7L, "KOR", 60), IronMillenniumEngine.businessCycleAnnual(7L, "USA", 60))
    }

    @Test
    fun `business cycle has its configured spread, no drift and AR(1) persistence`() {
        val paths = (1L..400L).map { seed -> (37..120).map { IronMillenniumEngine.businessCycleAnnual(seed, "KOR", it) } }
        val values = paths.flatten()
        val mean = values.average()
        val sd = sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
        assertTrue(abs(mean) < 0.001, "cycle mean $mean")
        assertEquals(SimulationConstants.BUSINESS_CYCLE_SD_ANNUAL, sd, 0.1 * SimulationConstants.BUSINESS_CYCLE_SD_ANNUAL)
        val lag1 = paths.flatMap { p -> p.zipWithNext { a, b -> a * b } }.average() / (sd * sd)
        assertEquals(SimulationConstants.BUSINESS_CYCLE_PERSISTENCE, lag1, 0.05)
    }

    @Test
    fun `shock scale stays within the jitter band and varies by seed`() {
        val scales = (1L..200L).map { IronMillenniumEngine.shockScale(it, 1L) }
        val j = SimulationConstants.SHOCK_MAGNITUDE_JITTER
        assertTrue(scales.all { it in (1.0 - j)..(1.0 + j) })
        assertTrue(scales.max() - scales.min() > j, "scales should spread across the band")
    }

    @Test
    fun `same seed replays the same campaign and another seed changes it`() {
        val policy = PolicyControls(0.22, 0.22, 0.18, 0.24, TacticalDoctrine.MANEUVER, 125.0, 25.0)
        fun run(seed: Long?): List<TurnSnapshot> {
            val engine = IronMillenniumEngine(NationStateFactory.createSimulationState("KOR"))
            return (1..60).map { if (seed == null) engine.step(policy) else engine.step(policy, gameSeed = seed) }
        }
        assertEquals(run(7L), run(7L))
        assertNotEquals(run(7L).map { it.gdp }, run(8L).map { it.gdp })
        // Engine-only runs (no session seed) are deterministic and carry no business cycle.
        assertEquals(run(null), run(null))
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState("KOR"))
        repeat(30) { engine.step(policy) }
        assertEquals(0.0, engine.lastStepBreakdown!!.terms.getValue("businessCycle"))
    }
}
