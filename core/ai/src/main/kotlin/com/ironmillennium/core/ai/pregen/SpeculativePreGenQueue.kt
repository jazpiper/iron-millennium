package com.ironmillennium.core.ai.pregen

import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.GrammarType
import com.ironmillennium.core.ai.engine.InferenceHandle
import com.ironmillennium.core.ai.engine.InferenceScheduler
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingParams
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import com.ironmillennium.core.ai.parser.ModifierBounds
import com.ironmillennium.core.ai.parser.NarrativeReportValidator
import com.ironmillennium.core.ai.parser.ParseOutcome
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

sealed interface Briefing {
    val report: TurnNarrativeReport

    data class Generated(override val report: TurnNarrativeReport, val strict: Boolean) : Briefing

    data class Fallback(override val report: TurnNarrativeReport, val reason: MissReason) : Briefing
}

/**
 * [OVER_BUDGET]: the prompt exceeded [SystemPromptBuilder.INPUT_TOKEN_CEILING] and was never sent to the model.
 * [DENIED_NAME], [STATE_NUMBER], [OFF_CAST_NAME]: generated, but rejected by the narrative validator (set by
 * AiGameMaster, never by the queue).
 */
enum class MissReason { NOT_REQUESTED, QUEUED, IN_FLIGHT, FAILED, STALE, PAUSED, CLOSED, OVER_BUDGET, DENIED_NAME, STATE_NUMBER, OFF_CAST_NAME }

/** [seed] goes into the request's sampling (real engines); it is not part of the cache identity. */
data class Candidate(val choiceId: String, val prompt: PromptParts, val priority: Int = 0, val seed: Long? = null)

data class EnqueueResult(val generation: Long, val accepted: List<String>, val dropped: List<String>)

/** Cache identity: a result is only valid for the generation, turn, choice and exact prompt it was produced from. */
data class PreGenKey(val generation: Long, val turn: Int, val choiceId: String, val promptHash: Long) {
    companion object {
        fun of(generation: Long, turn: Int, candidate: Candidate): PreGenKey = PreGenKey(
            generation, turn, normalizeChoiceId(candidate.choiceId),
            fnv1a64(candidate.prompt.stablePrefix, candidate.prompt.dynamicSuffix, GrammarType.TURN_REPORT_V2.name)
        )

        fun normalizeChoiceId(choiceId: String): String = choiceId.trim().lowercase(Locale.ROOT)

        /** 64-bit FNV-1a over the UTF-8 bytes of [parts], NUL-separated. */
        fun fnv1a64(vararg parts: String): Long {
            var hash = FNV_OFFSET_BASIS
            parts.forEachIndexed { index, part ->
                if (index > 0) hash *= FNV_PRIME // NUL separator byte (xor 0 is a no-op)
                for (byte in part.toByteArray(Charsets.UTF_8)) {
                    hash = (hash xor (byte.toLong() and 0xff)) * FNV_PRIME
                }
            }
            return hash
        }

        private const val FNV_OFFSET_BASIS = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
        private const val FNV_PRIME = 0x100000001b3L
    }
}

/**
 * Pre-generates candidate next-turn briefings on the SPECULATIVE lane during the player's decision window.
 * [acquire] never waits and never calls the engine: a miss returns a deterministic fallback with its reason.
 * Results are written back only if their generation is still current, so [invalidate] can never be undone
 * by a late completion. Conforms to docs/ONDEVICE_RUNTIME_SPEC.md §4 & §6.4.
 */
