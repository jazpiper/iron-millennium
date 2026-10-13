package com.ironmillennium.core.ai.service

import com.ironmillennium.core.ai.command.FilterVerdict
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.GrammarType
import com.ironmillennium.core.ai.engine.InferenceScheduler
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingProfiles
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.CommandParseOutcome
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import com.ironmillennium.core.ai.parser.ModifierBounds
import com.ironmillennium.core.ai.parser.NarrativeReportValidator
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.persona.PersonaOrchestrator
import com.ironmillennium.core.ai.pregen.Briefing
import com.ironmillennium.core.ai.pregen.Candidate
import com.ironmillennium.core.ai.pregen.EnqueueResult
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.pregen.SpeculativePreGenQueue
import com.ironmillennium.core.ai.prompt.BuiltPrompt
import com.ironmillennium.core.ai.prompt.EngineWorldDigest
import com.ironmillennium.core.ai.prompt.PromptEra
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.prompt.WorldDigestMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class CommandContext(
    val techTier: Int = 1,
    val nationId: String = "KOR",
    val leaderTitle: String = "대통령"
)

/**
 * Facade over the on-device AI Game Master: persona selection, turn prompt construction,
 * speculative briefing pre-generation and free-text command interpretation.
 * The [InferenceScheduler] it creates owns [engine] and closes it on [shutdown].
 */
