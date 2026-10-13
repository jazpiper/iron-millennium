package com.ironmillennium.core.database.dao

import com.ironmillennium.core.database.model.TurnHistoryRecord
import com.ironmillennium.core.database.sqlite.FlagsJson
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.queryOne
import com.ironmillennium.core.database.sqlite.setStringOrNull
import com.ironmillennium.core.database.sqlite.update
import org.json.JSONArray
import org.json.JSONObject
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Statement

/**
 * `event_flags_json` is either a full array (legacy rows, rebased rows) or `{"added":[...]}`, the flags added since
 * the slot's previous row; reads always return the cumulative list.
 */
internal class TurnHistoryDao(private val conn: Connection) {

    /** Inserts [h] after the slot's earlier rows; callers truncate turns >= [TurnHistoryRecord.turnNumber] first. */
    fun append(h: TurnHistoryRecord): Long {
        val previous = cumulativeFlags(h.slotId, belowTurn = h.turnNumber).lastOrNull()?.second.orEmpty()
        return insert(h, encodeFlags(h.eventFlags, previous))
    }

    /** Replaces the (slot, turn) row; the next row is rebased to a full array because its predecessor changed. */
    fun replace(h: TurnHistoryRecord): Long {
        val chain = cumulativeFlags(h.slotId)
        val previous = chain.lastOrNull { it.first < h.turnNumber }?.second.orEmpty()
        val next = chain.firstOrNull { it.first > h.turnNumber }
        deleteTurn(h.slotId, h.turnNumber)
        val id = insert(h, encodeFlags(h.eventFlags, previous))
        next?.let { (turn, flags) -> setFlagsJson(h.slotId, turn, FlagsJson.encode(flags)) }
        return id
    }

    /** Keeps the newest [keep] rows of the slot; the oldest kept row is rebased to its full flag set. */
    fun pruneToRecent(slotId: Int, keep: Int) {
        val count = conn.queryOne("SELECT COUNT(*) FROM turn_histories WHERE slot_id = ?", { it.setInt(1, slotId) }) { it.getInt(1) } ?: 0
        if (count <= keep) return
        val (oldestKept, flags) = cumulativeFlags(slotId)[count - keep]
        conn.update("DELETE FROM turn_histories WHERE slot_id = ? AND turn_number < ?") {
            it.setInt(1, slotId)
            it.setInt(2, oldestKept)
        }
        setFlagsJson(slotId, oldestKept, FlagsJson.encode(flags))
    }

    /** (slot_id, turn_number) is unique, so callers replace or truncate first. */
    private fun insert(h: TurnHistoryRecord, flagsJson: String): Long = conn.prepareStatement(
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
        ps.setString(12, flagsJson)
        ps.setString(13, h.activeCrisesJson ?: "[]")
        ps.setStringOrNull(14, h.customPlayerCommand)
        ps.setLong(15, h.recordedAt)
        ps.executeUpdate()
        ps.generatedKeys.use { rs -> if (rs.next()) rs.getLong(1) else 0L }
    }

    fun selectBySlot(slotId: Int): List<TurnHistoryRecord> = withCumulativeFlags(
        conn.queryList("SELECT * FROM turn_histories WHERE slot_id = ? ORDER BY turn_number ASC", { it.setInt(1, slotId) }, ::read)
    )

    fun select(slotId: Int, turnNumber: Int): TurnHistoryRecord? = withCumulativeFlags(
        conn.queryList(
            "SELECT * FROM turn_histories WHERE slot_id = ? AND turn_number <= ? ORDER BY turn_number ASC",
            { it.setInt(1, slotId); it.setInt(2, turnNumber) },
            ::read
        )
    ).lastOrNull()?.takeIf { it.turnNumber == turnNumber }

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

    private fun setFlagsJson(slotId: Int, turnNumber: Int, json: String) {
        conn.update("UPDATE turn_histories SET event_flags_json = ? WHERE slot_id = ? AND turn_number = ?") {
            it.setString(1, json)
            it.setInt(2, slotId)
            it.setInt(3, turnNumber)
        }
    }

    /** (turn, cumulative flags) of the slot's rows below [belowTurn], oldest first. */
    private fun cumulativeFlags(slotId: Int, belowTurn: Int = Int.MAX_VALUE): List<Pair<Int, List<String>>> {
        var flags = emptyList<String>()
        return conn.queryList(
            "SELECT turn_number, event_flags_json FROM turn_histories WHERE slot_id = ? AND turn_number < ? ORDER BY turn_number ASC",
            { it.setInt(1, slotId); it.setInt(2, belowTurn) }
        ) { it.getInt(1) to it.getString(2) }
            .map { (turn, json) -> flags = decodeFlags(json, flags); turn to flags }
    }

    private fun withCumulativeFlags(rows: List<Pair<TurnHistoryRecord, String?>>): List<TurnHistoryRecord> {
        var flags = emptyList<String>()
        return rows.map { (record, json) -> flags = decodeFlags(json, flags); record.copy(eventFlags = flags) }
    }

    private fun read(rs: ResultSet): Pair<TurnHistoryRecord, String?> = TurnHistoryRecord(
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
        activeCrisesJson = rs.getString("active_crises_json"),
        customPlayerCommand = rs.getString("custom_player_command"),
        recordedAt = rs.getLong("recorded_at")
    ) to rs.getString("event_flags_json")

    private companion object {
        const val ADDED_KEY = "added"

        /** A delta only when the list is sorted (as the session writes it) and extends [previous], so reads are exact. */
        fun encodeFlags(flags: List<String>, previous: List<String>): String {
            val distinct = flags.distinct()
            if (distinct != distinct.sorted() || !distinct.containsAll(previous)) return FlagsJson.encode(flags)
            return JSONObject().put(ADDED_KEY, JSONArray(distinct - previous.toSet())).toString()
        }

        fun decodeFlags(json: String?, previous: List<String>): List<String> {
            if (json == null || !json.trimStart().startsWith("{")) return FlagsJson.decode(json)
            val added = runCatching { FlagsJson.fromArray(JSONObject(json).getJSONArray(ADDED_KEY)) }.getOrDefault(emptyList())
            return (previous + added).distinct().sorted()
        }
    }
}
