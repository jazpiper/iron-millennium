package com.ironmillennium.core.ai.prompt

import com.ironmillennium.core.ai.command.CommandInterpreterPromptBuilder
import com.ironmillennium.core.ai.command.DiplomacyPromptBuilder
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.narrative.NarrativePrompts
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

    @Test
    @DisplayName("N5 diplomacy prompt stays under its own cap with the longest message and sender fields")
    fun testDiplomacyBudget() {
        val prompt = DiplomacyPromptBuilder.buildPrompt("가".repeat(500), "KOR", "USA")
        assertTrue(DiplomacyPromptBuilder.isWithinTokenBudget(prompt, counter), "${counter.count(prompt.stablePrefix) + counter.count(prompt.dynamicSuffix)}")
        assertTrue(DiplomacyPromptBuilder.TOKEN_BUDGET <= SystemPromptBuilder.INPUT_TOKEN_CEILING)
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

    private val cast = listOf("국방 강철민 매파", "야당 박서연 개혁", "기자 이한결 독설")
    private val memory = listOf(
        "T12 계엄 검토 후 철회", "T30 대북 송금 특검", "T41 이라크 파병 결정", "T55 FTA 협상 타결", "T70 탄핵 소추 기각", "T88 북핵 실험 대응"
    )

    @Test
    @DisplayName("CAST ≤ 30 and MEMORY ≤ 40 tokens; blocks drop trailing items to fit, CAST keeps at most 3 members")
    fun testNarrativeBlockCaps() {
        val castBlock = SystemPromptBuilder.formatCastBlock(cast + "외교 최유진 온건", counter)
        assertTrue(counter.count(castBlock) <= SystemPromptBuilder.CAST_MAX_TOKENS, castBlock)
        assertEquals("[CAST] " + cast.joinToString(" | "), castBlock)
        val memoryBlock = SystemPromptBuilder.formatMemoryBlock(memory, counter)
        assertTrue(counter.count(memoryBlock) <= SystemPromptBuilder.MEMORY_MAX_TOKENS, memoryBlock)
        assertTrue(memoryBlock.startsWith("[MEMORY] T12") && !memoryBlock.contains(memory.last()), "leading lines kept: $memoryBlock")
        assertEquals("", SystemPromptBuilder.formatMemoryBlock(emptyList(), counter))
        assertEquals("", SystemPromptBuilder.formatCastBlock(listOf("가".repeat(40)), counter))
    }

    @Test
    @DisplayName("N4 advisor, press and letter prompts stay under their own input caps with every field at full width")
    fun testDeskPromptCaps() {
        val wide = "가".repeat(200)
        fun tokens(parts: PromptParts) = counter.count(parts.stablePrefix) + counter.count(parts.dynamicSuffix)
        val advisor = tokens(NarrativePrompts.advisor(wide, wide, wide, wide))
        val press = maxOf(tokens(NarrativePrompts.press(wide, wide, wide, wide)), tokens(NarrativePrompts.press(wide, wide, wide, wide, scoop = true)))
        val letter = tokens(NarrativePrompts.letter(wide, wide, wide, wide))
        assertTrue(advisor <= NarrativePrompts.ADVISOR_INPUT_MAX_TOKENS, "advisor $advisor")
        assertTrue(press <= NarrativePrompts.PRESS_INPUT_MAX_TOKENS, "press $press")
        assertTrue(letter <= NarrativePrompts.LETTER_INPUT_MAX_TOKENS, "letter $letter")
        for (cap in listOf(NarrativePrompts.ADVISOR_INPUT_MAX_TOKENS, NarrativePrompts.PRESS_INPUT_MAX_TOKENS, NarrativePrompts.LETTER_INPUT_MAX_TOKENS)) {
            assertTrue(cap <= SystemPromptBuilder.INPUT_TOKEN_CEILING)
        }
        println("[N4] worst-case input tokens: advisor $advisor, press $press, letter $letter")
    }

    @Test
    @DisplayName("N6 era chapter prompt stays under its own input cap with every field and many facts at full width")
    fun testEraPromptCap() {
        val wide = "가".repeat(200)
        val parts = NarrativePrompts.era(wide, wide, wide, List(20) { wide })
        val era = counter.count(parts.stablePrefix) + counter.count(parts.dynamicSuffix)
        assertTrue(era <= NarrativePrompts.ERA_INPUT_MAX_TOKENS, "era $era")
        assertTrue(NarrativePrompts.ERA_INPUT_MAX_TOKENS <= SystemPromptBuilder.INPUT_TOKEN_CEILING)
        println("[N6] worst-case input tokens: era $era")
    }

    @ParameterizedTest
    @EnumSource(PromptEra::class)
    @DisplayName("Default turn prompt with 3 cast members and a full MEMORY block fits unpruned, for every persona")
    fun testDefaultTurnWithNarrativeBlocksFits(era: PromptEra) {
        val state = if (era == PromptEra.EXTENDED) PromptStateSnapshot(year = 2010, month = 1, turnNumber = 121) else PromptStateSnapshot()
        for (persona in AiPersona.entries) {
            val built = SystemPromptBuilder.build(state, null, persona, counter, era, cast, memory)
            assertTrue(built.parts.dynamicSuffix.contains(SystemPromptBuilder.formatCastBlock(cast, counter)))
            assertTrue(built.parts.dynamicSuffix.contains(SystemPromptBuilder.formatMemoryBlock(memory, counter)))
            assertFalse(built.overBudget, "$era ${persona.name}: ${built.tokens} tokens")
            assertTrue(built.pruned.isEmpty(), "$era ${persona.name}: pruned ${built.pruned}")
        }
    }

    @ParameterizedTest
    @EnumSource(PromptEra::class)
    @DisplayName("Worst case plus full CAST and MEMORY prunes only MEMORY; WORLD, DOSSIER and CAST stay intact")
    fun testWorstCaseWithNarrativeBlocksPrunesOnlyMemory(era: PromptEra) {
        val world = PromptWorld(
            records = listOf("USA:DECLARE_SANCTIONS>PRK", "JPN:SUMMIT_OFFER>KOR", "CHN:NAVAL_PATROL*>TWN"),
            dossier = "[DOSSIER] USA→CHN Rel+85 BHI82 CRIT ConfB",
            gravityTag = "[GRAVITY:DIVERGED]"
        )
        val state = PromptStateSnapshot(
            year = 2049, month = 11, turnNumber = 599,
            isBlackSwanTriggered = true, stabilityPercent = 22, moneyBillions = 123.4, tradeBalanceBillions = -12.6
        )
        val longest = AiPersona.entries.maxBy { counter.count(it.promptModifier) }

        val built = SystemPromptBuilder.build(state, world, longest, counter, era, cast, memory)
        assertEquals(listOf(PruneStage.MEMORY), built.pruned)
        assertFalse(built.overBudget, "$era: ${built.tokens} tokens")
        val suffix = built.parts.dynamicSuffix
        assertTrue(suffix.contains(SystemPromptBuilder.formatWorldBlock(world.records, counter)), "WORLD intact")
        assertTrue(suffix.contains(world.dossier ?: ""), "DOSSIER intact")
        assertTrue(suffix.contains(SystemPromptBuilder.formatCastBlock(cast, counter)), "CAST intact")
        assertTrue(suffix.contains("[BLACK_SWAN]"))
    }

    @Test
    @DisplayName("Prune order: MEMORY first, then CAST down to one member, then the WORLD/DOSSIER cascade")
    fun testNarrativePruneOrder() {
        val world = PromptWorld(
            records = listOf("USA:DECLARE_SANCTIONS>PRK", "JPN:SUMMIT_OFFER>KOR", "CHN:NAVAL_PATROL*>TWN"),
            dossier = "[DOSSIER] USA→CHN Rel+85 BHI82 CRIT ConfB",
            gravityTag = "[GRAVITY:DIVERGED]"
        )
        // A long order squeezes the budget so every stage up to WORLD_RECORDS must run.
        val state = PromptStateSnapshot(isBlackSwanTriggered = true, lastPlayerOrder = "서해 북방한계선 일대 해상 초계 강화와 긴급 방공 태세 점검 및 예비군 동원 훈련 실시".repeat(3))
        val built = SystemPromptBuilder.build(state, world, AiPersona.SATIRICAL_CYNIC, counter, PromptEra.CAMPAIGN, cast, memory)

        assertEquals(listOf(PruneStage.MEMORY, PruneStage.CAST), built.pruned.take(2), "pruned=${built.pruned}")
        assertTrue(PruneStage.WORLD_RECORDS in built.pruned, "pruned=${built.pruned}")
        val suffix = built.parts.dynamicSuffix
        assertFalse(suffix.contains("[MEMORY]"))
        assertTrue(suffix.contains("[CAST] ${cast.first()}") && !suffix.contains(cast[1]), "CAST keeps one member: $suffix")
        assertFalse(built.overBudget, "${built.tokens} tokens")
    }

    @Test
    @DisplayName("After HARD_TRUNCATE the last CAST member is dropped before the prompt is declared over budget")
    fun testCastDropsToZeroBeforeOverBudget() {
        // The policy focus is never pruned, so padding it (1 token per char) pins the prompt just under the ceiling.
        fun state(padding: Int) = PromptStateSnapshot(policyFocus = "가".repeat(padding))
        fun build(padding: Int, members: List<String>) =
            SystemPromptBuilder.build(state(padding), null, AiPersona.SATIRICAL_CYNIC, counter, PromptEra.CAMPAIGN, members)
        val padding = (0..400).last { !build(it, emptyList()).overBudget }

        val built = build(padding, cast)
        assertFalse(built.overBudget, "${built.tokens} tokens, pruned=${built.pruned}")
        assertEquals(listOf(PruneStage.HARD_TRUNCATE, PruneStage.CAST), built.pruned.takeLast(2), "pruned=${built.pruned}")
        assertEquals(PruneStage.CAST, built.pruned.first(), "the cascade still trims CAST to one member first: ${built.pruned}")
        assertFalse(built.parts.dynamicSuffix.contains("[CAST]"))
        assertTrue(build(padding + 1, cast).overBudget, "one token more is still honestly over budget")
    }
}
