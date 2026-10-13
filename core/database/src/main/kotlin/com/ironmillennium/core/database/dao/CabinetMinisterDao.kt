package com.ironmillennium.core.database.dao

import com.ironmillennium.core.database.model.CabinetMinisterRecord
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.update
import java.sql.Connection
import java.sql.ResultSet

internal class CabinetMinisterDao(private val conn: Connection) {

    fun upsertAll(cabinet: List<CabinetMinisterRecord>) {
        if (cabinet.isEmpty()) return
        conn.prepareStatement(
            """
            INSERT INTO cabinet_ministers (
                slot_id, nation_id, minister_id, name, role, loyalty, persona_seed, faction, dissent_level, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(slot_id, nation_id, minister_id) DO UPDATE SET
                name=excluded.name,
                role=excluded.role,
                loyalty=excluded.loyalty,
                persona_seed=excluded.persona_seed,
                faction=excluded.faction,
                dissent_level=excluded.dissent_level,
                updated_at=excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            for (c in cabinet) {
                ps.setInt(1, c.slotId)
                ps.setString(2, c.nationId)
                ps.setString(3, c.ministerId)
                ps.setString(4, c.name)
                ps.setString(5, c.role)
                ps.setInt(6, c.loyalty)
                ps.setString(7, c.personaSeed)
                ps.setString(8, c.faction)
                ps.setInt(9, c.dissentLevel)
                ps.setLong(10, c.updatedAt)
                ps.addBatch()
            }
            ps.executeBatch()
        }
    }

    fun selectBySlot(slotId: Int): List<CabinetMinisterRecord> =
        conn.queryList("SELECT * FROM cabinet_ministers WHERE slot_id = ?", { it.setInt(1, slotId) }, ::read)

    fun deleteBySlot(slotId: Int) {
        conn.update("DELETE FROM cabinet_ministers WHERE slot_id = ?") { it.setInt(1, slotId) }
    }

    private fun read(rs: ResultSet) = CabinetMinisterRecord(
        slotId = rs.getInt("slot_id"),
        nationId = rs.getString("nation_id"),
        ministerId = rs.getString("minister_id"),
        name = rs.getString("name"),
        role = rs.getString("role"),
        loyalty = rs.getInt("loyalty"),
        personaSeed = rs.getString("persona_seed"),
        faction = rs.getString("faction"),
        dissentLevel = rs.getInt("dissent_level"),
        updatedAt = rs.getLong("updated_at")
    )
}
