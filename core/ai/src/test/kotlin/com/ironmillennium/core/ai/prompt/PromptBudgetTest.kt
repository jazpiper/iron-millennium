package com.ironmillennium.core.ai.prompt

import com.ironmillennium.core.ai.command.CommandInterpreterPromptBuilder
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/** Per-part token budgets under the conservative production HEURISTIC counter, for both prompt eras. */
class PromptBudgetTest {

    private val counter = TokenCounter.HEURISTIC

    private fun snapshotTokens(state: PromptStateSnapshot) =
        counter.count(SystemPromptBuilder.formatStateSnapshot(state, emptyList(), null, null, counter))

    @Test
    @DisplayName("Base prompts: campaign 110, extended 119 heuristic tokens (docs/AI_PROMPT_ENGINEERING.md §2.3)")
    fun testBasePromptTokenCounts() {
        assertEquals(110, counter.count(SystemPromptBuilder.BASE_SYSTEM_PROMPT))
        assertEquals(119, counter.count(SystemPromptBuilder.EXTENDED_SYSTEM_PROMPT))
    }

    @ParameterizedTest
    @EnumSource(PromptEra::class)
    @DisplayName("Base prompt ≤ 120, every persona modifier ≤ 40, default snapshot ≤ 150 tokens")
    fun testPartBudgets(era: PromptEra) {
        val base = counter.count(SystemPromptBuilder.basePrompt(era))
        assertTrue(base <= 120, "$era base prompt is $base tokens")
        for (persona in AiPersona.entries) {
            val tokens = counter.count(persona.promptModifier)
            assertTrue(tokens <= 40, "${persona.name} modifier is $tokens tokens")
        }
        val snapshot = snapshotTokens(PromptStateSnapshot())
        assertTrue(snapshot <= 150, "default snapshot is $snapshot tokens")
    }

    @Test
    @DisplayName("Command interpreter prompt ≤ 250 tokens under HEURISTIC")
    fun testInterpreterBudget() {
        val prompt = CommandInterpreterPromptBuilder.buildPrompt("서해 NLL 해상 경계 편대의 초계 주기 강화 및 긴급 유류 예산 편성")
        assertTrue(CommandInterpreterPromptBuilder.isWithinTokenBudget(prompt, counter))
    }

    @ParameterizedTest
    @EnumSource(PromptEra::class)
    @DisplayName("Default turn prompt fits under HEURISTIC with no pruning, for every persona")
    fun testDefaultTurnFits(era: PromptEra) {
        val state = if (era == PromptEra.EXTENDED) PromptStateSnapshot(year = 2010, month = 1, turnNumber = 121) else PromptStateSnapshot()
        for (persona in AiPersona.entries) {
            val built = SystemPromptBuilder.build(state, null, persona, counter, era)
            assertEquals(SystemPromptBuilder.basePrompt(era), built.parts.stablePrefix)
            assertFalse(built.overBudget, "$era ${persona.name}: ${built.tokens} tokens")
            assertTrue(built.pruned.isEmpty(), "$era ${persona.name}: pruned ${built.pruned}")
        }
    }

    @ParameterizedTest
    @EnumSource(PromptEra::class)
    @DisplayName("Worst case (black swan + dossier + full WORLD block, longest persona) fits under HEURISTIC unpruned")
    fun testWorstCaseFits(era: PromptEra) {
        val world = PromptWorld(
            records = listOf("USA:DECLARE_SANCTIONS>PRK", "JPN:SUMMIT_OFFER>KOR", "CHN:NAVAL_PATROL*>TWN"),
            dossier = "[DOSSIER] USA→CHN Rel+85 BHI82 CRIT ConfB",
            gravityTag = "[GRAVITY:DIVERGED]"
        )
        // T599 (2049-11): the widest turn number the extended reign is verified to (EXTENDED_RULE_PLAN §1).
        val state = PromptStateSnapshot(
            year = 2049, month = 11, turnNumber = 599,
            isBlackSwanTriggered = true, stabilityPercent = 22, moneyBillions = 123.4, tradeBalanceBillions = -12.6
        )
        val longest = AiPersona.entries.maxBy { counter.count(it.promptModifier) }

        val built = SystemPromptBuilder.build(state, world, longest, counter, era)
        val worldBlock = SystemPromptBuilder.formatWorldBlock(world.records, counter)
        assertTrue(worldBlock.isNotEmpty() && built.parts.dynamicSuffix.contains(worldBlock), "WORLD block must survive")
        assertTrue(built.parts.dynamicSuffix.contains("[BLACK_SWAN]"))
        assertTrue(built.parts.dynamicSuffix.contains("[DOSSIER]"))
        assertFalse(built.overBudget, "$era worst case is ${built.tokens} tokens")
        assertTrue(built.pruned.isEmpty(), "$era pruned ${built.pruned}")
    }
}
