package com.ironmillennium.core.ui.terminal

/**
 * ANSI escape sequences matching BunkerColors. All codes collapse to empty strings
 * when [enabled] is false so rendered output stays plain text.
 */
class AnsiPalette(val enabled: Boolean = true) {
    val RESET = code("\u001B[0m")
    val BOLD = code("\u001B[1m")
    val DIM = code("\u001B[2m")
    val RADAR_GREEN = code("\u001B[38;2;0;255;102m")
    val AMBER_WARN = code("\u001B[38;2;255;179;0m")
    val ORANGE = code("\u001B[38;2;255;140;0m")
    val DEFCON_RED = code("\u001B[38;2;255;30;39m")
    val CRIMSON = code("\u001B[38;2;198;40;40m")
    val TEXT_PRIMARY = code("\u001B[38;2;224;230;237m")
    val TEXT_SEC = code("\u001B[38;2;140;155;174m")
    val CYAN = code("\u001B[38;2;0;200;255m")
    val BG_NAVY = code("\u001B[48;2;11;17;27m")

    /**
     * DEFCON palette: 5 green, 4 cyan, 3 amber, 2 orange, 1 red.
     */
    fun defcon(level: Int): String = when (level) {
        1 -> DEFCON_RED
        2 -> ORANGE
        3 -> AMBER_WARN
        4 -> CYAN
        else -> RADAR_GREEN
    }

    private fun code(sequence: String): String = if (enabled) sequence else ""
}
