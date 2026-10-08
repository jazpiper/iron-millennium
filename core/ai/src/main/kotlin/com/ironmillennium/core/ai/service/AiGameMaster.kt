package com.ironmillennium.core.ai.service

import com.ironmillennium.core.ai.command.CommandInterpreterPromptBuilder
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder

/**
 * High-Level Service coordinating On-Device AI Game Master operations.
 * Implements prompt generation, persona selection, command filtering, and recovery.
 */
class AiGameMaster(
    var activePersona: AiPersona = AiPersona.SATIRICAL_CYNIC
) {

    private val promptBuilder = SystemPromptBuilder(activePersona)

    /**
     * Dynamically selects the most fitting persona based on geopolitical context.
     * Conforms to docs/AI_PROMPT_ENGINEERING.md §3.1.
     */
    fun adaptPersona(
        stability: Int,
        defcon: Int,
        isAtWar: Boolean,
        hasDisaster: Boolean = false,
        approvalRating: Int = 50,
        techFocusActive: Boolean = false
    ): AiPersona {
        val selected = when {
            hasDisaster -> AiPersona.SOLEMN_CHRONICLER
            isAtWar || defcon <= 2 -> AiPersona.HARDLINE_MILITARISTIC
            stability < 35 -> AiPersona.REVOLUTIONARY
            approvalRating > 70 -> AiPersona.REVOLUTIONARY
            techFocusActive -> AiPersona.TECHNOCRATIC
            stability in 35..65 -> AiPersona.SATIRICAL_CYNIC
            defcon == 3 -> AiPersona.CAUTIOUS_DIPLOMATIC
            else -> AiPersona.SATIRICAL_CYNIC
        }
        activePersona = selected
        promptBuilder.persona = selected
        return selected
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
     */
    fun createTurnPrompt(state: PromptStateSnapshot): String {
        promptBuilder.persona = activePersona
        return promptBuilder.buildSystemPrompt(state)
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
}
