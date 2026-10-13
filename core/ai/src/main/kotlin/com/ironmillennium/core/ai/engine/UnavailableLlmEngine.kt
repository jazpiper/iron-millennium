package com.ironmillennium.core.ai.engine

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Engine used when no on-device model is installed: every request finishes immediately with
 * [FinishReason.ERROR], so speculation caches nothing (template briefings) and model-bound commands are deferred.
 */
class UnavailableLlmEngine : LlmEngine {

    override val capabilities = EngineCapabilities(supportsGrammar = false, supportsPrefixCache = false, maxContext = 2048)

    override suspend fun load(modelPath: String, config: LlmConfig): Result<Unit> =
        Result.failure(IllegalStateException("No on-device model available"))

    override fun isLoaded(): Boolean = false

    override fun countTokens(text: String): Int = TokenCounter.HEURISTIC.count(text)

    override fun stream(request: LlmRequest): Flow<LlmEvent> = flowOf(
        LlmEvent.Done(
            text = "",
            finish = FinishReason.ERROR,
            promptTokens = 0,
            outputTokens = 0,
            reusedPrefixTokens = 0,
            error = IllegalStateException("No on-device model available")
        )
    )

    override fun close() = Unit
}
