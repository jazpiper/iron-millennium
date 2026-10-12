package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.pregen.*
import kotlinx.coroutines.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.measureTimeMillis

class SpeculativePreGenQueueTest {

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
        assertNull(cache.get("k3"))

        cache.clear()
        assertEquals(0, cache.size())
    }

    @Test
    @DisplayName("LruMemoryCache is thread-safe under concurrent access")
    fun testLruMemoryCacheThreadSafety() {
        val cache = LruMemoryCache<Int, String>(capacity = 50)
        val threads = 8
        val opsPerThread = 500
        val latch = CountDownLatch(threads)
        val errors = ConcurrentLinkedQueue<Throwable>()

        for (t in 0 until threads) {
            Thread {
                try {
                    for (i in 0 until opsPerThread) {
                        val key = (t * opsPerThread + i) % 100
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

        assertTrue(latch.await(5, TimeUnit.SECONDS), "Concurrent operations should finish within 5s")
        assertTrue(errors.isEmpty(), "No exceptions should occur during concurrent cache access: $errors")
        assertTrue(cache.size() <= 50, "Cache size should not exceed capacity")
    }

    @Test
    @DisplayName("SpeculativePreGenQueue achieves 0ms perceptible latency upon cache hit")
    fun test0msCacheHitRetrieval() = runBlocking {
        val mockEngine = MockLlmEngine(
            defaultResponse = """{"world_news":"Candidate branch A ready.","previous_turn_evaluation":"Clean execution.","active_crises":[],"suggested_actions":[]}"""
        )
        val queue = SpeculativePreGenQueue(engine = mockEngine, cacheCapacity = 8)

        val taskKey = SpeculativePreGenQueue.formatTurnKey(5, "opt_a")
        val task = PreGenTask(
            targetTurnKey = taskKey,
            prompt = "Generate Turn 5 Option A",
            fallbackReport = SpeculativePreGenQueue.createDefaultFallback(5)
        )

        // Enqueue task into buffered background worker
        assertTrue(queue.enqueueSpeculativeGeneration(task))

        // Give the background worker a brief moment to process
        var attempts = 0
        while (!queue.hasReport(taskKey) && attempts < 20) {
            delay(15)
            attempts++
        }
        assertTrue(queue.hasReport(taskKey), "Task should be pre-generated in cache")

        // Measure retrieval latency
        val fallback = SpeculativePreGenQueue.createDefaultFallback(5)
        val elapsed = measureTimeMillis {
            val report = queue.acquireReport(taskKey, fallback)
            assertEquals("Candidate branch A ready.", report.worldNews)
        }

        // Perceptible latency must be 0ms (under 10ms CPU scheduling overhead)
        assertTrue(elapsed < 10, "Cache hit retrieval must be near 0ms, took ${elapsed}ms")

        queue.close()
    }

    @Test
    @DisplayName("SpeculativePreGenQueue returns fallback immediately on cache miss")
    fun testCacheMissFallback() {
        val mockEngine = MockLlmEngine()
        val queue = SpeculativePreGenQueue(engine = mockEngine, cacheCapacity = 8)

        val missingKey = SpeculativePreGenQueue.formatTurnKey(10, "unpredicted_choice")
        val customFallback = TurnNarrativeReport(
            worldNews = "Fallback world news",
            previousTurnEvaluation = "Fallback eval"
        )

        val elapsed = measureTimeMillis {
            val report = queue.acquireReport(missingKey, customFallback)
            assertEquals("Fallback world news", report.worldNews)
        }

        assertTrue(elapsed < 10, "Cache miss fallback retrieval should be immediate, took ${elapsed}ms")
        queue.close()
    }

    @Test
    @DisplayName("Atomic preemption via cancelActiveGeneration interrupts inference and does NOT pollute cache")
    fun testAtomicPreemptionDoesNotPolluteCache() = runBlocking {
        val mockEngine = MockLlmEngine(
            delayMs = 500L // 500ms simulated generation time
        )
        val queue = SpeculativePreGenQueue(engine = mockEngine, cacheCapacity = 8)

        val keyA = SpeculativePreGenQueue.formatTurnKey(3, "choice_a")
        val taskA = PreGenTask(
            targetTurnKey = keyA,
            prompt = "Simulate Choice A",
            fallbackReport = TurnNarrativeReport(worldNews = "Fallback A", previousTurnEvaluation = "Fallback A")
        )

        queue.enqueueSpeculativeGeneration(taskA)
        delay(50) // Worker has begun executing

        // Preempt generation atomically
        queue.cancelActiveGeneration()
        delay(200)

        // Cache must NOT contain un-finished / default fallback report
        assertFalse(queue.hasReport(keyA), "Cancelled task must not pollute the cache")

        queue.close()
    }

    @Test
    @DisplayName("Turn invalidation removes all candidate briefings for targeted turn number")
    fun testTurnInvalidation() = runBlocking {
        val mockEngine = MockLlmEngine(
            defaultResponse = """{"world_news":"Report","previous_turn_evaluation":"Eval","active_crises":[],"suggested_actions":[]}"""
        )
        val queue = SpeculativePreGenQueue(engine = mockEngine, cacheCapacity = 8)

        // Enqueue 2 choices for turn 4 and 1 choice for turn 5
        val decision4A = CandidateDecision("choice_a", prompt = "T4 A")
        val decision4B = CandidateDecision("choice_b", prompt = "T4 B")
        val decision5A = CandidateDecision("choice_a", prompt = "T5 A")

        queue.enqueueSpeculation(4, listOf(decision4A, decision4B))
        queue.enqueueSpeculation(5, listOf(decision5A))

        var attempts = 0
        while (queue.cachedCount() < 3 && attempts < 25) {
            delay(20)
            attempts++
        }
        assertEquals(3, queue.cachedCount(), "All 3 tasks should be cached")

        // Player changes domestic policy sliders on Turn 3 -> Invalidate Turn 4 predictions
        queue.invalidateTurn(4)

        assertEquals(1, queue.cachedCount(), "Only Turn 5 entry should remain")
        assertFalse(queue.hasReport(SpeculativePreGenQueue.formatTurnKey(4, "choice_a")))
        assertFalse(queue.hasReport(SpeculativePreGenQueue.formatTurnKey(4, "choice_b")))
        assertTrue(queue.hasReport(SpeculativePreGenQueue.formatTurnKey(5, "choice_a")))

        queue.close()
    }

    @Test
    @DisplayName("Buffered coroutine channel with capacity = 8 holds multiple candidate branches")
    fun testBufferedChannelCapacity8() = runBlocking {
        val mockEngine = MockLlmEngine(
            delayMs = 10L,
            defaultResponse = """{"world_news":"Buffered report","previous_turn_evaluation":"Ok","active_crises":[],"suggested_actions":[]}"""
        )
        val queue = SpeculativePreGenQueue(engine = mockEngine, cacheCapacity = 16)

        // Enqueue 8 distinct candidate decisions in one burst
        val candidates = (1..8).map { CandidateDecision("choice_$it", prompt = "Prompt $it") }
        queue.enqueueSpeculation(7, candidates)

        var attempts = 0
        while (queue.cachedCount() < 8 && attempts < 40) {
            delay(30)
            attempts++
        }

        assertEquals(8, queue.cachedCount(), "All 8 candidates should be processed through buffered channel")
        for (i in 1..8) {
            assertTrue(queue.hasReport(SpeculativePreGenQueue.formatTurnKey(7, "choice_$i")))
        }

        queue.close()
    }
}
