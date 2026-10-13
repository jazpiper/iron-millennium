package com.ironmillennium.core.ui.terminal

/**
 * Column-width aware text helpers for the 69-column bunker box layout
 * (67 inner columns plus the two border characters). CJK and fullwidth
 * characters count as 2 columns; ANSI color sequences count as 0.
 */
object TerminalText {

    const val BORDER_LINE = "-------------------------------------------------------------------"

    /** Columns available between the left and right border characters. */
    const val INNER_WIDTH = 67

    private const val RESET_SEQUENCE = "\u001B[0m"
    private val ANSI = Regex("\u001B\\[[;\\d]*m")
    private val WS = Regex("\\s+")

    fun charWidth(ch: Char): Int {
        val code = ch.code
        return if (code in 0x1100..0x11FF || code in 0x2E80..0x9FFF ||
            code in 0xAC00..0xD7AF || code in 0xF900..0xFAFF ||
            code in 0xFE30..0xFE4F || code in 0xFF01..0xFF60 ||
            code in 0xFFE0..0xFFE6
        ) 2 else 1
    }

    fun visibleWidth(str: String): Int {
        val stripped = str.replace(ANSI, "")
        var w = 0
        for (ch in stripped) w += charWidth(ch)
        return w
    }

    fun fitWidth(text: String, targetWidth: Int, padRight: Boolean = true): String {
        var currentW = 0
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            if (text[i] == '\u001B') {
                val mIdx = text.indexOf('m', i)
                if (mIdx != -1) {
                    val ansiSeq = text.substring(i, mIdx + 1)
                    if (ANSI.matches(ansiSeq)) {
                        sb.append(ansiSeq)
                        i = mIdx + 1
                        continue
                    }
                }
            }
            val ch = text[i]
            val chW = charWidth(ch)
            if (currentW + chW > targetWidth) {
                if (text.contains("\u001B[") && !sb.endsWith(RESET_SEQUENCE)) {
                    sb.append(RESET_SEQUENCE)
                }
                break
            }
            sb.append(ch)
            currentW += chW
            i++
        }
        val pad = maxOf(0, targetWidth - currentW)
        return if (padRight) sb.toString() + " ".repeat(pad) else " ".repeat(pad) + sb.toString()
    }

    fun boxLine(content: String, padRight: Boolean = true): String {
        val safeContent = if (visibleWidth(content) > INNER_WIDTH) fitWidth(content, INNER_WIDTH, padRight) else content
        val pad = maxOf(0, INNER_WIDTH - visibleWidth(safeContent))
        return if (padRight) "|$safeContent${" ".repeat(pad)}|" else "|${" ".repeat(pad)}$safeContent|"
    }

    fun boxLine(content: String, innerWidth: Int): String {
        val safeContent = if (visibleWidth(content) > innerWidth) fitWidth(content, innerWidth, true) else content
        val pad = maxOf(0, innerWidth - visibleWidth(safeContent))
        return "|$safeContent${" ".repeat(pad)}|"
    }

    fun bar(value: Double, max: Double, barLength: Int): String {
        val clamped = (value / max).coerceIn(0.0, 1.0)
        val filled = (clamped * barLength).toInt()
        val empty = barLength - filled
        return "█".repeat(filled) + "░".repeat(empty)
    }

    fun slider(value: Double, max: Double, barLength: Int): String {
        val clamped = (value / max).coerceIn(0.0, 1.0)
        val pos = (clamped * (barLength - 1)).toInt()
        val sb = StringBuilder()
        for (i in 0 until barLength) {
            if (i == pos) sb.append("●") else sb.append("=")
        }
        return sb.toString()
    }

    fun wrapText(text: String, maxWidth: Int = 60): List<String> {
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<String>()

        for (paragraph in text.split("\n")) {
            val trimmedPara = paragraph.trim()
            if (trimmedPara.isEmpty()) {
                result.add("")
                continue
            }

            var current = StringBuilder()
            var currentWidth = 0

            for (word in trimmedPara.split(WS)) {
                if (word.isEmpty()) continue
                val wordW = visibleWidth(word)

                if (wordW > maxWidth) {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current = StringBuilder()
                        currentWidth = 0
                    }
                    var chunkSb = StringBuilder()
                    var chunkW = 0
                    for (ch in word) {
                        val chW = charWidth(ch)
                        if (chunkW + chW > maxWidth) {
                            result.add(chunkSb.toString())
                            chunkSb = StringBuilder().append(ch)
                            chunkW = chW
                        } else {
                            chunkSb.append(ch)
                            chunkW += chW
                        }
                    }
                    if (chunkSb.isNotEmpty()) {
                        current = chunkSb
                        currentWidth = chunkW
                    }
                } else if (currentWidth + (if (current.isNotEmpty()) 1 else 0) + wordW > maxWidth) {
                    if (current.isNotEmpty()) result.add(current.toString())
                    current = StringBuilder(word)
                    currentWidth = wordW
                } else {
                    if (current.isNotEmpty()) {
                        current.append(" ")
                        currentWidth += 1
                    }
                    current.append(word)
                    currentWidth += wordW
                }
            }
            if (current.isNotEmpty()) result.add(current.toString())
        }
        return result
    }
}
