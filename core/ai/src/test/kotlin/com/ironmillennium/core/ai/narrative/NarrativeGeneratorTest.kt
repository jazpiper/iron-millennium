package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.GrammarType
import com.ironmillennium.core.ai.engine.InferenceScheduler
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingParams
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.testing.GatedFakeLlmEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NarrativeGeneratorTest {

    private val prompt = PromptParts("STABLE", "dynamic")
    private val sampling = SamplingParams(maxTokens = 120)

    private fun reason(narration: Narration) = (narration as Narration.Fallback).reason

    @Test
    fun freeTextJobIsServedFromTheCacheAndMissesFallBackToTheTemplate() = runTest {
        val fake = GatedFakeLlmEngine()
        val generator = NarrativeGenerator(InferenceScheduler(fake, backgroundScope))
        val key = NarrativeGenerator.Key(7, NarrativeKind.PRESS)
        val seed = narrativeSeed(42L, 7, NarrativeKind.PRESS)

        assertEquals(MissReason.NOT_REQUESTED, reason(generator.acquire(key, "템플릿")))
        assertTrue(generator.request(key, prompt, sampling.copy(seed = seed)))
        assertFalse(generator.request(key, prompt, sampling), "one job per (turn, kind, key)")
        runCurrent()
        val fallback = generator.acquire(key, "템플릿")
        assertEquals(Narration.Fallback("템플릿", MissReason.IN_FLIGHT), fallback)
        assertFalse(generator.isIdle())

        val request = fake.lastRequest()
        assertEquals(GrammarType.NONE, request.grammar)
        assertEquals(seed, request.sampling.seed)
        fake.complete(request.id, "  사설: 정부가 흔들린다.  ")
        runCurrent()
        assertEquals(Narration.Generated("사설: 정부가 흔들린다."), generator.acquire(key, "템플릿"))
        assertTrue(generator.isIdle())
    }

    @Test
    fun higherPriorityKindsStartFirstOnTheSharedLane() = runTest {
        val fake = GatedFakeLlmEngine()
        val generator = NarrativeGenerator(InferenceScheduler(fake, backgroundScope))
        val chronicle = NarrativeGenerator.Key(3, NarrativeKind.CHRONICLE)
        val letter = NarrativeGenerator.Key(3, NarrativeKind.LETTER)
        val advisor = NarrativeGenerator.Key(3, NarrativeKind.ADVISOR)

        generator.request(chronicle, prompt, sampling)
        runCurrent()
        generator.request(letter, prompt, sampling)
        generator.request(advisor, prompt, sampling)
        runCurrent()
        repeat(3) {
            fake.complete(fake.lastRequest().id, "글")
            runCurrent()
        }
        val started = fake.requests.map { it.id }
        val (chronicleId, letterId, advisorId) = started.sorted() // submission order
        assertEquals(listOf(chronicleId, advisorId, letterId), started, "the advisor, submitted last, ran before the letter")
        assertTrue(listOf(chronicle, letter, advisor).all { generator.acquire(it, "") is Narration.Generated })
    }

    @Test
    fun truncatedOrFailedOutputIsNotCachedAndInvalidateDropsLateCompletions() = runTest {
        val fake = GatedFakeLlmEngine()
        val generator = NarrativeGenerator(InferenceScheduler(fake, backgroundScope))
        val cut = NarrativeGenerator.Key(2, NarrativeKind.LETTER, "USA")
        generator.request(cut, prompt, sampling)
        runCurrent()
        fake.complete(fake.lastRequest().id, "잘린 서한", FinishReason.MAX_TOKENS)
        runCurrent()
        assertEquals(MissReason.FAILED, reason(generator.acquire(cut, "")))

        val late = NarrativeGenerator.Key(2, NarrativeKind.LETTER, "CHN")
        generator.request(late, prompt, sampling)
        runCurrent()
        val lateId = fake.lastRequest().id
        generator.invalidate()
        fake.complete(lateId, "늦게 온 서한")
        runCurrent()
        assertEquals(MissReason.NOT_REQUESTED, reason(generator.acquire(late, "")))
        assertTrue(generator.isIdle())
    }

    @Test
    fun olderTurnsFreeCapacityWithoutInvalidateAndAFailedKeyCanBeRetried() = runTest {
        val fake = GatedFakeLlmEngine()
        val generator = NarrativeGenerator(InferenceScheduler(fake, backgroundScope))
        val kinds = NarrativeKind.entries.take(4)
        for (turn in 1..10) {
            for ((index, kind) in kinds.withIndex()) {
                val key = NarrativeGenerator.Key(turn, kind)
                assertTrue(generator.request(key, prompt, sampling), "turn $turn $kind must be accepted")
                runCurrent()
                // Leave every state behind: cached, failed, and the turn's last job still in flight.
                when (index) {
                    1 -> fake.complete(fake.lastRequest().id, "", FinishReason.MAX_TOKENS)
                    kinds.lastIndex -> Unit
                    else -> fake.complete(fake.lastRequest().id, "글")
                }
                runCurrent()
            }
        }
        assertEquals(9, fake.events.count { it.startsWith("cancel:") }, "each older turn's running job was cancelled on eviction")
        fake.complete(fake.lastRequest().id, "글")
        runCurrent()

        val failed = NarrativeGenerator.Key(10, kinds[1])
        assertEquals(MissReason.FAILED, reason(generator.acquire(failed, "")))
        assertTrue(generator.request(failed, prompt, sampling), "a FAILED key can be requested again")
        assertFalse(generator.request(failed, prompt, sampling), "but not while the retry is in flight")
        runCurrent()
        fake.complete(fake.lastRequest().id, "재시도 성공")
        runCurrent()
        assertEquals(Narration.Generated("재시도 성공"), generator.acquire(failed, ""))
        assertEquals(MissReason.NOT_REQUESTED, reason(generator.acquire(NarrativeGenerator.Key(9, kinds[0]), "")), "turn 9 was evicted")
    }

    @Test
    fun overCeilingPromptsAndAClosedGeneratorNeverReachTheEngine() = runTest {
        val fake = GatedFakeLlmEngine()
        val generator = NarrativeGenerator(InferenceScheduler(fake, backgroundScope))
        val huge = NarrativeGenerator.Key(1, NarrativeKind.CHRONICLE)
        assertFalse(generator.request(huge, PromptParts("S", "가".repeat(500)), sampling))
        assertEquals(MissReason.OVER_BUDGET, reason(generator.acquire(huge, "")))

        generator.close()
        val after = NarrativeGenerator.Key(1, NarrativeKind.PRESS)
        assertFalse(generator.request(after, prompt, sampling))
        assertEquals(MissReason.CLOSED, reason(generator.acquire(after, "")))
        runCurrent()
        assertTrue(fake.requests.isEmpty())
    }
}
