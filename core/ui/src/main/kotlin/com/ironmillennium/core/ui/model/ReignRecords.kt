package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.engine.model.TurnSnapshot
import kotlin.math.max

/**
 * Reign records shown past T120 (EXTENDED_RULE_PLAN §3.3), tracked from T1 and kept in session extras.
 * A "peace" turn is one whose engine step ended with the player not at war.
 */
data class ReignRecords(
    val peakGdp: Double = 0.0,
    val peakGdpTurn: Int = 0,
    val peaceStreak: Int = 0,
    val longestPeaceStreak: Int = 0
) {
    fun after(snapshot: TurnSnapshot): ReignRecords {
        val streak = if (snapshot.isAtWar) 0 else peaceStreak + 1
        val newPeak = snapshot.gdp > peakGdp
        return ReignRecords(
            peakGdp = if (newPeak) snapshot.gdp else peakGdp,
            peakGdpTurn = if (newPeak) snapshot.turn else peakGdpTurn,
            peaceStreak = streak,
            longestPeaceStreak = max(longestPeaceStreak, streak)
        )
    }

    companion object {
        /** Saves written before the records existed: rebuilt from the engine history they still carry (≤ 120 turns). */
        fun fromHistory(history: List<TurnSnapshot>): ReignRecords = history.fold(ReignRecords()) { r, s -> r.after(s) }
    }
}

/** The scorecard's extended section: the recent-window re-score ("최근 10년 통치 평가") and the reign records. */
data class ExtendedReign(val windowScorecard: ScorecardResult, val records: ReignRecords)
