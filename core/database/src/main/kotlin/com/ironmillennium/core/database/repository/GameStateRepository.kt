package com.ironmillennium.core.database.repository

import com.ironmillennium.core.database.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet

/**
 * SQLite-backed Game State Persistence Repository.
 * Executes the DDL table schemas, transactions, and queries defined in docs/DATABASE_SCHEMA.md.
 */
class GameStateRepository(
    private val jdbcUrl: String = "jdbc:sqlite::memory:"
) : Closeable {

    private val connection: Connection = DriverManager.getConnection(jdbcUrl)

    init {
        connection.createStatement().use { stmt ->
            // PRAGMA configuration conforming to docs/DATABASE_SCHEMA.md
            stmt.execute("PRAGMA foreign_keys = ON;")
            if (!jdbcUrl.contains(":memory:")) {
                stmt.execute("PRAGMA journal_mode = WAL;")
            }
        }
        initializeSchema()
    }

    /**
     * Initializes all 6 SQLite tables according to docs/DATABASE_SCHEMA.md §3.
     */
    fun initializeSchema() {
        connection.createStatement().use { stmt ->
            // 1. save_games
            stmt.execute(
                """
                CREATE TABLE IF NOT EXISTS save_games (
                    slot_id INTEGER PRIMARY KEY NOT NULL,
                    save_name TEXT NOT NULL,
                    current_year INTEGER NOT NULL,
                    current_month INTEGER NOT NULL,
                    current_turn INTEGER NOT NULL,
                    player_nation_id TEXT NOT NULL,
                    player_nation_name TEXT NOT NULL,
                    player_leader TEXT NOT NULL,
                    ideology TEXT NOT NULL,
                    difficulty TEXT NOT NULL DEFAULT 'NORMAL',
                    engine_mode TEXT NOT NULL DEFAULT 'SLM_FAST',
                    event_flags_json TEXT NOT NULL DEFAULT '[]',
                    play_time_seconds INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL,
                    screenshot_path TEXT,
                    CONSTRAINT check_slot_id CHECK (slot_id >= 0 AND slot_id <= 10),
                    CONSTRAINT check_year CHECK (current_year >= 2000 AND current_year <= 2009),
                    CONSTRAINT check_month CHECK (current_month >= 1 AND current_month <= 12)
                );
                """.trimIndent()
            )

            // 2. nation_states
            stmt.execute(
                """
                CREATE TABLE IF NOT EXISTS nation_states (
                    slot_id INTEGER NOT NULL,
                    nation_id TEXT NOT NULL,
                    nation_name TEXT NOT NULL,
                    leader_name TEXT NOT NULL,
                    ideology TEXT NOT NULL,
                    defcon_level INTEGER NOT NULL DEFAULT 4,
                    tension_index REAL NOT NULL DEFAULT 30.0,
                    military_readiness INTEGER NOT NULL DEFAULT 80,
                    resources_json TEXT NOT NULL,
                    economy_json TEXT NOT NULL,
                    military_json TEXT NOT NULL,
                    domestic_json TEXT NOT NULL,
                    intelligence_json TEXT NOT NULL,
                    diplomacy_json TEXT NOT NULL,
                    is_player INTEGER NOT NULL DEFAULT 0,
                    updated_at INTEGER NOT NULL,
                    PRIMARY KEY (slot_id, nation_id),
                    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE
                );
                """.trimIndent()
            )

            // 3. cabinet_ministers
            stmt.execute(
                """
                CREATE TABLE IF NOT EXISTS cabinet_ministers (
                    slot_id INTEGER NOT NULL,
                    nation_id TEXT NOT NULL,
                    minister_id TEXT NOT NULL,
                    name TEXT NOT NULL,
                    role TEXT NOT NULL,
                    loyalty INTEGER NOT NULL DEFAULT 80,
                    persona_seed TEXT NOT NULL DEFAULT '[SEED:P1_CYNIC]',
                    faction TEXT NOT NULL DEFAULT '정통관료',
                    dissent_level INTEGER NOT NULL DEFAULT 0,
                    updated_at INTEGER NOT NULL,
                    PRIMARY KEY (slot_id, nation_id, minister_id),
                    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE
                );
                """.trimIndent()
            )

            // 4. turn_histories
            stmt.execute(
                """
                CREATE TABLE IF NOT EXISTS turn_histories (
                    history_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    slot_id INTEGER NOT NULL,
                    turn_number INTEGER NOT NULL,
                    year INTEGER NOT NULL,
                    month INTEGER NOT NULL,
                    world_news TEXT NOT NULL,
                    previous_turn_eval TEXT NOT NULL,
                    active_crisis_id TEXT,
                    active_crisis_title TEXT,
                    selected_choice_id TEXT,
                    selected_choice_label TEXT,
                    applied_modifiers_json TEXT,
                    event_flags_json TEXT NOT NULL DEFAULT '[]',
                    active_crises_json TEXT NOT NULL DEFAULT '[]',
                    custom_player_command TEXT,
                    recorded_at INTEGER NOT NULL,
                    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE
                );
                """.trimIndent()
            )

            // 5. historical_events
            stmt.execute(
                """
                CREATE TABLE IF NOT EXISTS historical_events (
                    event_id TEXT PRIMARY KEY NOT NULL,
                    trigger_year INTEGER,
                    trigger_month INTEGER,
                    target_country TEXT,
                    category TEXT NOT NULL,
                    title TEXT NOT NULL,
                    description TEXT NOT NULL,
                    choices_json TEXT NOT NULL,
                    image_asset_path TEXT,
                    image_fallback_key TEXT,
                    sfx_cue TEXT,
                    is_deterministic INTEGER NOT NULL DEFAULT 1,
                    precondition_expression TEXT
                );
                """.trimIndent()
            )

            // 6. tech_progress
            stmt.execute(
                """
                CREATE TABLE IF NOT EXISTS tech_progress (
                    slot_id INTEGER NOT NULL,
                    nation_id TEXT NOT NULL,
                    tech_tier INTEGER NOT NULL DEFAULT 1,
                    research_slots_unlocked INTEGER NOT NULL DEFAULT 1,
                    active_projects_json TEXT NOT NULL,
                    unlocked_techs_json TEXT NOT NULL,
                    updated_at INTEGER NOT NULL,
                    PRIMARY KEY (slot_id, nation_id),
                    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE
                );
                """.trimIndent()
            )
        }
    }

    /**
     * Saves game state in a single atomic transaction.
     */
    fun saveGame(
        save: SaveGameRecord,
        nations: List<NationStateRecord> = emptyList(),
        cabinet: List<CabinetMinisterRecord> = emptyList(),
        tech: List<TechProgressRecord> = emptyList()
    ) {
        val prevAutoCommit = connection.autoCommit
        connection.autoCommit = false
        try {
            // Upsert save_games
            val saveSql = """
                INSERT INTO save_games (
                    slot_id, save_name, current_year, current_month, current_turn,
                    player_nation_id, player_nation_name, player_leader, ideology,
                    difficulty, engine_mode, event_flags_json, play_time_seconds,
                    created_at, updated_at, screenshot_path
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                    screenshot_path=excluded.screenshot_path
            """.trimIndent()

            connection.prepareStatement(saveSql).use { ps ->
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
                ps.setString(12, JSONArray(save.eventFlags).toString())
                ps.setLong(13, save.playTimeSeconds)
                ps.setLong(14, save.createdAt)
                ps.setLong(15, save.updatedAt)
                ps.setString(16, save.screenshotPath)
                ps.executeUpdate()
            }

            // Upsert nation states
            val nationSql = """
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

            connection.prepareStatement(nationSql).use { ps ->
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

            // Upsert cabinet ministers
            val cabSql = """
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

            connection.prepareStatement(cabSql).use { ps ->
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

            // Upsert tech progress
            val techSql = """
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

            connection.prepareStatement(techSql).use { ps ->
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

            connection.commit()
        } catch (e: Exception) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = prevAutoCommit
        }
    }

    /**
     * Loads the complete save state for a slot.
     */
    fun loadSaveGame(slotId: Int): FullSaveGame? {
        val saveMeta = connection.prepareStatement("SELECT * FROM save_games WHERE slot_id = ?").use { ps ->
            ps.setInt(1, slotId)
            ps.executeQuery().use { rs ->
                if (rs.next()) readSaveGameRecord(rs) else null
            }
        } ?: return null

        val nations = connection.prepareStatement("SELECT * FROM nation_states WHERE slot_id = ?").use { ps ->
            ps.setInt(1, slotId)
            ps.executeQuery().use { rs ->
                val list = mutableListOf<NationStateRecord>()
                while (rs.next()) {
                    list.add(readNationStateRecord(rs))
                }
                list
            }
        }

        val cabinet = connection.prepareStatement("SELECT * FROM cabinet_ministers WHERE slot_id = ?").use { ps ->
            ps.setInt(1, slotId)
            ps.executeQuery().use { rs ->
                val list = mutableListOf<CabinetMinisterRecord>()
                while (rs.next()) {
                    list.add(readCabinetMinisterRecord(rs))
                }
                list
            }
        }

        val histories = getTurnHistories(slotId)

        val tech = connection.prepareStatement("SELECT * FROM tech_progress WHERE slot_id = ?").use { ps ->
            ps.setInt(1, slotId)
            ps.executeQuery().use { rs ->
                val list = mutableListOf<TechProgressRecord>()
                while (rs.next()) {
                    list.add(readTechProgressRecord(rs))
                }
                list
            }
        }

        return FullSaveGame(saveMeta, nations, cabinet, histories, tech)
    }

    /**
     * Lists all saved slots.
     */
    fun listSaveGames(): List<SaveGameRecord> {
        val list = mutableListOf<SaveGameRecord>()
        connection.createStatement().use { stmt ->
            stmt.executeQuery("SELECT * FROM save_games ORDER BY updated_at DESC").use { rs ->
                while (rs.next()) {
                    list.add(readSaveGameRecord(rs))
                }
            }
        }
        return list
    }

    fun deleteSaveGame(slotId: Int) {
        connection.prepareStatement("DELETE FROM save_games WHERE slot_id = ?").use { ps ->
            ps.setInt(1, slotId)
            ps.executeUpdate()
        }
    }

    /**
     * Records a turn history entry.
     */
    fun recordTurnHistory(history: TurnHistoryRecord): Long {
        val sql = """
            INSERT INTO turn_histories (
                slot_id, turn_number, year, month, world_news, previous_turn_eval,
                active_crisis_id, active_crisis_title, selected_choice_id,
                selected_choice_label, applied_modifiers_json, event_flags_json,
                active_crises_json, custom_player_command, recorded_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()

        return connection.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS).use { ps ->
            ps.setInt(1, history.slotId)
            ps.setInt(2, history.turnNumber)
            ps.setInt(3, history.year)
            ps.setInt(4, history.month)
            ps.setString(5, history.worldNews)
            ps.setString(6, history.previousTurnEval)
            ps.setString(7, history.activeCrisisId)
            ps.setString(8, history.activeCrisisTitle)
            ps.setString(9, history.selectedChoiceId)
            ps.setString(10, history.selectedChoiceLabel)
            ps.setString(11, history.appliedModifiersJson)
            ps.setString(12, JSONArray(history.eventFlags).toString())
            ps.setString(13, history.activeCrisesJson ?: "[]")
            ps.setString(14, history.customPlayerCommand)
            ps.setLong(15, history.recordedAt)
            ps.executeUpdate()

            ps.generatedKeys.use { rs ->
                if (rs.next()) rs.getLong(1) else 0L
            }
        }
    }

    /**
     * Retrieves turn histories for a slot, ordered chronologically.
     */
    fun getTurnHistories(slotId: Int): List<TurnHistoryRecord> {
        val list = mutableListOf<TurnHistoryRecord>()
        val sql = "SELECT * FROM turn_histories WHERE slot_id = ? ORDER BY turn_number ASC"
        connection.prepareStatement(sql).use { ps ->
            ps.setInt(1, slotId)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    list.add(readTurnHistoryRecord(rs))
                }
            }
        }
        return list
    }

    fun getTurnHistory(slotId: Int, turnNumber: Int): TurnHistoryRecord? {
        val sql = "SELECT * FROM turn_histories WHERE slot_id = ? AND turn_number = ?"
        return connection.prepareStatement(sql).use { ps ->
            ps.setInt(1, slotId)
            ps.setInt(2, turnNumber)
            ps.executeQuery().use { rs ->
                if (rs.next()) readTurnHistoryRecord(rs) else null
            }
        }
    }

    /**
     * Executes atomic turn transition transaction conforming to docs/DATABASE_SCHEMA.md §7.
     */
    fun advanceTurn(
        slotId: Int,
        nextYear: Int,
        nextMonth: Int,
        nextTurn: Int,
        updatedNations: List<NationStateRecord>,
        updatedCabinet: List<CabinetMinisterRecord>,
        updatedTech: List<TechProgressRecord>,
        turnHistory: TurnHistoryRecord,
        updatedEventFlags: List<String>? = null
    ) {
        val prev = connection.autoCommit
        connection.autoCommit = false
        try {
            // 1. Advance turn metadata & merge event flags
            val currentFlagsJson = connection.prepareStatement("SELECT event_flags_json FROM save_games WHERE slot_id = ?").use { ps ->
                ps.setInt(1, slotId)
                ps.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else "[]" }
            }
            val flagSet = mutableSetOf<String>()
            try {
                val fArr = JSONArray(currentFlagsJson)
                for (i in 0 until fArr.length()) flagSet.add(fArr.getString(i))
            } catch (_: Exception) {}
            if (updatedEventFlags != null) {
                flagSet.addAll(updatedEventFlags)
            } else {
                flagSet.addAll(turnHistory.eventFlags)
            }
            val newFlagsJson = JSONArray(flagSet.toList()).toString()

            val updateMetaSql = "UPDATE save_games SET current_year = ?, current_month = ?, current_turn = ?, event_flags_json = ?, updated_at = ? WHERE slot_id = ?"
            connection.prepareStatement(updateMetaSql).use { ps ->
                ps.setInt(1, nextYear)
                ps.setInt(2, nextMonth)
                ps.setInt(3, nextTurn)
                ps.setString(4, newFlagsJson)
                ps.setLong(5, System.currentTimeMillis())
                ps.setInt(6, slotId)
                ps.executeUpdate()
            }

            // 2. Insert Turn History
            recordTurnHistory(turnHistory)

            // 3. Update nations, cabinet, and tech
            for (n in updatedNations) {
                val nSql = """
                    UPDATE nation_states SET
                        defcon_level = ?, tension_index = ?, military_readiness = ?,
                        resources_json = ?, economy_json = ?, military_json = ?,
                        domestic_json = ?, intelligence_json = ?, diplomacy_json = ?,
                        updated_at = ?
                    WHERE slot_id = ? AND nation_id = ?
                """.trimIndent()
                connection.prepareStatement(nSql).use { ps ->
                    ps.setInt(1, n.defconLevel)
                    ps.setDouble(2, n.tensionIndex)
                    ps.setInt(3, n.militaryReadiness)
                    ps.setString(4, n.resourcesJson)
                    ps.setString(5, n.economyJson)
                    ps.setString(6, n.militaryJson)
                    ps.setString(7, n.domesticJson)
                    ps.setString(8, n.intelligenceJson)
                    ps.setString(9, n.diplomacyJson)
                    ps.setLong(10, n.updatedAt)
                    ps.setInt(11, slotId)
                    ps.setString(12, n.nationId)
                    ps.executeUpdate()
                }
            }

            for (c in updatedCabinet) {
                val cSql = """
                    UPDATE cabinet_ministers SET
                        loyalty = ?, persona_seed = ?, faction = ?, dissent_level = ?, updated_at = ?
                    WHERE slot_id = ? AND nation_id = ? AND minister_id = ?
                """.trimIndent()
                connection.prepareStatement(cSql).use { ps ->
                    ps.setInt(1, c.loyalty)
                    ps.setString(2, c.personaSeed)
                    ps.setString(3, c.faction)
                    ps.setInt(4, c.dissentLevel)
                    ps.setLong(5, c.updatedAt)
                    ps.setInt(6, slotId)
                    ps.setString(7, c.nationId)
                    ps.setString(8, c.ministerId)
                    ps.executeUpdate()
                }
            }

            for (t in updatedTech) {
                val tSql = """
                    UPDATE tech_progress SET
                        tech_tier = ?, research_slots_unlocked = ?, active_projects_json = ?, unlocked_techs_json = ?, updated_at = ?
                    WHERE slot_id = ? AND nation_id = ?
                """.trimIndent()
                connection.prepareStatement(tSql).use { ps ->
                    ps.setInt(1, t.techTier)
                    ps.setInt(2, t.researchSlotsUnlocked)
                    ps.setString(3, t.activeProjectsJson)
                    ps.setString(4, t.unlockedTechsJson)
                    ps.setLong(5, t.updatedAt)
                    ps.setInt(6, slotId)
                    ps.setString(7, t.nationId)
                    ps.executeUpdate()
                }
            }

            connection.commit()
        } catch (e: Exception) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = prev
        }
    }

    /**
     * Seeds historical events into the SQLite database.
     */
    fun seedHistoricalEvents(events: List<HistoricalEvent>) {
        val sql = """
            INSERT OR REPLACE INTO historical_events (
                event_id, trigger_year, trigger_month, target_country, category,
                title, description, choices_json, image_asset_path,
                image_fallback_key, sfx_cue, is_deterministic, precondition_expression
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()

        val prev = connection.autoCommit
        connection.autoCommit = false
        try {
            connection.prepareStatement(sql).use { ps ->
                for (ev in events) {
                    ps.setString(1, ev.id)
                    if (ev.trigger.year != null) ps.setInt(2, ev.trigger.year) else ps.setNull(2, java.sql.Types.INTEGER)
                    if (ev.trigger.month != null) ps.setInt(3, ev.trigger.month) else ps.setNull(3, java.sql.Types.INTEGER)
                    if (ev.trigger.targetCountry != null) ps.setString(4, ev.trigger.targetCountry) else ps.setNull(4, java.sql.Types.VARCHAR)
                    ps.setString(5, ev.category)
                    ps.setString(6, ev.title)
                    ps.setString(7, ev.description)
                    ps.setString(8, formatChoicesJson(ev.choices))
                    ps.setString(9, ev.imageAssetPath)
                    ps.setString(10, ev.imageFallbackKey)
                    ps.setString(11, ev.sfxCue)
                    ps.setInt(12, if (ev.isDeterministic) 1 else 0)

                    val preExprJson = when {
                        ev.trigger.requiredFlags.isNotEmpty() || ev.isBlackSwan -> {
                            val pObj = JSONObject()
                            if (ev.trigger.requiredFlags.isNotEmpty()) {
                                pObj.put("required_flags", JSONArray(ev.trigger.requiredFlags))
                            }
                            if (ev.isBlackSwan) {
                                pObj.put("is_black_swan", true)
                            }
                            pObj.toString()
                        }
                        else -> null
                    }
                    if (preExprJson != null) ps.setString(13, preExprJson) else ps.setNull(13, java.sql.Types.VARCHAR)
                    ps.addBatch()
                }
                ps.executeBatch()
            }
            connection.commit()
        } catch (e: Exception) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = prev
        }
    }

    fun getEventCountInDb(): Int {
        connection.createStatement().use { stmt ->
            stmt.executeQuery("SELECT COUNT(*) FROM historical_events").use { rs ->
                return if (rs.next()) rs.getInt(1) else 0
            }
        }
    }

    fun queryHistoricalEventsFromDb(
        year: Int? = null,
        month: Int? = null,
        targetCountry: String? = null
    ): List<HistoricalEvent> {
        val list = mutableListOf<HistoricalEvent>()
        val sb = StringBuilder("SELECT * FROM historical_events WHERE 1=1")
        val params = mutableListOf<Any>()

        if (year != null) {
            sb.append(" AND trigger_year = ?")
            params.add(year)
        }
        if (month != null) {
            sb.append(" AND trigger_month = ?")
            params.add(month)
        }
        if (targetCountry != null) {
            sb.append(" AND (target_country IS NULL OR target_country = ?)")
            params.add(targetCountry)
        }

        connection.prepareStatement(sb.toString()).use { ps ->
            for (i in params.indices) {
                ps.setObject(i + 1, params[i])
            }
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    list.add(readHistoricalEventFromDb(rs))
                }
            }
        }
        return list
    }

    fun queryConditionalGenericEventsFromDb(): List<HistoricalEvent> {
        val list = mutableListOf<HistoricalEvent>()
        val sql = "SELECT * FROM historical_events WHERE trigger_year IS NULL AND trigger_month IS NULL AND target_country IS NULL"
        connection.createStatement().use { stmt ->
            stmt.executeQuery(sql).use { rs ->
                while (rs.next()) {
                    list.add(readHistoricalEventFromDb(rs))
                }
            }
        }
        return list
    }

    fun queryNationUniqueEventsFromDb(nationId: String): List<HistoricalEvent> {
        val list = mutableListOf<HistoricalEvent>()
        val sql = "SELECT * FROM historical_events WHERE target_country = ?"
        connection.prepareStatement(sql).use { ps ->
            ps.setString(1, nationId)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    list.add(readHistoricalEventFromDb(rs))
                }
            }
        }
        return list
    }

    private fun readHistoricalEventFromDb(rs: ResultSet): HistoricalEvent {
        val eventId = rs.getString("event_id")
        val y = rs.getInt("trigger_year").let { if (rs.wasNull()) null else it }
        val m = rs.getInt("trigger_month").let { if (rs.wasNull()) null else it }
        val targetCountry = rs.getString("target_country")
        val category = rs.getString("category")
        val title = rs.getString("title")
        val desc = rs.getString("description")
        val choicesJson = rs.getString("choices_json")
        val imageAssetPath = rs.getString("image_asset_path")
        val imageFallbackKey = rs.getString("image_fallback_key")
        val sfxCue = rs.getString("sfx_cue")
        val isDet = rs.getInt("is_deterministic") == 1

        val preExpr = rs.getString("precondition_expression")
        var requiredFlags: List<String> = emptyList()
        var isBlackSwan = false
        if (!preExpr.isNullOrBlank()) {
            try {
                val trimmedExpr = preExpr.trim()
                if (trimmedExpr.startsWith("{")) {
                    val pObj = JSONObject(trimmedExpr)
                    if (pObj.has("required_flags")) {
                        val fArr = pObj.getJSONArray("required_flags")
                        requiredFlags = (0 until fArr.length()).map { fArr.getString(it) }
                    }
                    isBlackSwan = pObj.optBoolean("is_black_swan", false)
                } else if (trimmedExpr.startsWith("[")) {
                    val fArr = JSONArray(trimmedExpr)
                    requiredFlags = (0 until fArr.length()).map { fArr.getString(it) }
                }
            } catch (_: Exception) {}
        }

        val choices = parseChoicesJson(choicesJson)
        return HistoricalEvent(
            id = eventId,
            title = title,
            description = desc,
            category = category,
            trigger = EventTrigger(year = y, month = m, targetCountry = targetCountry, requiredFlags = requiredFlags),
            choices = choices,
            imageAssetPath = imageAssetPath,
            imageFallbackKey = imageFallbackKey,
            sfxCue = sfxCue,
            isDeterministic = isDet,
            isBlackSwan = isBlackSwan
        )
    }

    private fun formatChoicesJson(choices: List<EventChoice>): String {
        val arr = JSONArray()
        for (c in choices) {
            val obj = JSONObject()
            obj.put("choice_id", c.choiceId)
            obj.put("label", c.label)
            obj.put("expected_impact", c.expectedImpact)
            obj.put("state_modifiers", JSONObject(c.stateModifiers))
            if (c.ministerQuip != null) {
                obj.put("minister_quip", c.ministerQuip)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun parseChoicesJson(json: String?): List<EventChoice> {
        if (json.isNullOrBlank()) return emptyList()
        val list = mutableListOf<EventChoice>()
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val mods = mutableMapOf<String, Any>()
            if (obj.has("state_modifiers")) {
                val mObj = obj.getJSONObject("state_modifiers")
                val keys = mObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    mods[k] = mObj.get(k)
                }
            }
            list.add(
                EventChoice(
                    choiceId = obj.getString("choice_id"),
                    label = obj.getString("label"),
                    expectedImpact = obj.getString("expected_impact"),
                    stateModifiers = mods,
                    ministerQuip = obj.optString("minister_quip", null)
                )
            )
        }
        return list
    }

    private fun readSaveGameRecord(rs: ResultSet): SaveGameRecord {
        val flags = runCatching {
            val flagsArr = JSONArray(rs.getString("event_flags_json"))
            (0 until flagsArr.length()).map { flagsArr.getString(it) }.toSet()
        }.getOrDefault(emptySet()).toList()

        return SaveGameRecord(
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
            eventFlags = flags,
            playTimeSeconds = rs.getLong("play_time_seconds"),
            createdAt = rs.getLong("created_at"),
            updatedAt = rs.getLong("updated_at"),
            screenshotPath = rs.getString("screenshot_path")
        )
    }

    private fun readNationStateRecord(rs: ResultSet): NationStateRecord {
        return NationStateRecord(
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

    private fun readCabinetMinisterRecord(rs: ResultSet): CabinetMinisterRecord {
        return CabinetMinisterRecord(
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

    private fun readTurnHistoryRecord(rs: ResultSet): TurnHistoryRecord {
        val flags = runCatching {
            val flagsArr = JSONArray(rs.getString("event_flags_json"))
            (0 until flagsArr.length()).map { flagsArr.getString(it) }.toSet()
        }.getOrDefault(emptySet()).toList()

        return TurnHistoryRecord(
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
            eventFlags = flags,
            activeCrisesJson = rs.getString("active_crises_json"),
            customPlayerCommand = rs.getString("custom_player_command"),
            recordedAt = rs.getLong("recorded_at")
        )
    }

    private fun readTechProgressRecord(rs: ResultSet): TechProgressRecord {
        return TechProgressRecord(
            slotId = rs.getInt("slot_id"),
            nationId = rs.getString("nation_id"),
            techTier = rs.getInt("tech_tier"),
            researchSlotsUnlocked = rs.getInt("research_slots_unlocked"),
            activeProjectsJson = rs.getString("active_projects_json"),
            unlockedTechsJson = rs.getString("unlocked_techs_json"),
            updatedAt = rs.getLong("updated_at")
        )
    }

    override fun close() {
        if (!connection.isClosed) {
            connection.close()
        }
    }
}
