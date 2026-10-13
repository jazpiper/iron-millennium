package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.ExtendedMacroShocks
import com.ironmillennium.core.engine.rules.MacroShock
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.ln

/** EXTENDED_RULE_PLAN.md §3.2: rival threat cap, seeded post-2010 shocks, trend convergence and long-horizon bounds. */
class ExtendedMacroTest {

    private val policy = PolicyControls(0.22, 0.22, 0.18, 0.24, TacticalDoctrine.MANEUVER, 125.0, 25.0)

    @Test
    fun `rival threat stops growing after T120 and only a regional war lifts it`() {
        val base = 1000.0
        val atCap = SimulationFormulas.calculateRivalThreatIndex(120, base)
        assertEquals(base * (1.0 + SimulationConstants.RIVAL_THREAT_GROWTH * 119), atCap, 1e-9)
        for (turn in listOf(121, 240, 600, 5000)) {
            assertEquals(atCap, SimulationFormulas.calculateRivalThreatIndex(turn, base), 1e-9)
            assertEquals(atCap * SimulationConstants.RIVAL_THREAT_REGIONAL_WAR_MULT, SimulationFormulas.calculateRivalThreatIndex(turn, base, regionalWar = true), 1e-9)
        }
        // The campaign formula ignores the regional-war flag, so T1-120 stays as calibrated.
        assertEquals(SimulationFormulas.calculateRivalThreatIndex(110, base), SimulationFormulas.calculateRivalThreatIndex(110, base, regionalWar = true), 1e-9)
    }

    @Test
    fun `shock calendar is a pure function of seed, nation and turn and silent in the campaign`() {
        assertEquals(MacroShock(), ExtendedMacroShocks.at(7L, "KOR", 120))
        assertTrue((1..120).all { ExtendedMacroShocks.at(7L, "KOR", it) == MacroShock() })
        val path = { seed: Long, nation: String -> (121..600).map { ExtendedMacroShocks.at(seed, nation, it) } }
        assertEquals(path(7L, "KOR"), path(7L, "kor"))
        assertNotEquals(path(7L, "KOR"), path(8L, "KOR"))
        // Global recessions are shared by every nation of a game; national ones are not.
        val years = 2010..2049
        val global = { nation: String -> years.flatMap { y -> ExtendedMacroShocks.episodes(7L, nation, y).filter { it.kind == ExtendedMacroShocks.Kind.GLOBAL_RECESSION } } }
        assertEquals(global("KOR"), global("USA"))
        val national = { nation: String -> years.flatMap { y -> ExtendedMacroShocks.episodes(7L, nation, y).filter { it.kind == ExtendedMacroShocks.Kind.NATIONAL_RECESSION } } }
        assertNotEquals(national("KOR"), national("USA"))
    }

    @Test
    fun `episode rates and sizes follow their specs`() {
        val episodes = (1L..500L).flatMap { seed -> (2010..2029).flatMap { ExtendedMacroShocks.episodes(seed, "DEU", it) } }
        for ((kind, spec) in SimulationConstants.EXT_SHOCKS) {
            val ofKind = episodes.filter { it.kind == kind }
            assertEquals(spec.probabilityPerYear, ofKind.size / 10_000.0, 0.02, "$kind rate")
            assertTrue(ofKind.all { it.months in spec.months && it.months <= 12 && it.size in spec.size }, "$kind ranges")
            assertTrue(ofKind.all { (it.startTurn - 1) / 12 + 2000 in 2010..2029 }, "$kind starts inside its year")
        }
    }

    @Test
    fun `trend growth converges toward the steady rate and never rises`() {
        assertEquals(0.078, SimulationFormulas.extendedTrendGrowth(0.078, 121), 1e-12)
        val chn = (121..1200).map { SimulationFormulas.extendedTrendGrowth(0.078, it) }
        assertTrue(chn.zipWithNext().all { (a, b) -> b <= a })
        assertEquals(SimulationConstants.EXT_TREND_STEADY_ANNUAL, chn.last(), 0.001)
        // A trend already below the steady rate (JPN 1.4%) stays where it is.
        assertEquals(0.014, SimulationFormulas.extendedTrendGrowth(0.014, 600), 1e-12)
    }

    @Test
    fun `engine-only 600 turns with fixed imports stay bounded`() {
        // Fixed oil imports fall behind demand as GDP grows (the A2 collapse path); the extended phase must absorb it as a level loss.
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState("USA"))
        val snaps: List<TurnSnapshot> = (1..600).map { engine.step(policy, gameSeed = 42L) }
        val s = engine.state
        assertTrue(snaps.all { it.stability > 0.0 }, "regime collapse at T${snaps.firstOrNull { it.stability <= 0.0 }?.turn}")
        val lastDecade = snaps.takeLast(120)
        val annual = ln(lastDecade.last().gdp / lastDecade.first().gdp) / 10.0
        assertTrue(annual in 0.0..0.04, "last-decade growth $annual")
        assertTrue(abs(s.unemployment - s.naturalUnemployment) < 3.0, "unemployment ${s.unemployment} vs ${s.naturalUnemployment}")
        assertTrue(s.inflation in -0.01..0.06, "inflation ${s.inflation}")
        assertTrue(s.debt / s.gdp < 1.2, "debt ratio ${s.debt / s.gdp}")
        assertTrue(ln(s.gdp / s.potentialGdp) in -0.15..0.15, "output gap ${s.gdp / s.potentialGdp}")
    }

    @Test
    fun `extended steps replay identically for the same seed`() {
        fun run(seed: Long): List<TurnSnapshot> {
            val engine = IronMillenniumEngine(NationStateFactory.createSimulationState("KOR"))
            return (1..240).map { engine.step(policy, gameSeed = seed) }
        }
        assertEquals(run(7L), run(7L))
        assertNotEquals(run(7L).drop(120).map { it.gdp }, run(8L).drop(120).map { it.gdp })
    }
}
