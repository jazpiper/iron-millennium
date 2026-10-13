package com.ironmillennium.core.database.sqlite

import org.json.JSONArray
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types

internal inline fun <T> Connection.queryList(
    sql: String,
    bind: (PreparedStatement) -> Unit = {},
    map: (ResultSet) -> T
): List<T> = prepareStatement(sql).use { ps ->
    bind(ps)
    ps.executeQuery().use { rs ->
        val out = ArrayList<T>()
        while (rs.next()) out.add(map(rs))
        out
    }
}

internal inline fun <T> Connection.queryOne(
    sql: String,
    bind: (PreparedStatement) -> Unit = {},
    map: (ResultSet) -> T
): T? = prepareStatement(sql).use { ps ->
    bind(ps)
    ps.executeQuery().use { rs -> if (rs.next()) map(rs) else null }
}

internal inline fun Connection.update(sql: String, bind: (PreparedStatement) -> Unit = {}): Int =
    prepareStatement(sql).use { ps ->
        bind(ps)
        ps.executeUpdate()
    }

internal fun ResultSet.getIntOrNull(column: String): Int? = getInt(column).let { if (wasNull()) null else it }

internal fun ResultSet.getDoubleOrNull(column: String): Double? = getDouble(column).let { if (wasNull()) null else it }

internal fun PreparedStatement.setIntOrNull(index: Int, value: Int?) {
    if (value != null) setInt(index, value) else setNull(index, Types.INTEGER)
}

internal fun PreparedStatement.setStringOrNull(index: Int, value: String?) {
    if (value != null) setString(index, value) else setNull(index, Types.VARCHAR)
}

/** Event-flag lists are persisted as JSON string arrays; decoding is lenient and de-duplicates. */
internal object FlagsJson {
    fun encode(flags: List<String>): String = JSONArray(flags).toString()

    fun decode(json: String?): List<String> =
        runCatching { fromArray(JSONArray(json)) }.getOrDefault(emptyList())

    fun fromArray(arr: JSONArray): List<String> =
        (0 until arr.length()).map { arr.getString(it) }.distinct()
}
