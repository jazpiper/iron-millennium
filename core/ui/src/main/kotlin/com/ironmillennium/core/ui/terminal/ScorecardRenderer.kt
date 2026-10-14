package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.session.RegimeTransition
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import java.util.Locale

/** Renders the Scorecard screen using the shared [AnsiPalette]. */
internal class ScorecardRenderer(private val palette: AnsiPalette) {

    private val era = EraRenderer(palette)

    /**
     * [turn] = turns completed; past T120 the official (T120-frozen) grade is shown with the extended reign length,
     * followed by [extended] (recent-window grade and reign records) when given, then the latest of [chapters] and their list.
     * Grade thresholds are the same on every difficulty; [difficulty] is shown next to the grade.
     */
    fun render(
        result: ScorecardResult,
        turn: Int,
        phase: SessionPhase,
        difficulty: Difficulty,
        extended: ExtendedReign? = null,
        chapters: List<EraChapterState> = emptyList()
    ): String = with(palette) {
        val gradeColor = gradeColor(result.grade)
        val pastCampaign = turn > TurnClock.CAMPAIGN_TURNS

        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("           $BOLD[10-YEAR HISTORICAL GOVERNANCE SCORECARD]$RESET"))
        val reign = if (pastCampaign) {
            "공식 평가 T${TurnClock.CAMPAIGN_TURNS} 확정 · 연장 통치 ${turn - TurnClock.CAMPAIGN_TURNS}턴"
        } else {
            "세션 완주: $turn/${TurnClock.CAMPAIGN_TURNS} 턴"
        }
        // Two lines: reign + difficulty on one 67-column line would cut the grade title.
        sb.appendLine(boxLine("  $reign | 난이도: ${difficulty.labelKo}"))
        val gradeLabel = if (pastCampaign) "공식 통치 평가" else "최종 통치 평가"
        sb.appendLine(boxLine("  $gradeLabel: $gradeColor$BOLD${result.grade} 등급$RESET ($BOLD${result.title}$RESET)"))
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
        if (extended != null && pastCampaign) {
            renderExtended(sb, extended, turn)
            sb.appendLine("+$BORDER_LINE+")
        }
        chapters.lastOrNull()?.let { latest ->
            era.appendChapter(sb, latest, "${chapters.size}/${chapters.size}")
            sb.appendLine("|$BORDER_LINE|")
            era.appendIndex(sb, chapters)
            sb.appendLine("+$BORDER_LINE+")
        }
        when (phase) {
            SessionPhase.CAMPAIGN_COMPLETE ->
                sb.appendLine(boxLine("  $RADAR_GREEN[continue] 계속 통치 (2010년~, 대체 역사)  [retire] 은퇴하고 기록 보관$RESET"))
            SessionPhase.EXTENDED ->
                sb.appendLine(boxLine("  $RADAR_GREEN[1] 브리핑으로 복귀  [retire] 은퇴하고 기록 보관$RESET"))
            else -> sb.appendLine(boxLine("  $RADAR_GREEN[ENTER] 세션 종료 및 기록 보관$RESET"))
        }
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }

    /** "최근 10년 통치 평가": the window grade (same formulas over the last 120 turns) and the reign records. */
    private fun AnsiPalette.renderExtended(sb: StringBuilder, extended: ExtendedReign, turn: Int) {
        val window = extended.windowScorecard
        val color = gradeColor(window.grade)
        val from = turn - TurnClock.CAMPAIGN_TURNS + 1
        sb.appendLine(boxLine("  $BOLD[최근 10년 통치 평가]$RESET T$from~T$turn (${TurnClock.dotted(from)}~${TurnClock.dotted(turn)})"))
        sb.appendLine(boxLine("  평가 등급: $color$BOLD${window.grade} 등급$RESET (${window.title})"))
        sb.appendLine(boxLine(String.format(Locale.US, "  평점: %s%.1f%s / 1,000.0 점", color, window.totalScore, RESET)))
        val subs = window.subScores.entries.map { (name, score) -> String.format(Locale.US, "%s %.1f", name, score) }
        sb.appendLine(boxLine("  ${subs.take(3).joinToString(" · ")}"))
        if (subs.size > 3) sb.appendLine(boxLine("  ${subs.drop(3).joinToString(" · ")}"))
        sb.appendLine("|$BORDER_LINE|")

        val records = extended.records
        sb.appendLine(boxLine("  [통치 기록]"))
        sb.appendLine(
            boxLine("  통치 기간: ${span(turn)} (${turn}턴) · 연장 ${span(turn - TurnClock.CAMPAIGN_TURNS)}")
        )
        if (records.peakGdpTurn > 0) {
            sb.appendLine(
                boxLine(
                    String.format(
                        Locale.US, "  최고 GDP: $%,.1fB (%s, T%d)",
                        records.peakGdp / 1e9, TurnClock.dotted(records.peakGdpTurn), records.peakGdpTurn
                    )
                )
            )
        }
        val now = if (records.peaceStreak > 0) "현재 ${records.peaceStreak}턴째 평화" else "현재 전쟁 중"
        sb.appendLine(boxLine("  최장 평화: ${records.longestPeaceStreak}턴 · $now"))
        val capNote = if (records.regimeCrises >= RegimeTransition.MAX_CRISES) ", 다음 붕괴는 종료" else ""
        sb.appendLine(boxLine("  체제 전환 위기: ${records.regimeCrises}회 (최대 ${RegimeTransition.MAX_CRISES}회$capNote)"))
        val amendments = records.governmentChanges.count { it.cause == GovernmentChangeCause.AMENDMENT }
        if (amendments > 0) sb.appendLine(boxLine("  개헌: ${amendments}회 (체제 전환 위기 횟수에 들어가지 않음)"))
        for (change in records.governmentChanges) {
            sb.appendLine(
                boxLine("  · T${change.turn} (${TurnClock.dotted(change.turn)}) ${change.cause.labelKo}: ${change.from.labelKo} → ${change.to.labelKo}, ${change.leader}")
            )
        }
    }

    private fun span(turns: Int): String {
        val years = turns / 12
        val months = turns % 12
        return when {
            years == 0 -> "${months}개월"
            months == 0 -> "${years}년"
            else -> "${years}년 ${months}개월"
        }
    }

    private fun AnsiPalette.gradeColor(grade: HistoryGrade): String = when (grade) {
        HistoryGrade.S -> RADAR_GREEN
        HistoryGrade.A -> CYAN
        HistoryGrade.B -> AMBER_WARN
        HistoryGrade.C -> TEXT_PRIMARY
        HistoryGrade.D -> DEFCON_RED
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
