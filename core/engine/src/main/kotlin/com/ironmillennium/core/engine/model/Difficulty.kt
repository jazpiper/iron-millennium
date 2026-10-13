package com.ironmillennium.core.engine.model

/**
 * Difficulty profile (PLAYER_EXPERIENCE.md §2). Rules never change, only multipliers: [eventSeverityMul] scales the
 * harmful side of crisis choice deltas, [shockMul] the scheduled global shocks. NORMAL is the calibrated balance.
 */
enum class Difficulty(val labelKo: String, val eventSeverityMul: Double, val shockMul: Double) {
    EASY("쉬움", 0.6, 0.7),
    NORMAL("보통", 1.0, 1.0),
    HARD("어려움", 1.4, 1.3);

    companion object {
        /** Case-insensitive `easy|normal|hard`; null for anything else. */
        fun parse(text: String): Difficulty? = entries.firstOrNull { it.name.equals(text.trim(), ignoreCase = true) }
    }
}
