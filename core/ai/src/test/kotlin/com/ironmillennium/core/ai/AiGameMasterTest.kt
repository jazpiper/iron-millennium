package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.GrammarType
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.LlmEvent
import com.ironmillennium.core.ai.engine.LlmRequest
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingParams
import com.ironmillennium.core.ai.engine.SamplingProfiles
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.narrative.NarrativeGenerator
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.ThermalLevel
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.pregen.Briefing
import com.ironmillennium.core.ai.pregen.Candidate
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.ai.service.CommandContext
import com.ironmillennium.core.ai.testing.Fixtures
import com.ironmillennium.core.ai.testing.GatedFakeLlmEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AiGameMasterTest {

    private fun assertDeferred(result: CommandInterpretationResult) {
        assertTrue(result.deferred, "expected deferred result, got $result")
        assertEquals(0, result.immediateModifiers.stabilityDelta)
        assertEquals(0.0, result.immediateModifiers.moneyDelta)
        assertEquals(0, result.immediateModifiers.politicalPowerDelta)
    }

    @Test
    @DisplayName("AiGameMaster delegates persona weighting to PersonaOrchestrator (DEFCON 3 favours Hawk)")
    fun testAiGameMasterPersonaOrchestratorWiring() = runTest {
        val gm = AiGameMaster(GatedFakeLlmEngine(), backgroundScope)

        assertEquals(AiPersona.HARDLINE_MILITARISTIC, gm.adaptPersona(stability = 50, defcon = 1, isAtWar = true, tensionIndex = 90.0))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, gm.activePersona)

        assertEquals(
            AiPersona.SATIRICAL_CYNIC,
            gm.adaptPersona(stability = 50, defcon = 4, isAtWar = false, tensionIndex = 40.0, debtToGdpRatio = 1.35)
        )
        assertEquals(AiPersona.SOLEMN_CHRONICLER, gm.adaptPersona(stability = 20, defcon = 1, isAtWar = true, hasDisaster = true))

        assertEquals(
            AiPersona.HARDLINE_MILITARISTIC,
            gm.adaptPersona(PersonaMetrics(tensionIndex = 10.0, defcon = 3, isAtWar = false, stability = 85.0))
        )
        assertEquals(
            AiPersona.CAUTIOUS_DIPLOMATIC,
            gm.adaptPersona(PersonaMetrics(tensionIndex = 10.0, defcon = 5, isAtWar = false, stability = 85.0))
        )
        gm.shutdown()
    }

    @Test
    @DisplayName("Disaster outranks tech focus in the legacy adaptPersona overload; tech focus outranks weights")
    fun testDisasterOverridesTechFocus() = runTest {
        val gm = AiGameMaster(GatedFakeLlmEngine(), backgroundScope)
        assertEquals(
            AiPersona.SOLEMN_CHRONICLER,
            gm.adaptPersona(stability = 60, defcon = 4, isAtWar = false, hasDisaster = true, techFocusActive = true)
        )
        assertEquals(AiPersona.TECHNOCRATIC, gm.adaptPersona(stability = 60, defcon = 1, isAtWar = true, techFocusActive = true))
        gm.shutdown()
    }

    @Test
    @DisplayName("speculate() + briefing() serve a pre-generated report; a miss is a non-blocking fallback")
    fun testSpeculateAndBriefing() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val candidate = Candidate("choice_alpha", PromptParts("S", "alpha"))

        val result = gm.speculate(8, listOf(candidate))
        assertEquals(listOf("choice_alpha"), result.accepted)
        assertEquals(MissReason.QUEUED, (gm.briefing(8, candidate) as Briefing.Fallback).reason)

        runCurrent()
        fake.complete(fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertTrue(gm.briefing(8, candidate) is Briefing.Generated)

        gm.preGenQueue.invalidate()
        assertEquals(MissReason.STALE, (gm.briefing(8, candidate) as Briefing.Fallback).reason)
        gm.shutdown()
    }

    @Test
    @DisplayName("An advisor line (shown this turn) starts before next turn's briefing speculation queued ahead of it")
    fun testAdvisorDebateOutranksQueuedBriefingSpeculation() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val sampling = SamplingParams(maxTokens = 70)
        gm.narrative.request(NarrativeGenerator.Key(4, NarrativeKind.CHRONICLE, "c"), PromptParts("S", "chronicle"), sampling)
        runCurrent()
        val blocker = fake.lastRequest()
        gm.speculate(5, listOf(Candidate("a", PromptParts("S", "briefing"))))
        runCurrent()
        gm.narrative.request(NarrativeGenerator.Key(4, NarrativeKind.ADVISOR, "t4.m1"), PromptParts("S", "advisor"), sampling)
        runCurrent()
        assertEquals(listOf(blocker.id), fake.requests.map { it.id }, "the lane is busy: both wait")

        fake.complete(blocker.id, "글")
        runCurrent()
        assertEquals("advisor", fake.lastRequest().prompt.dynamicSuffix)
        fake.complete(fake.lastRequest().id, "글")
        runCurrent()
        assertEquals("briefing", fake.lastRequest().prompt.dynamicSuffix)
        gm.shutdown()
    }

    @Test
    @DisplayName("thermalDegraded shrinks the turn-report output budget to 300 tokens")
    fun testThermalDegradation() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        gm.thermalDegraded = true
        gm.speculate(2, listOf(Candidate("a", PromptParts("S", "a"))))
        runCurrent()
        assertEquals(SamplingProfiles.TURN_REPORT_DEGRADED_MAX_TOKENS, fake.lastRequest().sampling.maxTokens)
        gm.shutdown()
    }

    @Test
    @DisplayName("thermalLevel drives the output cap and the budget; thermalDegraded is its MODERATE alias")
    fun testThermalLevelAndBudget() = runTest {
        val gm = AiGameMaster(GatedFakeLlmEngine(), backgroundScope)
        assertEquals(listOf(NarrativeKind.BRIEFING), gm.admit(listOf(gm.briefingRequest)).admitted)

        gm.thermalLevel = ThermalLevel.MODERATE
        assertTrue(gm.thermalDegraded)
        assertEquals(SamplingProfiles.TURN_REPORT_DEGRADED_MAX_TOKENS, gm.briefingRequest.maxTokens)
        gm.thermalLevel = ThermalLevel.SEVERE
        assertEquals(listOf(NarrativeKind.BRIEFING), gm.admit(listOf(gm.briefingRequest)).rejected)

        gm.thermalDegraded = false
        assertEquals(ThermalLevel.NONE, gm.thermalLevel)
        assertEquals(SamplingProfiles.TURN_REPORT_MAX_TOKENS, gm.briefingRequest.maxTokens)
        gm.narrationModel = NarrationModel.NONE
        assertTrue(gm.admit(listOf(gm.briefingRequest)).admitted.isEmpty())
        gm.shutdown()
    }

    @Test
    @DisplayName("With narration off an undecided command is deferred without calling the engine")
    fun testNarrationOffNeverCallsTheEngine() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        gm.narrationModel = NarrationModel.NONE
        assertDeferred(gm.interpretCommand("국가 핵심 기간망 통신 인프라 및 전산 보안 투자"))
        runCurrent()
        assertTrue(fake.requests.isEmpty())
        gm.shutdown()
    }

    @Test
    @DisplayName("A generated briefing stating a state number falls back with STATE_NUMBER")
    fun testBriefingStateNumberFallsBack() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val candidate = Candidate("a", PromptParts("S", "a"))
        gm.speculate(4, listOf(candidate))
        runCurrent()
        fake.complete(fake.lastRequest().id, Fixtures.VALID_REPORT_JSON.replace("외교적 돌파구가 마련되었습니다.", "지지율 62 기록"))
        runCurrent()
        assertEquals(MissReason.STATE_NUMBER, (gm.briefing(4, candidate) as Briefing.Fallback).reason)
        gm.shutdown()
    }

    @Test
    @DisplayName("awaitIdle returns once the speculative briefing is cached")
    fun testAwaitIdle() {
        val gm = AiGameMaster(MockLlmEngine(tokenDelayMs = 2))
        try {
            val candidate = Candidate("a", PromptParts("S", "a"))
            gm.speculate(3, listOf(candidate))
            assertTrue(gm.awaitIdle(5_000))
            assertTrue(gm.briefing(3, candidate) is Briefing.Generated)
        } finally {
            gm.close()
        }
    }

    @Test
    @DisplayName("interpretCommand passes deterministic Final verdicts through without touching the engine")
    fun testInterpretCommandFinalPassThrough() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val result = gm.interpretCommand("타임머신을 개발하여 1950년으로 전송하라")
        assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, result.disposition)
        assertTrue(fake.requests.isEmpty())
        gm.shutdown()
    }

    @Test
    @DisplayName("interpretCommand sends undecided commands to the FOREGROUND lane and clamps parsed modifiers")
    fun testInterpretCommandModelPath() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val pending = async { gm.interpretCommand("서해 NLL 초계 강화", CommandContext(techTier = 2)) }
        runCurrent()

        val request = fake.lastRequest()
        assertEquals(GrammarType.COMMAND_INTERPRETER, request.grammar)
        assertEquals(SamplingProfiles.COMMAND_MAX_TOKENS, request.sampling.maxTokens)
        assertTrue(request.prompt.dynamicSuffix.contains("서해 NLL 초계 강화"))
        fake.complete(
            request.id,
            """{"disposition":"APPROVED_DIRECT","minister_title":"국방부","official_report":"초계 강화",
               "immediate_modifiers":{"stability_delta":99,"money_delta":-9.0e12,"political_power_delta":-500}}"""
        )
        runCurrent()

        val result = pending.await()
        assertEquals(CommandDisposition.APPROVED_DIRECT, result.disposition)
        assertFalse(result.deferred)
        assertEquals(30, result.immediateModifiers.stabilityDelta)
        assertEquals(-1.5e10, result.immediateModifiers.moneyDelta)
        assertEquals(-80, result.immediateModifiers.politicalPowerDelta)
        gm.shutdown()
    }

    @Test
    @DisplayName("interpretCommand cancels and defers when no first token arrives within 3 s")
    fun testInterpretCommandTtftDeadline() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val pending = async { gm.interpretCommand("서해 NLL 초계 강화") }
        runCurrent()
        val requestId = fake.lastRequest().id

        advanceTimeBy(AiGameMaster.COMMAND_TTFT_DEADLINE_MS - 1)
        runCurrent()
        assertFalse(pending.isCompleted)

        advanceTimeBy(2)
        runCurrent()
        assertDeferred(pending.await())
        assertTrue("cancel:$requestId" in fake.events)
        gm.shutdown()
    }

    @Test
    @DisplayName("interpretCommand defers when tokens arrive but no result within the 12 s soft cap")
    fun testInterpretCommandSoftCap() = runTest {
        val stalling = object : LlmEngine by GatedFakeLlmEngine() {
            override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
                emit(LlmEvent.Token("{\"disposition\":"))
                awaitCancellation()
            }
        }
        val gm = AiGameMaster(stalling, backgroundScope)
        val pending = async { gm.interpretCommand("서해 NLL 초계 강화") }
        advanceTimeBy(AiGameMaster.COMMAND_SOFT_CAP_MS - 1)
        runCurrent()
        assertFalse(pending.isCompleted, "first token arrived, so the TTFT deadline does not apply")

        advanceTimeBy(2)
        runCurrent()
        assertDeferred(pending.await())
        gm.shutdown()
    }

    @Test
    @DisplayName("MAX_TOKENS output is used only if it parses strictly; truncated JSON is deferred, not regex-rescued")
    fun testInterpretCommandMaxTokens() = runTest {
        val truncated = """{"disposition":"APPROVED_DIRECT","minister_title":"m","official_report":"r","immediate_modifiers":{"money_delta":-45"""
        val complete = """{"disposition":"APPROVED_DIRECT","minister_title":"m","official_report":"r","immediate_modifiers":{"political_power_delta":-10}}"""
        for ((raw, expectDeferred) in listOf(truncated to true, complete to false)) {
            val fake = GatedFakeLlmEngine()
            val gm = AiGameMaster(fake, backgroundScope)
            val pending = async { gm.interpretCommand("서해 NLL 초계 강화") }
            runCurrent()
            fake.complete(fake.lastRequest().id, raw, FinishReason.MAX_TOKENS)
            runCurrent()
            val result = pending.await()
            assertEquals(expectDeferred, result.deferred, raw)
            if (!expectDeferred) assertEquals(-10, result.immediateModifiers.politicalPowerDelta)
            gm.shutdown()
        }
    }

    @Test
    @DisplayName("Model project conversion is capped at the command context's tech tier + 1")
    fun testInterpretCommandProjectTierFromContext() = runTest {
        val fake = GatedFakeLlmEngine()
        val gm = AiGameMaster(fake, backgroundScope)
        val pending = async { gm.interpretCommand("서해 NLL 초계 강화", CommandContext(techTier = 2)) }
        runCurrent()
        fake.complete(
            fake.lastRequest().id,
            """{"disposition":"ADAPTED_PROJECT","minister_title":"m","official_report":"r",
               "project_conversion":{"project_name":"P","duration_months":24,"monthly_cost":1000,"required_tech_tier":9}}"""
        )
        runCurrent()
        assertEquals(3, pending.await().projectConversion?.requiredTechTier)
        gm.shutdown()
    }

    @Test
    @DisplayName("Unusable model output (missing or unknown disposition) becomes a deferred zero-modifier result")
    fun testInterpretCommandUnusableOutput() = runTest {
        for (raw in listOf("""{"minister_title":"x","official_report":"y"}""", """{"disposition":"YOLO"}""", "garbage")) {
            val fake = GatedFakeLlmEngine()
            val gm = AiGameMaster(fake, backgroundScope)
            val pending = async { gm.interpretCommand("서해 NLL 초계 강화") }
            runCurrent()
            fake.complete(fake.lastRequest().id, raw)
            runCurrent()
            assertDeferred(pending.await())
            gm.shutdown()
        }
    }

    @Test
    @DisplayName("Deprecated no-arg constructor still wires the dev MockLlmEngine and close() is idempotent")
    @Suppress("DEPRECATION")
    fun testLegacyConstructorAndIdempotentClose() {
        val gm = AiGameMaster()
        assertEquals(AiPersona.SATIRICAL_CYNIC, gm.activePersona)
        gm.close()
        gm.close()
    }

    @Test
    @DisplayName("AiGameMaster(engine) runs the dev engine end-to-end on its own inference thread")
    fun testOwnedDispatcherEndToEnd() {
        val engine = MockLlmEngine(defaultResponse = Fixtures.VALID_REPORT_JSON)
        val gm = AiGameMaster(engine)
        val candidate = Candidate("a", PromptParts("S", "a"))
        gm.speculate(1, listOf(candidate))
        val deadline = System.nanoTime() + 10_000_000_000L
        while (gm.briefing(1, candidate) !is Briefing.Generated && System.nanoTime() < deadline) Thread.sleep(5)
        assertTrue(gm.briefing(1, candidate) is Briefing.Generated)
        gm.close()
        assertFalse(engine.isLoaded(), "shutdown closes the engine")
    }
}
