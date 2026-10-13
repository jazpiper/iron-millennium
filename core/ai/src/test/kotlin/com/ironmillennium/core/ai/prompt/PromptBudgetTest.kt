package com.ironmillennium.core.ai.prompt

import com.ironmillennium.core.ai.command.CommandInterpreterPromptBuilder
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/** Per-part token budgets under the conservative production HEURISTIC counter. */
class PromptBudgetTest {

    private val counter = TokenCounter.HEURISTIC

    private fun snapshotTokens(state: PromptStateSnapshot) =
        counter.count(SystemPromptBuilder.formatStateSnapshot(state, emptyList(), null, null, counter))

    @Test
    @DisplayName("Base prompt ≤ 120, every persona modifier ≤ 40, default snapshot ≤ 150 tokens")
    fun testPartBudgets() {
        val base = counter.count(SystemPromptBuilder.BASE_SYSTEM_PROMPT)
        assertTrue(base <= 120, "BASE_SYSTEM_PROMPT is $base tokens")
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

    @Test
    @DisplayName("Default KOR turn-1 prompt fits under HEURISTIC with no pruning, for every persona")
    fun testDefaultTurnOneFits() {
        for (persona in AiPersona.entries) {
            val built = SystemPromptBuilder.build(PromptStateSnapshot(), null, persona, counter)
            assertFalse(built.overBudget, "${persona.name}: ${built.tokens} tokens")
            assertTrue(built.pruned.isEmpty(), "${persona.name}: pruned ${built.pruned}")
        }
    }

    @Test
    @DisplayName("Worst case (black swan + dossier + full WORLD block, longest persona) fits under HEURISTIC unpruned")
    fun testWorstCaseFits() {
        val world = PromptWorld(
            records = listOf("USA:DECLARE_SANCTIONS>PRK", "JPN:SUMMIT_OFFER>KOR", "CHN:NAVAL_PATROL*>TWN"),
            dossier = "[DOSSIER] USA→CHN Rel+85 BHI82 CRIT ConfB",
            gravityTag = "[GRAVITY:DIVERGED]"
        )
        val state = PromptStateSnapshot(isBlackSwanTriggered = true, stabilityPercent = 22, moneyBillions = 123.4, tradeBalanceBillions = -12.6)
        val longest = AiPersona.entries.maxBy { counter.count(it.promptModifier) }

        val built = SystemPromptBuilder.build(state, world, longest, counter)
        val worldBlock = SystemPromptBuilder.formatWorldBlock(world.records, counter)
        assertTrue(worldBlock.isNotEmpty() && built.parts.dynamicSuffix.contains(worldBlock), "WORLD block must survive")
        assertTrue(built.parts.dynamicSuffix.contains("[BLACK_SWAN]"))
        assertTrue(built.parts.dynamicSuffix.contains("[DOSSIER]"))
        assertFalse(built.overBudget, "worst case is ${built.tokens} tokens")
        assertTrue(built.pruned.isEmpty(), "pruned ${built.pruned}")
    }
}
