package com.ironmillennium.core.ai.pregen

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class GrammarType {
    NONE,
    TURN_REPORT_V2,
    COMMAND_INTERPRETER
}

/**
 * Common on-device / test LLM Engine abstraction.
 * Allows decoupling background speculative queue execution from native Android JNI libraries.
 */
interface LlmEngineInterface {
    suspend fun generate(
        prompt: String,
        grammarType: GrammarType = GrammarType.TURN_REPORT_V2
    ): Result<String>

    fun generateStream(
        prompt: String,
        grammarType: GrammarType = GrammarType.TURN_REPORT_V2
    ): Flow<String> = flow {
        val res = generate(prompt, grammarType)
        if (res.isSuccess) {
            emit(res.getOrThrow())
        }
    }

    fun cancelCurrentInference()

    fun isLoaded(): Boolean = true

    fun release() {}
}
