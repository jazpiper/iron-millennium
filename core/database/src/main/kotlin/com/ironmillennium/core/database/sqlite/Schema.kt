package com.ironmillennium.core.database.sqlite

import java.sql.Connection

/** DDL and `PRAGMA user_version` migrations (docs/DATABASE_SCHEMA.md §3 and §7). */
internal object Schema {

    const val SCHEMA_VERSION = 4

    private val SAVE_GAMES_V2_COLUMNS = listOf("world_state_json", "resolved_event_ids_json", "session_extras_json")

    private val SAVE_GAMES_COLUMNS = listOf(
        "slot_id", "save_name", "current_year", "current_month", "current_turn",
        "player_nation_id", "player_nation_name", "player_leader", "ideology",
        "difficulty", "engine_mode", "event_flags_json", "play_time_seconds",
        "created_at", "updated_at", "screenshot_path"
    ) + SAVE_GAMES_V2_COLUMNS

    fun migrate(db: SqliteDatabase) {
        val conn = db.connection
        val version = userVersion(conn)
        check(version <= SCHEMA_VERSION) {
            "Database schema version $version is newer than supported version $SCHEMA_VERSION"
        }
        if (version == SCHEMA_VERSION) return
        // The v3/v4 table rebuilds must not cascade-delete child rows; foreign_keys is a no-op inside a transaction.
        val restoreForeignKeys = version < 4 && conn.autoCommit && foreignKeysEnabled(conn)
        if (restoreForeignKeys) setForeignKeys(conn, false)
        try {
            db.inTransaction {
                if (version < 1) createV1Tables(conn)
                if (version < 2) migrateToV2(conn)
                if (version < 3) rebuildSaveGames(conn, "save_games_v3", "current_year >= 2000 AND current_year <= 2009")
                if (version < 4) rebuildSaveGames(conn, "save_games_v4", "current_year >= 2000")
                conn.createStatement().use { it.execute("PRAGMA user_version = $SCHEMA_VERSION") }
            }
        } finally {
            if (restoreForeignKeys) setForeignKeys(conn, true)
        }
    }

    private fun userVersion(conn: Connection): Int =
        conn.createStatement().use { stmt -> stmt.executeQuery("PRAGMA user_version").use { if (it.next()) it.getInt(1) else 0 } }

    private fun foreignKeysEnabled(conn: Connection): Boolean =
        conn.createStatement().use { stmt -> stmt.executeQuery("PRAGMA foreign_keys").use { it.next() && it.getInt(1) == 1 } }

    private fun setForeignKeys(conn: Connection, enabled: Boolean) {
        conn.createStatement().use { it.execute("PRAGMA foreign_keys = ${if (enabled) "ON" else "OFF"}") }
    }

    /**
     * SQLite table-rebuild procedure (CHECK constraints cannot be altered): v3 widened check_slot_id to 0..13
     * (act checkpoints 11..13), v4 drops the `current_year <= 2009` cap for the extended reign.
     */
    private fun rebuildSaveGames(conn: Connection, newTable: String, yearCheck: String) {
        val columns = SAVE_GAMES_COLUMNS.joinToString(", ")
        conn.createStatement().use { stmt ->
            stmt.execute(saveGamesDdl(newTable, yearCheck))
            stmt.execute("INSERT INTO $newTable ($columns) SELECT $columns FROM save_games")
            stmt.execute("DROP TABLE save_games")
            stmt.execute("ALTER TABLE $newTable RENAME TO save_games")
            stmt.executeQuery("PRAGMA foreign_key_check").use { rs ->
                check(!rs.next()) { "Foreign key violation after save_games rebuild in table ${rs.getString(1)}" }
            }
        }
    }

    private fun saveGamesDdl(table: String, yearCheck: String): String =
        """
        CREATE TABLE $table (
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
            world_state_json TEXT,
            resolved_event_ids_json TEXT,
            session_extras_json TEXT,
            CONSTRAINT check_slot_id CHECK (slot_id >= 0 AND slot_id <= 13),
            CONSTRAINT check_year CHECK ($yearCheck),
            CONSTRAINT check_month CHECK (current_month >= 1 AND current_month <= 12)
        )
        """.trimIndent()

    private fun migrateToV2(conn: Connection) {
        conn.createStatement().use { stmt ->
            stmt.execute(
                """
                DELETE FROM turn_histories WHERE history_id NOT IN (
                    SELECT MAX(history_id) FROM turn_histories GROUP BY slot_id, turn_number
                )
                """.trimIndent()
            )
            stmt.execute(
                "CREATE UNIQUE INDEX IF NOT EXISTS uq_turn_histories_slot_turn ON turn_histories(slot_id, turn_number)"
            )
            stmt.execute(
                """
                CREATE TABLE IF NOT EXISTS ai_content_reports (
                    report_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    slot_id INTEGER,
                    turn_number INTEGER,
                    content_kind TEXT NOT NULL,
                    content_excerpt TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    user_note TEXT,
                    engine_mode TEXT,
                    created_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
            stmt.execute(
                "CREATE INDEX IF NOT EXISTS idx_ai_content_reports_created_at ON ai_content_reports(created_at DESC)"
            )
            val existing = stmt.executeQuery("PRAGMA table_info(save_games)").use { rs ->
                val names = HashSet<String>()
                while (rs.next()) names.add(rs.getString("name"))
                names
            }
            for (column in SAVE_GAMES_V2_COLUMNS) {
                if (column !in existing) stmt.execute("ALTER TABLE save_games ADD COLUMN $column TEXT")
            }
        }
    }

    private fun createV1Tables(conn: Connection) {
        conn.createStatement().use { stmt ->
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
                )
                """.trimIndent()
            )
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
                )
                """.trimIndent()
            )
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
                )
                """.trimIndent()
            )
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
                )
                """.trimIndent()
            )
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
                )
                """.trimIndent()
            )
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
                )
                """.trimIndent()
            )
        }
    }
}
