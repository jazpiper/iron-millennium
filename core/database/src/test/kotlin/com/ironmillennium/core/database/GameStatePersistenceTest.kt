package com.ironmillennium.core.database

import com.ironmillennium.core.database.loader.EventJsonLoader
import com.ironmillennium.core.database.model.*
import com.ironmillennium.core.database.repository.AiContentReportRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.database.sqlite.SqliteDatabase
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.StringWriter
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

class GameStatePersistenceTest {

    @TempDir
    lateinit var tmp: Path

    private fun dbFile(): Path = tmp.resolve("game.db")

    private fun url(path: Path = dbFile()) = "jdbc:sqlite:${path.toAbsolutePath()}"

    private fun rawConnection(path: Path = dbFile()): Connection = DriverManager.getConnection(url(path))

    private fun Connection.scalarLong(sql: String): Long =
        createStatement().use { st -> st.executeQuery(sql).use { rs -> rs.next(); rs.getLong(1) } }

    private fun save(
        slot: Int = 1,
        nation: String = "KOR",
        turn: Int = 1,
        month: Int = 1,
        flags: List<String> = emptyList()
    ) = SaveGameRecord(
        slotId = slot, saveName = "save-$slot", currentYear = 2000, currentMonth = month, currentTurn = turn,
        playerNationId = nation, playerNationName = "name-$nation", playerLeader = "leader-$nation",
        ideology = "ideo", eventFlags = flags
    )

    private fun nation(slot: Int = 1, id: String = "KOR", isPlayer: Boolean = true, readiness: Int = 80) =
        NationStateRecord(
            slotId = slot, nationId = id, nationName = "name-$id", leaderName = "leader-$id", ideology = "ideo",
            militaryReadiness = readiness, isPlayer = isPlayer
        )

    private fun minister(slot: Int = 1, nationId: String = "KOR", id: String = "m1") =
        CabinetMinisterRecord(slotId = slot, nationId = nationId, ministerId = id, name = "n-$id", role = "r")

    private fun tech(slot: Int = 1, nationId: String = "KOR") = TechProgressRecord(slotId = slot, nationId = nationId)

    private fun history(slot: Int = 1, turn: Int = 1, news: String = "news-$turn") = TurnHistoryRecord(
        slotId = slot, turnNumber = turn, year = 2000, month = 1, worldNews = news, previousTurnEval = "eval"
    )

    private fun commit(repo: GameStateRepository, slot: Int = 1, turn: Int, readiness: Int = 80): Long =
        repo.commitTurn(
            save(slot, turn = turn), listOf(nation(slot, readiness = readiness)), listOf(minister(slot)),
            listOf(tech(slot)), history(slot, turn)
        )

    // ---------------------------------------------------------------- file persistence

    @Test
    fun fileDbSurvivesReopen() {
        GameStateRepository.openFile(tmp.resolve("nested/dir/game.db")).use { repo ->
            repo.saveGame(save(flags = listOf("f1")), listOf(nation()), listOf(minister()), listOf(tech()))
            repo.recordTurnHistory(history())
        }
        GameStateRepository.openFile(tmp.resolve("nested/dir/game.db")).use { repo ->
            val loaded = repo.loadSaveGame(1, includeHistories = true)!!
            assertEquals(listOf("f1"), loaded.saveGame.eventFlags)
            assertEquals(1, loaded.nations.size)
            assertEquals(1, loaded.cabinet.size)
            assertEquals(1, loaded.techProgress.size)
            assertEquals(1, loaded.histories.size)
        }
    }

    @Test
    fun defaultDbPathHonoursSystemProperty() {
        val previous = System.getProperty("ironmillennium.db.path")
        try {
            System.setProperty("ironmillennium.db.path", dbFile().toString())
            assertEquals(dbFile(), GameStateRepository.defaultDbPath())
        } finally {
            if (previous == null) System.clearProperty("ironmillennium.db.path")
            else System.setProperty("ironmillennium.db.path", previous)
        }
    }

