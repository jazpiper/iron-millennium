package com.ironmillennium.core.ai.pregen

import com.ironmillennium.core.ai.model.TurnNarrativeReport

typealias TurnNarrative = TurnNarrativeReport

/**
 * Candidate decision for speculative next-turn narrative pre-generation.
 */
data class CandidateDecision(
    val id: String,
    val label: String = "",
    val prompt: String = "",
    val fallback: TurnNarrativeReport? = null
)

/**
 * Speculative pre-generation work item dispatched to the coroutine background channel.
 */
data class PreGenTask(
    val targetTurnKey: String,
    val prompt: String,
    val grammarType: GrammarType = GrammarType.TURN_REPORT_V2,
    val fallbackReport: TurnNarrativeReport,
    val priority: Int = 0
)

/**
 * Formal interface contract for SpeculativePreGenQueue (conforms to PROJECT.md § Interface Contracts).
 */
interface SpeculativePreGenQueueInterface {
    fun enqueueSpeculation(turn: Int, candidateDecisions: List<CandidateDecision>)
    suspend fun getOrGenerate(turn: Int, decision: CandidateDecision, timeoutMs: Long = 100): TurnNarrative
    fun cancelActiveGeneration()
    fun invalidateTurn(turn: Int)
}
