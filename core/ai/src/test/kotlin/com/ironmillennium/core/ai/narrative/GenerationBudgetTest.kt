package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.catalog.NarrationModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GenerationBudgetTest {

    private val requests = listOf(
        GenerationRequest(NarrativeKind.CHRONICLE, 500),
        GenerationRequest(NarrativeKind.PRESS, 350),
        GenerationRequest(NarrativeKind.BRIEFING, 400),
        GenerationRequest(NarrativeKind.LETTER, 200),
        GenerationRequest(NarrativeKind.ADVISOR, 300)
    )

    @Test
    fun admitsInPriorityOrderUntilTheTurnBudgetRunsOut() {
        val gemma = GenerationBudget.admit(NarrationModel.GEMMA4_E2B, ThermalLevel.NONE, requests)
        assertEquals(1_600, GenerationBudget.tokensPerTurn(NarrationModel.GEMMA4_E2B, ThermalLevel.LIGHT))
        assertEquals(listOf(NarrativeKind.BRIEFING, NarrativeKind.ADVISOR, NarrativeKind.PRESS, NarrativeKind.LETTER), gemma.admitted)
        assertEquals(listOf(NarrativeKind.CHRONICLE), gemma.rejected)

        val qwen = GenerationBudget.admit(NarrationModel.QWEN2_5_0_5B, ThermalLevel.NONE, requests)
        assertEquals(listOf(NarrativeKind.BRIEFING, NarrativeKind.ADVISOR), qwen.admitted)
        assertEquals(
            listOf(NarrativeKind.PRESS, NarrativeKind.LETTER, NarrativeKind.CHRONICLE), qwen.rejected,
            "a rejected kind stops the walk, so the cheaper letter cannot jump ahead"
        )
    }

    @Test
    fun moderateShrinksTheBudgetAndSevereOrCriticalAdmitNothing() {
        for (model in listOf(NarrationModel.QWEN2_5_0_5B, NarrationModel.GEMMA4_E2B)) {
            assertTrue(
                GenerationBudget.tokensPerTurn(model, ThermalLevel.MODERATE) < GenerationBudget.tokensPerTurn(model, ThermalLevel.NONE), "$model"
            )
            for (hot in listOf(ThermalLevel.SEVERE, ThermalLevel.CRITICAL)) {
                val admission = GenerationBudget.admit(model, hot, requests)
                assertTrue(admission.admitted.isEmpty(), "$model $hot")
                assertEquals(5, admission.rejected.size)
            }
        }
        val moderate = GenerationBudget.admit(NarrationModel.GEMMA4_E2B, ThermalLevel.MODERATE, requests.map { if (it.kind == NarrativeKind.BRIEFING) it.copy(maxTokens = 300) else it })
        assertEquals(listOf(NarrativeKind.BRIEFING, NarrativeKind.ADVISOR), moderate.admitted)
    }

    @Test
    fun narrationOffAdmitsNothingAtAnyTemperature() {
        for (level in ThermalLevel.entries) {
            assertEquals(0, GenerationBudget.tokensPerTurn(NarrationModel.NONE, level))
            assertTrue(GenerationBudget.admit(NarrationModel.NONE, level, requests).admitted.isEmpty())
        }
    }
}