    @Test
    fun filePragmas() {
        SqliteDatabase(url()).use { db ->
            fun pragma(name: String) = db.connection.createStatement().use { st ->
                st.executeQuery("PRAGMA $name").use { rs -> rs.next(); rs.getString(1) }
            }
            assertEquals("wal", pragma("journal_mode"))
            assertEquals("1", pragma("synchronous"))
            assertEquals("1", pragma("foreign_keys"))
            assertEquals("5000", pragma("busy_timeout"))
        }
        SqliteDatabase(GameStateRepository.IN_MEMORY_URL).use { db ->
            val mode = db.connection.createStatement().use { st ->
                st.executeQuery("PRAGMA journal_mode").use { rs -> rs.next(); rs.getString(1) }
            }
            assertNotEquals("wal", mode)
        }
    }

    // ---------------------------------------------------------------- saveGame semantics

    @Test
    fun saveGameReplacesChildRowsOnNationChange() {
        GameStateRepository(url()).use { repo ->
            repo.saveGame(save(nation = "KOR"), listOf(nation(id = "KOR"), nation(id = "USA", isPlayer = false)),
                listOf(minister(nationId = "KOR")), listOf(tech(nationId = "KOR")))
            repo.saveGame(save(nation = "JPN"), listOf(nation(id = "JPN")),
                listOf(minister(nationId = "JPN")), listOf(tech(nationId = "JPN")))

            val loaded = repo.loadSaveGame(1)!!
            assertEquals(listOf("JPN"), loaded.nations.map { it.nationId })
            assertEquals(listOf("JPN"), loaded.cabinet.map { it.nationId })
            assertEquals(listOf("JPN"), loaded.techProgress.map { it.nationId })
            assertEquals(1, loaded.nations.count { it.isPlayer })
        }
    }

    @Test
    fun saveGameKeepsTurnHistories() {
        GameStateRepository().use { repo ->
            repo.saveGame(save())
            repo.recordTurnHistory(history(turn = 1))
            repo.saveGame(save(nation = "USA"), listOf(nation(id = "USA")))
            assertEquals(1, repo.getTurnHistories(1).size)
        }
    }

    @Test
    fun childRecordsMustMatchSaveSlot() {
        GameStateRepository().use { repo ->
            assertThrows(IllegalArgumentException::class.java) { repo.saveGame(save(slot = 1), listOf(nation(slot = 2))) }
            assertThrows(IllegalArgumentException::class.java) { repo.saveGame(save(slot = 1), cabinet = listOf(minister(slot = 2))) }
            assertThrows(IllegalArgumentException::class.java) { repo.saveGame(save(slot = 1), tech = listOf(tech(slot = 2))) }
            assertThrows(IllegalArgumentException::class.java) {
                repo.commitTurn(save(slot = 1), emptyList(), emptyList(), emptyList(), history(slot = 2))
            }
            assertFalse(repo.hasSave(1))
            assertFalse(repo.hasSave(2))

            repo.saveGame(save(slot = 1), listOf(nation(slot = 1)))
            assertThrows(IllegalArgumentException::class.java) { repo.saveGame(save(slot = 1, turn = 5), listOf(nation(slot = 2))) }
            assertEquals(1, repo.loadSaveGame(1)!!.saveGame.currentTurn)
            assertEquals(1, repo.loadSaveGame(1)!!.nations.size)
        }
    }

    @Test
    fun playTimeIsRecordBaselinePlusDelta() {
        GameStateRepository().use { repo ->
            repo.saveGame(save().copy(playTimeSeconds = 100), additionalPlayTimeSeconds = 25)
            val base = repo.loadSaveGame(1)!!.saveGame
            assertEquals(125L, base.playTimeSeconds)
            repo.commitTurn(base.copy(currentTurn = 2), emptyList(), emptyList(), emptyList(), history(turn = 2), 10)
            assertEquals(135L, repo.loadSaveGame(1)!!.saveGame.playTimeSeconds)
        }
    }

