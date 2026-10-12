package com.ironmillennium.core.ai.pregen

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Deterministic, thread-safe Mock LLM Engine for JVM testing and offline simulation.
 * Supports configurable delays, cancellations, and custom prompt responses.
 */
class MockLlmEngine(
    var defaultResponse: String = """{"world_news":"Global security conditions stable.","previous_turn_evaluation":"Directives executed cleanly.","active_crises":[],"suggested_actions":[]}""",
    var delayMs: Long = 0L
) : LlmEngineInterface {

    val isCancelled = AtomicBoolean(false)
    val callCount = AtomicInteger(0)
    private val promptResponses = ConcurrentHashMap<String, String>()
    private val failurePrompts = ConcurrentHashMap<String, Throwable>()

    fun setResponseForPrompt(promptSubstring: String, jsonResponse: String) {
        promptResponses[promptSubstring] = jsonResponse
    }

    fun setFailureForPrompt(promptSubstring: String, error: Throwable) {
        failurePrompts[promptSubstring] = error
    }

    fun reset() {
        isCancelled.set(false)
        callCount.set(0)
        promptResponses.clear()
        failurePrompts.clear()
    }

    override suspend fun generate(prompt: String, grammarType: GrammarType): Result<String> {
        isCancelled.set(false)
        callCount.incrementAndGet()

        if (delayMs > 0) {
            val step = 10L
            var elapsed = 0L
            while (elapsed < delayMs) {
                if (isCancelled.get()) {
                    return Result.failure(CancellationException("Inference preempted by cancelActiveGeneration"))
                }
                delay(step)
                elapsed += step
            }
        }

        if (isCancelled.get()) {
            return Result.failure(CancellationException("Inference preempted by cancelActiveGeneration"))
        }

        val forcedFailure = failurePrompts.entries.firstOrNull { prompt.contains(it.key) }?.value
        if (forcedFailure != null) {
            return Result.failure(forcedFailure)
        }

        val matchedResponse = promptResponses.entries.firstOrNull { prompt.contains(it.key) }?.value
            ?: defaultResponse

        return Result.success(matchedResponse)
    }

    override fun cancelCurrentInference() {
        isCancelled.set(true)
    }

    override fun isLoaded(): Boolean = true

    override fun release() {
        cancelCurrentInference()
    }
}
