package com.ironmillennium.core.ai.engine

import com.ironmillennium.core.ai.engine.InferenceScheduler.Lane
import com.ironmillennium.core.ai.testing.GatedFakeLlmEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InferenceSchedulerTest {

    private val prompt = PromptParts("STABLE", "dynamic")
    private val sampling = SamplingProfiles.turnReport()

    @Test
    @DisplayName("FOREGROUND preempts a running SPECULATIVE request, which is re-queued and finishes afterwards")
    fun testForegroundPreemptsAndRequeuesSpeculative() = runTest {
        val fake = GatedFakeLlmEngine()
        val scheduler = InferenceScheduler(fake, backgroundScope)

        val spec = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        runCurrent()
        assertEquals(listOf(spec.id), fake.requests.map { it.id })

        val fg = scheduler.submit(prompt, GrammarType.COMMAND_INTERPRETER, SamplingProfiles.COMMAND, Lane.FOREGROUND)
        runCurrent()
        assertEquals(listOf(spec.id, fg.id), fake.requests.map { it.id })
        assertTrue("cancel:${spec.id}" in fake.events, "speculative attempt must be interrupted")

        fake.complete(fg.id, "{\"fg\":1}")
        runCurrent()
        assertEquals(FinishReason.STOP, fg.await().finish)
        assertEquals(listOf(spec.id, fg.id, spec.id), fake.requests.map { it.id }, "preempted request restarts")

        fake.complete(spec.id, "{\"spec\":1}")
        runCurrent()
        val done = spec.await()
        assertEquals(FinishReason.STOP, done.finish)
        assertEquals("{\"spec\":1}", done.text)
    }

    @Test
    @DisplayName("Queued SPECULATIVE requests start highest priority first, FIFO among equals; a running one is not preempted")
    fun testSpeculativePriorityOrder() = runTest {
        val fake = GatedFakeLlmEngine()
        val scheduler = InferenceScheduler(fake, backgroundScope)

        val running = scheduler.submit(prompt, GrammarType.NONE, sampling, Lane.SPECULATIVE, priority = 0)
        runCurrent()
        val low = scheduler.submit(prompt, GrammarType.NONE, sampling, Lane.SPECULATIVE, priority = 1)
        val highFirst = scheduler.submit(prompt, GrammarType.NONE, sampling, Lane.SPECULATIVE, priority = 5)
        val highSecond = scheduler.submit(prompt, GrammarType.NONE, sampling, Lane.SPECULATIVE, priority = 5)
        runCurrent()
        assertEquals(listOf(running.id), fake.requests.map { it.id }, "no intra-lane preemption")

        for (handle in listOf(running, highFirst, highSecond, low)) {
            fake.complete(handle.id, "ok")
            runCurrent()
        }
        assertEquals(listOf(running.id, highFirst.id, highSecond.id, low.id), fake.requests.map { it.id })
        assertTrue(scheduler.isIdle())
    }

    @Test
    @DisplayName("A preempted SPECULATIVE request re-queues at the head and beats queued requests of equal priority")
    fun testPreemptedRequeuesAtHead() = runTest {
        val fake = GatedFakeLlmEngine()
        val scheduler = InferenceScheduler(fake, backgroundScope)

        val first = scheduler.submit(prompt, GrammarType.NONE, sampling, Lane.SPECULATIVE, priority = 2)
        val second = scheduler.submit(prompt, GrammarType.NONE, sampling, Lane.SPECULATIVE, priority = 2)
        runCurrent()
        val fg = scheduler.submit(prompt, GrammarType.COMMAND_INTERPRETER, SamplingProfiles.COMMAND, Lane.FOREGROUND)
        runCurrent()
        fake.complete(fg.id, "{}")
        runCurrent()
        assertEquals(listOf(first.id, fg.id, first.id), fake.requests.map { it.id }, "preempted request restarts before its equal")

        fake.complete(first.id, "a")
        runCurrent()
        fake.complete(second.id, "b")
        runCurrent()
        assertEquals("a", first.await().text)
        assertEquals("b", second.await().text)
    }

    @Test
    @DisplayName("A handle cancelled before it starts completes as CANCELLED and never reaches the engine")
    fun testCancelBeforeStartNotLost() = runTest {
        val fake = GatedFakeLlmEngine()
        val scheduler = InferenceScheduler(fake, backgroundScope)

        val first = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        val second = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        val third = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        third.cancel() // before the worker even ran once
        runCurrent()
        second.cancel() // queued behind `first`
        runCurrent()

        assertEquals(FinishReason.CANCELLED, second.await().finish)
        assertEquals(FinishReason.CANCELLED, third.await().finish)

        fake.complete(first.id, "ok")
        runCurrent()
        assertEquals(FinishReason.STOP, first.await().finish)
        assertEquals(listOf(first.id), fake.requests.map { it.id }, "cancelled handles must never start")
    }

    @Test
    @DisplayName("Cancelling an in-flight handle stops the engine and reports CANCELLED with the partial text")
    fun testCancelInFlight() = runTest {
        val fake = GatedFakeLlmEngine()
        val scheduler = InferenceScheduler(fake, backgroundScope)

        val handle = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        runCurrent()
        handle.cancel()
        runCurrent()

        assertEquals(FinishReason.CANCELLED, handle.await().finish)
        assertTrue("cancel:${handle.id}" in fake.events)
        assertEquals(1, fake.requests.size, "cancelled request is not re-queued")
    }

    @Test
    @DisplayName("shutdown() joins the in-flight generation before closing the engine and fails pending work")
    fun testShutdownJoinsBeforeEngineClose() = runTest {
        val fake = GatedFakeLlmEngine()
        val scheduler = InferenceScheduler(fake, backgroundScope)

        val running = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        val queued = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        runCurrent()

        scheduler.shutdown()

        assertEquals(listOf("start:${running.id}", "cancel:${running.id}", "close"), fake.events.toList())
        assertEquals(FinishReason.CANCELLED, running.await().finish)
        assertEquals(FinishReason.CANCELLED, queued.await().finish)

        val late = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.FOREGROUND)
        assertEquals(FinishReason.CANCELLED, late.await().finish, "submit after shutdown must not hang")
        scheduler.shutdown() // idempotent
        assertEquals(1, fake.events.count { it == "close" })
    }

    @Test
    @DisplayName("If the injected scope is cancelled, running, queued and later requests complete as CANCELLED instead of hanging")
    fun testScopeCancellationFailsPendingWork() = runTest {
        val fake = GatedFakeLlmEngine()
        val scope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
        val scheduler = InferenceScheduler(fake, scope)

        val running = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        val queued = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.SPECULATIVE)
        runCurrent()
        scope.cancel()
        runCurrent()

        assertEquals(FinishReason.CANCELLED, running.await().finish)
        assertEquals(FinishReason.CANCELLED, queued.await().finish)
        val late = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.FOREGROUND)
        assertEquals(FinishReason.CANCELLED, late.await().finish)

        scheduler.shutdown()
        assertTrue("close" in fake.events, "shutdown still closes the engine after the scope died")
    }

    @Test
    @DisplayName("Engine exceptions and missing Done are reported as ERROR, not thrown")
    fun testEngineFailuresBecomeErrorDone() = runTest {
        val throwing = object : LlmEngine by GatedFakeLlmEngine() {
            override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
                emit(LlmEvent.Token("par"))
                throw IllegalStateException("native crash")
            }
        }
        val scheduler = InferenceScheduler(throwing, backgroundScope)
        val handle = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, sampling, Lane.FOREGROUND)
        runCurrent()
        val done = handle.await()
        assertEquals(FinishReason.ERROR, done.finish)
        assertEquals("par", done.text)
        assertEquals("native crash", done.error?.message)
    }

    @Test
    @DisplayName("MockLlmEngine streams tokens, respects maxTokens with MAX_TOKENS and token flow replays the text")
    fun testMockEngineStreamingAndMaxTokens() = runTest {
        val engine = MockLlmEngine(defaultResponse = "0123456789abcdef") // 4 tokens of 4 chars
        val scheduler = InferenceScheduler(engine, backgroundScope)

        val full = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, SamplingParams(maxTokens = 10), Lane.FOREGROUND)
        val tokens = async { full.tokens.toList().joinToString("") }
        runCurrent()
        assertEquals(FinishReason.STOP, full.await().finish)
        assertEquals("0123456789abcdef", tokens.await())

        val truncated = scheduler.submit(prompt, GrammarType.TURN_REPORT_V2, SamplingParams(maxTokens = 2), Lane.FOREGROUND)
        runCurrent()
        val done = truncated.await()
        assertEquals(FinishReason.MAX_TOKENS, done.finish)
        assertEquals("01234567", done.text)
        assertFalse(engine.cancelledCount.get() > 0)
    }
}
