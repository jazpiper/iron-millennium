package com.ironmillennium.core.ai.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * DEV-ONLY engine: canned JSON responses streamed in 4-char tokens. Kept in main solely because
 * core/ui wires it through the deprecated no-arg AiGameMaster(); never ship it as a production engine.
 */
class MockLlmEngine(
    @Volatile var defaultResponse: String = DEFAULT_RESPONSE,
    @Volatile var tokenDelayMs: Long = 0L
) : LlmEngine {

    val callCount = AtomicInteger(0)
    val cancelledCount = AtomicInteger(0)
    private val closed = AtomicBoolean(false)
    private val promptResponses = ConcurrentHashMap<String, String>()
    private val failurePrompts = ConcurrentHashMap<String, Throwable>()

    override val capabilities = EngineCapabilities(supportsGrammar = false, supportsPrefixCache = false, maxContext = 2048)

    fun setResponseForPrompt(promptSubstring: String, jsonResponse: String) {
        promptResponses[promptSubstring] = jsonResponse
    }

    fun setFailureForPrompt(promptSubstring: String, error: Throwable) {
        failurePrompts[promptSubstring] = error
    }

    override suspend fun load(modelPath: String, config: LlmConfig): Result<Unit> = Result.success(Unit)

    override fun isLoaded(): Boolean = !closed.get()

    override fun countTokens(text: String): Int = TokenCounter.HEURISTIC.count(text)

    override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
        callCount.incrementAndGet()
        val prompt = request.prompt.stablePrefix + request.prompt.dynamicSuffix
        val promptTokens = countTokens(prompt)
        val failure = failurePrompts.entries.firstOrNull { prompt.contains(it.key) }?.value
        if (failure != null) {
            emit(LlmEvent.Done("", FinishReason.ERROR, promptTokens, 0, 0, failure))
            return@flow
        }
        val response = promptResponses.entries.firstOrNull { prompt.contains(it.key) }?.value ?: defaultResponse
        val pieces = response.chunked(4)
        val emitted = StringBuilder()
        try {
            for (piece in pieces.take(request.sampling.maxTokens)) {
                if (tokenDelayMs > 0) delay(tokenDelayMs)
                emitted.append(piece)
                emit(LlmEvent.Token(piece))
            }
        } catch (e: CancellationException) {
            cancelledCount.incrementAndGet()
            throw e
        }
        val finish = if (pieces.size > request.sampling.maxTokens) FinishReason.MAX_TOKENS else FinishReason.STOP
        emit(LlmEvent.Done(emitted.toString(), finish, promptTokens, minOf(pieces.size, request.sampling.maxTokens), 0))
    }

    override fun close() {
        closed.set(true)
    }

    companion object {
        const val DEFAULT_RESPONSE: String =
            """{"world_news":"Global security conditions stable.","previous_turn_evaluation":"Directives executed cleanly.","active_crises":[],"suggested_actions":[]}"""
    }
}
