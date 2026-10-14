package com.ironmillennium.core.ai.testing

import org.junit.jupiter.api.Assertions.assertTrue
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Runs [body] on [count] real threads and returns whatever each thread threw. */
fun runThreads(count: Int, body: (Int) -> Unit): List<Throwable> {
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