    @Test
    fun sessionPayloadColumnsRoundTrip() {
        GameStateRepository(url()).use { repo ->
            val withExtras = save().copy(
                worldStateJson = """{"w":1}""", resolvedEventIdsJson = """["e1","e2"]""", sessionExtrasJson = """{"policy":[1]}"""
            )
            repo.saveGame(withExtras)
            assertEquals(withExtras, repo.loadSaveGame(1)!!.saveGame)

            val committed = withExtras.copy(currentTurn = 2, sessionExtrasJson = """{"policy":[2]}""", worldStateJson = null)
            repo.commitTurn(committed, emptyList(), emptyList(), emptyList(), history(turn = 2))
            val reloaded = repo.loadSaveGame(1)!!.saveGame
            assertEquals("""{"policy":[2]}""", reloaded.sessionExtrasJson)
            assertNull(reloaded.worldStateJson)
            assertEquals("""["e1","e2"]""", reloaded.resolvedEventIdsJson)

            repo.saveGame(save())
            val plain = repo.loadSaveGame(1)!!.saveGame
            assertNull(plain.worldStateJson)
            assertNull(plain.resolvedEventIdsJson)
            assertNull(plain.sessionExtrasJson)
        }
    }

    @Test
    fun saveGameRoundTripsEveryRecordField() {
        GameStateRepository(url()).use { repo ->
            val meta = save(flags = listOf("flag_imf_workout_in_progress")).copy(saveName = "대한민국 2000 시작")
            val nations = listOf(nation().copy(nationName = "대한민국", leaderName = "김대중", defconLevel = 4, tensionIndex = 28.5, militaryReadiness = 85))
            val cabinet = listOf(minister(id = "min_def_kor").copy(name = "조성태", role = "국방부 장관", loyalty = 85, personaSeed = "[SEED:P2_HAWK]"))
            val tech = listOf(tech().copy(techTier = 1, researchSlotsUnlocked = 1, unlockedTechsJson = "[\"tech_mat_t1_composite_armor\"]"))
            repo.saveGame(meta, nations, cabinet, tech)

            val loaded = repo.loadSaveGame(1)!!
            assertEquals(meta, loaded.saveGame)
            assertEquals(nations.map { it.copy(updatedAt = 0) }, loaded.nations.map { it.copy(updatedAt = 0) })
            assertEquals(cabinet.map { it.copy(updatedAt = 0) }, loaded.cabinet.map { it.copy(updatedAt = 0) })
            assertEquals(tech.map { it.copy(updatedAt = 0) }, loaded.techProgress.map { it.copy(updatedAt = 0) })
        }
    }

    // ---------------------------------------------------------------- commitTurn

    @Test
    fun commitTurnAdvancesSaveAndPersistsFlagsWhileHistoriesStayOptIn() {
        GameStateRepository().use { repo ->
            val first = save(slot = 0, flags = listOf("initial_flag"))
            repo.saveGame(first, listOf(nation(0)))
            val turn1 = history(0, 1).copy(
                activeCrisisId = "event_2000_01_y2k_aftermath", selectedChoiceId = "y2k_invest_digital_infra", eventFlags = listOf("new_turn1_flag")
            )

            val historyId = repo.commitTurn(
                first.copy(currentMonth = 2, currentTurn = 2, eventFlags = listOf("initial_flag", "new_turn1_flag")),
                listOf(nation(0, readiness = 86)), emptyList(), emptyList(), turn1
            )
            assertTrue(historyId > 0)

            val updated = repo.loadSaveGame(0)!!
            assertEquals(2, updated.saveGame.currentMonth)
            assertEquals(2, updated.saveGame.currentTurn)
            assertEquals(listOf("initial_flag", "new_turn1_flag"), updated.saveGame.eventFlags)
            assertTrue(updated.histories.isEmpty(), "Histories are opt-in on load")

            val histories = repo.getTurnHistories(0)
            assertEquals("y2k_invest_digital_infra", histories.single().selectedChoiceId)
            assertEquals(listOf("new_turn1_flag"), histories.single().eventFlags)
            assertEquals(histories, repo.loadSaveGame(0, includeHistories = true)!!.histories)
        }
    }

    @Test
    fun commitTurnIsAtomic() {
        GameStateRepository(url()).use { repo ->
            commit(repo, turn = 1, readiness = 80)

            rawConnection().use { raw ->
                raw.createStatement().use {
                    it.execute("CREATE TRIGGER t BEFORE INSERT ON turn_histories BEGIN SELECT RAISE(ABORT,'x'); END")
                }
            }

            assertThrows(Exception::class.java) { commit(repo, turn = 2, readiness = 99) }

            val loaded = repo.loadSaveGame(1, includeHistories = true)!!
            assertEquals(1, loaded.saveGame.currentTurn)
            assertEquals(80, loaded.nations.single().militaryReadiness)
            assertEquals(listOf(1), loaded.histories.map { it.turnNumber })

            // Connection is usable again (autocommit restored, no dangling transaction).
            rawConnection().use { it.createStatement().use { st -> st.execute("DROP TRIGGER t") } }
            commit(repo, turn = 2, readiness = 99)
            assertEquals(99, repo.loadSaveGame(1)!!.nations.single().militaryReadiness)
        }
    }

