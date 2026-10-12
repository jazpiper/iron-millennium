package com.ironmillennium.core.ai.pregen

import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import kotlinx.coroutines.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Empirical Adversarial Concurrency Stress Test Suite for AI Runtime:
 * Stress-tests SpeculativePreGenQueue and LruMemoryCache under extreme thread contention,
 * rapid cancellation storms, channel backpressure, and LRU cache eviction under load.
 */
class AdversarialConcurrencyStressTest {

    @Test
    @DisplayName("LruMemoryCache: High-concurrency multi-threaded thrashing under small capacity")
    fun testLruMemoryCacheMultiThreadedThrashing() {
        val capacity = 8
        val cache = LruMemoryCache<String, String>(capacity = capacity)
        val threads = 32
        val opsPerThread = 2000
        val latch = CountDownLatch(threads)
        val errors = ConcurrentLinkedQueue<Throwable>()

        for (t in 0 until threads) {
            Thread {
                try {
                    for (i in 0 until opsPerThread) {
                        val key = "key_${(t * 17 + i) % 100}"
                        val value = "val_$i"
                        cache.put(key, value)
                        val read = cache.get(key)
                        if (read != null) {
                            assertTrue(read.startsWith("val_"))
                        }
                        if (i % 20 == 0) {
                            val snap = cache.snapshot()
                            assertTrue(snap.size <= capacity, "Snapshot size must never exceed capacity $capacity")
                        }
                        if (i % 50 == 0) {
                            cache.remove("key_${(t * 31 + i) % 100}")
                        }
                        val currentSize = cache.size()
                        assertTrue(currentSize <= capacity, "Cache size $currentSize must never exceed capacity $capacity")
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                } finally {
                    latch.countDown()
                }
            }.start()
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS), "Threads did not complete in time")
        assertTrue(errors.isEmpty(), "Concurrent thrashing produced errors: ${errors.map { it.message }}")
        assertTrue(cache.size() <= capacity, "Final cache size must be <= $capacity")
    }

