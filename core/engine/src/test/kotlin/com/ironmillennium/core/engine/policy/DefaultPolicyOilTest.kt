package com.ironmillennium.core.engine.policy

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.model.UnitRegistry
import com.ironmillennium.core.engine.nation.NationStateFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** BALANCE_PLAN.md T1: the default plan imports current net oil demand and holds a half-month reserve. */
class DefaultPolicyOilTest {

    private val nations = listOf("KOR", "USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA")

    // Oil-shock import-cut months of IronMillenniumEngine step A.
    private val shockTurns = setOf(21, 104) + (38..55) + (75..85)

    /** Engine-only 120-turn run with the default plan re-planned every month, as GameSessionController does. */
    private fun play(iso: String): List<Pair<TurnSnapshot, Double>> {
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso))
        var policy = DefaultPolicy.forEngine(engine)
        return List(120) {
            policy = DefaultPolicy.withDemandImports(policy, engine.state)
            engine.step(policy) to DefaultPolicy.oilDemand(engine.state)
        }
    }

    @Test
    fun `domestic oil output is the 2000 self-sufficiency ratio of T1 demand, so exporters import nothing`() {
        val ratios = mapOf("RUS" to 2.50, "GBR" to 1.55, "CHN" to 0.70, "USA" to 0.40, "KOR" to 0.0)
        for ((iso, ratio) in ratios) {
            val s = NationStateFactory.createSimulationState(iso)
            assertEquals(ratio * DefaultPolicy.oilDemand(s), s.baseProduction.getValue("oil"), 1e-9, iso)
        }
        for (iso in listOf("RUS", "GBR")) {
            val shortages = play(iso).count { (snap, _) -> snap.oilDeficitRatio > 0.0 }
            assertEquals(0, shortages, "$iso is a net exporter")
        }
    }

    @Test
    fun `oil import covers net demand plus a twelfth of the reserve gap`() {
        for (iso in listOf("KOR", "RUS", "USA")) {
            val s = NationStateFactory.createSimulationState(iso)
            val milOil = s.forces.entries.sumOf { (code, n) -> (UnitRegistry.REGISTRY[code]?.oilUpkeep ?: 0.0) * n }
            val demand = 0.12 * s.gdp / 12.0 / 1e9 + milOil
            assertEquals(demand, DefaultPolicy.oilDemand(s), 1e-9, iso)
            for (stock in listOf(0.0, 0.5 * demand, 3.0 * demand)) {
                s.stockpiles["oil"] = stock
                val expected = maxOf(0.0, demand - s.baseProduction.getValue("oil") + (0.5 * demand - stock) / 12.0)
                assertEquals(expected, DefaultPolicy.withDemandImports(DefaultPolicy.BASE, s).oilImportTarget, 1e-9, "$iso stock $stock")
            }
        }
    }

    @Test
    fun `re-planned import follows demand as GDP grows`() {
        val s = NationStateFactory.createSimulationState("KOR")
        s.stockpiles["oil"] = 0.0
        val before = DefaultPolicy.withDemandImports(DefaultPolicy.BASE, s).oilImportTarget
        s.gdp *= 1.5
        val after = DefaultPolicy.withDemandImports(DefaultPolicy.BASE, s).oilImportTarget
        val civilianRise = 0.12 * 0.5 * (s.gdp / 1.5) / 12.0 / 1e9
        assertEquals(civilianRise * (1.0 + 0.5 / 12.0), after - before, 1e-9)
    }

    @Test
    fun `starting stock is drawn down to the reserve cover`() {
        for (iso in listOf("KOR", "JPN", "FRA", "IND")) {
            val start = NationStateFactory.createSimulationState(iso).stockpiles.getValue("oil")
            val run = play(iso)
            assertTrue(start > 5.0 * run.first().second, "$iso starts with several months of cover")
            for ((snap, demand) in run.drop(59)) {
                assertTrue(snap.oilStockpile <= 2.0 * DefaultPolicy.OIL_COVER_MONTHS * demand, "$iso T${snap.turn} stock ${snap.oilStockpile} demand $demand")
            }
        }
    }

    @Test
    fun `import-dependent nations run short in oil-shock windows only`() {
        for (iso in listOf("KOR", "JPN", "DEU", "FRA", "IND")) {
            val short = play(iso).map { it.first }.filter { it.oilDeficitRatio > 0.0 }
            assertTrue(short.any { it.turn in shockTurns }, "$iso never runs short in a shock window")
            assertTrue(short.all { it.turn in shockTurns }, "$iso short outside windows: ${short.map { it.turn }}")
            assertTrue(short.all { it.oilDeficitRatio < 0.15 }, "$iso shortage stays bounded: ${short.maxOf { it.oilDeficitRatio }}")
        }
    }

    @Test
    fun `no nation slides into a permanent oil deficit over 120 turns`() {
        for (iso in nations) {
            val run = play(iso)
            val calmShort = run.count { (snap, _) -> snap.turn !in shockTurns && snap.oilDeficitRatio > 0.0 }
            assertEquals(0, calmShort, "$iso oil shortage outside shock windows")
            val (last, demand) = run.last()
            assertTrue(last.oilStockpile >= 0.25 * DefaultPolicy.OIL_COVER_MONTHS * demand, "$iso ends with reserve ${last.oilStockpile}")
        }
    }
}