    @Test
    fun commitTurnReplayTruncatesFutureHistory() {
        GameStateRepository().use { repo ->
            for (t in 1..4) commit(repo, turn = t)
            assertEquals(listOf(1, 2, 3, 4), repo.getTurnHistories(1).map { it.turnNumber })

            repo.commitTurn(save(turn = 3), listOf(nation()), emptyList(), emptyList(), history(turn = 3, news = "replayed"))

            val turns = repo.getTurnHistories(1)
            assertEquals(listOf(1, 2, 3), turns.map { it.turnNumber })
            assertEquals("replayed", turns.last().worldNews)
        }
    }

    @Test
    fun commitTurnCreatesSlotThatWasDeleted() {
        GameStateRepository().use { repo ->
            commit(repo, slot = 0, turn = 1)
            repo.deleteSaveGame(0)
            val id = commit(repo, slot = 0, turn = 2)
            assertTrue(id > 0)
            assertEquals(listOf(2), repo.getTurnHistories(0).map { it.turnNumber })
        }
    }

    @Test
    fun recordTurnHistoryReplacesSameTurn() {
        GameStateRepository().use { repo ->
            repo.saveGame(save())
            repo.recordTurnHistory(history(turn = 1, news = "a"))
            repo.recordTurnHistory(history(turn = 1, news = "b"))
            assertEquals(listOf("b"), repo.getTurnHistories(1).map { it.worldNews })
        }
    }

    @Test
    fun copyAndDeleteTurnHistories() {
        GameStateRepository().use { repo ->
            for (t in 1..3) commit(repo, slot = 1, turn = t)
            repo.saveGame(save(slot = 2))
            repo.recordTurnHistory(history(slot = 2, turn = 1, news = "old"))

            repo.copyTurnHistories(1, 2)
            assertEquals(listOf("news-1", "news-2", "news-3"), repo.getTurnHistories(2).map { it.worldNews })
            assertEquals(3, repo.getTurnHistories(1).size)
            assertThrows(IllegalArgumentException::class.java) { repo.copyTurnHistories(1, 1) }

            repo.deleteTurnHistories(2)
            assertTrue(repo.getTurnHistories(2).isEmpty())
            assertEquals(3, repo.getTurnHistories(1).size)
        }
    }

    @Test
    fun saveGameWithHistoriesWritesSnapshotAndHistoriesTogether() {
        GameStateRepository(url()).use { repo ->
            for (t in 1..3) commit(repo, slot = 0, turn = t)
            repo.saveGame(save(slot = 2))
            repo.recordTurnHistory(history(slot = 2, turn = 1, news = "other-campaign"))

            repo.saveGameWithHistories(save(slot = 2, turn = 3), listOf(nation(2, readiness = 70)), emptyList(), emptyList(), 0)
            assertEquals(3, repo.loadSaveGame(2)!!.saveGame.currentTurn)
            assertEquals(listOf("news-1", "news-2", "news-3"), repo.getTurnHistories(2).map { it.worldNews })

            repo.saveGameWithHistories(save(slot = 2, turn = 1), listOf(nation(2)), emptyList(), emptyList(), null)
            assertTrue(repo.getTurnHistories(2).isEmpty(), "null source clears the slot's histories")
            assertThrows(IllegalArgumentException::class.java) {
                repo.saveGameWithHistories(save(slot = 2), emptyList(), emptyList(), emptyList(), 2)
            }

            // A failing history copy rolls the snapshot back too.
            for (t in 1..2) commit(repo, slot = 1, turn = t)
            rawConnection().use { raw ->
                raw.createStatement().use {
                    it.execute("CREATE TRIGGER t BEFORE INSERT ON turn_histories WHEN NEW.slot_id = 2 BEGIN SELECT RAISE(ABORT,'x'); END")
                }
            }
            assertThrows(Exception::class.java) {
                repo.saveGameWithHistories(save(slot = 2, turn = 9), listOf(nation(2, readiness = 11)), emptyList(), emptyList(), 1)
            }
            assertEquals(1, repo.loadSaveGame(2)!!.saveGame.currentTurn)
            assertEquals(80, repo.loadSaveGame(2)!!.nations.single().militaryReadiness)
        }
    }

