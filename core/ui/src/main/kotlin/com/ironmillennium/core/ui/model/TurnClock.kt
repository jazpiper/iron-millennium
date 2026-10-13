package com.ironmillennium.core.ui.model

import java.util.Locale

/** Turn → calendar mapping (turn 1 = 2000.01, one month per turn). */
object TurnClock {
    const val START_YEAR = 2000

    /** Official score freeze point (2009.12); the session may continue past it in the extended phase. */
    const val CAMPAIGN_TURNS = 120

    fun year(turn: Int): Int = START_YEAR + (turn - 1) / 12

    fun month(turn: Int): Int = (turn - 1) % 12 + 1

    fun yearMonth(turn: Int): Pair<Int, Int> = year(turn) to month(turn)

    /** `2000.01` */
    fun dotted(turn: Int): String = String.format(Locale.US, "%04d.%02d", year(turn), month(turn))

    /** `2000년 01월` */
    fun korean(turn: Int): String = String.format(Locale.US, "%04d년 %02d월", year(turn), month(turn))

    /** `Turn 37/120` in the campaign, `연장 2년차 (Turn 133)` after it. */
    fun turnLabel(turn: Int): String =
        if (turn <= CAMPAIGN_TURNS) "Turn $turn/$CAMPAIGN_TURNS"
        else "연장 ${(turn - CAMPAIGN_TURNS - 1) / 12 + 1}년차 (Turn $turn)"
}
