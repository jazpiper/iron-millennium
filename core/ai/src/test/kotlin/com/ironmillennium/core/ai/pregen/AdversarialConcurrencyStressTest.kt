package com.ironmillennium.core.ai.pregen

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.ai.testing.Fixtures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Adversarial concurrency suite: real threads hammering the LRU cache and the pre-generation queue
 * (via AiGameMaster on its own inference thread). Asserts invariants only — no timing assertions.
 */
class AdversarialConcurrencyStressTest {

    private fun runThreads(count: Int, body: (Int) -> Unit): List<Throwable> {
        val latch = CountDownLatch(count)
        val errors = ConcurrentLinkedQueue<Throwable>()
        repeat(count) { t ->
            Thread {
                try {
                    body(t)
                } catch (e: Throwable) {
                    errors.add(e)
                } finally {
                    latch.countDown()
                }
            }.start()
        }
        assertTrue(latch.await(60, TimeUnit.SECONDS), "threads did not finish")
        return errors.toList()
    }

    @Test
    @DisplayName("LruMemoryCache: High-concurrency multi-threaded thrashing under small capacity")
    fun testLruMemoryCacheMultiThreadedThrashing() {
        val capacity = 8
        val cache = LruMemoryCache<String, String>(capacity = capacity)
        val errors = runThreads(32) { t ->
            for (i in 0 until 2000) {
                val key = "key_${(t * 17 + i) % 100}"
                cache.put(key, "val_$i")
                cache.get(key)?.let { check(it.startsWith("val_")) }
                if (i % 20 == 0) check(cache.snapshot().size <= capacity) { "snapshot exceeded capacity" }
                if (i % 50 == 0) cache.remove("key_${(t * 31 + i) % 100}")
                check(cache.size() <= capacity) { "size exceeded capacity" }
            }
        }
        assertTrue(errors.isEmpty(), "Concurrent thrashing produced errors: ${errors.map { it.message }}")
        assertTrue(cache.size() <= capacity)
    }

    @Test
    @DisplayName("Queue: concurrent speculate / briefing / invalidate / prioritize / pause never throws or blocks")
    fun testQueueContention() {
        val engine = MockLlmEngine(defaultResponse = Fixtures.VALID_REPORT_JSON)
        val gm = AiGameMaster(engine)
        val errors = runThreads(16) { t ->
            for (step in 0 until 200) {
                val turn = step % 5 + 1
                val candidates = (0 until 4).map { Candidate("opt_$it", PromptParts("S", "t$turn-o$it-g${step / 10}")) }
                when ((t + step) % 6) {
                    0 -> gm.speculate(turn, candidates)
                    1 -> gm.preGenQueue.invalidate()
                    2 -> gm.preGenQueue.prioritize("opt_${step % 4}")
                    3 -> if (step % 2 == 0) gm.preGenQueue.pause() else gm.preGenQueue.resume()
                    else -> Unit
                }
                for (c in candidates) {
                    val briefing = gm.briefing(turn, c)
                    check(briefing.report.worldNews.isNotBlank())
                }
            }
        }
        gm.preGenQueue.resume()
        val probe = Candidate("probe", PromptParts("S", "probe"))
        gm.preGenQueue.invalidate()
        assertTrue(gm.briefing(99, probe) is Briefing.Fallback, "nothing survives invalidate()")
        gm.close()
        assertTrue(errors.isEmpty(), "Contention produced errors: ${errors.map { "${it::class.simpleName}: ${it.message}" }}")
    }

    @Test
    @DisplayName("Queue: after close() every briefing is Fallback(CLOSED) and close is idempotent")
    fun testPostCloseInvariants() {
        val gm = AiGameMaster(MockLlmEngine())
        val candidate = Candidate("c1", PromptParts("S", "c1"))
        gm.close()
        gm.close()
        assertEquals(MissReason.CLOSED, (gm.briefing(1, candidate) as Briefing.Fallback).reason)
        assertEquals(listOf("c1"), gm.speculate(1, listOf(candidate)).dropped)
    }
}
