package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import java.util.Locale

/** Renders the Scorecard screen using the shared [AnsiPalette]. */
internal class ScorecardRenderer(private val palette: AnsiPalette) {

    fun render(result: ScorecardResult, turn: Int): String = with(palette) {
        val gradeColor = when (result.grade) {
            HistoryGrade.S -> RADAR_GREEN
            HistoryGrade.A -> CYAN
            HistoryGrade.B -> AMBER_WARN
            HistoryGrade.C -> TEXT_PRIMARY
            HistoryGrade.D -> DEFCON_RED
        }

        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("           $BOLD[10-YEAR HISTORICAL GOVERNANCE SCORECARD]$RESET"))
        sb.appendLine(
            boxLine("  세션 완주: $turn/120 턴 | 최종 통치 평가: $gradeColor$BOLD${result.grade} 등급$RESET ($BOLD${result.title}$RESET)")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  종합 거버넌스 평점: %s%6.1f / 1,000.0 점%s",
                    gradeColor,
                    result.totalScore,
                    RESET
                )
            )
        )
        sb.appendLine("|$BORDER_LINE|")
        sb.appendLine(boxLine("  [5대 평가 영역 세부 채점표]"))
        for ((sub, score) in result.subScores) {
            sb.appendLine(
                boxLine(
                    String.format(Locale.US, "  • %-26s: %6.1f 점", sub, score)
                )
            )
        }
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $RADAR_GREEN[ENTER] 세션 종료 및 기록 보관$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
