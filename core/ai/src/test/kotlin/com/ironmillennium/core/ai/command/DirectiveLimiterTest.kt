package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.ImmediateModifiers
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DirectiveLimiterTest {

    private val gdp = 5.7e11
    private val max = ImmediateModifiers(stabilityDelta = 30, moneyDelta = 1.5e10, politicalPowerDelta = 80)

    @Test
    fun `model effects are capped and approved directives pay PP`() {
        val applied = DirectiveLimiter().admit(max, CommandDisposition.APPROVED_DIRECT, "DEFENSE", turn = 1, annualGdp = gdp)
        assertEquals(1, applied.stabilityDelta)
        assertEquals(0.002 * gdp, applied.moneyDelta, 1.0)
        assertEquals(10 - 5, applied.politicalPowerDelta)

        val harsh = ImmediateModifiers(stabilityDelta = -18, moneyDelta = -4.5e9, politicalPowerDelta = -40)
        val counter = DirectiveLimiter().admit(harsh, CommandDisposition.COUNTER_EFFECT, "FINANCE", turn = 1, annualGdp = gdp)
        assertEquals(ImmediateModifiers(-1, -0.002 * gdp, -10 - 5), counter)
    }

    @Test
    fun `PP cost scales by disposition and fixed costs pass through`() {
        val none = ImmediateModifiers()
        assertEquals(-3, DirectiveLimiter().admit(none, CommandDisposition.ADAPTED_PROJECT, "SCI", 1, gdp).politicalPowerDelta)
        val rejection = ImmediateModifiers(politicalPowerDelta = -5)
        assertEquals(rejection, DirectiveLimiter().admit(rejection, CommandDisposition.REJECTED_IMPOSSIBLE, "SCI", 1, gdp))
        assertEquals(none, DirectiveLimiter().admit(none, CommandDisposition.POLICY_PROHIBITED, "SCI", 1, gdp))
    }

    @Test
    fun `repeats in one category within 12 months halve positive effects, negatives stay`() {
        val limiter = DirectiveLimiter()
        val stability = (1..4).map { t -> limiter.admit(max, CommandDisposition.APPROVED_DIRECT, "FINANCE", t, gdp).stabilityDelta }
        assertEquals(listOf(1, 1, 0, 0), stability, "1 x 0.5^k rounded: a 5-ministry rotation (2 priors each) gets nothing")
        assertEquals(0.002 * gdp / 16, limiter.admit(max, CommandDisposition.APPROVED_DIRECT, "FINANCE", 5, gdp).moneyDelta, 1.0)
        assertEquals(1, limiter.admit(max, CommandDisposition.APPROVED_DIRECT, "DEFENSE", 5, gdp).stabilityDelta, "other category is fresh")

        val negative = ImmediateModifiers(stabilityDelta = -1, moneyDelta = -1e8, politicalPowerDelta = -4)
        assertEquals(ImmediateModifiers(-1, -1e8, -4 - 5), limiter.admit(negative, CommandDisposition.APPROVED_DIRECT, "FINANCE", 6, gdp))
    }

    @Test
    fun `uses older than the window expire and are pruned`() {
        val limiter = DirectiveLimiter()
        limiter.admit(max, CommandDisposition.APPROVED_DIRECT, "INTEL", 1, gdp)
        assertEquals(1, limiter.priorUses("INTEL", 12))
        assertEquals(0, limiter.priorUses("INTEL", 13))
        assertEquals(1, limiter.admit(max, CommandDisposition.APPROVED_DIRECT, "INTEL", 13, gdp).stabilityDelta)
        assertEquals(listOf(DirectiveUse(13, "INTEL")), limiter.uses)
    }

    @Test
    fun `one directive per turn and restore keeps the window`() {
        val limiter = DirectiveLimiter()
        assertEquals(1, limiter.remaining(7))
        limiter.admit(max, CommandDisposition.REJECTED_IMPOSSIBLE, "DEFENSE", 7, gdp)
        assertEquals(0, limiter.remaining(7))
        assertEquals(1, limiter.remaining(8))

        val restored = DirectiveLimiter().apply { restore(limiter.uses) }
        assertEquals(0, restored.remaining(7))
        assertEquals(1, restored.priorUses("DEFENSE", 8))
    }

    @Test
    fun `interpreter prompt states the caps and stays within its token budget`() {
        val prompt = CommandInterpreterPromptBuilder.buildPrompt("서해 NLL 해상 경계 편대의 초계 주기 강화 및 긴급 유류 예산 편성")
        assertTrue(prompt.stablePrefix.contains("stability ±${DirectiveLimiter.STABILITY_CAP}, PP ±${DirectiveLimiter.POLITICAL_POWER_CAP}"))
        assertTrue(CommandInterpreterPromptBuilder.isWithinTokenBudget(prompt, TokenCounter.HEURISTIC))
    }
}
