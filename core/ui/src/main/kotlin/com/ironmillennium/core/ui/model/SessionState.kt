package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.ScorecardResult

/**
 * Top-level session state and navigation controller model.
 */
enum class WarRoomScreenView {
    DASHBOARD,
    BRIEFING,
    CRISIS_MODAL,
    COMMAND_CONSOLE,
    SCORECARD
}

data class SessionState(
    val activeView: WarRoomScreenView = WarRoomScreenView.BRIEFING,
    val currentTurn: Int = 1,
    val maxTurns: Int = 120,
    val playerNationId: String = "KOR",
    val playerNationName: String = "대한민국",
    val playerLeaderName: String = "김대중",
    val isGameOver: Boolean = false,
    val finalScorecard: ScorecardResult? = null,
    val turnsCompleted: Int = 0,
    val totalDirectivesIssued: Int = 0,
    val totalCrisesResolved: Int = 0,
    val totalBlackSwansEncountered: Int = 0,
    val eventFlags: Set<String> = emptySet()
)
