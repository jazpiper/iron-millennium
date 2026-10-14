package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.fitWidth
import com.ironmillennium.core.ui.terminal.TerminalText.visibleWidth
import com.ironmillennium.core.ui.terminal.TerminalText.wrapText

/** Renders the CrisisModal screen using the shared [AnsiPalette]. */
internal class CrisisModalRenderer(private val palette: AnsiPalette) {

    fun render(state: CrisisModalState?): String =
        if (state == null) renderStandby() else renderModal(state)

    private fun renderStandby(): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("       $RADAR_GREEN[STATUS: NORMAL] 현재 대기 중인 긴급 돌발 위기 없음$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  국정 전반에 즉각적인 안보/경제 돌발 사태가 보고되지 않았습니다."))
        sb.appendLine(boxLine("  상황판([D]) 및 국정 콘솔([3])에서 정책을 점검하고 [N] 턴을 진행하십시오."))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  [D] 대시보드 복귀                           [N] 차기 턴 진행"))
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }

    private fun renderModal(state: CrisisModalState): String = with(palette) {
        val alertColor = if (state.isBlackSwan) DEFCON_RED else AMBER_WARN
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        val alertPart = fitWidth(state.alertHeader, 50)
        val defconPart = "[DEFCON ${state.defconLevel}]"
        val spacesAlert = maxOf(1, 65 - 2 - visibleWidth(alertPart) - visibleWidth(defconPart))
        sb.appendLine(
            boxLine("  $alertColor$BOLD$alertPart$RESET${" ".repeat(spacesAlert)}$defconPart")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  [RECON FOOTAGE: $CYAN● REC 00:24:11$RESET] 배너: ${fitWidth(state.imageFallbackKey ?: "", 26)}")
        )
        val catStr = fitWidth(state.category, 6)
        val prefix = "  카테고리: [$catStr] | 발생: ${state.dateFormatted} | "
        val availTitle = maxOf(10, 65 - visibleWidth(prefix))
        val titleStr = fitWidth(state.title, availTitle)
        sb.appendLine(
            boxLine("  카테고리: $AMBER_WARN[$catStr]$RESET | 발생: ${state.dateFormatted} | $BOLD$titleStr$RESET")
        )
        sb.appendLine(boxLine("  내용:"))
        wrapText(state.description, 60).forEach { line ->
            sb.appendLine(boxLine("    $line"))
        }
        sb.appendLine("+$BORDER_LINE+")
        if (state.advisors.isNotEmpty()) {
            sb.appendLine(boxLine("  $BOLD[참모 토론]$RESET"))
            state.advisors.forEach { a ->
                val badge = if (a.isAiGenerated) " $CYAN[AI 생성]$RESET" else ""
                sb.appendLine(boxLine("  ${a.speaker} → ${a.optionKey}$badge"))
                wrapText(a.text, 60).forEach { sb.appendLine(boxLine("    $TEXT_SEC$it$RESET")) }
            }
            sb.appendLine("+$BORDER_LINE+")
        } else if (state.advisorsUnavailable != null) {
            wrapText("[참모 토론] 표시할 수 없습니다: ${state.advisorsUnavailable}", 63).forEach { sb.appendLine(boxLine("  $it")) }
            sb.appendLine("+$BORDER_LINE+")
        }

        state.choices.forEach { choice ->
            val selMark = if (choice.choiceId == state.selectedChoiceId) "$RADAR_GREEN[선택됨]$RESET " else ""
            sb.appendLine(boxLine("  $BOLD${choice.optionKey}$RESET $selMark${choice.label}"))
            sb.appendLine(boxLine("    >> 효과: ${choice.expectedImpact}"))
            if (choice.ministerQuip != null) {
                sb.appendLine(boxLine("    >> $TEXT_SEC${choice.ministerQuip}$RESET"))
            }

            // Diff chips line
            val chipsStr = choice.diffChips.joinToString("  ") { chip ->
                val cColor = if (chip.isPositive) RADAR_GREEN else DEFCON_RED
                "[$cColor${chip.label} ${chip.deltaFormatted}${chip.unit}$RESET]"
            }
            if (chipsStr.isNotBlank()) {
                sb.appendLine(boxLine("    >> $chipsStr"))
            }
            sb.appendLine(boxLine("    >> ${choice.costSummary}"))
            sb.appendLine("|$BORDER_LINE|")
        }

        sb.appendLine(
            boxLine("  $CYAN[A/B/C/D] 선택지 번호 입력 결단$RESET             [D] 대시보드 복귀")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
