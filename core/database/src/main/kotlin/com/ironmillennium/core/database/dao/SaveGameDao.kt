package com.ironmillennium.core.database.dao

import com.ironmillennium.core.database.model.SaveGameRecord
import com.ironmillennium.core.database.model.SaveSlotSummary
import com.ironmillennium.core.database.model.StateSerialization
import com.ironmillennium.core.database.sqlite.FlagsJson
import com.ironmillennium.core.database.sqlite.getIntOrNull
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.queryOne
import com.ironmillennium.core.database.sqlite.setStringOrNull
import com.ironmillennium.core.database.sqlite.update
import java.sql.Connection
import java.sql.ResultSet

internal class SaveGameDao(private val conn: Connection) {

    /**
     * Upserts in place. Never INSERT OR REPLACE: the implicit delete would cascade into turn_histories.
     * Stored play time is `save.playTimeSeconds + additionalPlayTimeSeconds`.
     */
    fun upsert(save: SaveGameRecord, additionalPlayTimeSeconds: Long) {
        conn.update(
            """
            INSERT INTO save_games (
                slot_id, save_name, current_year, current_month, current_turn,
                player_nation_id, player_nation_name, player_leader, ideology,
                difficulty, engine_mode, event_flags_json, play_time_seconds,
                created_at, updated_at, screenshot_path,
                world_state_json, resolved_event_ids_json, session_extras_json
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(slot_id) DO UPDATE SET
                save_name=excluded.save_name,
                current_year=excluded.current_year,
                current_month=excluded.current_month,
                current_turn=excluded.current_turn,
                player_nation_id=excluded.player_nation_id,
                player_nation_name=excluded.player_nation_name,
                player_leader=excluded.player_leader,
                ideology=excluded.ideology,
                difficulty=excluded.difficulty,
                engine_mode=excluded.engine_mode,
                event_flags_json=excluded.event_flags_json,
                play_time_seconds=excluded.play_time_seconds,
                updated_at=excluded.updated_at,
                screenshot_path=excluded.screenshot_path,
                world_state_json=excluded.world_state_json,
                resolved_event_ids_json=excluded.resolved_event_ids_json,
                session_extras_json=excluded.session_extras_json
            """.trimIndent()
        ) { ps ->
            ps.setInt(1, save.slotId)
            ps.setString(2, save.saveName)
            ps.setInt(3, save.currentYear)
            ps.setInt(4, save.currentMonth)
            ps.setInt(5, save.currentTurn)
            ps.setString(6, save.playerNationId)
            ps.setString(7, save.playerNationName)
            ps.setString(8, save.playerLeader)
            ps.setString(9, save.ideology)
            ps.setString(10, save.difficulty)
            ps.setString(11, save.engineMode)
            ps.setString(12, FlagsJson.encode(save.eventFlags))
            ps.setLong(13, save.playTimeSeconds + additionalPlayTimeSeconds)
            ps.setLong(14, save.createdAt)
            ps.setLong(15, save.updatedAt)
            ps.setStringOrNull(16, save.screenshotPath)
            ps.setStringOrNull(17, save.worldStateJson)
            ps.setStringOrNull(18, save.resolvedEventIdsJson)
            ps.setStringOrNull(19, save.sessionExtrasJson)
        }
    }

    fun select(slotId: Int): SaveGameRecord? =
        conn.queryOne("SELECT * FROM save_games WHERE slot_id = ?", { it.setInt(1, slotId) }, ::read)

    fun exists(slotId: Int): Boolean =
        conn.queryOne("SELECT 1 FROM save_games WHERE slot_id = ?", { it.setInt(1, slotId) }) { true } ?: false

    /** Rows that fail to decode (corrupt or hand-edited) are skipped rather than failing the whole list. */
    fun selectAll(): List<SaveGameRecord> =
        conn.queryList("SELECT * FROM save_games ORDER BY updated_at DESC") { rs -> runCatching { read(rs) }.getOrNull() }
            .filterNotNull()

    /** JSON money/stability are parsed in Kotlin (no json_extract: JSON1 is not guaranteed on old Android). */
    fun selectSummaries(): List<SaveSlotSummary> = conn.queryList(
        """
        SELECT s.slot_id, s.save_name, s.updated_at, s.player_nation_id, s.player_nation_name,
               s.current_turn, s.current_year, s.current_month,
               n.defcon_level, n.resources_json, n.domestic_json
        FROM save_games s
        LEFT JOIN nation_states n ON n.slot_id = s.slot_id AND n.nation_id = s.player_nation_id
        ORDER BY s.slot_id
        """.trimIndent()
    ) { rs ->
        runCatching {
            val (treasury, stability) =
                StateSerialization.extractTreasuryAndStability(rs.getString("resources_json"), rs.getString("domestic_json"))
            SaveSlotSummary(
                slotId = rs.getInt("slot_id"),
                saveName = rs.getString("save_name"),
                updatedAt = rs.getLong("updated_at"),
                playerNationId = rs.getString("player_nation_id"),
                playerNationName = rs.getString("player_nation_name"),
                currentTurn = rs.getInt("current_turn"),
                currentYear = rs.getInt("current_year"),
                currentMonth = rs.getInt("current_month"),
                defconLevel = rs.getIntOrNull("defcon_level"),
                treasury = treasury,
                stability = stability
            )
        }.getOrNull()
    }.filterNotNull()

    fun delete(slotId: Int) {
        conn.update("DELETE FROM save_games WHERE slot_id = ?") { it.setInt(1, slotId) }
    }

    private fun read(rs: ResultSet) = SaveGameRecord(
        slotId = rs.getInt("slot_id"),
        saveName = rs.getString("save_name"),
        currentYear = rs.getInt("current_year"),
        currentMonth = rs.getInt("current_month"),
        currentTurn = rs.getInt("current_turn"),
        playerNationId = rs.getString("player_nation_id"),
        playerNationName = rs.getString("player_nation_name"),
        playerLeader = rs.getString("player_leader"),
        ideology = rs.getString("ideology"),
        difficulty = rs.getString("difficulty"),
        engineMode = rs.getString("engine_mode"),
        eventFlags = FlagsJson.decode(rs.getString("event_flags_json")),
        playTimeSeconds = rs.getLong("play_time_seconds"),
        createdAt = rs.getLong("created_at"),
        updatedAt = rs.getLong("updated_at"),
        screenshotPath = rs.getString("screenshot_path"),
        worldStateJson = rs.getString("world_state_json"),
        resolvedEventIdsJson = rs.getString("resolved_event_ids_json"),
        sessionExtrasJson = rs.getString("session_extras_json")
    )
}
