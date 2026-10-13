package com.ironmillennium.app.balance

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T2: whether the world AI goes to war on the player is a function of the game seed (BALANCE_PLAN §7 T2 결과). */
class AiWarFrequencyTest {

    @Test
    fun sameSeedGivesTheSameAiWarAndAnotherSeedMayGiveNone() {
        // Seed 1 lost its war to P3's leaning terms (POLITICS_PLAN §5.3); 2026 is a war run before and after.
        val first = BalanceRunner.run("KOR", 2026L, 1, 120, AutoPlayerMode.AUTO)
        val again = BalanceRunner.run("KOR", 2026L, 1, 120, AutoPlayerMode.AUTO)
        val wars = BalanceMetrics.aiWars(first)
        assertEquals(wars, BalanceMetrics.aiWars(again))
        assertTrue(wars.isNotEmpty(), "KOR seed 2026 is one of the tuned AI-war runs")
        assertTrue(first.rows.filter { it.warEnemy.isNotEmpty() }.all { it.warEnemy == "CHN" }, "KOR's only rival is CHN")
        assertTrue(first.rows.none { it.stability <= 0.0 })

        val calm = BalanceRunner.run("KOR", 42L, 1, 120, AutoPlayerMode.AUTO)
        assertTrue(BalanceMetrics.aiWars(calm).isEmpty(), "KOR seed 42 sees no coercion, so no war crisis")
    }

    @Test
    fun nationWithoutAHistoricalRivalIsNeverAttacked() {
        // BRA seed 7 went to war with KOR before rivals were limited to historical rivalries.
        val run = BalanceRunner.run("BRA", 7L, 1, 120, AutoPlayerMode.AUTO)
        assertTrue(BalanceMetrics.aiWars(run).isEmpty())
    }
}
