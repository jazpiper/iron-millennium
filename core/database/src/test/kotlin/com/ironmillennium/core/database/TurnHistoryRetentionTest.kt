package com.ironmillennium.core.database

import com.ironmillennium.core.database.model.*
import com.ironmillennium.core.database.repository.GameStateRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.DriverManager

/** Turn history storage: per-turn flag deltas with cumulative reads, legacy cumulative rows, the 240-row cap. */
class TurnHistoryRetentionTest {

    @TempDir
    lateinit var tmp: Path

    private val url get() = "jdbc:sqlite:${tmp.resolve("game.db").toAbsolutePath()}"

    private fun save(slot: Int = 1, turn: Int) = SaveGameRecord(
        slotId = slot, saveName = "save-$slot", currentYear = 2000, currentMonth = 1, currentTurn = turn,
        playerNationId = "KOR", playerNationName = "Korea", playerLeader = "leader", ideology = "ideo"
    )

    private fun history(turn: Int, flags: List<String>, slot: Int = 1) = TurnHistoryRecord(
        slotId = slot, turnNumber = turn, year = 2000, month = 1, worldNews = "news-$turn", previousTurnEval = "eval",
        eventFlags = flags
    )

    private fun commit(repo: GameStateRepository, turn: Int, flags: List<String>, slot: Int = 1) =
        repo.commitTurn(save(slot, turn), emptyList(), emptyList(), emptyList(), history(turn, flags, slot))

    /** Sorted cumulative flags as the session writes them: one new flag every 7 turns. */
    private fun flagsAt(turn: Int): List<String> = (1..turn step 7).map { "flag_%04d".format(it) }

    private fun rawFlags(slot: Int, turn: Int): String = DriverManager.getConnection(url).use { c ->
        c.prepareStatement("SELECT event_flags_json FROM turn_histories WHERE slot_id = ? AND turn_number = ?").use { ps ->
            ps.setInt(1, slot)
            ps.setInt(2, turn)
            ps.executeQuery().use { rs -> rs.next(); rs.getString(1) }
        }
    }

    private fun insertLegacyRows(slot: Int, turns: IntRange, flags: (Int) -> List<String>) {
        DriverManager.getConnection(url).use { c ->
            c.prepareStatement(
                "INSERT INTO turn_histories (slot_id, turn_number, year, month, world_news, previous_turn_eval, event_flags_json, recorded_at) " +
                    "VALUES (?, ?, 2000, 1, ?, 'eval', ?, 0)"
            ).use { ps ->
                for (turn in turns) {
                    ps.setInt(1, slot)
                    ps.setInt(2, turn)
                    ps.setString(3, "legacy-$turn")
                    ps.setString(4, org.json.JSONArray(flags(turn)).toString())
                    ps.executeUpdate()
                }
            }
        }
    }

    @Test
    fun rowsStoreOnlyAddedFlagsAndReadCumulative() {
        GameStateRepository(url).use { repo ->
            for (turn in 1..20) commit(repo, turn, flagsAt(turn))

            assertEquals("""{"added":["flag_0008"]}""", rawFlags(1, 8))
            assertEquals("""{"added":[]}""", rawFlags(1, 9))
            assertEquals((1..20).map(::flagsAt), repo.getTurnHistories(1).map { it.eventFlags })
            assertEquals(flagsAt(13), repo.getTurnHistory(1, 13)!!.eventFlags)
            assertNull(repo.getTurnHistory(1, 21))
        }
    }

    @Test
    fun flagListsThatAreNotSortedSupersetsAreStoredInFull() {
        GameStateRepository(url).use { repo ->
            commit(repo, 1, listOf("b", "a"))
            commit(repo, 2, listOf("a"))
            commit(repo, 3, listOf("a", "c"))

            assertEquals("""["b","a"]""", rawFlags(1, 1))
            assertEquals("""["a"]""", rawFlags(1, 2))
            assertEquals(listOf(listOf("b", "a"), listOf("a"), listOf("a", "c")), repo.getTurnHistories(1).map { it.eventFlags })
        }
    }

    @Test
    fun legacyCumulativeRowsReadUnchangedAndNewRowsChainOntoThem() {
        GameStateRepository(url).use { repo -> commit(repo, 1, emptyList()) }
        DriverManager.getConnection(url).use { c -> c.createStatement().use { it.executeUpdate("DELETE FROM turn_histories") } }
        insertLegacyRows(1, 1..30, ::flagsAt)

        GameStateRepository(url).use { repo ->
            assertEquals((1..30).map(::flagsAt), repo.getTurnHistories(1).map { it.eventFlags })
            commit(repo, 31, flagsAt(31))
            assertEquals("""{"added":[]}""", rawFlags(1, 31))
            assertEquals(flagsAt(31), repo.getTurnHistory(1, 31)!!.eventFlags)
            assertEquals(flagsAt(29), repo.getTurnHistory(1, 29)!!.eventFlags)
        }
    }

    @Test
    fun commitTurnKeepsTheNewest240RowsAndRebasesTheOldest() {
        GameStateRepository(url).use { repo ->
            for (turn in 1..300) commit(repo, turn, flagsAt(turn))

            val rows = repo.getTurnHistories(1)
            assertEquals(GameStateRepository.MAX_TURN_HISTORIES, rows.size)
            assertEquals((61..300).toList(), rows.map { it.turnNumber })
            assertEquals((61..300).map(::flagsAt), rows.map { it.eventFlags })
            assertTrue(rawFlags(1, 61).startsWith("["), "the oldest kept row carries the full set")
        }
    }

    @Test
    fun copiesOfLegacyLongHistoriesArePruned() {
        GameStateRepository(url).use { repo -> commit(repo, 1, emptyList()) }
        DriverManager.getConnection(url).use { c -> c.createStatement().use { it.executeUpdate("DELETE FROM turn_histories") } }
        insertLegacyRows(1, 1..300, ::flagsAt)

        GameStateRepository(url).use { repo ->
            repo.saveGameWithHistories(save(slot = 2, turn = 300), emptyList(), emptyList(), emptyList(), historiesFromSlot = 1)
            repo.saveGame(save(slot = 3, turn = 300))
            repo.copyTurnHistories(1, 3)
            for (slot in listOf(2, 3)) {
                val rows = repo.getTurnHistories(slot)
                assertEquals((61..300).toList(), rows.map { it.turnNumber }, "slot $slot")
                assertEquals((61..300).map(::flagsAt), rows.map { it.eventFlags }, "slot $slot")
            }
            assertEquals(300, repo.getTurnHistories(1).size, "the source slot is untouched until its next commit")
            commit(repo, 301, flagsAt(301))
            assertEquals((62..301).map(::flagsAt), repo.getTurnHistories(1).map { it.eventFlags })
        }
    }

    @Test
    fun replacingAMiddleTurnKeepsLaterTurnsExact() {
        GameStateRepository(url).use { repo ->
            commit(repo, 1, listOf("a"))
            commit(repo, 2, listOf("a", "b"))
            commit(repo, 3, listOf("a", "b", "c"))

            repo.recordTurnHistory(history(2, listOf("a", "x")))

            assertEquals(listOf(listOf("a"), listOf("a", "x"), listOf("a", "b", "c")), repo.getTurnHistories(1).map { it.eventFlags })
            assertEquals(listOf("news-1", "news-2", "news-3"), repo.getTurnHistories(1).map { it.worldNews })
        }
    }
}
