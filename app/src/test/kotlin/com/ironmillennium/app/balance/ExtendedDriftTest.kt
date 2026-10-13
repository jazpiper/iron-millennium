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
                assertTrue(opposition(r) <= OPPOSITION_CAP, "$nation T${r.turn} opposition ${opposition(r)}")
                assertTrue(r.moneyBillions * 1e9 / r.gdp < MONEY_TO_GDP_CAP, "$nation T${r.turn} money/GDP ${r.moneyBillions * 1e9 / r.gdp}")
            }
            // A4 crises keep opposition at a bounded 35-40 level, so "no drift" means no upward trend, not a fixed ceiling.
            val mid = run.rows.filter { it.turn in 241..360 }.map(::opposition).average()
            val last = run.rows.takeLast(120).map(::opposition).average()
            assertTrue(last <= mid + OPPOSITION_TREND_TOLERANCE, "$nation opposition trend: T241-360 mean $mid, last-120 mean $last")
        }
    }

    private fun opposition(r: TurnRow): Double = r.breakdown.terms["opposition"] ?: 0.0

    private companion object {
        const val MONEY_TO_GDP_CAP = 3.0
        const val OPPOSITION_CAP = 60.0
        const val OPPOSITION_TREND_TOLERANCE = 5.0
    }
}