    @Test
    @DisplayName("SpeculativePreGenQueue: High concurrent thread contention across getOrGenerate and enqueue")
    fun testSpeculativePreGenQueueHighConcurrencyContention() = runBlocking {
        val engine = MockLlmEngine(delayMs = 5L)
        val queue = SpeculativePreGenQueue(
            engine = engine,
            cacheCapacity = 8
        )

        val concurrentCallers = 40
        val operationsPerCaller = 25
        val errors = ConcurrentLinkedQueue<Throwable>()

        val jobs = (0 until concurrentCallers).map { callerId ->
            launch(Dispatchers.Default) {
                try {
                    for (step in 0 until operationsPerCaller) {
                        val turn = (step % 5) + 1
                        val decisionId = "opt_${callerId % 4}"
                        val decision = CandidateDecision(
                            id = decisionId,
                            label = "Option $decisionId",
                            prompt = "Generate turn $turn option $decisionId",
                            fallback = JsonGuardFallbackParser.createDefaultFallbackReport()
                        )

                        if (step % 3 == 0) {
                            queue.enqueueSpeculation(turn, listOf(decision))
                        }

                        val report = queue.getOrGenerate(
                            turn = turn,
                            decision = decision,
                            timeoutMs = 50L
                        )

                        assertNotNull(report, "Retrieved report must never be null")
                        assertTrue(report.worldNews.isNotBlank())

                        if (step % 5 == 0) {
                            queue.invalidateTurn(turn)
                        }

                        if (step % 7 == 0) {
                            queue.cancelActiveGeneration()
                        }
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                }
            }
        }

        jobs.joinAll()
        queue.close()

        assertTrue(errors.isEmpty(), "High contention produced unhandled exceptions: ${errors.map { it.message }}")
    }

    @Test
    @DisplayName("SpeculativePreGenQueue: Rapid Cancellation Storm interleaving with active generation")
    fun testRapidCancellationStormUnderLoad() = runBlocking {
        val engine = MockLlmEngine(delayMs = 20L)
        val queue = SpeculativePreGenQueue(
            engine = engine,
            cacheCapacity = 8
        )

        val completedGenerations = AtomicInteger(0)
        val cancelledGenerations = AtomicInteger(0)
        val isStressRunning = AtomicBoolean(true)

        // Cancellation storm coroutine
        val cancellerJob = launch(Dispatchers.Default) {
            while (isStressRunning.get()) {
                queue.cancelActiveGeneration()
                delay(2) // Rapid cancellation pulses every 2ms
            }
        }

        // Generator coroutines attempting work against the storm
        val generatorJobs = (0 until 20).map { genId ->
            launch(Dispatchers.Default) {
                for (i in 0 until 15) {
                    val turn = i + 1
                    val decision = CandidateDecision(
                        id = "choice_$genId",
                        label = "Choice $genId",
                        prompt = "Generate prompt $genId-$i"
                    )

                    val narrative = queue.getOrGenerate(turn, decision, timeoutMs = 15L)
                    // If timeout or cancelled, getOrGenerate returns deterministic fallback safely
                    assertNotNull(narrative)
                    if (narrative.worldNews.contains("Global security conditions") || narrative.worldNews.contains("국제 정세") || narrative.worldNews.isNotBlank()) {
                        completedGenerations.incrementAndGet()
                    } else {
                        cancelledGenerations.incrementAndGet()
                    }
                }
            }
        }

        generatorJobs.joinAll()
        isStressRunning.set(false)
        cancellerJob.join()
        queue.close()

        assertTrue(completedGenerations.get() > 0, "Generations should complete or safely fall back without hanging")
    }

    @Test
    @DisplayName("SpeculativePreGenQueue: Channel backpressure and burst overflow handling")
    fun testChannelBackpressureAndBurstOverflow() {
        val slowEngine = MockLlmEngine(delayMs = 100L)
        val queue = SpeculativePreGenQueue(
            engine = slowEngine,
            cacheCapacity = 8
        )

        // Rapid burst: enqueue 200 tasks into channel with capacity = 8
        var accepted = 0
        var rejected = 0
        for (i in 0 until 200) {
            val task = PreGenTask(
                targetTurnKey = "burst_$i",
                prompt = "Prompt $i",
                grammarType = GrammarType.TURN_REPORT_V2,
                fallbackReport = JsonGuardFallbackParser.createDefaultFallbackReport()
            )
            if (queue.enqueueSpeculativeGeneration(task)) {
                accepted++
            } else {
                rejected++
            }
        }

        // Channel capacity is 8, so while slowEngine is busy, subsequent trySend must return false without blocking
        assertTrue(accepted in 1..20, "Only buffer-capacity tasks should be accepted during burst: accepted=$accepted")
        assertTrue(rejected >= 180, "Overflow tasks must be safely dropped without exception: rejected=$rejected")

        queue.close()
    }

    @Test
    @DisplayName("SpeculativePreGenQueue: Invalidation race condition against concurrent cache insertions")
    fun testInvalidationRaceCondition() = runBlocking {
        val engine = MockLlmEngine(delayMs = 0L)
        val queue = SpeculativePreGenQueue(engine = engine, cacheCapacity = 16)

        val targetTurn = 10
        val errors = ConcurrentLinkedQueue<Throwable>()

        val inserterJobs = (0 until 10).map { id ->
            launch(Dispatchers.Default) {
                try {
                    for (i in 0 until 50) {
                        val decision = CandidateDecision(
                            id = "opt_${id}_$i",
                            label = "Option $id",
                            prompt = "Prompt $id-$i"
                        )
                        queue.getOrGenerate(targetTurn, decision, timeoutMs = 100L)
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                }
            }
        }

        val invalidatorJobs = (0 until 5).map {
            launch(Dispatchers.Default) {
                try {
                    for (i in 0 until 50) {
                        queue.invalidateTurn(targetTurn)
                        delay(1)
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                }
            }
        }

        (inserterJobs + invalidatorJobs).joinAll()
        queue.close()

        assertTrue(errors.isEmpty(), "Invalidation race produced errors: ${errors.map { it.message }}")
    }

    @Test
    @DisplayName("SpeculativePreGenQueue: Behavior after close() is clean and non-crashing")
    fun testPostCloseQueueInvariants() = runBlocking {
        val engine = MockLlmEngine()
        val queue = SpeculativePreGenQueue(engine = engine, cacheCapacity = 8)

        // Close immediately
        queue.close()

        // 1. Enqueue after close should return false without throwing ClosedSendChannelException
        val task = PreGenTask(
            targetTurnKey = "after_close",
            prompt = "Closed prompt",
            grammarType = GrammarType.TURN_REPORT_V2,
            fallbackReport = JsonGuardFallbackParser.createDefaultFallbackReport()
        )
        assertFalse(queue.enqueueSpeculativeGeneration(task), "enqueue after close must safely return false")

        // 2. getOrGenerate after close should immediately return deterministic fallback
        val fallback = JsonGuardFallbackParser.createDefaultFallbackReport()
        val decision = CandidateDecision(
            id = "c1",
            label = "C1",
            fallback = fallback
        )

        val result = queue.getOrGenerate(1, decision, timeoutMs = 10L)
        assertSame(fallback, result, "getOrGenerate after close must return fallback cleanly")

        // 3. Repeated close calls must be idempotent
        assertDoesNotThrow {
            queue.close()
            queue.close()
        }
    }
}
