package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.SaveGameRecord
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.TurnClock

/**
 * Detailed metadata of a save game slot for Situation Room persistence listings.
 * Slot 0 = autosave, 1..10 = manual, 11..13 = read-only act checkpoints (docs/DATABASE_SCHEMA.md).
 */
data class SaveSlotMetadata(
    val slotId: Int,
    val saveName: String,
    val savedAtTimestamp: Long,
    val nationCode: String,
    val turnNumber: Int,
    val defconLevel: Int,
    val treasuryBillions: Double,
    val domesticStability: Double,
    /** Saved session phase; a halted phase opens the scorecard on load. Only set by single-slot lookups. */
    val phase: SessionPhase = SessionPhase.CAMPAIGN
) {
    val isAutosave: Boolean get() = slotId == SaveGameRecord.AUTOSAVE_SLOT
    val isReadOnly: Boolean get() = isReadOnlySlot(slotId)
    val currentTurn: Int get() = turnNumber
    val dateFormatted: String get() = TurnClock.dotted(turnNumber)
    val timestampFormatted: String get() {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
        return sdf.format(java.util.Date(savedAtTimestamp))
    }

    companion object {
        const val MAX_SLOT_ID = SaveGameRecord.MAX_SLOT_ID

        fun isReadOnlySlot(slotId: Int): Boolean = slotId in SaveGameRecord.ACT_CHECKPOINT_SLOTS
    }
}

/**
 * Controller API contract for slot 0..13 save/load management (manual saves only into 1..10).
 */
interface SaveLoadControllerApi {
    fun listSaveSlots(): List<SaveSlotMetadata>
    fun saveSession(slotId: Int, saveName: String): Boolean
    fun loadSession(slotId: Int): Boolean
    fun deleteSession(slotId: Int): Boolean
}
