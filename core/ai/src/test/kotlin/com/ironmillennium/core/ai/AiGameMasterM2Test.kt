package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.pregen.CandidateDecision
import com.ironmillennium.core.ai.pregen.MockLlmEngine
import com.ironmillennium.core.ai.prompt.NpcActionRecord
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.prompt.WorldDigest
import com.ironmillennium.core.ai.service.AiGameMaster
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class AiGameMasterM2Test {

    @Test
    @DisplayName("AiGameMaster delegates continuous dynamic persona weighting to PersonaOrchestrator")
    fun testAiGameMasterPersonaOrchestratorWiring() {
        val gm = AiGameMaster()

        // Wartime tension
        val warPersona = gm.adaptPersona(
            stability = 50,
            defcon = 1,
            isAtWar = true,
            tensionIndex = 90.0
        )
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, warPersona)
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, gm.activePersona)

        // Peacetime high debt stress
        val debtPersona = gm.adaptPersona(
            stability = 50,
            defcon = 4,
            isAtWar = false,
            tensionIndex = 40.0,
            debtToGdpRatio = 1.35
        )
        assertEquals(AiPersona.SATIRICAL_CYNIC, debtPersona)

        // Disaster override
        val disasterPersona = gm.adaptPersona(
            stability = 20,
            defcon = 1,
            isAtWar = true,
            hasDisaster = true
        )
        assertEquals(AiPersona.SOLEMN_CHRONICLER, disasterPersona)

        // Formal PersonaMetrics overload
        val metrics = PersonaMetrics(tensionIndex = 10.0, defcon = 3, isAtWar = false, stability = 85.0)
        val dovePersona = gm.adaptPersona(metrics)
        assertEquals(AiPersona.CAUTIOUS_DIPLOMATIC, dovePersona)

        gm.close()
    }

    @Test
    @DisplayName("AiGameMaster injects WorldDigest into system prompt construction")
    fun testAiGameMasterWorldDigestPromptCreation() {
        val gm = AiGameMaster()

        val digest = WorldDigest(
            turn = 3,
            records = listOf(
                NpcActionRecord("USA", "DECLARE_SANCTIONS", "PRK"),
                NpcActionRecord("JPN", "SUMMIT_OFFER", "KOR")
            )
        )
        val snapshot = PromptStateSnapshot()

        val prompt = gm.createTurnPrompt(snapshot, digest)
        assertTrue(prompt.contains("[WORLD] USA:DECLARE_SANCTIONS>PRK | JPN:SUMMIT_OFFER>KOR"))
        assertTrue(SystemPromptBuilder.estimateTokenCount(prompt) < 400)

        gm.close()
    }

    @Test
    @DisplayName("AiGameMaster coordinates SpeculativePreGenQueue end-to-end lifecycle")
    fun testAiGameMasterPreGenQueueCoordination() = runBlocking {
        val mockEngine = MockLlmEngine(
            defaultResponse = """{"world_news":"Pre-generated via GM.","previous_turn_evaluation":"Ready.","active_crises":[],"suggested_actions":[]}"""
        )
        val gm = AiGameMaster(engine = mockEngine)

        val candidate = CandidateDecision("choice_alpha", prompt = "Pre-gen GM Prompt")
        gm.enqueueSpeculation(8, listOf(candidate))

        var attempts = 0
        while (gm.preGenQueue.cachedCount() == 0 && attempts < 25) {
            delay(20)
            attempts++
        }
        assertEquals(1, gm.preGenQueue.cachedCount())

        // 0ms Retrieval
        val report = gm.acquireOrGenerateBriefing(8, candidate)
        assertEquals("Pre-generated via GM.", report.worldNews)

        // Invalidation
        gm.invalidateTurn(8)
        assertEquals(0, gm.preGenQueue.cachedCount())

        gm.close()
    }
}
