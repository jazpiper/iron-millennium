package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.LettersState
import com.ironmillennium.core.ui.model.PressState
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.wrapText

/** The monthly press and the summit-letter box (NARRATIVE_PLAN §3.4, §3.6), in the 69-column frame. */
internal class PressRenderer(private val palette: AnsiPalette) {

    fun renderPress(state: PressState): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $BOLD[언론 지면] ${state.dateFormatted}$RESET"))
        state.poll?.let { poll -> wrapText(poll, 63).forEach { sb.appendLine(boxLine("  $RADAR_GREEN$it$RESET")) } }
        sb.appendLine("+$BORDER_LINE+")
        if (state.unavailable != null) {
            wrapText("언론 지면을 표시할 수 없습니다: ${state.unavailable}", 63).forEach { sb.appendLine(boxLine("  $it")) }
            sb.appendLine("+$BORDER_LINE+")
        }
        state.articles.forEach { a ->
            val badge = if (a.isAiGenerated) " $CYAN[AI 생성]$RESET" else ""
            sb.appendLine(boxLine("  $AMBER_WARN${a.outlet}$RESET (${a.leaning})$badge"))
            wrapText(a.headline, 63).forEach { sb.appendLine(boxLine("  $BOLD$it$RESET")) }
            wrapText(a.editorial, 61).forEach { sb.appendLine(boxLine("    $TEXT_SEC$it$RESET")) }
            sb.appendLine("+$BORDER_LINE+")
        }
        sb.toString()
    }

    fun renderLetters(state: LettersState): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $BOLD[정상 서한함] ${state.dateFormatted}$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        if (state.unavailable != null) {
            wrapText("정상 서한을 표시할 수 없습니다: ${state.unavailable}", 63).forEach { sb.appendLine(boxLine("  $it")) }
            sb.appendLine("+$BORDER_LINE+")
        } else if (state.letters.isEmpty()) {
            sb.appendLine(boxLine("  이달 도착한 정상 서한이 없습니다."))
            sb.appendLine("+$BORDER_LINE+")
        }
        state.letters.forEach { l ->
            val badge = if (l.isAiGenerated) " $CYAN[AI 생성]$RESET" else ""
            sb.appendLine(boxLine("  $AMBER_WARN${l.title}$RESET · ${l.sender}$badge"))
            sb.appendLine(boxLine("  사안: ${l.action}"))
            wrapText(l.body, 61).forEach { sb.appendLine(boxLine("    $TEXT_SEC$it$RESET")) }
            sb.appendLine("+$BORDER_LINE+")
        }
        sb.toString()
    }
}
