package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.narrative.ThermalLevel
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticMessage
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** N5: the model may only name one action of the closed set; anything else reads as no answer. */
class DiplomacyPromptBuilderTest {

    @Test
    fun `only an in-set action survives parsing and extra fields are ignored`() {
        assertEquals(DiplomaticMessage.TRADE_OFFER, DiplomacyPromptBuilder.parse("""{"action":"TRADE_OFFER"}"""))
        assertEquals(DiplomaticMessage.APOLOGY, DiplomacyPromptBuilder.parse("""답: {"action":"apology","relation":100,"money":1e12}"""))
        assertNull(DiplomacyPromptBuilder.parse("""{"action":"DECLARE_WAR"}"""))
        assertNull(DiplomacyPromptBuilder.parse("""{"action":"DEFENSE_PACT","relation_delta":100}"""))
        assertNull(DiplomacyPromptBuilder.parse("IMPROVE_RELATIONS"))
        assertNull(DiplomacyPromptBuilder.parse("""{"action": 3}"""))
    }

    @Test
    fun `the message is clipped and quoted as data`() {
        val prompt = DiplomacyPromptBuilder.buildPrompt("가".repeat(300), "KOR", "USA")
        assertTrue(prompt.dynamicSuffix.contains("가".repeat(DiplomacyPromptBuilder.MESSAGE_FIELD_CHARS) + "\""))
        assertTrue(DiplomacyPromptBuilder.SYSTEM_PROMPT.contains(DiplomaticMessage.entries.joinToString(" | ")))
    }

    @Test
    fun `no budget means no call and the model answer is read otherwise`() {
        val mock = MockLlmEngine("""{"action":"WARNING"}""")
        AiGameMaster(mock).use { ai ->
            ai.narrationModel = NarrationModel.NONE
            assertNull(runBlocking { ai.interpretDiplomacy("경고합니다", "KOR", "CHN", 1L) })
            ai.narrationModel = NarrationModel.GEMMA4_E2B
            ai.thermalLevel = ThermalLevel.SEVERE
            assertNull(runBlocking { ai.interpretDiplomacy("경고합니다", "KOR", "CHN", 1L) })
            assertEquals(0, mock.callCount.get())
            ai.thermalLevel = ThermalLevel.NONE
            assertEquals(DiplomaticMessage.WARNING, runBlocking { ai.interpretDiplomacy("경고합니다", "KOR", "CHN", 1L) })
            assertEquals(1, mock.callCount.get())
        }
    }
}
