package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.GrammarType
import com.ironmillennium.core.ai.engine.InferenceHandle
import com.ironmillennium.core.ai.engine.InferenceScheduler
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingParams
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import kotlinx.coroutines.launch

sealed interface Narration {
    val text: String

    data class Generated(override val text: String) : Narration

    data class Fallback(override val text: String, val reason: MissReason) : Narration
}

/**
 * Free-text narrative jobs ([GrammarType.NONE]) on the SPECULATIVE lane at their kind's (or the caller's) priority, cached per
 * (turn, kind, key) until a later turn is requested. [acquire] never waits or touches the engine; only a clean STOP is cached. [invalidate] drops
 * everything and late completions of the old generation are discarded. Callers validate before display.
 */
class NarrativeGenerator(private val scheduler: InferenceScheduler, val capacity: Int = 16) : AutoCloseable {

    data class Key(val turn: Int, val kind: NarrativeKind, val key: String = "")

    private enum class Status { SUBMITTED, FAILED, OVER_BUDGET, CACHED }

    private data class Slot(val status: Status, val text: String = "")

    private val lock = Any()
    private val slots = HashMap<Key, Slot>()
    private val handles = HashMap<Key, InferenceHandle>()
    private var generation = 0L
    private var closed = false

    /**
     * Queues [key] unless it is closed, at [capacity] or already known (a FAILED key may be retried); a prompt over the
     * input ceiling acquires as OVER_BUDGET. Slots of turns before [Key.turn] are evicted first, cancelling their jobs.
     */
    fun request(key: Key, prompt: PromptParts, sampling: SamplingParams, priority: Int = key.kind.schedulerPriority): Boolean {
        val (stale, gen) = synchronized(lock) {
            if (closed) return false
            val stale = evictBefore(key.turn)
            stale to when {
                !admits(key) -> null
                isOverBudget(prompt) -> null.also { slots[key] = Slot(Status.OVER_BUDGET) }
                else -> generation.also { slots[key] = Slot(Status.SUBMITTED) }
            }
        }
        stale.forEach { it.cancel() }
        if (gen == null) return false
        val handle = scheduler.submit(prompt, GrammarType.NONE, sampling, InferenceScheduler.Lane.SPECULATIVE, priority)
        val current = synchronized(lock) {
            (gen == generation && slots[key]?.status == Status.SUBMITTED).also { if (it) handles[key] = handle }
        }
        if (!current) {
            handle.cancel()
            return false
        }
        scheduler.scope.launch {
            val done = handle.await()
            synchronized(lock) {
                // An evicted job no longer owns a handle entry; its late completion is dropped.
                if (gen != generation || handles[key] !== handle) return@launch
                handles.remove(key)
                val text = done.text.trim()
                slots[key] = if (done.finish == FinishReason.STOP && text.isNotEmpty()) Slot(Status.CACHED, text) else Slot(Status.FAILED)
            }
        }
        return true
    }

    /** Non-suspending: the cached text, else [template] with the miss reason. */
    fun acquire(key: Key, template: String): Narration {
        val reason = synchronized(lock) {
            val slot = slots[key]
            when {
                closed -> MissReason.CLOSED
                slot == null -> MissReason.NOT_REQUESTED
                slot.status == Status.CACHED -> return Narration.Generated(slot.text)
                slot.status == Status.SUBMITTED -> MissReason.IN_FLIGHT
                slot.status == Status.OVER_BUDGET -> MissReason.OVER_BUDGET
                else -> MissReason.FAILED
            }
        }
        return Narration.Fallback(template, reason)
    }

    /** Forgets [key] once its caller has stored a text for it: the slot is freed and a job still running is cancelled. */
    fun release(key: Key) {
        val handle = synchronized(lock) {
            slots.remove(key)
            handles.remove(key)
        }
        handle?.cancel()
    }

    fun isIdle(): Boolean = synchronized(lock) { slots.values.none { it.status == Status.SUBMITTED } }

    fun invalidate() {
        val cancelled = synchronized(lock) {
            generation++
            slots.clear()
            handles.values.toList().also { handles.clear() }
        }
        cancelled.forEach { it.cancel() }
    }

    override fun close() {
        synchronized(lock) { closed = true }
        invalidate()
    }

    /** A FAILED key may be replaced in place; any other known key, or a full table, refuses. Caller holds [lock]. */
    private fun admits(key: Key): Boolean = slots[key]?.let { it.status == Status.FAILED } ?: (slots.size < capacity)

    /** Drops slots of turns before [turn] and returns their running jobs for the caller to cancel. Caller holds [lock]. */
    private fun evictBefore(turn: Int): List<InferenceHandle> {
        slots.keys.removeAll { it.turn < turn }
        val old = handles.keys.filter { it.turn < turn }
        return old.mapNotNull { handles.remove(it) }
    }

    private fun isOverBudget(prompt: PromptParts): Boolean =
        TokenCounter.HEURISTIC.count(prompt.stablePrefix) + TokenCounter.HEURISTIC.count(prompt.dynamicSuffix) >
            SystemPromptBuilder.INPUT_TOKEN_CEILING
}
