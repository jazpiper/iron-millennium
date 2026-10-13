package com.ironmillennium.core.ui

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.GameSessionController
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager

/**
 * `fixtures/v3_legacy_saves.db` was written by the pre-v4 code (schema v3, extras with `gameOver`): slot 0 = KOR
 * campaign finished at T120, slot 1 = mid-campaign T13, slot 2 = regime collapse at T6. Act checkpoints and the
 * seeded event table were dropped to keep the file small.
 */
class LegacyV3SaveMigrationTest {

    @TempDir
    lateinit var tempDir: Path

    private val opened = mutableListOf<AutoCloseable>()

    @AfterEach
    fun tearDown() {
        opened.reversed().forEach { runCatching { it.close() } }
    }

    private fun fixtureCopy(): Path {
        val target = tempDir.resolve("legacy.db")
        checkNotNull(javaClass.getResourceAsStream("/fixtures/v3_legacy_saves.db")).use { Files.copy(it, target) }
        return target
    }

    private fun userVersion(path: Path): Int =
        DriverManager.getConnection("jdbc:sqlite:$path").use { c ->
            c.createStatement().use { s -> s.executeQuery("PRAGMA user_version").use { it.next(); it.getInt(1) } }
        }

    @Test
    fun v3SavesMigrateToV4AndLoadIntoTheirSessionPhases() {
        val path = fixtureCopy()
        assertEquals(3, userVersion(path))
        val repo = GameStateRepository.openFile(path).also { opened += it }
        assertEquals(4, userVersion(path))
        assertEquals(listOf(0, 1, 2), repo.listSaveSlotSummaries().map { it.slotId }.sorted())
        assertEquals(listOf(120, 12, 6), listOf(0, 1, 2).map { repo.getTurnHistories(it).size }, "the rebuild keeps child rows")

        val controller = GameSessionController(
            eventRepository = EventRepository(),
            gameStateRepository = repo,
            aiGameMaster = AiGameMaster(MockLlmEngine())
        ).also { opened += it }
        assertEquals(SessionPhase.CAMPAIGN_COMPLETE, controller.getSaveSlot(0)!!.phase, "gameOver at T120 → scorecard")
        assertEquals(SessionPhase.CAMPAIGN, controller.getSaveSlot(1)!!.phase)
        assertEquals(SessionPhase.ENDED, controller.getSaveSlot(2)!!.phase, "gameOver before T120 → ended")

        // Slot 0 first: loading another slot mirrors it into the autosave.
        assertTrue(controller.loadSession(0))
        assertNull(controller.lastLoadNotice)
        val complete = controller.sessionState.value
        assertEquals(SessionPhase.CAMPAIGN_COMPLETE, complete.phase)
        assertEquals(WarRoomScreenView.SCORECARD, complete.activeView)
        assertEquals(121, controller.engine.state.turn, "v3 clamped current_turn to 120; the engine keeps 121")
        val official = checkNotNull(complete.finalScorecard) { "a pre-v4 finished save recomputes its scorecard" }
        assertTrue(controller.continueCampaign())
        controller.advanceTurn()
        assertEquals(true, controller.lastCommitSucceeded, "a 2010 autosave must pass the v4 CHECK")
        assertEquals(2010, repo.loadSaveGame(0)!!.saveGame.currentYear)
        assertEquals(122, repo.loadSaveGame(0)!!.saveGame.currentTurn)
        assertEquals(official, controller.sessionState.value.finalScorecard)

        assertTrue(controller.loadSession(1))
        assertEquals(SessionPhase.CAMPAIGN, controller.sessionState.value.phase)
        assertEquals(13, controller.engine.state.turn)
        assertEquals(WarRoomScreenView.BRIEFING, controller.sessionState.value.activeView)

        assertTrue(controller.loadSession(2))
        assertEquals(SessionPhase.ENDED, controller.sessionState.value.phase)
        assertNotNull(controller.sessionState.value.finalScorecard)
        assertFalse(controller.continueCampaign(), "a collapsed regime cannot continue")
    }
}
