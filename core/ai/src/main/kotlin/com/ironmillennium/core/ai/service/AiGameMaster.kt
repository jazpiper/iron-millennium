package com.ironmillennium.core.ai.service

import com.ironmillennium.core.ai.command.CommandInterpreterPromptBuilder
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.persona.PersonaOrchestrator
import com.ironmillennium.core.ai.pregen.CandidateDecision
import com.ironmillennium.core.ai.pregen.LlmEngineInterface
import com.ironmillennium.core.ai.pregen.MockLlmEngine
import com.ironmillennium.core.ai.pregen.SpeculativePreGenQueue
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.prompt.WorldDigest

/**
 * High-Level Service coordinating On-Device AI Game Master operations.
 * Implements prompt generation, persona selection, command filtering, recovery,
 * and speculative background pre-generation for 0ms perceptible turn latency.
 */
class AiGameMaster(
    var activePersona: AiPersona = AiPersona.SATIRICAL_CYNIC,
    val engine: LlmEngineInterface = MockLlmEngine()
) : AutoCloseable {

    private val promptBuilder = SystemPromptBuilder(activePersona)
    val preGenQueue: SpeculativePreGenQueue = SpeculativePreGenQueue(engine = engine)

    /**
     * Dynamically selects the most fitting persona based on geopolitical context.
     * Conforms to docs/AI_PROMPT_ENGINEERING.md §3 and delegates continuous weighting
     * to PersonaOrchestrator.
     */
    fun adaptPersona(
        stability: Int,
        defcon: Int,
        isAtWar: Boolean,
        hasDisaster: Boolean = false,
        approvalRating: Int = 50,
        techFocusActive: Boolean = false,
        tensionIndex: Double = 50.0,
        debtToGdpRatio: Double = 0.50
    ): AiPersona {
        if (techFocusActive) {
            activePersona = AiPersona.TECHNOCRATIC
            promptBuilder.persona = activePersona
            return activePersona
        }

        val metrics = PersonaMetrics(
            tensionIndex = tensionIndex,
            debtToGdpRatio = debtToGdpRatio,
            isAtWar = isAtWar,
            defcon = defcon,
            stability = stability.toDouble(),
            publicOpinion = approvalRating.toDouble(),
            hasDisaster = hasDisaster
        )
        return adaptPersona(metrics)
    }

    /**
     * Overload accepting formal PersonaMetrics structure.
     */
    fun adaptPersona(metrics: PersonaMetrics): AiPersona {
        val selected = PersonaOrchestrator.selectPersona(metrics)
        activePersona = selected
        promptBuilder.persona = selected
        return selected
    }

    /**
     * Speculative Pre-Generation Queue Operations (0ms Latency Pipeline)
     */
    fun enqueueSpeculation(turn: Int, candidateDecisions: List<CandidateDecision>) {
        preGenQueue.enqueueSpeculation(turn, candidateDecisions)
    }

    suspend fun acquireOrGenerateBriefing(
        turn: Int,
        decision: CandidateDecision,
        timeoutMs: Long = 100
    ): TurnNarrativeReport {
        return preGenQueue.getOrGenerate(turn, decision, timeoutMs)
    }

    fun cancelActiveGeneration() {
        preGenQueue.cancelActiveGeneration()
    }

    fun invalidateTurn(turn: Int) {
        preGenQueue.invalidateTurn(turn)
    }

    /**
     * Checks if Betrayal Hazard Index exceeds threshold (> 75).
     * BHI = (100 - AlliedMilitaryCommitment) * 0.4 + (RivalTradeVolume * 0.3) + (PlayerWeaknessFactor * 0.3)
     */
    fun calculateBhi(
        alliedMilitaryCommitment: Double,
        rivalTradeVolume: Double,
        playerWeaknessFactor: Double
    ): Double {
        return (100.0 - alliedMilitaryCommitment) * 0.4 + (rivalTradeVolume * 0.3) + (playerWeaknessFactor * 0.3)
    }

    fun isBlackSwanCondition(
        stability: Double,
        debtToGdp: Double,
        forexBillions: Double,
        covertOpExposed: Boolean = false,
        diplomacyWithRival: Double = 0.0
    ): Boolean {
        if (stability < 28.0) return true
        if (debtToGdp > 130.0 && forexBillions < 10.0) return true
        if (covertOpExposed && diplomacyWithRival < -70.0) return true
        return false
    }

    /**
     * Builds the system prompt payload within the <400 token ceiling.
     * Incorporates WorldDigest records and diplomatic dossier if provided.
     */
    fun createTurnPrompt(state: PromptStateSnapshot, worldDigest: WorldDigest? = null): String {
        promptBuilder.persona = activePersona
        return promptBuilder.buildSystemPrompt(state, worldDigest)
    }

    fun createTurnPrompt(state: PromptStateSnapshot): String {
        return createTurnPrompt(state, null)
    }

    /**
     * Evaluates a player free-text command using the deterministic realism filter first.
     */
    fun evaluatePlayerCommand(command: String, currentTechTier: Int = 1): CommandInterpretationResult {
        return RealismFilter.evaluate(command, currentTechTier)
    }

    /**
     * Builds an SLM prompt for a command that requires full AI interpretation.
     */
    fun createCommandPrompt(
        command: String,
        nationId: String = "KOR",
        leaderTitle: String = "대통령",
        currentTechTier: Int = 1
    ): String {
        return CommandInterpreterPromptBuilder.buildPrompt(command, nationId, leaderTitle, currentTechTier)
    }

    /**
     * Parses or recovers an AI narrative report from raw LLM output.
     */
    fun parseNarrativeReport(rawOutput: String): TurnNarrativeReport {
        return JsonGuardFallbackParser.parseOrRecover(rawOutput)
    }

    override fun close() {
        preGenQueue.close()
    }
}
