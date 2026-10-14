package com.ironmillennium.core.ai.service

import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.command.DiplomacyPromptBuilder
import com.ironmillennium.core.ai.command.FilterVerdict
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.engine.FinishReason
import com.ironmillennium.core.ai.engine.GrammarType
import com.ironmillennium.core.ai.engine.InferenceScheduler
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingParams
import com.ironmillennium.core.ai.engine.SamplingProfiles
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.narrative.Admission
import com.ironmillennium.core.ai.narrative.GenerationBudget
import com.ironmillennium.core.ai.narrative.GenerationRequest
import com.ironmillennium.core.ai.narrative.NarrativeGenerator
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativePrompts
import com.ironmillennium.core.ai.narrative.NarrativeValidator
import com.ironmillennium.core.ai.narrative.ThermalLevel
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
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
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

    val preGenQueue = SpeculativePreGenQueue(
        scheduler, fallbackProvider, SamplingProfiles.turnReport(), lanePriority = NarrativeKind.BRIEFING.schedulerPriority
    )

    /** Free-text narrative kinds below the briefing (N2: chronicle lines and cast backgrounds). */
    val narrative = NarrativeGenerator(scheduler)

    @Volatile
    var activePersona: AiPersona = initialPersona
        private set

    /** MODERATE or worse shrinks the turn-report output cap; the level also keys the per-turn [GenerationBudget]. */
    @Volatile
    var thermalLevel: ThermalLevel = ThermalLevel.NONE
        set(value) {
            field = value
            preGenQueue.profile = SamplingProfiles.turnReport(value.degraded)
        }

    /** Alias of [thermalLevel] ≥ MODERATE; setting it picks MODERATE or NONE. */
    var thermalDegraded: Boolean
        get() = thermalLevel.degraded
        set(value) {
            thermalLevel = if (value) ThermalLevel.MODERATE else ThermalLevel.NONE
        }

    /**
     * The session's effective model (device tier of the [GenerationBudget]). Defaults to the top tier so an injected
     * engine is not throttled; [NarrationModel.NONE] never calls the engine.
     */
    @Volatile
    var narrationModel: NarrationModel = NarrationModel.GEMMA4_E2B

    /** What this turn's briefing would cost the budget. */
    val briefingRequest: GenerationRequest
        get() = GenerationRequest(NarrativeKind.BRIEFING, preGenQueue.profile.maxTokens)

    fun admit(requests: List<GenerationRequest>, order: List<NarrativeKind> = NarrativeKind.entries): Admission =
        GenerationBudget.admit(narrationModel, thermalLevel, requests, order)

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

    /** The fictional cast name pool (N2); pool names outside [castNames] are rejected ([MissReason.OFF_CAST_NAME]). */
    @Volatile
    var castNamePool: Set<String> = emptySet()

    /** Name forms model text may use from [castNamePool]: the current cast and the ruling leaders. */
    @Volatile
    var castNames: Set<String> = emptySet()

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
    fun buildTurnPrompt(
        state: PromptStateSnapshot,
        digest: EngineWorldDigest? = null,
        cast: List<String> = emptyList(),
        memory: List<String> = emptyList()
    ): BuiltPrompt = SystemPromptBuilder.build(
        state, digest?.let(WorldDigestMapper::toPromptWorld), activePersona, TokenCounter.HEURISTIC, promptEra, cast, memory
    )

    fun speculate(turn: Int, candidates: List<Candidate>): EnqueueResult = preGenQueue.beginSpeculation(turn, candidates)

    /** Non-suspending; a miss or a [NarrativeValidator] rejection yields a deterministic fallback with its [MissReason]. */
    fun briefing(turn: Int, candidate: Candidate): Briefing {
        val briefing = preGenQueue.acquire(turn, candidate)
        if (briefing !is Briefing.Generated) return briefing
        val violation = NarrativeValidator.check(briefing.report, deniedNames, castNamePool, castNames) ?: return briefing
        val reason = when (violation.rule) {
            NarrativeValidator.Rule.DENIED_NAME -> MissReason.DENIED_NAME
            NarrativeValidator.Rule.STATE_NUMBER -> MissReason.STATE_NUMBER
            NarrativeValidator.Rule.OFF_CAST_NAME -> MissReason.OFF_CAST_NAME
        }
        return Briefing.Fallback(fallbackProvider(turn, candidate.choiceId), reason)
    }

    /** A one-line narration ([NarrativePrompts.line]) that passes every [NarrativeValidator] rule, else null; [denied] adds names to [deniedNames]. */
    fun validLine(text: String, maxChars: Int, denied: Set<String> = emptySet()): String? =
        NarrativePrompts.line(text, maxChars)?.takeIf { NarrativeValidator.check(listOf(it), deniedNames + denied, castNamePool, castNames) == null }

    /**
     * Deterministic filter first; undecided commands go to the model on the FOREGROUND lane ([NarrationModel.NONE]:
     * deferred without a call). No first token within [COMMAND_TTFT_DEADLINE_MS], no result within
     * [COMMAND_SOFT_CAP_MS] or unusable output → deferred zero-modifier result.
     */
    suspend fun interpretCommand(text: String, ctx: CommandContext = CommandContext()): CommandInterpretationResult =
        when (val verdict = RealismFilter.screen(text, ctx.techTier, ctx.nationId, ctx.leaderTitle)) {
            is FilterVerdict.Final -> verdict.result
            is FilterVerdict.NeedsInterpretation ->
                if (narrationModel == NarrationModel.NONE) RealismFilter.deferredResult() else interpretWithModel(verdict.prompt, ctx.techTier)
        }

    /**
     * The model's reading of a message to a foreign leader (NARRATIVE_PLAN §3.7) on the FOREGROUND lane under the command
     * deadlines. Null without a call when the turn's [GenerationBudget] has no tokens (NONE, SEVERE/CRITICAL heat), and null
     * for a timeout or any answer outside the action set: the caller then uses its keyword fallback.
     */
    suspend fun interpretDiplomacy(message: String, sender: String, recipient: String, seed: Long?): DiplomaticMessage? {
        if (GenerationBudget.tokensPerTurn(narrationModel, thermalLevel) < DiplomacyPromptBuilder.MAX_TOKENS) return null
        val prompt = DiplomacyPromptBuilder.buildPrompt(message, sender, recipient)
        val handle = scheduler.submit(
            prompt, GrammarType.DIPLOMACY_ACTION, SamplingParams(maxTokens = DiplomacyPromptBuilder.MAX_TOKENS, seed = seed), InferenceScheduler.Lane.FOREGROUND
        )
        try {
            val done = withTimeoutOrNull(COMMAND_SOFT_CAP_MS) {
                withTimeoutOrNull(COMMAND_TTFT_DEADLINE_MS) { handle.tokens.firstOrNull() ?: "" } ?: return@withTimeoutOrNull null
                handle.await()
            }
            if (done == null) {
                handle.cancel()
                return null
            }
            return if (done.finish == FinishReason.STOP || done.finish == FinishReason.MAX_TOKENS) DiplomacyPromptBuilder.parse(done.text) else null
        } catch (e: CancellationException) {
            handle.cancel()
            throw e
        }
    }

    /** Test hook: blocks until no speculative work is queued or running; false on timeout. */
    fun awaitIdle(timeoutMs: Long): Boolean = runBlocking {
        withTimeoutOrNull(timeoutMs) {
            while (!(preGenQueue.isIdle() && narrative.isIdle() && scheduler.isIdle())) delay(IDLE_POLL_MS)
            true
        } ?: false
    }

    /** Stops speculation and the inference worker, then closes the engine. Idempotent. */
    suspend fun shutdown() {
        if (!closed.compareAndSet(false, true)) return
        preGenQueue.close()
        narrative.close()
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

        private const val IDLE_POLL_MS: Long = 5L

        private val DEFAULT_FALLBACK: (Int, String) -> TurnNarrativeReport =
            { turn, _ -> JsonGuardFallbackParser.createTurnFallbackReport(turn) }

        private fun newInferenceDispatcher(): ExecutorCoroutineDispatcher =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "ai-inference").apply { isDaemon = true }
            }.asCoroutineDispatcher()
    }
}
