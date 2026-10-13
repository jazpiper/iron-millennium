package com.ironmillennium.app.balance

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.ln

/** EXTENDED_RULE_PLAN.md extended-macro block: a 600-turn session keeps every macro variable bounded (no drift). */
class ExtendedDriftTest {

    @Test
    fun `600 turns of auto play stay bounded for USA, KOR and CHN`() {
        for (nation in listOf("USA", "KOR", "CHN")) {
            val run = BalanceRunner.run(nation, 42L, 1, 600, AutoPlayerMode.AUTO)
            assertEquals(600, run.rows.size, "$nation ended early (collapse) at T${run.rows.last().turn}")
            assertTrue(run.rows.all { it.stability > 0.0 }, nation)
            val late = run.rows.filter { it.turn > 480 }
            val annual = ln(late.last().gdp / late.first().gdp) / ((late.size - 1) / 12.0)
            assertTrue(annual in 0.0..0.05, "$nation last-decade growth $annual")
            for (r in late) {
                assertTrue(r.debtRatio < 1.2, "$nation T${r.turn} debt ${r.debtRatio}")
                assertTrue(r.inflation in -0.01..0.06, "$nation T${r.turn} inflation ${r.inflation}")
                assertTrue(abs(r.unemployment - r.naturalUnemployment) < 3.0, "$nation T${r.turn} unemployment ${r.unemployment}")
                assertTrue((r.breakdown.terms["opposition"] ?: 0.0) < 40.0, "$nation T${r.turn} opposition")
                assertTrue(r.moneyBillions * 1e9 / r.gdp < MONEY_TO_GDP_CAP, "$nation T${r.turn} money/GDP ${r.moneyBillions * 1e9 / r.gdp}")
            }
        }
    }

    private companion object {
        const val MONEY_TO_GDP_CAP = 3.0
    }
}
