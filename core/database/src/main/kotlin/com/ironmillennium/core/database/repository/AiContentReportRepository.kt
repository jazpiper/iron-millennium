package com.ironmillennium.core.database.repository

import com.ironmillennium.core.database.model.AiContentKind
import com.ironmillennium.core.database.model.AiContentReport
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.sqlite.SqliteDatabase
import com.ironmillennium.core.database.sqlite.getIntOrNull
import com.ironmillennium.core.database.sqlite.queryList
import com.ironmillennium.core.database.sqlite.queryOne
import com.ironmillennium.core.database.sqlite.setIntOrNull
import com.ironmillennium.core.database.sqlite.setStringOrNull
import com.ironmillennium.core.database.sqlite.update
import org.json.JSONObject
import java.io.Writer
import java.sql.ResultSet
import java.sql.Statement

/**
 * In-app reports of AI-generated content (Google Play generative-AI policy). Shares the game DB connection;
 * rows carry no foreign key, so they survive save-slot deletion.
 */
class AiContentReportRepository internal constructor(private val db: SqliteDatabase) {

    private val conn get() = db.connection

    /**
     * Stores [report] (excerpt truncated to [MAX_EXCERPT_CODE_POINTS], user note to [MAX_NOTE_CODE_POINTS])
     * and returns its new report id.
     */
    fun submit(report: AiContentReport): Long {
        require(report.contentExcerpt.isNotBlank()) { "Report excerpt must not be blank" }
        val excerpt = truncateCodePoints(report.contentExcerpt, MAX_EXCERPT_CODE_POINTS)
        val note = report.userNote?.let { truncateCodePoints(it, MAX_NOTE_CODE_POINTS) }
        return conn.prepareStatement(
            """
            INSERT INTO ai_content_reports (
                slot_id, turn_number, content_kind, content_excerpt, reason, user_note, engine_mode, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            Statement.RETURN_GENERATED_KEYS
        ).use { ps ->
            ps.setIntOrNull(1, report.slotId)
            ps.setIntOrNull(2, report.turnNumber)
            ps.setString(3, report.contentKind.name)
            ps.setString(4, excerpt)
            ps.setString(5, report.reason.name)
            ps.setStringOrNull(6, note)
            ps.setStringOrNull(7, report.engineMode)
            ps.setLong(8, report.createdAt)
            ps.executeUpdate()
            ps.generatedKeys.use { rs -> if (rs.next()) rs.getLong(1) else 0L }
        }
    }

    /** Newest first. */
    fun list(limit: Int = 100, offset: Int = 0): List<AiContentReport> = conn.queryList(
        "SELECT * FROM ai_content_reports ORDER BY created_at DESC, report_id DESC LIMIT ? OFFSET ?",
        { it.setInt(1, limit); it.setInt(2, offset) },
        ::read
    )

    fun count(): Int = conn.queryOne("SELECT COUNT(*) FROM ai_content_reports") { it.getInt(1) } ?: 0

    fun delete(reportId: Long): Boolean =
        conn.update("DELETE FROM ai_content_reports WHERE report_id = ?") { it.setLong(1, reportId) } > 0

    /** Writes one JSON object per line (oldest first) to [out] without closing it; returns the number of lines. */
    fun exportJsonl(out: Writer): Int {
        var written = 0
        conn.prepareStatement("SELECT * FROM ai_content_reports ORDER BY report_id ASC").use { ps ->
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    val r = read(rs)
                    val obj = JSONObject()
                        .put("report_id", r.reportId)
                        .put("slot_id", r.slotId ?: JSONObject.NULL)
                        .put("turn_number", r.turnNumber ?: JSONObject.NULL)
                        .put("content_kind", r.contentKind.name)
                        .put("content_excerpt", r.contentExcerpt)
                        .put("reason", r.reason.name)
                        .put("user_note", r.userNote ?: JSONObject.NULL)
                        .put("engine_mode", r.engineMode ?: JSONObject.NULL)
                        .put("created_at", r.createdAt)
                    out.write(obj.toString())
                    out.write("\n")
                    written++
                }
            }
        }
        out.flush()
        return written
    }

    private fun read(rs: ResultSet) = AiContentReport(
        reportId = rs.getLong("report_id"),
        slotId = rs.getIntOrNull("slot_id"),
        turnNumber = rs.getIntOrNull("turn_number"),
        contentKind = AiContentKind.values().firstOrNull { it.name == rs.getString("content_kind") } ?: AiContentKind.OTHER,
        contentExcerpt = rs.getString("content_excerpt"),
        reason = AiReportReason.values().firstOrNull { it.name == rs.getString("reason") } ?: AiReportReason.OTHER,
        userNote = rs.getString("user_note"),
        engineMode = rs.getString("engine_mode"),
        createdAt = rs.getLong("created_at")
    )

    private fun truncateCodePoints(text: String, max: Int): String =
        if (text.codePointCount(0, text.length) <= max) text else text.substring(0, text.offsetByCodePoints(0, max))

    companion object {
        const val MAX_EXCERPT_CODE_POINTS = 2000
        const val MAX_NOTE_CODE_POINTS = 500
    }
}
