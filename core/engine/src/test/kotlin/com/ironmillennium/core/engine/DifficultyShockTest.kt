package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.nation.NationStateFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DifficultyShockTest {

    private val policy = PolicyControls(
        defenseShare = 0.25, infraShare = 0.20, rdShare = 0.15, socialShare = 0.20,
        targetDoctrine = TacticalDoctrine.MANEUVER, oilImportTarget = 120.0, steelImportTarget = 40.0
    )

    private fun run(difficulty: Difficulty?, turns: Int = 113, gameSeed: Long? = null): List<TurnSnapshot> {
        val state = NationStateFactory.createSimulationState("KOR")
        val engine = if (difficulty == null) IronMillenniumEngine(state) else IronMillenniumEngine(state, difficulty = difficulty)
        return List(turns) { engine.step(policy, gameSeed = gameSeed) }
    }

    @Test
    fun `normal difficulty is the default engine bit for bit`() {
        assertEquals(run(null), run(Difficulty.NORMAL))
    }

    @Test
    fun `shock multiplier deepens or softens the 2009 recession`() {
        // Turns 105..113 are the financial-crisis months: growth there ranks hard < normal < easy.
        fun crisisGrowth(d: Difficulty) = run(d).filter { it.turn in 105..113 }.sumOf { it.gdpGrowthMonthly }
        val easy = crisisGrowth(Difficulty.EASY)
        val normal = crisisGrowth(Difficulty.NORMAL)
        val hard = crisisGrowth(Difficulty.HARD)
        assertTrue(hard < normal && normal < easy, "hard $hard, normal $normal, easy $easy")
    }

    @Test
    fun `shock multiplier composes with the seeded shock jitter`() {
        // Dot-com months (6..14) carry the per-campaign jitter; the same seed must still rank hard < normal < easy.
        fun dotcomGrowth(d: Difficulty) = run(d, turns = 14, gameSeed = 7L).filter { it.turn in 6..14 }.sumOf { it.gdpGrowthMonthly }
        val easy = dotcomGrowth(Difficulty.EASY)
        val normal = dotcomGrowth(Difficulty.NORMAL)
        val hard = dotcomGrowth(Difficulty.HARD)
        assertTrue(hard < normal && normal < easy, "hard $hard, normal $normal, easy $easy")
    }

    @Test
    fun `only NORMAL keeps every multiplier at one`() {
        assertEquals(1.0, Difficulty.NORMAL.eventSeverityMul)
        assertEquals(1.0, Difficulty.NORMAL.shockMul)
        assertTrue(Difficulty.EASY.eventSeverityMul < 1.0 && Difficulty.EASY.shockMul < 1.0)
        assertTrue(Difficulty.HARD.eventSeverityMul > 1.0 && Difficulty.HARD.shockMul > 1.0)
        assertEquals(Difficulty.HARD, Difficulty.parse(" hard "))
        assertEquals(null, Difficulty.parse("insane"))
    }
}
