package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import java.util.Locale

/** Renders the Scorecard screen using the shared [AnsiPalette]. */
internal class ScorecardRenderer(private val palette: AnsiPalette) {

    /**
     * [turn] = turns completed; past T120 the official (T120-frozen) grade is shown with the extended reign length.
     * Grade thresholds are the same on every difficulty; [difficulty] is shown next to the grade.
     */
    fun render(result: ScorecardResult, turn: Int, phase: SessionPhase, difficulty: Difficulty): String = with(palette) {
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
        val reign = if (turn > TurnClock.CAMPAIGN_TURNS) {
            "공식 평가 T${TurnClock.CAMPAIGN_TURNS} 확정 · 연장 통치 ${turn - TurnClock.CAMPAIGN_TURNS}턴"
        } else {
            "세션 완주: $turn/${TurnClock.CAMPAIGN_TURNS} 턴"
        }
        // Two lines: reign + difficulty on one 67-column line would cut the grade title.
        sb.appendLine(boxLine("  $reign | 난이도: ${difficulty.labelKo}"))
        sb.appendLine(boxLine("  최종 통치 평가: $gradeColor$BOLD${result.grade} 등급$RESET ($BOLD${result.title}$RESET)"))
        sb.appendLine(boxLine("  ${gradeMeaning(result.grade)}"))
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
        if (phase == SessionPhase.CAMPAIGN_COMPLETE) {
            sb.appendLine(boxLine("  $RADAR_GREEN[continue] 계속 통치 (2010년~, 대체 역사)  [retire] 은퇴하고 기록 보관$RESET"))
        } else {
            sb.appendLine(boxLine("  $RADAR_GREEN[ENTER] 세션 종료 및 기록 보관$RESET"))
        }
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }

    // One-line grade definitions from GDD.md §8.2 (strict grading: default play centres on B).
    private fun gradeMeaning(grade: HistoryGrade): String = when (grade) {
        HistoryGrade.S -> "경제·군사·사회·외교를 모두 이룬 전설적 지도자"
        HistoryGrade.A -> "심각한 위기를 극복하고 국가 위상을 끌어올린 지도자"
        HistoryGrade.B -> "큰 실책 없이 현상과 안보를 지킨 현실주의자"
        HistoryGrade.C -> "체제는 지켰으나 성장이 정체된 과도기 정권"
        HistoryGrade.D -> "분열과 부채를 남기고 국민의 심판을 받은 정권"
    }
}
