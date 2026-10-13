package com.ironmillennium.core.database.dao

import com.ironmillennium.core.database.model.NationStateRecord
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.update
import java.sql.Connection
import java.sql.ResultSet

internal class NationStateDao(private val conn: Connection) {

    fun upsertAll(nations: List<NationStateRecord>) {
        if (nations.isEmpty()) return
        conn.prepareStatement(
            """
            INSERT INTO nation_states (
                slot_id, nation_id, nation_name, leader_name, ideology,
                defcon_level, tension_index, military_readiness,
                resources_json, economy_json, military_json, domestic_json,
                intelligence_json, diplomacy_json, is_player, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(slot_id, nation_id) DO UPDATE SET
                nation_name=excluded.nation_name,
                leader_name=excluded.leader_name,
                ideology=excluded.ideology,
                defcon_level=excluded.defcon_level,
                tension_index=excluded.tension_index,
                military_readiness=excluded.military_readiness,
                resources_json=excluded.resources_json,
                economy_json=excluded.economy_json,
                military_json=excluded.military_json,
                domestic_json=excluded.domestic_json,
                intelligence_json=excluded.intelligence_json,
                diplomacy_json=excluded.diplomacy_json,
                is_player=excluded.is_player,
                updated_at=excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            for (n in nations) {
                ps.setInt(1, n.slotId)
                ps.setString(2, n.nationId)
                ps.setString(3, n.nationName)
                ps.setString(4, n.leaderName)
                ps.setString(5, n.ideology)
                ps.setInt(6, n.defconLevel)
                ps.setDouble(7, n.tensionIndex)
                ps.setInt(8, n.militaryReadiness)
                ps.setString(9, n.resourcesJson)
                ps.setString(10, n.economyJson)
                ps.setString(11, n.militaryJson)
                ps.setString(12, n.domesticJson)
                ps.setString(13, n.intelligenceJson)
                ps.setString(14, n.diplomacyJson)
                ps.setInt(15, if (n.isPlayer) 1 else 0)
                ps.setLong(16, n.updatedAt)
                ps.addBatch()
            }
            ps.executeBatch()
        }
    }

    fun selectBySlot(slotId: Int): List<NationStateRecord> =
        conn.queryList("SELECT * FROM nation_states WHERE slot_id = ?", { it.setInt(1, slotId) }, ::read)

    fun deleteBySlot(slotId: Int) {
        conn.update("DELETE FROM nation_states WHERE slot_id = ?") { it.setInt(1, slotId) }
    }

    private fun read(rs: ResultSet) = NationStateRecord(
        slotId = rs.getInt("slot_id"),
        nationId = rs.getString("nation_id"),
        nationName = rs.getString("nation_name"),
        leaderName = rs.getString("leader_name"),
        ideology = rs.getString("ideology"),
        defconLevel = rs.getInt("defcon_level"),
        tensionIndex = rs.getDouble("tension_index"),
        militaryReadiness = rs.getInt("military_readiness"),
        resourcesJson = rs.getString("resources_json"),
        economyJson = rs.getString("economy_json"),
        militaryJson = rs.getString("military_json"),
        domesticJson = rs.getString("domestic_json"),
        intelligenceJson = rs.getString("intelligence_json"),
        diplomacyJson = rs.getString("diplomacy_json"),
        isPlayer = rs.getInt("is_player") == 1,
        updatedAt = rs.getLong("updated_at")
    )
}
