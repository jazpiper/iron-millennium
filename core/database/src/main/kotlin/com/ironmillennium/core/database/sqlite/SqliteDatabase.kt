package com.ironmillennium.core.database.sqlite

import java.sql.Connection
import java.sql.DriverManager

/**
 * Owns the single JDBC connection: PRAGMA setup, schema migration and the nesting-safe transaction helper.
 */
internal class SqliteDatabase(jdbcUrl: String) : AutoCloseable {

    val connection: Connection = DriverManager.getConnection(jdbcUrl)
    private val fileBacked = !jdbcUrl.contains(":memory:")

    init {
        try {
            configure()
            Schema.migrate(this)
        } catch (t: Throwable) {
            runCatching { connection.close() }.exceptionOrNull()?.let(t::addSuppressed)
            throw t
        }
    }

    /** PRAGMAs run outside any transaction (journal_mode and foreign_keys are no-ops inside one). */
    private fun configure() {
        connection.createStatement().use { stmt ->
            stmt.execute("PRAGMA foreign_keys = ON;")
            if (fileBacked) {
                stmt.execute("PRAGMA journal_mode = WAL;")
                stmt.execute("PRAGMA synchronous = NORMAL;")
                stmt.execute("PRAGMA busy_timeout = 5000;")
            }
        }
    }

    /** Runs [block] atomically; joins an already-open transaction instead of nesting. */
    fun <T> inTransaction(block: () -> T): T {
        if (!connection.autoCommit) return block()
        connection.autoCommit = false
        var primary: Throwable? = null
        try {
            return block().also { connection.commit() }
        } catch (t: Throwable) {
            primary = t
            runCatching { connection.rollback() }.exceptionOrNull()?.let(t::addSuppressed)
            throw t
        } finally {
            // After SQLite's own auto-rollback (FULL/IOERR/BUSY) this issues a failing `commit;`; never mask the cause.
            val restoreError = runCatching { connection.autoCommit = true }.exceptionOrNull()
            if (restoreError != null) primary?.addSuppressed(restoreError) ?: throw restoreError
        }
    }

    override fun close() {
        if (!connection.isClosed) connection.close()
    }
}
