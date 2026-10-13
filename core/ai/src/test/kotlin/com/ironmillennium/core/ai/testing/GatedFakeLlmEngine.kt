package com.ironmillennium.core.ai.testing

import com.ironmillennium.core.ai.engine.EngineCapabilities
import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.LlmConfig
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.LlmEvent
import com.ironmillennium.core.ai.engine.LlmRequest
import com.ironmillennium.core.ai.engine.TokenCounter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Deterministic test engine: every request blocks on a per-request gate until the test completes it.
 * Cancellation completes the gate with Done(CANCELLED), so a restarted attempt gets a fresh gate.
 */
class GatedFakeLlmEngine : LlmEngine {

    /** Every started attempt, in start order (a preempted request appears again when restarted). */
    val requests = CopyOnWriteArrayList<LlmRequest>()

    /** Lifecycle log: `start:<id>`, `cancel:<id>`, `close`. */
    val events = CopyOnWriteArrayList<String>()

    /** Invoked inside the stream right after Done is emitted (to simulate races after completion). */
    @Volatile var afterDone: ((LlmRequest) -> Unit)? = null

    private val gates = ConcurrentHashMap<Long, CompletableDeferred<LlmEvent.Done>>()

    override val capabilities = EngineCapabilities(supportsGrammar = true, supportsPrefixCache = true, maxContext = 2048)

    override suspend fun load(modelPath: String, config: LlmConfig): Result<Unit> = Result.success(Unit)

    override fun isLoaded(): Boolean = true

    /** What the engine "tokenizer" reports. */
    @Volatile var tokenizer: TokenCounter = TokenCounter.HEURISTIC

    override fun countTokens(text: String): Int = tokenizer.count(text)

    fun gate(id: Long): CompletableDeferred<LlmEvent.Done> = gates.computeIfAbsent(id) { CompletableDeferred() }

    fun complete(id: Long, text: String, finish: FinishReason = FinishReason.STOP): Boolean =
        gate(id).complete(LlmEvent.Done(text, finish, promptTokens = 10, outputTokens = text.length / 4, reusedPrefixTokens = 0))

    fun lastRequest(): LlmRequest = requests.last()

    override fun stream(request: LlmRequest): Flow<LlmEvent> = flow {
        requests += request
        events += "start:${request.id}"
        val gate = gate(request.id)
        val done = try {
            gate.await()
        } catch (e: CancellationException) {
            gate.complete(LlmEvent.Done("", FinishReason.CANCELLED, 0, 0, 0))
            gates.remove(request.id, gate)
            events += "cancel:${request.id}"
            throw e
        }
        if (done.text.isNotEmpty()) emit(LlmEvent.Token(done.text))
        emit(done)
        afterDone?.invoke(request)
    }

    override fun close() {
        events += "close"
    }
}