    @Test
    fun transactionKeepsThePrimaryErrorWhenSqliteAlreadyRolledBack() {
        SqliteDatabase(url()).use { db ->
            val primary = IllegalStateException("disk full")
            val thrown = assertThrows(IllegalStateException::class.java) {
                db.inTransaction {
                    // Simulates SQLite's own auto-rollback (SQLITE_FULL / IOERR): no transaction is active any more.
                    db.connection.createStatement().use { it.execute("ROLLBACK") }
                    throw primary
                }
            }
            assertSame(primary, thrown)
            assertTrue(thrown.suppressed.size >= 2, "failed rollback and autocommit restore are attached, not thrown")
            assertTrue(db.connection.autoCommit, "autocommit flag is restored")
            assertEquals(42, db.inTransaction { 42 }, "connection stays usable")
        }
    }

    // ---------------------------------------------------------------- listing

    @Test
    fun listSaveSlotSummariesValuesAndNulls() {
        GameStateRepository().use { repo ->
            repo.saveGame(
                save(slot = 3, nation = "KOR", turn = 7, month = 7),
                listOf(
                    nation(slot = 3, id = "KOR").copy(
                        defconLevel = 2, resourcesJson = """{"money":1500.5}""", domesticJson = """{"stability":61.25}"""
                    ),
                    nation(slot = 3, id = "USA", isPlayer = false).copy(defconLevel = 5)
                )
            )
            repo.saveGame(save(slot = 1)) // no nation rows
            repo.saveGame(save(slot = 2, nation = "JPN"), listOf(nation(slot = 2, id = "KOR"))) // player row missing
            repo.saveGame(
                save(slot = 4),
                listOf(nation(slot = 4).copy(resourcesJson = "not json", domesticJson = "{}"))
            )

            val summaries = repo.listSaveSlotSummaries()
            assertEquals(listOf(1, 2, 3, 4), summaries.map { it.slotId })

            val s3 = summaries.single { it.slotId == 3 }
            assertEquals("save-3", s3.saveName)
            assertEquals("KOR", s3.playerNationId)
            assertEquals("name-KOR", s3.playerNationName)
            assertEquals(7, s3.currentTurn)
            assertEquals(2000, s3.currentYear)
            assertEquals(7, s3.currentMonth)
            assertEquals(2, s3.defconLevel)
            assertEquals(1500.5, s3.treasury)
            assertEquals(61.25, s3.stability)

            for (slot in listOf(1, 2)) {
                val s = summaries.single { it.slotId == slot }
                assertNull(s.defconLevel)
                assertNull(s.treasury)
                assertNull(s.stability)
            }
            val s4 = summaries.single { it.slotId == 4 }
            assertEquals(4, s4.defconLevel)
            assertNull(s4.treasury)
            assertNull(s4.stability)
        }
    }

    @Test
    fun listSaveGamesSkipsUndecodableRows() {
        GameStateRepository(url()).use { repo ->
            repo.saveGame(save(slot = 1))
            repo.saveGame(save(slot = 2))
            rawConnection().use { raw ->
                raw.createStatement().use {
                    it.execute("UPDATE save_games SET current_turn = 0 WHERE slot_id = 2")
                }
            }
            assertEquals(listOf(1), repo.listSaveGames().map { it.slotId })
            assertEquals(listOf(1, 2), repo.listSaveSlotSummaries().map { it.slotId })
            assertTrue(repo.hasSave(2))
        }
    }

    @Test
    fun deleteCascades() {
        GameStateRepository(url()).use { repo ->
            commit(repo, slot = 1, turn = 1)
            commit(repo, slot = 2, turn = 1)
            repo.deleteSaveGame(1)

            assertNull(repo.loadSaveGame(1))
            rawConnection().use { raw ->
                for (table in listOf("nation_states", "cabinet_ministers", "tech_progress", "turn_histories")) {
                    assertEquals(0L, raw.scalarLong("SELECT COUNT(*) FROM $table WHERE slot_id = 1"), table)
                    assertEquals(1L, raw.scalarLong("SELECT COUNT(*) FROM $table WHERE slot_id = 2"), table)
                }
            }
        }
    }

