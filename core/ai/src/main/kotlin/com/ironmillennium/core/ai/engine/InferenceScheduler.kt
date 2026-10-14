package com.ironmillennium.core.ai.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Handle to one scheduled inference. [tokens] replays the generated text as deltas and completes
 * when the request finishes; [await] always returns a terminal [LlmEvent.Done].
 */
class InferenceHandle internal constructor(
    val id: Long,
    val tokens: Flow<String>,
    private val done: Deferred<LlmEvent.Done>,
    private val onCancel: (Long) -> Unit
) {
    suspend fun await(): LlmEvent.Done = done.await()

    /** Idempotent. A handle cancelled before it starts never reaches the engine. */
    fun cancel() = onCancel(id)
}

/**
 * Single-worker inference queue in front of the engine, which it owns. FOREGROUND requests run before
 * SPECULATIVE ones and preempt a running SPECULATIVE request; the preempted request is re-queued at
 * the head of its lane unless its handle was cancelled. SPECULATIVE requests start highest priority
 * first, FIFO among equals; a running one is never preempted by a higher-priority SPECULATIVE request.
 *
 * [scope] should be single-threaded: the engine is not required to be thread-safe.
 */
class InferenceScheduler(
    private val engine: LlmEngine,
    internal val scope: CoroutineScope
) {
    enum class Lane { FOREGROUND, SPECULATIVE }

    private class Task(val request: LlmRequest, val lane: Lane, val priority: Int) {
        val visible = MutableStateFlow(Visible("", closed = false))
        val done = CompletableDeferred<LlmEvent.Done>()
        var cancelled = false   // guarded by lock
        var preempted = false   // guarded by lock
        @Volatile var outcome: LlmEvent.Done? = null
        @Volatile var attemptText: String = ""

        fun publish(text: String) {
            attemptText = text
            // A restarted attempt only surfaces text beyond what consumers have already seen.
            if (text.length > visible.value.text.length) visible.value = Visible(text, closed = false)
        }

        fun finish(result: LlmEvent.Done) {
            visible.value = Visible(visible.value.text, closed = true)
            done.complete(result)
        }
    }

    private data class Visible(val text: String, val closed: Boolean)

    private val lock = Any()
    private val foreground = ArrayDeque<Task>()
    private val speculative = ArrayDeque<Task>()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val ids = AtomicLong(0)
    private var running = true
    private var shutdownStarted = false
    private var current: Task? = null
    private var currentRun: Job? = null
    private val tasks = HashMap<Long, Task>()

    private val workerJob: Job = scope.launch { workLoop() }.apply {
        // If the injected scope dies, nothing would ever run queued work: fail it instead of hanging awaiters.
        invokeOnCompletion { drainPending().forEach { it.finish(cancelledDone(it)) } }
    }

    /** [priority] orders the SPECULATIVE lane (higher first); FOREGROUND ignores it. */
    fun submit(prompt: PromptParts, grammar: GrammarType, sampling: SamplingParams, lane: Lane, priority: Int = 0): InferenceHandle {
        val task = Task(LlmRequest(ids.incrementAndGet(), prompt, grammar, sampling), lane, priority)
        val accepted = synchronized(lock) {
            if (!running) return@synchronized false
            tasks[task.request.id] = task
            if (lane == Lane.FOREGROUND) {
                foreground.addLast(task)
                val cur = current
                if (cur != null && cur.lane == Lane.SPECULATIVE) {
                    cur.preempted = true
                    currentRun?.cancel()
                }
            } else {
                speculative.addLast(task)
            }
            true
        }
        if (accepted) wake.trySend(Unit) else task.finish(cancelledDone(task))
        return InferenceHandle(task.request.id, tokensOf(task), task.done, ::cancel)
    }

    /** Stops the worker (joining any in-flight generation), fails pending work as CANCELLED, then closes the engine. */
    suspend fun shutdown() {
        val first = synchronized(lock) { !shutdownStarted.also { shutdownStarted = true } }
        if (!first) return
        drainPending().forEach { it.finish(cancelledDone(it)) }
        workerJob.cancelAndJoin()
        engine.close()
    }

    /** Stops accepting work and removes everything still queued (the running task is finished by the worker). */
    private fun drainPending(): List<Task> = synchronized(lock) {
        running = false
        val all = foreground + speculative
        foreground.clear()
        speculative.clear()
        all.forEach { tasks.remove(it.request.id) }
        all
    }

    private fun cancel(id: Long) {
        val unstarted = synchronized(lock) {
            val task = tasks[id] ?: return
            task.cancelled = true
            when {
                foreground.remove(task) || speculative.remove(task) -> task
                current === task -> {
                    currentRun?.cancel()
                    null
                }
                else -> null
            }
        }
        unstarted?.let {
            synchronized(lock) { tasks.remove(id) }
            it.finish(cancelledDone(it))
        }
    }

    private suspend fun CoroutineScope.workLoop() {
        while (true) {
            val task = synchronized(lock) {
                (foreground.removeFirstOrNull() ?: popHighestSpeculative())?.also { current = it }
            }
            if (task == null) {
                wake.receive()
                continue
            }
            val run = launch(start = CoroutineStart.LAZY) { execute(task) }
            val skip = synchronized(lock) {
                currentRun = run
                task.cancelled || task.preempted
            }
            if (skip) run.cancel() else run.start()
            try {
                run.join()
            } finally {
                val requeued = synchronized(lock) {
                    current = null
                    currentRun = null
                    val requeue = task.preempted && !task.cancelled && task.outcome == null && running
                    task.preempted = false
                    if (requeue) speculative.addFirst(task) else tasks.remove(task.request.id)
                    requeue
                }
                if (!requeued) task.finish(task.outcome ?: cancelledDone(task))
            }
        }
    }

    /** Caller holds [lock]. The first of the highest priority wins, so a re-queued (head) task beats its equals. */
    private fun popHighestSpeculative(): Task? {
        if (speculative.isEmpty()) return null
        var best = 0
        for (i in 1 until speculative.size) if (speculative[i].priority > speculative[best].priority) best = i
        return speculative.removeAt(best)
    }

    /** True when nothing is queued or running. */
    fun isIdle(): Boolean = synchronized(lock) { current == null && foreground.isEmpty() && speculative.isEmpty() }

    private suspend fun execute(task: Task) {
        val text = StringBuilder()
        task.attemptText = ""
        try {
            engine.stream(task.request).collect { event ->
                when (event) {
                    is LlmEvent.Token -> {
                        text.append(event.text)
                        task.publish(text.toString())
                    }
                    is LlmEvent.Done -> task.outcome = event
                }
            }
            if (task.outcome == null) {
                task.outcome = LlmEvent.Done(
                    text.toString(), FinishReason.ERROR, 0, 0, 0,
                    IllegalStateException("engine stream ended without Done")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            task.outcome = LlmEvent.Done(text.toString(), FinishReason.ERROR, 0, 0, 0, e)
        }
    }

    private fun cancelledDone(task: Task) =
        LlmEvent.Done(task.attemptText, FinishReason.CANCELLED, 0, 0, 0)

    private fun tokensOf(task: Task): Flow<String> = flow {
        var sent = 0
        task.visible.transformWhile { v ->
            if (v.text.length > sent) {
                emit(v.text.substring(sent))
                sent = v.text.length
            }
            !v.closed
        }.collect { emit(it) }
    }
}
