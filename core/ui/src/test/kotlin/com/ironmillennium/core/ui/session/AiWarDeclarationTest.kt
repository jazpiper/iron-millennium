package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.rules.DefconCalculator
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** BALANCE_PLAN.md B4: the rival's war reaches the session, survives save/load and ends by armistice. */
class AiWarDeclarationTest {

    private val dbFile = File.createTempFile("iron_ai_war_", ".db")
    private val repo = GameStateRepository("jdbc:sqlite:${dbFile.absolutePath}")
    private val controller = GameSessionController(
        eventRepository = EventRepository(), gameStateRepository = repo, audioService = MockAudioEngineService()
    )

    private val replayDbFile = File.createTempFile("iron_ai_war_replay_", ".db")
    private val replayRepo = GameStateRepository("jdbc:sqlite:${replayDbFile.absolutePath}")
    private val replay = GameSessionController(
        eventRepository = EventRepository(), gameStateRepository = replayRepo, audioService = MockAudioEngineService()
    )

    @AfterEach
    fun tearDown() {
        controller.close()
        repo.close()
        dbFile.delete()
        replay.close()
        replayRepo.close()
        replayDbFile.delete()
    }

    /** KOR on seed 42 with CHN in WAR_CRISIS and no deterrent: CHN declares war on the third turn. */
    private fun startRivalCrisis(session: GameSessionController) {
        session.startSession("KOR", gameSeed = 42L)
        val world = session.turnEngine.worldState
        session.turnEngine.worldState = world.copy(
            relations = world.relations + mapOf((NationId.CHN to NationId.KOR) to -95.0, (NationId.KOR to NationId.CHN) to -95.0)
        )
        session.engine.state.bonusDeterrence = -100.0
    }

    @Test
    fun `mid-war save and load replays the same turns as an uninterrupted run`() {
        startRivalCrisis(controller)
        startRivalCrisis(replay)
        repeat(5) {
            controller.advanceTurn()
            replay.advanceTurn()
        }
        assertTrue(controller.engine.state.isAtWar, "fixture must be mid-war")

        assertTrue(replay.saveSession(3, "mid-war"))
        assertTrue(replay.loadSession(3))

        val uninterrupted = List(8) { controller.advanceTurn() }
        val reloaded = List(8) { replay.advanceTurn() }
        assertEquals(uninterrupted, reloaded)
        assertEquals(controller.engine.state, replay.engine.state)
        assertEquals(controller.engine.history, replay.engine.history)
        assertEquals(controller.worldState, replay.worldState)
        assertEquals(controller.activeWarTarget, replay.activeWarTarget)
    }

    @Test
    fun `rival war is declared, persisted and ended by armistice`() {
        startRivalCrisis(controller)

        repeat(3) { controller.advanceTurn() }
        val war = requireNotNull(controller.activeWarTarget) { "rival declared no war" }
        assertEquals("CHN", war.targetNationId)
        assertTrue(controller.warNotice!!.contains("선전포고"))
        assertTrue(controller.briefingState.value.previousTurnAudit.contains("선전포고"))
        // The declaration turn itself is already wartime: DEFCON 1 matches the briefing.
        assertTrue(controller.engine.state.isAtWar)
        assertEquals(1, controller.calculateDefcon())
        assertTrue(controller.deriveDynamicStateFlags(controller.engine.state, 1).contains("state_border_tension_high"))

        // A save/load of the declaration turn keeps the war notice in the briefing.
        assertTrue(controller.saveSession(2, "declared"))
        assertTrue(controller.loadSession(2))
        assertTrue(controller.warNotice!!.contains("선전포고"))
        assertTrue(controller.briefingState.value.previousTurnAudit.contains("선전포고"))
        assertEquals(1, controller.calculateDefcon())

        controller.advanceTurn()
        assertTrue(controller.engine.state.isAtWar)
        assertEquals(1, controller.calculateDefcon())

        assertTrue(controller.saveSession(1, "war"))
        assertTrue(controller.loadSession(1))
        assertEquals(war, controller.activeWarTarget)
        assertEquals(1, DefconCalculator.of(controller.engine.state))

        controller.activeWarTarget = war.copy(forcePeace = true)
        controller.advanceTurn()
        assertNull(controller.activeWarTarget)
        assertTrue(controller.warNotice!!.contains("휴전"))
        assertTrue(controller.worldState.getRelation(NationId.CHN, NationId.KOR) >= SimulationConstants.TRUCE_RIVAL_RELATION)
    }
}
