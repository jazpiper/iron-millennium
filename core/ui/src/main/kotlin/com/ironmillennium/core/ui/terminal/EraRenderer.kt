package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.EraChapterState
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.wrapText

/** Era chapters ("역사책", NARRATIVE_PLAN §3.8) in the 69-column frame: the `history` screen and the result screens' block. */
internal class EraRenderer(private val palette: AnsiPalette) {

    /** The `history` screen: chapter [index] of [chapters] and the list to page through. */
    fun render(chapters: List<EraChapterState>, index: Int): String {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        appendChapter(sb, chapters[index], "${index + 1}/${chapters.size}")
        sb.appendLine("|$BORDER_LINE|")
        appendIndex(sb, chapters)
        sb.appendLine("+$BORDER_LINE+")
        return sb.toString()
    }

    /** Heading and paragraphs (a paragraph still being written shows as such); no borders. */
    fun appendChapter(sb: StringBuilder, chapter: EraChapterState, position: String) = with(palette) {
        val badge = if (chapter.paragraphs.any { it.isAiGenerated }) " $CYAN[AI 생성 문단 포함]$RESET" else ""
        sb.appendLine(boxLine("  $BOLD[역사책 ${chapter.title}]$RESET ($position)$badge"))
        sb.appendLine(boxLine("  ${chapter.period}"))
        chapter.paragraphs.forEach { p ->
            val text = p.text ?: "(집필 중… 잠시 뒤 다시 열면 이어서 보입니다)"
            wrapText(text, 63).forEach { sb.appendLine(boxLine("  ${if (p.text == null) TEXT_SEC else ""}$it$RESET")) }
        }
    }

    /** Every chapter's number and period, and how to open one. */
    fun appendIndex(sb: StringBuilder, chapters: List<EraChapterState>) {
        val list = chapters.joinToString(" · ") { "제${it.number}장 ${it.period}" }
        wrapText("역사책 목록: $list", 63).forEach { sb.appendLine(boxLine("  $it")) }
        sb.appendLine(boxLine("  ${palette.RADAR_GREEN}[history N] N번째 장 열람 (역사 N)${palette.RESET}"))
    }
}
