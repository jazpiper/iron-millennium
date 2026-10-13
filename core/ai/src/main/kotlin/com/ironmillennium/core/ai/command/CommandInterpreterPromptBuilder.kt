package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.TokenCounter

/**
 * Builds the specialized system and user prompt for player free-text command interpretation.
 * Conforms to docs/AI_PROMPT_ENGINEERING.md §9.3 (< 250 tokens). The money cap is GDP-relative, so only clamping enforces it.
 */
object CommandInterpreterPromptBuilder {

    const val TOKEN_BUDGET: Int = 250

    const val INTERPRETER_SYSTEM_PROMPT: String = """You are the Cabinet Reality Filter for 'Iron Millennium'. Turn the leader's free-text command into realistic policy. Write in Korean.
[Realism Laws]
1. Time: advanced weapons need 5-15 years of R&D and billions; never months.
2. Treaties: rogue acts (nuclear breakout, attacking allies) bring sanctions and isolation.
3. Bureaucracy: turn grand orders into multi-year programs (ADAPTED_PROJECT) or reject with advice (REJECTED_IMPOSSIBLE).
[Dispositions]
APPROVED_DIRECT | ADAPTED_PROJECT | REJECTED_IMPOSSIBLE | COUNTER_EFFECT | POLICY_PROHIBITED
[Caps] stability ±${DirectiveLimiter.STABILITY_CAP}, PP ±${DirectiveLimiter.POLITICAL_POWER_CAP}"""

    fun buildPrompt(
        playerDirective: String,
        nationId: String = "KOR",
        leaderTitle: String = "대통령",
        currentTechTier: Int = 1
    ): PromptParts = PromptParts(
        stablePrefix = INTERPRETER_SYSTEM_PROMPT,
        dynamicSuffix = """
[CMD] $nationId $leaderTitle Tier$currentTechTier: "$playerDirective""""
    )

    fun isWithinTokenBudget(prompt: PromptParts, counter: TokenCounter = TokenCounter.HEURISTIC): Boolean =
        counter.count(prompt.stablePrefix) + counter.count(prompt.dynamicSuffix) <= TOKEN_BUDGET
}
