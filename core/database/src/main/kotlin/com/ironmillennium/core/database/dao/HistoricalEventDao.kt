package com.ironmillennium.core.database.dao

import com.ironmillennium.core.database.model.EventJsonCodec
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.sqlite.getIntOrNull
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.queryOne
import com.ironmillennium.core.database.sqlite.setIntOrNull
import com.ironmillennium.core.database.sqlite.setStringOrNull
import java.sql.Connection
import java.sql.ResultSet

internal class HistoricalEventDao(private val conn: Connection) {

    fun upsertAll(events: List<HistoricalEvent>) {
        if (events.isEmpty()) return
        conn.prepareStatement(
            """
            INSERT OR REPLACE INTO historical_events (
                event_id, trigger_year, trigger_month, target_country, category,
                title, description, choices_json, image_asset_path,
                image_fallback_key, sfx_cue, is_deterministic, precondition_expression
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { ps ->
            for (ev in events) {
                ps.setString(1, ev.id)
                ps.setIntOrNull(2, ev.trigger.year)
                ps.setIntOrNull(3, ev.trigger.month)
                ps.setStringOrNull(4, ev.trigger.targetCountry)
                ps.setString(5, ev.category)
                ps.setString(6, ev.title)
                ps.setString(7, ev.description)
                ps.setString(8, EventJsonCodec.choicesToJson(ev.choices))
                ps.setStringOrNull(9, ev.imageAssetPath)
                ps.setStringOrNull(10, ev.imageFallbackKey)
                ps.setStringOrNull(11, ev.sfxCue)
                ps.setInt(12, if (ev.isDeterministic) 1 else 0)
                ps.setStringOrNull(13, EventJsonCodec.preconditionToJson(ev))
                ps.addBatch()
            }
            ps.executeBatch()
        }
    }

    fun count(): Int = conn.queryOne("SELECT COUNT(*) FROM historical_events") { it.getInt(1) } ?: 0

    /**
     * Mirrors EventRepository.getEventsForTurn: with no [targetCountry] every event matches; with one, global
     * plus that nation's unique events (case-insensitive).
     */
    fun query(year: Int?, month: Int?, targetCountry: String?): List<HistoricalEvent> {
        val sql = StringBuilder("SELECT * FROM historical_events WHERE 1=1")
        val params = mutableListOf<Any>()
        if (year != null) {
            sql.append(" AND trigger_year = ?")
            params.add(year)
        }
        if (month != null) {
            sql.append(" AND trigger_month = ?")
            params.add(month)
        }
        if (targetCountry != null) {
            sql.append(" AND (target_country IS NULL OR target_country = ? COLLATE NOCASE)")
            params.add(targetCountry)
        }
        return conn.queryList(sql.toString(), { ps -> params.forEachIndexed { i, p -> ps.setObject(i + 1, p) } }, ::read)
    }

    fun conditionalGeneric(): List<HistoricalEvent> = conn.queryList(
        "SELECT * FROM historical_events WHERE trigger_year IS NULL AND trigger_month IS NULL AND target_country IS NULL",
        map = ::read
    ).filterNot { it.isFollowup }

    fun nationUnique(nationId: String): List<HistoricalEvent> = conn.queryList(
        "SELECT * FROM historical_events WHERE target_country = ? COLLATE NOCASE",
        { it.setString(1, nationId) },
        ::read
    )

    private fun read(rs: ResultSet): HistoricalEvent {
        val precondition = EventJsonCodec.preconditionFromJson(rs.getString("precondition_expression"))
        return HistoricalEvent(
            id = rs.getString("event_id"),
            title = rs.getString("title"),
            description = rs.getString("description"),
            category = rs.getString("category"),
            trigger = EventTrigger(
                year = rs.getIntOrNull("trigger_year"),
                month = rs.getIntOrNull("trigger_month"),
                targetCountry = rs.getString("target_country"),
                requiredFlags = precondition.requiredFlags
            ),
            choices = EventJsonCodec.choicesFromJson(rs.getString("choices_json")),
            imageAssetPath = rs.getString("image_asset_path"),
            imageFallbackKey = rs.getString("image_fallback_key"),
            sfxCue = rs.getString("sfx_cue"),
            isDeterministic = rs.getInt("is_deterministic") == 1,
            isBlackSwan = precondition.isBlackSwan,
            recurrence = precondition.recurrence,
            isFollowup = precondition.isFollowup
        )
    }
}
