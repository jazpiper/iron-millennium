package com.ironmillennium.core.ai.pregen

import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Background Speculative Pre-Generation Queue.
 * Pre-generates candidate turn briefings during the player's 45-75s decision window
 * using a buffered coroutine channel (capacity = 8) and an in-memory LRU cache,
 * achieving 0ms perceptible latency upon turn transition.
 *
 * Conforms to docs/ONDEVICE_RUNTIME_SPEC.md §4 & §6.4.
 */
class SpeculativePreGenQueue(
    private val engine: LlmEngineInterface = MockLlmEngine(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    val cacheCapacity: Int = 8
) : SpeculativePreGenQueueInterface, AutoCloseable {

    private val resultCache = LruMemoryCache<String, TurnNarrativeReport>(cacheCapacity)
    private val taskChannel = Channel<PreGenTask>(capacity = 8)
    private val isRunning = AtomicBoolean(true)
    private var workerJob: Job? = null

    init {
        startWorker()
    }

    private fun startWorker() {
        workerJob = scope.launch {
            for (task in taskChannel) {
                if (!isRunning.get() || !isActive) break

                // If already computed and cached, skip redundant inference
                if (resultCache.containsKey(task.targetTurnKey)) continue

                // Execute inference with graceful error handling and cancellation protection
                val generatedReport = runCatching {
                    val rawOutput = engine.generate(task.prompt, task.grammarType).getOrThrow()
                    JsonGuardFallbackParser.parseOrRecover(rawOutput, task.fallbackReport)
                }.getOrNull()

                // Only store if completed successfully without cooperative cancellation
                if (generatedReport != null && isRunning.get()) {
                    resultCache.put(task.targetTurnKey, generatedReport)
                }
            }
        }
    }

    /**
     * Enqueues candidate decisions for speculative background pre-generation.
     */
    override fun enqueueSpeculation(turn: Int, candidateDecisions: List<CandidateDecision>) {
        if (!isRunning.get()) return
        for (decision in candidateDecisions) {
            val key = formatTurnKey(turn, decision.id)
            val fallback = decision.fallback ?: createDefaultFallback(turn)
            val task = PreGenTask(
                targetTurnKey = key,
                prompt = decision.prompt,
                grammarType = GrammarType.TURN_REPORT_V2,
                fallbackReport = fallback
            )
            enqueueSpeculativeGeneration(task)
        }
    }

    /**
     * Enqueues an individual PreGenTask into the buffered channel (capacity = 8).
     */
    fun enqueueSpeculativeGeneration(task: PreGenTask): Boolean {
        if (!isRunning.get()) return false
        return taskChannel.trySend(task).isSuccess
    }

    /**
     * Retrieves the pre-generated report in 0ms if cached, or attempts rapid generation
     * within timeoutMs before falling back to the deterministic default report.
     */
    override suspend fun getOrGenerate(
        turn: Int,
        decision: CandidateDecision,
        timeoutMs: Long
    ): TurnNarrative {
        val key = formatTurnKey(turn, decision.id)
        val fallback = decision.fallback ?: createDefaultFallback(turn)

        // 0ms Cache Hit
        val cached = resultCache.get(key)
        if (cached != null) {
            return cached
        }

        // Cache Miss: if prompt is provided and timeout > 0, attempt direct synchronous inference
        if (decision.prompt.isNotBlank() && timeoutMs > 0) {
            val result = withTimeoutOrNull(timeoutMs) {
                runCatching {
                    val raw = engine.generate(decision.prompt, GrammarType.TURN_REPORT_V2).getOrThrow()
                    JsonGuardFallbackParser.parseOrRecover(raw, fallback)
                }.getOrNull()
            }
            if (result != null) {
                resultCache.put(key, result)
                return result
            }
        }

        return fallback
    }

    /**
     * Immediate synchronous non-blocking retrieval from LRU cache.
     * Returns provided fallback if not yet generated or missing (0ms perceptible latency).
     */
    fun acquireReport(turnKey: String, fallback: TurnNarrativeReport): TurnNarrativeReport {
        return resultCache.get(turnKey) ?: fallback
    }

    fun hasReport(turnKey: String): Boolean = resultCache.containsKey(turnKey)

    fun getCachedReport(turnKey: String): TurnNarrativeReport? = resultCache.get(turnKey)

    /**
     * Atomically interrupts active native LLM inference when player intent changes.
     */
    override fun cancelActiveGeneration() {
        engine.cancelCurrentInference()
    }

    /**
     * Invalidates all speculative briefings for a specific turn number.
     * Triggered when player modifies policies, sliders, or orders before ending turn.
     */
    override fun invalidateTurn(turn: Int) {
        val prefix = "turn_${turn}_"
        val keysToRemove = resultCache.snapshot().keys.filter { it.startsWith(prefix) }
        for (k in keysToRemove) {
            resultCache.remove(k)
        }
    }

    /**
     * Clears all cached briefings (e.g. on thermal throttling or memory pressure).
     */
    fun clearCache() {
        resultCache.clear()
    }

    fun cachedCount(): Int = resultCache.size()

    override fun close() {
        isRunning.set(false)
        cancelActiveGeneration()
        taskChannel.close()
        workerJob?.cancel()
    }

    companion object {
        fun formatTurnKey(turn: Int, choiceId: String): String {
            return "turn_${turn}_choice_${choiceId.lowercase().trim()}"
        }

        fun createDefaultFallback(@Suppress("UNUSED_PARAMETER") turn: Int = 1): TurnNarrativeReport {
            return JsonGuardFallbackParser.createDefaultFallbackReport()
        }
    }
}