    // ---------------------------------------------------------------- migration

    private fun createV0Database(path: Path) {
        rawConnection(path).use { raw ->
            raw.createStatement().use { st ->
                st.execute(
                    """CREATE TABLE save_games (slot_id INTEGER PRIMARY KEY NOT NULL, save_name TEXT NOT NULL,
                    current_year INTEGER NOT NULL, current_month INTEGER NOT NULL, current_turn INTEGER NOT NULL,
                    player_nation_id TEXT NOT NULL, player_nation_name TEXT NOT NULL, player_leader TEXT NOT NULL,
                    ideology TEXT NOT NULL, difficulty TEXT NOT NULL DEFAULT 'NORMAL',
                    engine_mode TEXT NOT NULL DEFAULT 'SLM_FAST', event_flags_json TEXT NOT NULL DEFAULT '[]',
                    play_time_seconds INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL, screenshot_path TEXT)"""
                )
                st.execute(
                    """CREATE TABLE turn_histories (history_id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    slot_id INTEGER NOT NULL, turn_number INTEGER NOT NULL, year INTEGER NOT NULL,
                    month INTEGER NOT NULL, world_news TEXT NOT NULL, previous_turn_eval TEXT NOT NULL,
                    active_crisis_id TEXT, active_crisis_title TEXT, selected_choice_id TEXT,
                    selected_choice_label TEXT, applied_modifiers_json TEXT,
                    event_flags_json TEXT NOT NULL DEFAULT '[]', active_crises_json TEXT NOT NULL DEFAULT '[]',
                    custom_player_command TEXT, recorded_at INTEGER NOT NULL,
                    FOREIGN KEY (slot_id) REFERENCES save_games(slot_id) ON DELETE CASCADE)"""
                )
                st.execute(
                    "INSERT INTO save_games VALUES (1,'old',2000,1,1,'KOR','Korea','L','I','NORMAL','SLM_FAST','[]',42,1,1,NULL)"
                )
                for ((turn, news) in listOf(1 to "first", 1 to "dup-newer", 2 to "second")) {
                    st.execute(
                        "INSERT INTO turn_histories (slot_id, turn_number, year, month, world_news, previous_turn_eval, recorded_at) " +
                            "VALUES (1, $turn, 2000, 1, '$news', 'e', 1)"
                    )
                }
            }
        }
    }

