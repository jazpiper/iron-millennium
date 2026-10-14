package com.ironmillennium.core.ai.prompt

import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.testing.WordLevelTokenCounter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class SystemPromptBuilderTest {

    /** Budget tests run against a tokenizer stand-in; see testHeuristicCounterContract for the HEURISTIC path. */
    private val counter = WordLevelTokenCounter

    private fun build(state: PromptStateSnapshot, persona: AiPersona = AiPersona.SATIRICAL_CYNIC): BuiltPrompt =
        SystemPromptBuilder.build(state, null, persona, counter)

    private fun BuiltPrompt.text() = parts.stablePrefix + "\n\n" + parts.dynamicSuffix

    @Test
    @DisplayName("SystemPromptBuilder generates complete prompt with serious geopolitical tone")
    fun testPromptGenerationGeopoliticalTone() {
        val built = build(PromptStateSnapshot())
        val prompt = built.text()

        assertEquals(SystemPromptBuilder.BASE_SYSTEM_PROMPT, built.parts.stablePrefix, "base prompt is the cacheable stable prefix")
        assertTrue(prompt.contains("Iron Millennium GM (2000-2010). Write in Korean."))
        assertTrue(prompt.contains("never change state numbers"))
        assertTrue(prompt.contains("[STATE] 2000-01 T1 KOR 김대중"))
        assertTrue(prompt.contains("$85B +1.1B/m PP120 Oil65 Steel120 Elec65"))
        assertTrue(prompt.contains("GDP5.4 Inf2.8 Unemp4.1 Trade+1.2B"))
        assertTrue(prompt.contains("Dip USA+85 JPN+60 CHN+45 RUS+40 PRK-75"))
        assertEquals(counter.count(built.parts.stablePrefix) + counter.count(built.parts.dynamicSuffix), built.tokens)
        assertTrue(built.pruned.isEmpty())
    }

    @Test
    @DisplayName("With the conservative HEURISTIC counter the postcondition still holds: tokens re-measured, overBudget honest")
    fun testHeuristicCounterContract() {
        val heuristic = TokenCounter.HEURISTIC
        val plain = SystemPromptBuilder.build(PromptStateSnapshot(), null, AiPersona.SATIRICAL_CYNIC, heuristic)
        val extreme = SystemPromptBuilder.build(
            PromptStateSnapshot(lastPlayerOrder = "초대형 국정 개혁 지시안 ".repeat(50), diplomaticDossier = "극비 외교 전문 ".repeat(30)),
            null, AiPersona.SATIRICAL_CYNIC, heuristic
        )
        for (built in listOf(plain, extreme)) {
            assertEquals(heuristic.count(built.parts.stablePrefix) + heuristic.count(built.parts.dynamicSuffix), built.tokens)
            assertEquals(built.tokens > SystemPromptBuilder.INPUT_TOKEN_CEILING, built.overBudget)
        }
        assertTrue(plain.pruned.isEmpty() && !plain.overBudget)
        assertTrue(extreme.pruned.isNotEmpty() && !extreme.overBudget, "cascade prunes oversized order/dossier under the ceiling")
    }

    @Test
    @DisplayName("Numbers are formatted with Locale.ROOT regardless of the default locale")
    fun testLocaleIndependentFormatting() {
        val original = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            val prompt = build(PromptStateSnapshot(tradeBalanceBillions = -2.25, gdpGrowthPercent = 3.14159, moneyBillions = 1234.56)).text()
            assertTrue(prompt.contains("$1235B"), prompt)
            assertTrue(prompt.contains("GDP3.1 "), prompt)
            assertTrue(prompt.contains("Trade-2.3B") || prompt.contains("Trade-2.2B"), prompt)
            assertFalse(prompt.contains("3,1"))
        } finally {
            java.util.Locale.setDefault(original)
        }
    }

    @Test
    @DisplayName("Black-swan alert fires on stability < 28 or debt/GDP > 1.30 with forex < 10B")
    fun testBlackSwanAlert() {
        val alert = "[BLACK_SWAN]"
        assertFalse(build(PromptStateSnapshot()).text().contains(alert))
        assertTrue(build(PromptStateSnapshot(stabilityPercent = 25)).text().contains(alert))
        assertTrue(build(PromptStateSnapshot(debtToGdpRatio = 1.35, forexBillions = 8.0)).text().contains(alert))
        assertFalse(build(PromptStateSnapshot(debtToGdpRatio = 1.35, forexBillions = 50.0)).text().contains(alert))
        assertFalse(build(PromptStateSnapshot(debtToGdpRatio = 0.80, forexBillions = 8.0)).text().contains(alert))
    }

    @Test
    @DisplayName("Persona Injection accurately injects all 5 persona modifiers after the base prompt")
    fun testAllFivePersonasInjection() {
        val testPersonas = listOf(
            AiPersona.SATIRICAL_CYNIC to "[SEED:P1_CYNIC]",
            AiPersona.HARDLINE_MILITARISTIC to "[SEED:P2_HAWK]",
            AiPersona.CAUTIOUS_DIPLOMATIC to "[SEED:P3_DIPLOMAT]",
            AiPersona.REVOLUTIONARY to "[SEED:P4_RADICAL]",
            AiPersona.TECHNOCRATIC to "[SEED:P5_TECHNOCRAT]",
            AiPersona.ERRATIC_GAMBLER to "[SEED:P5_GAMBLER]",
            AiPersona.SOLEMN_CHRONICLER to "[SEED:NEUTRAL_RECORD]"
        )

        for ((persona, expectedTag) in testPersonas) {
            val built = build(PromptStateSnapshot(), persona)
            assertEquals(SystemPromptBuilder.BASE_SYSTEM_PROMPT, built.parts.stablePrefix, "persona must not touch the stable prefix")
            assertTrue(built.parts.dynamicSuffix.startsWith(expectedTag), "Dynamic suffix should start with persona tag: $expectedTag")
            assertTrue(built.parts.dynamicSuffix.contains(persona.promptModifier), "Prompt should contain persona modifier: ${persona.name}")
        }
    }

    @Test
    @DisplayName("SystemPromptBuilder strictly enforces <= 400 token ceiling even with massive input order & dossier")
    fun testMassiveInputGuaranteesTokenCeiling() {
        val massiveOrder = "전국 모든 시군구에 최첨단 5세대 스텔스 전투기 기지와 대양해군 항공모함 모항을 즉시 건설하고 전국민에게 1억 원씩 지급하며 우주센터를 건설하라 ".repeat(5)
        val massiveDossier = "Top secret declassified intelligence cable detailing covert negotiations between Washington, Beijing, Moscow, and Tokyo concerning emergency defense protocols and backchannel trade deals in Northeast Asia. ".repeat(6)

        val extremeSnapshot = PromptStateSnapshot(
            lastPlayerOrder = massiveOrder,
            diplomaticDossier = massiveDossier,
            isBlackSwanTriggered = true,
            stabilityPercent = 22
        )

        for (persona in AiPersona.entries) {
            val built = build(extremeSnapshot, persona)
            assertTrue(built.tokens <= 400, "Tokens (${built.tokens}) must NOT exceed 400 under extreme input for persona ${persona.name}")
            assertFalse(built.overBudget)
            assertTrue(built.pruned.isNotEmpty(), "extreme input must be pruned")
            assertEquals(
                counter.count(built.parts.stablePrefix) + counter.count(built.parts.dynamicSuffix),
                built.tokens,
                "tokens are recomputed after the final stage"
            )
        }
    }
}
