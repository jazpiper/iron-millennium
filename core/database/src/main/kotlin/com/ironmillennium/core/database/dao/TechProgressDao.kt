package com.ironmillennium.core.database.dao

import com.ironmillennium.core.database.model.TechProgressRecord
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.update
import java.sql.Connection
import java.sql.ResultSet

internal class TechProgressDao(private val conn: Connection) {

    fun upsertAll(tech: List<TechProgressRecord>) {
        if (tech.isEmpty()) return
        conn.prepareStatement(
            """
            INSERT INTO tech_progress (
                slot_id, nation_id, tech_tier, research_slots_unlocked, active_projects_json, unlocked_techs_json, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(slot_id, nation_id) DO UPDATE SET
                tech_tier=excluded.tech_tier,
                research_slots_unlocked=excluded.research_slots_unlocked,
                active_projects_json=excluded.active_projects_json,
                unlocked_techs_json=excluded.unlocked_techs_json,
                updated_at=excluded.updated_at
            """.trimIndent()
        ).use { ps ->
            for (t in tech) {
                ps.setInt(1, t.slotId)
                ps.setString(2, t.nationId)
                ps.setInt(3, t.techTier)
                ps.setInt(4, t.researchSlotsUnlocked)
                ps.setString(5, t.activeProjectsJson)
                ps.setString(6, t.unlockedTechsJson)
                ps.setLong(7, t.updatedAt)
                ps.addBatch()
            }
            ps.executeBatch()
        }
    }

    fun selectBySlot(slotId: Int): List<TechProgressRecord> =
        conn.queryList("SELECT * FROM tech_progress WHERE slot_id = ?", { it.setInt(1, slotId) }, ::read)

    fun deleteBySlot(slotId: Int) {
        conn.update("DELETE FROM tech_progress WHERE slot_id = ?") { it.setInt(1, slotId) }
    }

    private fun read(rs: ResultSet) = TechProgressRecord(
        slotId = rs.getInt("slot_id"),
        nationId = rs.getString("nation_id"),
        techTier = rs.getInt("tech_tier"),
        researchSlotsUnlocked = rs.getInt("research_slots_unlocked"),
        activeProjectsJson = rs.getString("active_projects_json"),
        unlockedTechsJson = rs.getString("unlocked_techs_json"),
        updatedAt = rs.getLong("updated_at")
    )
}