class AiGameMaster private constructor(
    engine: LlmEngine,
    scope: CoroutineScope,
    private val ownedDispatcher: ExecutorCoroutineDispatcher?,
    initialPersona: AiPersona,
    private val fallbackProvider: (turn: Int, choiceId: String) -> TurnNarrativeReport,
    private val bounds: ModifierBounds
) : AutoCloseable {

    /** [scope] must be single-threaded; it runs the inference worker. */
    constructor(
        engine: LlmEngine,
        scope: CoroutineScope,
        initialPersona: AiPersona = AiPersona.SATIRICAL_CYNIC,
        fallbackProvider: (turn: Int, choiceId: String) -> TurnNarrativeReport = DEFAULT_FALLBACK,
        bounds: ModifierBounds = ModifierBounds()
    ) : this(engine, scope, null, initialPersona, fallbackProvider, bounds)

    /** Runs inference on a dedicated daemon thread, released by [shutdown]. */
    constructor(engine: LlmEngine) : this(engine, newInferenceDispatcher())

    private constructor(engine: LlmEngine, dispatcher: ExecutorCoroutineDispatcher) : this(
        engine, CoroutineScope(SupervisorJob() + dispatcher), dispatcher,
        AiPersona.SATIRICAL_CYNIC, DEFAULT_FALLBACK, ModifierBounds()
    )

    @Deprecated("Inject the engine explicitly: AiGameMaster(engine). This wires the dev-only MockLlmEngine.")
    constructor() : this(MockLlmEngine())

    private val scheduler = InferenceScheduler(engine, scope)
    private val closed = AtomicBoolean(false)

    val preGenQueue = SpeculativePreGenQueue(scheduler, fallbackProvider, SamplingProfiles.turnReport())

    @Volatile
    var activePersona: AiPersona = initialPersona
        private set

    /** Thermal state MODERATE or worse: shrinks the turn-report output budget for subsequent generations. */
    @Volatile
    var thermalDegraded: Boolean = false
        set(value) {
            field = value
            preGenQueue.profile = SamplingProfiles.turnReport(value)
        }

    /** Stable-prefix era (single writer: the session). A change drops every briefing pre-generated on the old prefix. */
    @Volatile
    var promptEra: PromptEra = PromptEra.CAMPAIGN
        set(value) {
            if (field == value) return
            field = value
            preGenQueue.invalidate()
        }

    /** Real-person names model text must not contain; a hit falls back to the template ([MissReason.DENIED_NAME]). */
    @Volatile
    var deniedNames: Set<String> = emptySet()

    fun adaptPersona(metrics: PersonaMetrics): AiPersona {
        val selected = PersonaOrchestrator.selectPersona(metrics)
        activePersona = selected
        return selected
    }

    /** Legacy positional overload kept for core/ui; prefer [adaptPersona] with [PersonaMetrics]. */
    fun adaptPersona(
        stability: Int,
        defcon: Int,
        isAtWar: Boolean,
        hasDisaster: Boolean = false,
        approvalRating: Int = 50,
        techFocusActive: Boolean = false,
        tensionIndex: Double = 50.0,
        debtToGdpRatio: Double = 0.50
    ): AiPersona = adaptPersona(
        PersonaMetrics(
            tensionIndex = tensionIndex,
            debtToGdpRatio = debtToGdpRatio,
            isAtWar = isAtWar,
            defcon = defcon,
            stability = stability.toDouble(),
            publicOpinion = approvalRating.toDouble(),
            hasDisaster = hasDisaster,
            techFocusActive = techFocusActive
        )
    )

    /** Measured with [TokenCounter.HEURISTIC]: the engine is owned by the inference thread and must not be called from here. */
    fun buildTurnPrompt(state: PromptStateSnapshot, digest: EngineWorldDigest? = null): BuiltPrompt =
        SystemPromptBuilder.build(state, digest?.let(WorldDigestMapper::toPromptWorld), activePersona, TokenCounter.HEURISTIC, promptEra)

    fun speculate(turn: Int, candidates: List<Candidate>): EnqueueResult = preGenQueue.beginSpeculation(turn, candidates)

    /** Non-suspending; a miss yields a deterministic fallback with its [MissReason]. */
    fun briefing(turn: Int, candidate: Candidate): Briefing {
        val briefing = preGenQueue.acquire(turn, candidate)
        if (briefing !is Briefing.Generated || NarrativeReportValidator.deniedName(briefing.report, deniedNames) == null) return briefing
        return Briefing.Fallback(fallbackProvider(turn, candidate.choiceId), MissReason.DENIED_NAME)
    }

    /**
     * Deterministic filter first; undecided commands go to the model on the FOREGROUND lane.
     * No first token within [COMMAND_TTFT_DEADLINE_MS], no result within [COMMAND_SOFT_CAP_MS] or unusable
     * output → deferred zero-modifier result.
     */
    suspend fun interpretCommand(text: String, ctx: CommandContext = CommandContext()): CommandInterpretationResult =
        when (val verdict = RealismFilter.screen(text, ctx.techTier, ctx.nationId, ctx.leaderTitle)) {
            is FilterVerdict.Final -> verdict.result
            is FilterVerdict.NeedsInterpretation -> interpretWithModel(verdict.prompt, ctx.techTier)
        }

    /** Stops speculation and the inference worker, then closes the engine. Idempotent. */
    suspend fun shutdown() {
        if (!closed.compareAndSet(false, true)) return
        preGenQueue.close()
        scheduler.shutdown()
        ownedDispatcher?.close()
    }

    /** Blocking [shutdown]; do not call from the inference scope's own thread. */
    override fun close() {
        if (closed.get()) return
        runBlocking { shutdown() }
    }

    private suspend fun interpretWithModel(prompt: PromptParts, techTier: Int): CommandInterpretationResult {
        val handle = scheduler.submit(prompt, GrammarType.COMMAND_INTERPRETER, SamplingProfiles.COMMAND, InferenceScheduler.Lane.FOREGROUND)
        try {
            val done = withTimeoutOrNull(COMMAND_SOFT_CAP_MS) {
                withTimeoutOrNull(COMMAND_TTFT_DEADLINE_MS) { handle.tokens.firstOrNull() ?: "" } ?: return@withTimeoutOrNull null
                handle.await()
            }
            if (done == null) {
                handle.cancel()
                return RealismFilter.deferredResult()
            }
            // Truncated output is only trusted if it still parses strictly; regex rescue could take cut-off numbers.
            val strictOnly = when (done.finish) {
                FinishReason.STOP -> false
                FinishReason.MAX_TOKENS -> true
                else -> return RealismFilter.deferredResult()
            }
            return when (val outcome = JsonGuardFallbackParser.parseCommand(done.text, bounds, techTier, strictOnly)) {
                is CommandParseOutcome.Parsed -> outcome.result.takeIf { r ->
                    NarrativeReportValidator.deniedName(
                        listOfNotNull(r.ministerTitle, r.officialReport, r.projectConversion?.projectName), deniedNames
                    ) == null
                } ?: RealismFilter.deferredResult()
                is CommandParseOutcome.Unusable -> RealismFilter.deferredResult()
            }
        } catch (e: CancellationException) {
            handle.cancel()
            throw e
        }
    }

    companion object {
        const val COMMAND_TTFT_DEADLINE_MS: Long = 3_000L

        /** Total budget from submit to parsed result (docs/ONDEVICE_RUNTIME_SPEC.md §4.3). */
        const val COMMAND_SOFT_CAP_MS: Long = 12_000L

        private val DEFAULT_FALLBACK: (Int, String) -> TurnNarrativeReport =
            { turn, _ -> JsonGuardFallbackParser.createTurnFallbackReport(turn) }

        private fun newInferenceDispatcher(): ExecutorCoroutineDispatcher =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "ai-inference").apply { isDaemon = true }
            }.asCoroutineDispatcher()
    }
}