    @Test
    fun migrationV0toV4() {
        createV0Database(dbFile())

        GameStateRepository(url()).use { repo ->
            // The v3/v4 save_games rebuilds must not cascade into the child history rows.
            assertEquals(listOf("dup-newer", "second"), repo.getTurnHistories(1).map { it.worldNews })
            // New columns usable on the migrated save row, existing data preserved.
            val loaded = repo.loadSaveGame(1)!!.saveGame
            assertEquals(42L, loaded.playTimeSeconds)
            repo.saveGame(loaded.copy(sessionExtrasJson = "{}"))
            assertEquals("{}", repo.loadSaveGame(1)!!.saveGame.sessionExtrasJson)
            repo.aiContentReports.submit(AiContentReport(slotId = 1, turnNumber = 1, contentKind = AiContentKind.OTHER, contentExcerpt = "x", reason = AiReportReason.OTHER))
            // v3: act checkpoint slots 11..13 are accepted by the widened CHECK constraint.
            repo.saveGame(loaded.copy(slotId = 13, saveName = "act4"))
            assertTrue(repo.hasSave(13))
            repo.copyTurnHistories(1, 13)
            repo.deleteSaveGame(13)
            assertTrue(repo.getTurnHistories(13).isEmpty(), "Foreign-key cascade must still work after the rebuild")
            // v4: the extended reign saves past 2009.12 / T120.
            repo.saveGame(loaded.copy(currentYear = 2049, currentMonth = 12, currentTurn = 600))
            assertEquals(600, repo.loadSaveGame(1)!!.saveGame.currentTurn)
        }

        rawConnection().use { raw ->
            assertEquals(GameStateRepository.SCHEMA_VERSION.toLong(), raw.scalarLong("PRAGMA user_version"))
            assertEquals(4L, raw.scalarLong("PRAGMA user_version"))
            assertThrows(Exception::class.java, { raw.createStatement().use { it.execute("UPDATE save_games SET current_year = 1999") } }, "the lower year bound stays")
            assertThrows(Exception::class.java) {
                raw.createStatement().use {
                    it.execute("INSERT INTO save_games VALUES (14,'x',2000,1,1,'KOR','K','L','I','NORMAL','SLM_FAST','[]',0,1,1,NULL,NULL,NULL,NULL)")
                }
            }
            assertThrows(Exception::class.java) {
                raw.createStatement().use {
                    it.execute(
                        "INSERT INTO turn_histories (slot_id, turn_number, year, month, world_news, previous_turn_eval, recorded_at) " +
                            "VALUES (1, 2, 2000, 1, 'dup', 'e', 1)"
                    )
                }
            }
            assertEquals(1L, raw.scalarLong("SELECT COUNT(*) FROM sqlite_master WHERE name = 'uq_turn_histories_slot_turn'"))
            assertEquals(1L, raw.scalarLong("SELECT COUNT(*) FROM sqlite_master WHERE name = 'idx_ai_content_reports_created_at'"))
            val columns = raw.createStatement().use { st ->
                st.executeQuery("PRAGMA table_info(save_games)").use { rs ->
                    generateSequence { if (rs.next()) rs.getString("name") else null }.toList()
                }
            }
            assertTrue(columns.containsAll(listOf("world_state_json", "resolved_event_ids_json", "session_extras_json")))
        }

        // Re-opening a migrated database is a no-op.
        GameStateRepository(url()).use { repo -> assertEquals(2, repo.getTurnHistories(1).size) }
    }

    @Test
    fun newerSchemaVersionIsRejected() {
        rawConnection().use { it.createStatement().use { st -> st.execute("PRAGMA user_version = 99") } }
        val ex = assertThrows(IllegalStateException::class.java) { GameStateRepository(url()) }
        assertTrue(ex.message!!.contains("99"))
    }

    // ---------------------------------------------------------------- events

    @Test
    fun missingCanonicalEventFileFails() {
        val ex = assertThrows(IllegalArgumentException::class.java) { EventJsonLoader.loadAllFromDirectory(tmp.toFile()) }
        assertTrue(ex.message!!.startsWith("Missing canonical event file"))
    }

    @Test
    fun dbEventQueriesMatchEventRepositorySemantics() {
        fun event(id: String, year: Int?, month: Int?, country: String?) = HistoricalEvent(
            id = id, title = id, description = id, category = "c",
            trigger = EventTrigger(year, month, country),
            choices = listOf(EventChoice("c1", "l", "i"))
        )
        GameStateRepository().use { repo ->
            repo.seedHistoricalEvents(
                listOf(
                    event("global", 2000, 1, null),
                    event("kor_unique", 2000, 1, "KOR"),
                    event("usa_unique", 2000, 1, "USA"),
                    event("generic", null, null, null)
                )
            )
            assertEquals(
                setOf("global", "kor_unique", "usa_unique"),
                repo.queryHistoricalEventsFromDb(2000, 1).map { it.id }.toSet(),
                "no country means every event of the month, like EventRepository.getEventsForTurn(nationId = null)"
            )
            assertEquals(
                setOf("global", "kor_unique"),
                repo.queryHistoricalEventsFromDb(2000, 1, "kor").map { it.id }.toSet()
            )
            assertEquals(listOf("kor_unique"), repo.queryNationUniqueEventsFromDb("Kor").map { it.id })
            assertEquals(listOf("generic"), repo.queryConditionalGenericEventsFromDb().map { it.id })
        }
    }

    // ---------------------------------------------------------------- AI content reports

    private fun report(excerpt: String = "bad text", slot: Int? = 1, createdAt: Long = System.currentTimeMillis()) =
        AiContentReport(
            slotId = slot, turnNumber = 3, contentKind = AiContentKind.WORLD_NEWS, contentExcerpt = excerpt,
            reason = AiReportReason.MISINFORMATION, userNote = "note", engineMode = "SLM_FAST", createdAt = createdAt
        )

