package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.GrammarType
import com.ironmillennium.core.ai.engine.InferenceScheduler
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingProfiles
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import com.ironmillennium.core.ai.pregen.Briefing
import com.ironmillennium.core.ai.pregen.Candidate
import com.ironmillennium.core.ai.pregen.LruMemoryCache
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.pregen.PreGenKey
import com.ironmillennium.core.ai.pregen.SpeculativePreGenQueue
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.testing.Fixtures
import com.ironmillennium.core.ai.testing.GatedFakeLlmEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class SpeculativePreGenQueueTest {

    private fun candidate(id: String, priority: Int = 0) = Candidate(id, PromptParts("STABLE", "dynamic-$id"), priority)

    private class Rig(val fake: GatedFakeLlmEngine, val queue: SpeculativePreGenQueue)

    private fun TestScope.rig(scope: CoroutineScope = backgroundScope): Rig {
        val fake = GatedFakeLlmEngine()
        val scheduler = InferenceScheduler(fake, scope)
        return Rig(fake, SpeculativePreGenQueue(scheduler, profile = SamplingProfiles.turnReport()))
    }

    private fun Briefing.reason(): MissReason? = (this as? Briefing.Fallback)?.reason

    @Test
    @DisplayName("LruMemoryCache correctly evicts eldest entry beyond capacity and preserves LRU order")
    fun testLruMemoryCacheEviction() {
        val cache = LruMemoryCache<String, String>(capacity = 3)
        cache.put("k1", "v1")
        cache.put("k2", "v2")
        cache.put("k3", "v3")
        assertEquals(3, cache.size())
        assertEquals("v1", cache.get("k1")) // k1 is accessed, so k2 becomes eldest
        cache.put("k4", "v4") // should evict k2
        assertEquals(3, cache.size())
        assertNull(cache.get("k2"), "k2 should have been evicted")
        assertEquals("v1", cache.get("k1"))
        assertEquals("v3", cache.get("k3"))
        assertEquals("v4", cache.get("k4"))
        cache.remove("k3")
        assertEquals(2, cache.size())
        cache.clear()
        assertEquals(0, cache.size())
    }

    @Test
    @DisplayName("LruMemoryCache is thread-safe under concurrent access")
    fun testLruMemoryCacheThreadSafety() {
        val cache = LruMemoryCache<Int, String>(capacity = 50)
        val threads = 8
        val latch = CountDownLatch(threads)
        val errors = ConcurrentLinkedQueue<Throwable>()
        repeat(threads) { t ->
            Thread {
                try {
                    for (i in 0 until 500) {
                        val key = (t * 500 + i) % 100
                        cache.put(key, "val-$key")
                        cache.get(key)
                        if (i % 10 == 0) cache.snapshot()
                    }
                } catch (e: Throwable) {
                    errors.add(e)
                } finally {
                    latch.countDown()
                }
            }.start()
        }
        assertTrue(latch.await(30, TimeUnit.SECONDS))
        assertTrue(errors.isEmpty(), "No exceptions should occur during concurrent cache access: $errors")
        assertTrue(cache.size() <= 50)
    }

    @Test
    @DisplayName("Completed STOP + strict JSON is served from cache as Generated(strict)")
    fun testCacheHit() = runTest {
        val r = rig()
        val a = candidate("Opt_A ")
        r.queue.beginSpeculation(5, listOf(a))
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()

        val briefing = r.queue.acquire(5, a.copy(choiceId = "opt_a")) // choiceId is trimmed + lowercased
        assertTrue(briefing is Briefing.Generated, "expected cache hit, got $briefing")
        assertTrue((briefing as Briefing.Generated).strict)
        assertEquals("남북정상회담이 평양에서 개최되었습니다.", briefing.report.worldNews)
        assertEquals(GrammarType.TURN_REPORT_V2, r.fake.lastRequest().grammar)
        assertEquals(SamplingProfiles.TURN_REPORT_MAX_TOKENS, r.fake.lastRequest().sampling.maxTokens)
    }

    @Test
    @DisplayName("acquire() never calls the engine and reports NOT_REQUESTED / QUEUED / IN_FLIGHT misses")
    fun testMissReasons() = runTest {
        val r = rig()
        val a = candidate("a")
        val b = candidate("b")
        assertEquals(MissReason.NOT_REQUESTED, r.queue.acquire(1, a).reason())

        r.queue.beginSpeculation(1, listOf(a, b))
        runCurrent()
        assertEquals(MissReason.IN_FLIGHT, r.queue.acquire(1, a).reason())
        assertEquals(MissReason.QUEUED, r.queue.acquire(1, b).reason())
        assertEquals(MissReason.STALE, r.queue.acquire(1, a.copy(prompt = PromptParts("STABLE", "changed"))).reason())
        assertEquals(1, r.fake.requests.size, "acquire must never start inference")

        val fallback = r.queue.acquire(1, b).report
        assertTrue(fallback.worldNews.contains("2000년 1월"), "default fallback is turn-specific")
        assertEquals(fallback, r.queue.acquire(1, b).report, "fallback is deterministic")
    }

    @Test
    @DisplayName("invalidate() while in flight cancels the job; the candidate reads STALE and nothing is written back")
    fun testInvalidateWhileInFlight() = runTest {
        val r = rig()
        val a = candidate("a")
        r.queue.beginSpeculation(3, listOf(a))
        runCurrent()
        val requestId = r.fake.lastRequest().id

        r.queue.invalidate()
        runCurrent()
        assertTrue("cancel:$requestId" in r.fake.events)
        assertEquals(MissReason.STALE, r.queue.acquire(3, a).reason())
    }

    @Test
    @DisplayName("A STOP completion that lands after invalidate() is dropped by the generation guard")
    fun testLateCompletionAfterInvalidateIsDropped() = runTest {
        val r = rig()
        val a = candidate("a")
        val first = r.queue.beginSpeculation(3, listOf(a))
        runCurrent()
        r.fake.afterDone = { r.queue.invalidate() } // Done(STOP) is already emitted when the generation moves on
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()

        assertEquals(MissReason.STALE, r.queue.acquire(3, a).reason())
        r.fake.afterDone = null
        val second = r.queue.beginSpeculation(3, listOf(a))
        assertNotEquals(first.generation, second.generation)
        runCurrent()
        assertEquals(MissReason.IN_FLIGHT, r.queue.acquire(3, a).reason(), "old result must not resurface")
    }

    @Test
    @DisplayName("MAX_TOKENS, ERROR and CANCELLED completions are never cached")
    fun testNonStopNotCached() = runTest {
        val r = rig()
        val a = candidate("a")
        val b = candidate("b")
        val c = candidate("c")
        r.queue.beginSpeculation(2, listOf(a, b, c))
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON, FinishReason.MAX_TOKENS)
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON, FinishReason.ERROR)
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON, FinishReason.CANCELLED)
        runCurrent()

        for (cand in listOf(a, b, c)) assertEquals(MissReason.FAILED, r.queue.acquire(2, cand).reason())
        assertEquals(3, r.fake.requests.size, "non-STOP outcomes are not retried")
    }

    @Test
    @DisplayName("Fallback parse is not cached and is retried exactly once per key per generation")
    fun testFallbackRetriedOnce() = runTest {
        val r = rig()
        val a = candidate("a")
        r.queue.beginSpeculation(4, listOf(a))
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.GIBBERISH)
        runCurrent()
        assertEquals(2, r.fake.requests.size, "first Fallback triggers one retry")
        assertEquals(MissReason.IN_FLIGHT, r.queue.acquire(4, a).reason())

        r.fake.complete(r.fake.lastRequest().id, Fixtures.GIBBERISH)
        runCurrent()
        assertEquals(2, r.fake.requests.size, "no second retry")
        assertEquals(MissReason.FAILED, r.queue.acquire(4, a).reason())
    }

    @Test
    @DisplayName("Recovered output is cached only when a validated crisis was rescued")
    fun testRecoveredCachingRule() = runTest {
        val r = rig()
        val withCrisis = candidate("with")
        val without = candidate("without")
        r.queue.beginSpeculation(6, listOf(withCrisis, without))
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.RECOVERABLE_WITH_CRISIS)
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.RECOVERABLE_WITHOUT_CRISIS)
        runCurrent()

        val hit = r.queue.acquire(6, withCrisis)
        assertTrue(hit is Briefing.Generated && !hit.strict, "recovered with crisis → Generated(strict=false), got $hit")
        assertEquals("crisis_oil", hit.report.activeCrises.single().id)
        assertEquals(MissReason.FAILED, r.queue.acquire(6, without).reason())
    }

    @Test
    @DisplayName("prioritize() moves a queued candidate ahead of earlier ones")
    fun testPrioritizeReorders() = runTest {
        val r = rig()
        val a = candidate("a")
        val b = candidate("b")
        val c = candidate("c")
        r.queue.beginSpeculation(7, listOf(a, b, c))
        runCurrent()
        assertEquals("dynamic-a", r.fake.lastRequest().prompt.dynamicSuffix)

        r.queue.prioritize(" C ")
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertEquals("dynamic-c", r.fake.lastRequest().prompt.dynamicSuffix)
    }

    @Test
    @DisplayName("Candidate priority orders the queue; beginSpeculation reports duplicates and overflow as dropped")
    fun testEnqueueResult() = runTest {
        val fake = GatedFakeLlmEngine()
        val queue = SpeculativePreGenQueue(InferenceScheduler(fake, backgroundScope), profile = SamplingProfiles.turnReport(), cacheCapacity = 2)
        val result = queue.beginSpeculation(1, listOf(candidate("low"), candidate("LOW"), candidate("high", priority = 5), candidate("extra")))
        assertEquals(listOf("low", "high"), result.accepted)
        assertEquals(listOf("LOW", "extra"), result.dropped)
        runCurrent()
        assertEquals("dynamic-high", fake.lastRequest().prompt.dynamicSuffix)
    }

    @Test
    @DisplayName("pause() cancels and re-queues the running job (PAUSED); resume() restarts it")
    fun testPauseResume() = runTest {
        val r = rig()
        val a = candidate("a")
        r.queue.beginSpeculation(8, listOf(a))
        runCurrent()
        r.queue.pause()
        runCurrent()
        assertEquals(MissReason.PAUSED, r.queue.acquire(8, a).reason())
        assertEquals(1, r.fake.requests.size)

        r.queue.resume()
        runCurrent()
        assertEquals(2, r.fake.requests.size)
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertTrue(r.queue.acquire(8, a) is Briefing.Generated)
    }

    @Test
    @DisplayName("pause() immediately followed by resume() still re-queues the cancelled job instead of marking it FAILED")
    fun testQuickPauseResumeKeepsJob() = runTest {
        val r = rig()
        val a = candidate("a")
        r.queue.beginSpeculation(8, listOf(a))
        runCurrent()
        r.queue.pause()
        r.queue.resume() // before the worker observes the cancellation
        runCurrent()
        assertEquals(2, r.fake.requests.size, "job restarted, not lost")
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertTrue(r.queue.acquire(8, a) is Briefing.Generated)
    }

    @Test
    @DisplayName("A Throwable while finishing one job marks it FAILED and the worker keeps serving the rest")
    fun testWorkerSurvivesThrowable() = runTest {
        val fake = GatedFakeLlmEngine()
        var calls = 0
        val queue = SpeculativePreGenQueue(
            InferenceScheduler(fake, backgroundScope),
            fallbackProvider = { turn, _ ->
                if (calls++ == 0) throw StackOverflowError("regex rescue")
                JsonGuardFallbackParser.createTurnFallbackReport(turn)
            },
            profile = SamplingProfiles.turnReport()
        )
        val a = candidate("a")
        val b = candidate("b")
        queue.beginSpeculation(3, listOf(a, b))
        runCurrent()
        fake.complete(fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertEquals(MissReason.FAILED, queue.acquire(3, a).reason())

        assertEquals("dynamic-b", fake.lastRequest().prompt.dynamicSuffix, "worker moved on to the next job")
        fake.complete(fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertTrue(queue.acquire(3, b) is Briefing.Generated)
    }

    @Test
    @DisplayName("A prompt over the 400-token input ceiling is never sent and acquires as Fallback(OVER_BUDGET)")
    fun testOverBudgetPromptNotSent() = runTest {
        val r = rig()
        val huge = Candidate("huge", PromptParts("STABLE", "가".repeat(SystemPromptBuilder.INPUT_TOKEN_CEILING)))
        val a = candidate("a")
        val result = r.queue.beginSpeculation(4, listOf(huge, a))
        assertEquals(listOf("huge"), result.dropped)
        assertEquals(listOf("a"), result.accepted)
        runCurrent()
        assertEquals(listOf("dynamic-a"), r.fake.requests.map { it.prompt.dynamicSuffix })
        assertEquals(MissReason.OVER_BUDGET, r.queue.acquire(4, huge).reason())
    }

    @Test
    @DisplayName("streamInFlight() exposes the live token flow of the running candidate only")
    fun testStreamInFlight() = runTest {
        val r = rig()
        val a = candidate("a")
        val b = candidate("b")
        r.queue.beginSpeculation(9, listOf(a, b))
        runCurrent()
        assertNull(r.queue.streamInFlight(9, b))
        val flow = r.queue.streamInFlight(9, a)
        assertNotNull(flow)
        val text = async { flow!!.toList().joinToString("") }
        runCurrent()
        r.fake.complete(r.fake.lastRequest().id, Fixtures.VALID_REPORT_JSON)
        runCurrent()
        assertEquals(Fixtures.VALID_REPORT_JSON, text.await())
    }

    @Test
    @DisplayName("After close() every acquire is Fallback(CLOSED) and enqueue drops everything")
    fun testClose() = runTest {
        val r = rig()
        val a = candidate("a")
        r.queue.close()
        r.queue.close() // idempotent
        assertEquals(MissReason.CLOSED, r.queue.acquire(1, a).reason())
        assertEquals(listOf("a"), r.queue.beginSpeculation(1, listOf(a)).dropped)
    }

    @Test
    @DisplayName("PreGenKey hashes stable prefix, dynamic suffix and grammar; choice ids are normalized")
    fun testPreGenKey() {
        val k1 = PreGenKey.of(1, 1, Candidate(" A ", PromptParts("x", "y")))
        val k2 = PreGenKey.of(1, 1, Candidate("a", PromptParts("x", "y")))
        val k3 = PreGenKey.of(1, 1, Candidate("a", PromptParts("xy", "")))
        assertEquals(k1, k2)
        assertNotEquals(k1.promptHash, k3.promptHash, "part boundary must affect the hash")
        assertEquals(0xcbf29ce484222325uL.toLong(), PreGenKey.fnv1a64(""), "FNV-1a 64 offset basis for empty input")
        assertEquals(0xaf63dc4c8601ec8cuL.toLong(), PreGenKey.fnv1a64("a"), "FNV-1a 64 reference vector")
    }
}
