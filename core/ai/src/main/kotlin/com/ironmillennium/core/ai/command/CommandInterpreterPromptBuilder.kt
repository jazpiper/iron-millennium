package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.prompt.SystemPromptBuilder

/**
 * Builds the specialized system and user prompt for player free-text command interpretation.
 * Conforms to docs/AI_PROMPT_ENGINEERING.md §9.3 (< 250 tokens).
 */
object CommandInterpreterPromptBuilder {

    const val INTERPRETER_SYSTEM_PROMPT: String = """You are the Executive Cabinet & Reality Filter for 'Iron Millennium'.
Translate the Head of State's free-text command into realistic government policy.

[Realism Laws]
1. Time & Physics: High-tech military platforms take 5-15 years of R&D and billions of dollars. They CANNOT be built in months.
2. Geopolitics & Treaties: Rogue actions (unprovoked nuclear breakout, attacking allies) trigger immediate sanctions and isolation.
3. Bureaucracy: Transform grandiose unrealistic orders into authentic multi-stage programs (ADAPTED_PROJECT) or reject with ministerial advisory (REJECTED_IMPOSSIBLE).

[Dispositions]
APPROVED_DIRECT | ADAPTED_PROJECT | REJECTED_IMPOSSIBLE | COUNTER_EFFECT | POLICY_PROHIBITED"""

    fun buildPrompt(
        playerDirective: String,
        nationId: String = "KOR",
        leaderTitle: String = "대통령",
        currentTechTier: Int = 1
    ): String {
        return """$INTERPRETER_SYSTEM_PROMPT

[INPUT_COMMAND]
Nation: $nationId ($leaderTitle) | Current Tech Tier: $currentTechTier
Directive: "$playerDirective""""
    }

    fun isWithinTokenBudget(prompt: String): Boolean {
        // Must stay under 250 tokens budget
        return SystemPromptBuilder.estimateTokenCount(prompt) <= 250
    }
}