    @Test
    fun aiReportsSubmitListCountDeleteExport() {
        GameStateRepository().use { repo ->
            val reports = repo.aiContentReports
            val id1 = reports.submit(report("first", createdAt = 1000))
            val id2 = reports.submit(report("second", slot = null, createdAt = 2000))
            assertTrue(id2 > id1)
            assertEquals(2, reports.count())

            val listed = reports.list()
            assertEquals(listOf("second", "first"), listed.map { it.contentExcerpt })
            assertNull(listed[0].slotId)
            assertEquals(1, listed[1].slotId)
            assertEquals(AiContentKind.WORLD_NEWS, listed[1].contentKind)
            assertEquals(AiReportReason.MISINFORMATION, listed[1].reason)
            assertEquals("note", listed[1].userNote)
            assertEquals("SLM_FAST", listed[1].engineMode)
            assertEquals(listOf("first"), reports.list(limit = 1, offset = 1).map { it.contentExcerpt })

            val out = StringWriter()
            assertEquals(2, reports.exportJsonl(out))
            val lines = out.toString().trimEnd('\n').split('\n')
            assertEquals(2, lines.size)
            val first = org.json.JSONObject(lines[0])
            assertEquals("first", first.getString("content_excerpt"))
            assertEquals("WORLD_NEWS", first.getString("content_kind"))
            assertEquals(1, first.getInt("slot_id"))
            assertTrue(org.json.JSONObject(lines[1]).isNull("slot_id"))

            assertTrue(reports.delete(id1))
            assertFalse(reports.delete(id1))
            assertEquals(1, reports.count())
        }
    }

    @Test
    fun aiReportsSurviveSlotDeletion() {
        GameStateRepository().use { repo ->
            repo.saveGame(save(slot = 1))
            repo.aiContentReports.submit(report(slot = 1))
            repo.deleteSaveGame(1)
            assertEquals(1, repo.aiContentReports.count())
        }
    }

    @Test
    fun aiReportsRejectBlankAndTruncateWithoutSplittingSurrogates() {
        GameStateRepository().use { repo ->
            val reports = repo.aiContentReports
            assertThrows(IllegalArgumentException::class.java) { reports.submit(report("   ")) }

            val emoji = "😀" // one code point, two chars
            val id = reports.submit(report(emoji.repeat(2500)))
            val stored = reports.list().single { it.reportId == id }.contentExcerpt
            assertEquals(2000, stored.codePointCount(0, stored.length))
            assertEquals(4000, stored.length)
            assertTrue(stored.endsWith(emoji))

            reports.submit(report("x".repeat(2000) + emoji))
            val exact = reports.list().first { it.contentExcerpt.startsWith("xxx") }.contentExcerpt
            assertEquals(2000, exact.length)
        }
    }

    @Test
    fun aiReportUserNoteIsCappedWithoutSplittingSurrogates() {
        GameStateRepository().use { repo ->
            val reports = repo.aiContentReports
            val emoji = "😀"
            val id = reports.submit(report().copy(userNote = "a" + emoji.repeat(600)))
            val note = reports.list().single { it.reportId == id }.userNote!!
            assertEquals(AiContentReportRepository.MAX_NOTE_CODE_POINTS, note.codePointCount(0, note.length))
            assertTrue(note.endsWith(emoji), "the cut must not leave a lone high surrogate")

            val nullId = reports.submit(report().copy(userNote = null))
            assertNull(reports.list().single { it.reportId == nullId }.userNote)
        }
    }

    @Test
    fun aiReportsDecodeUnknownEnumNamesAsOther() {
        GameStateRepository(url()).use { repo ->
            rawConnection().use { raw ->
                raw.createStatement().use {
                    it.execute(
                        "INSERT INTO ai_content_reports (content_kind, content_excerpt, reason, created_at) " +
                            "VALUES ('FUTURE_KIND', 'x', 'FUTURE_REASON', 1)"
                    )
                }
            }
            val r = repo.aiContentReports.list().single()
            assertEquals(AiContentKind.OTHER, r.contentKind)
            assertEquals(AiReportReason.OTHER, r.reason)
        }
    }
}
