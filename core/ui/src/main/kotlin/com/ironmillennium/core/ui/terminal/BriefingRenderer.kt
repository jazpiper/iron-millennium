package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.fitWidth
import com.ironmillennium.core.ui.terminal.TerminalText.visibleWidth
import com.ironmillennium.core.ui.terminal.TerminalText.wrapText

/** Renders the Briefing screen using the shared [AnsiPalette]. */
internal class BriefingRenderer(private val palette: AnsiPalette) {

    fun render(state: BriefingReportState): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        val folderPart = "  [FOLDER: ${fitWidth(state.folderCode, 26)}]"
        val audioPart = "[AUDIO: ■ ON]"
        val spaceHdr = maxOf(1, 65 - visibleWidth(folderPart) - visibleWidth(audioPart))
        sb.appendLine(
            boxLine("  $BOLD[FOLDER: ${fitWidth(state.folderCode, 26)}]$RESET${" ".repeat(spaceHdr)}$RADAR_GREEN[AUDIO: ■ ON]$RESET")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $CRIMSON$BOLD${state.classificationLabel}$RESET"))
        sb.appendLine(boxLine("  $BOLD${state.title}$RESET (${state.dateFormatted})"))
        sb.appendLine(boxLine("  분석관 성향: $AMBER_WARN${state.personaDisplayName}$RESET (${state.personaSeed})"))
        sb.appendLine("|$BORDER_LINE|")

        val aiBadge = if (state.isAiGenerated) " $CYAN[AI 생성]$RESET" else ""
        sb.appendLine(boxLine("  $AMBER_WARN$BOLD[1] 세계 정세 및 나비효과 (World News Briefing)$RESET$aiBadge"))
        wrapText(state.worldNews, 60).forEach { line ->
            sb.appendLine(boxLine("  █ $line"))
        }
        sb.appendLine(boxLine(""))

        sb.appendLine(boxLine("  $RADAR_GREEN$BOLD[2] 지난달 통치 명령 사후 감사 (Declassified Audit)$RESET"))
        // One marker per notice: session notices already start with "- ", and wrapped continuations are indented.
        state.previousTurnAudit.lines().filter { it.isNotBlank() }.forEach { notice ->
            wrapText(notice.removePrefix("- "), 60).forEachIndexed { i, line ->
                sb.appendLine(boxLine(if (i == 0) "  - $line" else "    $line"))
            }
        }

        if (state.betrayalHazardWarning != null) {
            sb.appendLine(boxLine(""))
            sb.appendLine(boxLine("  $DEFCON_RED$BOLD[!] 막후 외교 배신 및 기밀 감청 경보$RESET"))
            wrapText(state.betrayalHazardWarning, 60).forEach { line ->
                sb.appendLine(boxLine("  $DEFCON_RED★ $line$RESET"))
            }
        }

        sb.appendLine(boxLine(""))
        sb.appendLine(boxLine("                $CYAN[ SEAL: ${state.sealLabel} ]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            if (state.isSigned) {
                boxLine("  $RADAR_GREEN[ 통치권자 서명 및 결재 완료 ]$RESET               [D] 대시보드 복귀")
            } else {
                boxLine("  $BOLD$RADAR_GREEN[S] 통치권자 열람 완료 및 결재 서명$RESET             [D] 대시보드 복귀")
            }
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