class SpeculativePreGenQueue(
    private val scheduler: InferenceScheduler,
    private val fallbackProvider: (turn: Int, choiceId: String) -> TurnNarrativeReport =
        { turn, _ -> JsonGuardFallbackParser.createTurnFallbackReport(turn) },
    /** Applies to jobs started after the change (e.g. thermal degradation). */
    @Volatile var profile: SamplingParams,
    val cacheCapacity: Int = 8,
    private val bounds: ModifierBounds = ModifierBounds(),
    /** SPECULATIVE-lane priority of every job (AiGameMaster passes the briefing's). */
    private val lanePriority: Int = 0
) : AutoCloseable {

    private data class PreGenJob(val key: PreGenKey, val candidate: Candidate, val priority: Int, val attempt: Int = 0)

    private data class Slot(val turn: Int, val choiceId: String)

    private enum class Status { QUEUED, IN_FLIGHT, FAILED, CACHED, OVER_BUDGET }

    private data class Entry(val promptHash: Long, val status: Status)

    private data class Cached(val report: TurnNarrativeReport, val strict: Boolean)

    private val lock = Any()
    private val pending = ArrayDeque<PreGenJob>()
    private val cache = LruMemoryCache<PreGenKey, Cached>(cacheCapacity)
    private val entries = HashMap<Slot, Entry>()
    private var retired: Set<Pair<Slot, Long>> = emptySet()
    private var generation = 0L
    private var inFlight: PreGenJob? = null
    private var inFlightHandle: InferenceHandle? = null
    /** Set when [pause] cancels the in-flight job, so a quick [resume] cannot turn the cancellation into FAILED. */
    private var inFlightPausedOut = false
    private var paused = false
    private var closed = false
    private val wake = Channel<Unit>(Channel.CONFLATED)

    private val workerJob: Job = scheduler.scope.launch {
        while (isActive) {
            val job = synchronized(lock) {
                if (paused || closed) null
                else popHighestPriority()?.also {
                    inFlight = it
                    inFlightPausedOut = false
                    entries[slotOf(it.key)] = Entry(it.key.promptHash, Status.IN_FLIGHT)
                }
            }
            if (job == null) {
                wake.receive()
                continue
            }
            try {
                run(job)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                markFailed(job) // e.g. StackOverflowError in regex rescue; keep the worker alive
            }
        }
    }

    /**
     * Starts a new speculation round: invalidates everything, then enqueues up to [cacheCapacity] unique candidates.
     * Prompts over the input ceiling are dropped and acquire as [MissReason.OVER_BUDGET].
     */
    fun beginSpeculation(turn: Int, candidates: List<Candidate>): EnqueueResult {
        invalidate()
        val accepted = mutableListOf<String>()
        val dropped = mutableListOf<String>()
        val gen = synchronized(lock) {
            for (candidate in candidates) {
                val key = PreGenKey.of(generation, turn, candidate)
                val slot = slotOf(key)
                if (closed || slot in entries || pending.size >= cacheCapacity) {
                    dropped += candidate.choiceId
                    continue
                }
                if (isOverBudget(candidate.prompt)) {
                    entries[slot] = Entry(key.promptHash, Status.OVER_BUDGET)
                    dropped += candidate.choiceId
                    continue
                }
                pending.addLast(PreGenJob(key, candidate, candidate.priority))
                entries[slot] = Entry(key.promptHash, Status.QUEUED)
                accepted += candidate.choiceId
            }
            generation
        }
        wake.trySend(Unit)
        return EnqueueResult(gen, accepted, dropped)
    }

    /** Moves a queued candidate ahead of every other queued candidate. */
    fun prioritize(choiceId: String) {
        val id = PreGenKey.normalizeChoiceId(choiceId)
        synchronized(lock) {
            val index = pending.indexOfFirst { it.key.choiceId == id }
            if (index < 0) return
            val top = pending.maxOf { it.priority }
            pending[index] = pending[index].copy(priority = top + 1)
        }
    }

    /** Non-suspending; never touches the engine. */
    fun acquire(turn: Int, candidate: Candidate): Briefing {
        val reason = synchronized(lock) {
            if (closed) return@synchronized MissReason.CLOSED
            val key = PreGenKey.of(generation, turn, candidate)
            cache.get(key)?.let { return Briefing.Generated(it.report, it.strict) }
            val slot = slotOf(key)
            val entry = entries[slot]
            when {
                entry == null -> if ((slot to key.promptHash) in retired) MissReason.STALE else MissReason.NOT_REQUESTED
                entry.promptHash != key.promptHash -> MissReason.STALE
                entry.status == Status.IN_FLIGHT -> MissReason.IN_FLIGHT
                entry.status == Status.QUEUED -> if (paused) MissReason.PAUSED else MissReason.QUEUED
                entry.status == Status.FAILED -> MissReason.FAILED
                entry.status == Status.OVER_BUDGET -> MissReason.OVER_BUDGET
                else -> MissReason.NOT_REQUESTED // cached result was evicted or cleared
            }
        }
        return Briefing.Fallback(fallbackProvider(turn, candidate.choiceId), reason)
    }

    /** Live token preview of [candidate] if it is generating right now. */
    fun streamInFlight(turn: Int, candidate: Candidate): Flow<String>? = synchronized(lock) {
        val job = inFlight ?: return null
        if (job.key != PreGenKey.of(generation, turn, candidate)) return null
        inFlightHandle?.tokens
    }

    /** Drops every queued, running and cached result; late completions of the old generation are discarded. */
    fun invalidate() {
        val handle = synchronized(lock) {
            generation++
            pending.clear()
            cache.clear()
            retired = entries.map { (slot, entry) -> slot to entry.promptHash }.toSet()
            entries.clear()
            inFlightHandle
        }
        handle?.cancel()
    }

    /** Stops starting new jobs; the running job is cancelled and re-queued. */
    fun pause() {
        val handle = synchronized(lock) {
            paused = true
            if (inFlight != null) inFlightPausedOut = true
            inFlightHandle
        }
        handle?.cancel()
    }

    fun resume() {
        synchronized(lock) { paused = false }
        wake.trySend(Unit)
    }

    /** True when no job is queued or running (a paused queue with work left is not idle). */
    fun isIdle(): Boolean = synchronized(lock) { pending.isEmpty() && inFlight == null }

    fun clearCache() {
        synchronized(lock) { cache.clear() }
    }

    override fun close() {
        val handle = synchronized(lock) {
            if (closed) return
            closed = true
            pending.clear()
            inFlightHandle
        }
        handle?.cancel()
        workerJob.cancel()
    }

    private suspend fun run(job: PreGenJob) {
        val sampling = job.candidate.seed?.let { profile.copy(seed = it) } ?: profile
        val handle = scheduler.submit(job.candidate.prompt, GrammarType.TURN_REPORT_V2, sampling, InferenceScheduler.Lane.SPECULATIVE, lanePriority)
        val stale = synchronized(lock) {
            inFlightHandle = handle
            if (paused) inFlightPausedOut = true
            job.key.generation != generation || paused || closed
        }
        if (stale) handle.cancel()
        val done = handle.await()
        val fallback = fallbackProvider(job.key.turn, job.candidate.choiceId)
        val outcome = if (done.finish == FinishReason.STOP) JsonGuardFallbackParser.parse(done.text, fallback) else null
        synchronized(lock) {
            val pausedOut = inFlightPausedOut
            inFlight = null
            inFlightHandle = null
            inFlightPausedOut = false
            if (job.key.generation != generation) return // invalidated meanwhile: drop
            val slot = slotOf(job.key)
            when {
                outcome != null && isCacheable(outcome) -> {
                    val report = NarrativeReportValidator.validate(outcome.report, bounds, fallback)
                    cache.put(job.key, Cached(report, strict = outcome is ParseOutcome.Strict))
                    entries[slot] = Entry(job.key.promptHash, Status.CACHED)
                }
                outcome is ParseOutcome.Fallback && job.attempt == 0 -> requeueFront(job.copy(attempt = 1), slot)
                done.finish == FinishReason.CANCELLED && (pausedOut || closed) -> requeueFront(job, slot)
                else -> entries[slot] = Entry(job.key.promptHash, Status.FAILED)
            }
        }
        wake.trySend(Unit)
    }

    private fun markFailed(job: PreGenJob) {
        synchronized(lock) {
            inFlight = null
            inFlightHandle = null
            inFlightPausedOut = false
            if (job.key.generation == generation) entries[slotOf(job.key)] = Entry(job.key.promptHash, Status.FAILED)
        }
    }

    private fun isCacheable(outcome: ParseOutcome): Boolean = when (outcome) {
        is ParseOutcome.Strict -> true
        is ParseOutcome.Recovered -> JsonGuardFallbackParser.FIELD_ACTIVE_CRISES in outcome.recovered &&
            NarrativeReportValidator.firstValidCrisis(outcome.report) != null
        is ParseOutcome.Fallback -> false
    }

    private fun requeueFront(job: PreGenJob, slot: Slot) {
        pending.addFirst(job)
        entries[slot] = Entry(job.key.promptHash, Status.QUEUED)
    }

    /** Highest priority first; FIFO among equals. */
    private fun popHighestPriority(): PreGenJob? {
        if (pending.isEmpty()) return null
        var best = 0
        for (i in 1 until pending.size) if (pending[i].priority > pending[best].priority) best = i
        return pending.removeAt(best)
    }

    private fun slotOf(key: PreGenKey) = Slot(key.turn, key.choiceId)

    /** Same counter as AiGameMaster.buildTurnPrompt, so a prompt the builder reports in budget is accepted here. */
    private fun isOverBudget(prompt: PromptParts): Boolean =
        TokenCounter.HEURISTIC.count(prompt.stablePrefix) + TokenCounter.HEURISTIC.count(prompt.dynamicSuffix) >
            SystemPromptBuilder.INPUT_TOKEN_CEILING
}
