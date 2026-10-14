package com.ironmillennium.core.ai.engine

import kotlinx.coroutines.flow.Flow

enum class GrammarType {
    NONE,
    TURN_REPORT_V2,
    COMMAND_INTERPRETER,
    /** `{"action": <DiplomaticMessage>}` only (NARRATIVE_PLAN §3.7). */
    DIPLOMACY_ACTION
}

data class LlmConfig(
    val contextWindowTokens: Int = 2048,
    val threadCount: Int = 4,
    val useGpu: Boolean = true
)

data class SamplingParams(
    val maxTokens: Int,
    val temperature: Float = 0.65f,
    val topP: Float = 0.90f,
    val seed: Long? = null
)

/** [stablePrefix] is identical across turns so engines with a prefix cache can reuse its KV state. */
data class PromptParts(
    val stablePrefix: String,
    val dynamicSuffix: String
)

data class LlmRequest(
    val id: Long,
    val prompt: PromptParts,
    val grammar: GrammarType,
    val sampling: SamplingParams
)

enum class FinishReason { STOP, MAX_TOKENS, CANCELLED, ERROR }

sealed interface LlmEvent {
    data class Token(val text: String) : LlmEvent

    data class Done(
        val text: String,
        val finish: FinishReason,
        val promptTokens: Int,
        val outputTokens: Int,
        val reusedPrefixTokens: Int,
        val error: Throwable? = null
    ) : LlmEvent
}

data class EngineCapabilities(
    val supportsGrammar: Boolean,
    val supportsPrefixCache: Boolean,
    val maxContext: Int
)

/**
 * On-device inference engine (future llama.cpp JNI / LiteRT-LM; [MockLlmEngine] for development).
 * Engines are driven exclusively by [InferenceScheduler], which owns and closes them.
 */
interface LlmEngine : AutoCloseable {
    val capabilities: EngineCapabilities

    suspend fun load(modelPath: String, config: LlmConfig): Result<Unit>

    fun isLoaded(): Boolean

    fun countTokens(text: String): Int

    /**
     * Cold; a completed collection always ends with exactly one [LlmEvent.Done] (errors are reported as
     * [FinishReason.ERROR], never thrown). Cancelling the collector stops generation promptly; because a
     * cancelled collector cannot receive events, [InferenceScheduler] reports that case as [FinishReason.CANCELLED].
     */
    fun stream(request: LlmRequest): Flow<LlmEvent>
}
