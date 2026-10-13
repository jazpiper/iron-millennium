package com.ironmillennium.core.ai.engine

import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.pregen.Briefing
import com.ironmillennium.core.ai.pregen.Candidate
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.ai.service.CommandContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UnavailableLlmEngineTest {

    @Test
    @DisplayName("stream emits exactly one Done(ERROR) with no tokens; engine reports not loaded and no caches")
    fun streamIsSingleErrorDone() = runTest {
        val engine = UnavailableLlmEngine()
        val events = engine.stream(LlmRequest(1, PromptParts("S", "D"), GrammarType.TURN_REPORT_V2, SamplingParams(maxTokens = 10))).toList()
        assertEquals(1, events.size)
        val done = events.single() as LlmEvent.Done
        assertEquals(FinishReason.ERROR, done.finish)
        assertEquals("", done.text)
        assertFalse(engine.isLoaded())
        assertFalse(engine.capabilities.supportsGrammar)
        assertFalse(engine.capabilities.supportsPrefixCache)
        assertTrue(engine.load("model.gguf", LlmConfig()).isFailure)
    }

    @Test
    @DisplayName("Speculation through SpeculativePreGenQueue caches nothing: briefing is a FAILED fallback")
    fun speculationYieldsFallback() = runTest {
        val gm = AiGameMaster(UnavailableLlmEngine(), backgroundScope)
        val candidates = listOf(Candidate("a", PromptParts("S", "a")), Candidate("b", PromptParts("S", "b")))
        assertEquals(listOf("a", "b"), gm.speculate(3, candidates).accepted)
        runCurrent()

        for (candidate in candidates) {
            val briefing = gm.briefing(3, candidate)
            assertTrue(briefing is Briefing.Fallback, "expected fallback, got $briefing")
            assertEquals(MissReason.FAILED, (briefing as Briefing.Fallback).reason)
        }
        gm.shutdown()
    }

    @Test
    @DisplayName("Model-bound commands come back deferred with zero modifiers; deterministic verdicts still apply")
    fun commandsDeferWithoutModel() = runTest {
        val gm = AiGameMaster(UnavailableLlmEngine(), backgroundScope)

        val deferred = gm.interpretCommand("서해 NLL 초계 강화", CommandContext(techTier = 2))
        assertTrue(deferred.deferred)
        assertEquals(0, deferred.immediateModifiers.stabilityDelta)
        assertEquals(0.0, deferred.immediateModifiers.moneyDelta)
        assertEquals(0, deferred.immediateModifiers.politicalPowerDelta)

        val rejected = gm.interpretCommand("타임머신을 개발하여 1950년으로 전송하라")
        assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, rejected.disposition)
        gm.shutdown()
    }
}
