package com.ironmillennium.app.balance

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T2: whether the world AI goes to war on the player is a function of the game seed (BALANCE_PLAN §7 T2 결과). */
class AiWarFrequencyTest {

    @Test
    fun sameSeedGivesTheSameAiWarAndAnotherSeedMayGiveNone() {
        val first = BalanceRunner.run("BRA", 7L, 1, 120, AutoPlayerMode.AUTO)
        val again = BalanceRunner.run("BRA", 7L, 1, 120, AutoPlayerMode.AUTO)
        val wars = BalanceMetrics.aiWars(first)
        assertEquals(wars, BalanceMetrics.aiWars(again))
        assertTrue(wars.isNotEmpty(), "BRA seed 7 is one of the tuned AI-war runs")
        assertTrue(first.rows.none { it.stability <= 0.0 })

        val calm = BalanceRunner.run("BRA", 42L, 1, 120, AutoPlayerMode.AUTO)
        assertTrue(BalanceMetrics.aiWars(calm).isEmpty(), "BRA seed 42 sees no coercion, so no war crisis")
    }
}
