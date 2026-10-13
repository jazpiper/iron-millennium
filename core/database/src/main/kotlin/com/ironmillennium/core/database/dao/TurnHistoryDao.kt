package com.ironmillennium.core.database.dao

import com.ironmillennium.core.database.model.TurnHistoryRecord
import com.ironmillennium.core.database.sqlite.FlagsJson
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.queryOne
import com.ironmillennium.core.database.sqlite.setStringOrNull
import com.ironmillennium.core.database.sqlite.update
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Statement

internal class TurnHistoryDao(private val conn: Connection) {

    /** Plain insert; (slot_id, turn_number) is unique, so callers replace or truncate first. */
    fun insert(h: TurnHistoryRecord): Long = conn.prepareStatement(
        """
        INSERT INTO turn_histories (
            slot_id, turn_number, year, month, world_news, previous_turn_eval,
            active_crisis_id, active_crisis_title, selected_choice_id,
            selected_choice_label, applied_modifiers_json, event_flags_json,
            active_crises_json, custom_player_command, recorded_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent(),
        Statement.RETURN_GENERATED_KEYS
    ).use { ps ->
        ps.setInt(1, h.slotId)
        ps.setInt(2, h.turnNumber)
        ps.setInt(3, h.year)
        ps.setInt(4, h.month)
        ps.setString(5, h.worldNews)
        ps.setString(6, h.previousTurnEval)
        ps.setStringOrNull(7, h.activeCrisisId)
        ps.setStringOrNull(8, h.activeCrisisTitle)
        ps.setStringOrNull(9, h.selectedChoiceId)
        ps.setStringOrNull(10, h.selectedChoiceLabel)
        ps.setStringOrNull(11, h.appliedModifiersJson)
        ps.setString(12, FlagsJson.encode(h.eventFlags))
        ps.setString(13, h.activeCrisesJson ?: "[]")
        ps.setStringOrNull(14, h.customPlayerCommand)
        ps.setLong(15, h.recordedAt)
        ps.executeUpdate()
        ps.generatedKeys.use { rs -> if (rs.next()) rs.getLong(1) else 0L }
    }

    fun selectBySlot(slotId: Int): List<TurnHistoryRecord> = conn.queryList(
        "SELECT * FROM turn_histories WHERE slot_id = ? ORDER BY turn_number ASC", { it.setInt(1, slotId) }, ::read
    )

    fun select(slotId: Int, turnNumber: Int): TurnHistoryRecord? = conn.queryOne(
        "SELECT * FROM turn_histories WHERE slot_id = ? AND turn_number = ?",
        { it.setInt(1, slotId); it.setInt(2, turnNumber) },
        ::read
    )

    fun deleteBySlot(slotId: Int) {
        conn.update("DELETE FROM turn_histories WHERE slot_id = ?") { it.setInt(1, slotId) }
    }

    fun deleteTurn(slotId: Int, turnNumber: Int) {
        conn.update("DELETE FROM turn_histories WHERE slot_id = ? AND turn_number = ?") {
            it.setInt(1, slotId)
            it.setInt(2, turnNumber)
        }
    }

    fun deleteFromTurn(slotId: Int, turnNumber: Int) {
        conn.update("DELETE FROM turn_histories WHERE slot_id = ? AND turn_number >= ?") {
            it.setInt(1, slotId)
            it.setInt(2, turnNumber)
        }
    }

    fun copy(fromSlot: Int, toSlot: Int) {
        conn.update(
            """
            INSERT INTO turn_histories (
                slot_id, turn_number, year, month, world_news, previous_turn_eval,
                active_crisis_id, active_crisis_title, selected_choice_id,
                selected_choice_label, applied_modifiers_json, event_flags_json,
                active_crises_json, custom_player_command, recorded_at
            )
            SELECT ?, turn_number, year, month, world_news, previous_turn_eval,
                active_crisis_id, active_crisis_title, selected_choice_id,
                selected_choice_label, applied_modifiers_json, event_flags_json,
                active_crises_json, custom_player_command, recorded_at
            FROM turn_histories WHERE slot_id = ? ORDER BY turn_number
            """.trimIndent()
        ) {
            it.setInt(1, toSlot)
            it.setInt(2, fromSlot)
        }
    }

    private fun read(rs: ResultSet) = TurnHistoryRecord(
        historyId = rs.getLong("history_id"),
        slotId = rs.getInt("slot_id"),
        turnNumber = rs.getInt("turn_number"),
        year = rs.getInt("year"),
        month = rs.getInt("month"),
        worldNews = rs.getString("world_news"),
        previousTurnEval = rs.getString("previous_turn_eval"),
        activeCrisisId = rs.getString("active_crisis_id"),
        activeCrisisTitle = rs.getString("active_crisis_title"),
        selectedChoiceId = rs.getString("selected_choice_id"),
        selectedChoiceLabel = rs.getString("selected_choice_label"),
        appliedModifiersJson = rs.getString("applied_modifiers_json"),
        eventFlags = FlagsJson.decode(rs.getString("event_flags_json")),
        activeCrisesJson = rs.getString("active_crises_json"),
        customPlayerCommand = rs.getString("custom_player_command"),
        recordedAt = rs.getLong("recorded_at")
    )
}
