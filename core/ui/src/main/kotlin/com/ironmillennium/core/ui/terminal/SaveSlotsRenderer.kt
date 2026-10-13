package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.session.SaveSlotMetadata
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.fitWidth
import java.util.Locale

/** Renders the SaveSlots screen using the shared [AnsiPalette]. */
internal class SaveSlotsRenderer(private val palette: AnsiPalette) {

    fun render(slots: List<SaveSlotMetadata>): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("        $BOLD[WAR ROOM STRATEGIC ARCHIVES & SAVE SLOTS]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  슬롯  세이브 명칭     국가 Turn/연월       DEFCON     일시   "))
        sb.appendLine("|$BORDER_LINE|")

        val slotsById = slots.associateBy { it.slotId }

        for (i in 0..SaveSlotMetadata.MAX_SLOT_ID) {
            val slot = slotsById[i]
            val slotBadge = when {
                i == 0 -> "[ 0]*"
                SaveSlotMetadata.isReadOnlySlot(i) -> String.format(Locale.US, "[%2d]R", i)
                else -> String.format(Locale.US, "[%2d] ", i)
            }
            if (slot == null || slot.saveName.isBlank()) {
                // Act checkpoint slots stay hidden until the campaign reaches them.
                if (!SaveSlotMetadata.isReadOnlySlot(i)) sb.appendLine(boxLine("  $slotBadge $TEXT_SEC[EMPTY]$RESET"))
            } else {
                val defconColor = defcon(slot.defconLevel)
                val turnStr = String.format(Locale.US, "Turn %2d(%s)", slot.turnNumber, TurnClock.dotted(slot.turnNumber))

                val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", Locale.US)
                val timeStr = sdf.format(java.util.Date(slot.savedAtTimestamp))

                val slotPart = fitWidth(slotBadge, 5)
                val namePart = fitWidth(slot.saveName, 16)
                val nationPart = fitWidth(slot.nationCode, 4)
                val turnPart = fitWidth(turnStr, 14)
                val defconPart = fitWidth("[DEFCON ${slot.defconLevel}]", 10)
                val timePart = fitWidth(timeStr, 11)

                sb.appendLine(
                    boxLine("  $BOLD$slotPart$RESET $namePart $nationPart $turnPart $defconColor$defconPart$RESET $TEXT_SEC$timePart$RESET")
                )
            }
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $CYAN[save <1-10> <name>] 저장$RESET | $RADAR_GREEN[load <0-13>] 불러오기$RESET | [D] 대시보드")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
