package com.ironmillennium.core.database.repository

import com.ironmillennium.core.database.dao.CabinetMinisterDao
import com.ironmillennium.core.database.dao.HistoricalEventDao
import com.ironmillennium.core.database.dao.NationStateDao
import com.ironmillennium.core.database.dao.SaveGameDao
import com.ironmillennium.core.database.dao.TechProgressDao
import com.ironmillennium.core.database.dao.TurnHistoryDao
import com.ironmillennium.core.database.model.*
import com.ironmillennium.core.database.sqlite.Schema
import com.ironmillennium.core.database.sqlite.SqliteDatabase
import java.io.Closeable
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * SQLite-backed Game State Persistence Repository (facade over the per-table DAOs).
 * Schema, PRAGMAs and migrations are described in docs/DATABASE_SCHEMA.md.
 * Every write path runs in one transaction that joins an already-open one instead of nesting.
 */
class GameStateRepository(
    jdbcUrl: String = IN_MEMORY_URL
) : Closeable {

    private val db = SqliteDatabase(jdbcUrl)
    private val saves = SaveGameDao(db.connection)
    private val nationDao = NationStateDao(db.connection)
    private val cabinetDao = CabinetMinisterDao(db.connection)
    private val techDao = TechProgressDao(db.connection)
    private val histories = TurnHistoryDao(db.connection)
    private val eventDao = HistoricalEventDao(db.connection)

    /** Player-submitted reports of AI-generated content; shares this repository's connection. */
    val aiContentReports: AiContentReportRepository = AiContentReportRepository(db)

    /** Creates missing tables and applies pending migrations (idempotent; also runs on construction). */
    fun initializeSchema() = Schema.migrate(db)

    // ---- Saves ----

    /**
     * Writes the full snapshot of a slot atomically. Child rows are replaced, not merged, so overwriting a
     * slot with another nation leaves no stale rows; turn histories are untouched.
     * Stored play time is `save.playTimeSeconds + additionalPlayTimeSeconds`.
     */
    fun saveGame(
        save: SaveGameRecord,
        nations: List<NationStateRecord> = emptyList(),
        cabinet: List<CabinetMinisterRecord> = emptyList(),
        tech: List<TechProgressRecord> = emptyList(),
        additionalPlayTimeSeconds: Long = 0L
    ) {
        requireSameSlot(save, nations, cabinet, tech)
        db.inTransaction { writeSnapshot(save, nations, cabinet, tech, additionalPlayTimeSeconds) }
    }

    /**
     * [saveGame] plus, in the same transaction, replaces the slot's turn histories with a copy of
     * [historiesFromSlot]'s; null clears them (a snapshot whose histories live nowhere yet).
     */
    fun saveGameWithHistories(
        save: SaveGameRecord,
        nations: List<NationStateRecord>,
        cabinet: List<CabinetMinisterRecord>,
        tech: List<TechProgressRecord>,
        historiesFromSlot: Int?
    ) {
        require(historiesFromSlot != save.slotId) { "Cannot copy turn histories onto the same slot" }
        requireSameSlot(save, nations, cabinet, tech)
        db.inTransaction {
            writeSnapshot(save, nations, cabinet, tech, 0L)
            histories.deleteBySlot(save.slotId)
            if (historiesFromSlot != null) {
                histories.copy(historiesFromSlot, save.slotId)
                histories.pruneToRecent(save.slotId, MAX_TURN_HISTORIES)
            }
        }
    }

    /**
     * Atomically stores the post-turn snapshot and its history entry; returns the history id.
     * Replaying a turn truncates history at `history.turnNumber` and beyond, so a reloaded earlier
     * state never leaves a stale future behind. Only the newest [MAX_TURN_HISTORIES] entries are kept.
     */
    fun commitTurn(
        save: SaveGameRecord,
        nations: List<NationStateRecord>,
        cabinet: List<CabinetMinisterRecord>,
        tech: List<TechProgressRecord>,
        history: TurnHistoryRecord,
        additionalPlayTimeSeconds: Long = 0L
    ): Long {
        require(history.slotId == save.slotId) { "History slot ${history.slotId} != save slot ${save.slotId}" }
        requireSameSlot(save, nations, cabinet, tech)
        return db.inTransaction {
            writeSnapshot(save, nations, cabinet, tech, additionalPlayTimeSeconds)
            histories.deleteFromTurn(save.slotId, history.turnNumber)
            val id = histories.append(history)
            histories.pruneToRecent(save.slotId, MAX_TURN_HISTORIES)
            id
        }
    }

    /** Loads a slot; turn histories are only read when [includeHistories] is set (they are never needed to resume). */
    fun loadSaveGame(slotId: Int, includeHistories: Boolean = false): FullSaveGame? {
        val save = saves.select(slotId) ?: return null
        return FullSaveGame(
            saveGame = save,
            nations = nationDao.selectBySlot(slotId),
            cabinet = cabinetDao.selectBySlot(slotId),
            histories = if (includeHistories) histories.selectBySlot(slotId) else emptyList(),
            techProgress = techDao.selectBySlot(slotId)
        )
    }

    /** All readable slots, most recently updated first; rows that fail to decode are skipped. */
    fun listSaveGames(): List<SaveGameRecord> = saves.selectAll()

    /** Slot-picker rows (by slot id) built with one join; no per-slot full load. */
    fun listSaveSlotSummaries(): List<SaveSlotSummary> = saves.selectSummaries()

    fun hasSave(slotId: Int): Boolean = saves.exists(slotId)

    /** Deletes the slot; foreign keys cascade to nations, cabinet, tech and turn histories. */
    fun deleteSaveGame(slotId: Int) = saves.delete(slotId)

    // ---- Turn histories ----

    /** Records a history entry, replacing any existing entry for the same (slot, turn). */
    fun recordTurnHistory(history: TurnHistoryRecord): Long = db.inTransaction {
        val id = histories.replace(history)
        histories.pruneToRecent(history.slotId, MAX_TURN_HISTORIES)
        id
    }

    fun getTurnHistories(slotId: Int): List<TurnHistoryRecord> = histories.selectBySlot(slotId)

    fun getTurnHistory(slotId: Int, turnNumber: Int): TurnHistoryRecord? = histories.select(slotId, turnNumber)

    /** Replaces [toSlot]'s histories with a copy of [fromSlot]'s (for save-to-slot copies). */
    fun copyTurnHistories(fromSlot: Int, toSlot: Int) {
        require(fromSlot != toSlot) { "Cannot copy turn histories onto the same slot" }
        db.inTransaction {
            histories.deleteBySlot(toSlot)
            histories.copy(fromSlot, toSlot)
            histories.pruneToRecent(toSlot, MAX_TURN_HISTORIES)
        }
    }

    fun deleteTurnHistories(slotId: Int) = histories.deleteBySlot(slotId)

    // ---- Historical events ----

    fun seedHistoricalEvents(events: List<HistoricalEvent>) {
        db.inTransaction { eventDao.upsertAll(events) }
    }

    fun getEventCountInDb(): Int = eventDao.count()

    fun queryHistoricalEventsFromDb(
        year: Int? = null,
        month: Int? = null,
        targetCountry: String? = null
    ): List<HistoricalEvent> = eventDao.query(year, month, targetCountry)

    fun queryConditionalGenericEventsFromDb(): List<HistoricalEvent> = eventDao.conditionalGeneric()

    fun queryNationUniqueEventsFromDb(nationId: String): List<HistoricalEvent> = eventDao.nationUnique(nationId)

    override fun close() = db.close()

    // ---- Internals ----

    private fun requireSameSlot(
        save: SaveGameRecord,
        nations: List<NationStateRecord>,
        cabinet: List<CabinetMinisterRecord>,
        tech: List<TechProgressRecord>
    ) {
        require(nations.all { it.slotId == save.slotId }) { "Nation records must target slot ${save.slotId}" }
        require(cabinet.all { it.slotId == save.slotId }) { "Cabinet records must target slot ${save.slotId}" }
        require(tech.all { it.slotId == save.slotId }) { "Tech records must target slot ${save.slotId}" }
    }

    /** Must run inside a transaction. Upserts the slot row (keeps turn histories), then replaces all child rows. */
    private fun writeSnapshot(
        save: SaveGameRecord,
        nations: List<NationStateRecord>,
        cabinet: List<CabinetMinisterRecord>,
        tech: List<TechProgressRecord>,
        additionalPlayTimeSeconds: Long
    ) {
        saves.upsert(save, additionalPlayTimeSeconds)
        nationDao.deleteBySlot(save.slotId)
        cabinetDao.deleteBySlot(save.slotId)
        techDao.deleteBySlot(save.slotId)
        nationDao.upsertAll(nations)
        cabinetDao.upsertAll(cabinet)
        techDao.upsertAll(tech)
    }

    companion object {
        const val IN_MEMORY_URL = "jdbc:sqlite::memory:"
        const val SCHEMA_VERSION = Schema.SCHEMA_VERSION

        /** Turn history rows kept per slot (20 years); older rows are pruned on every write. */
        const val MAX_TURN_HISTORIES = 240

        /** `ironmillennium.db.path` property, else `IRON_MILLENNIUM_DB` env, else `~/.iron-millennium/iron_millennium.db`. */
        fun defaultDbPath(): Path {
            val configured = System.getProperty("ironmillennium.db.path")?.takeIf { it.isNotBlank() }
                ?: System.getenv("IRON_MILLENNIUM_DB")?.takeIf { it.isNotBlank() }
            return Paths.get(configured ?: "${System.getProperty("user.home")}/.iron-millennium/iron_millennium.db")
        }

        /** Opens (creating parent directories and the file if needed) a WAL-mode file database. */
        fun openFile(path: Path = defaultDbPath()): GameStateRepository {
            val absolute = path.toAbsolutePath()
            Files.createDirectories(absolute.parent)
            return GameStateRepository("jdbc:sqlite:$absolute")
        }
    }
}
