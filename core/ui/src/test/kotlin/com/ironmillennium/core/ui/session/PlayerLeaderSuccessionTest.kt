package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.SessionPhase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** POLITICS_PLAN P2: the player's leader follows the historical schedule in the campaign and is fictional from "continue". */
class PlayerLeaderSuccessionTest {

    private val opened = mutableListOf<AutoCloseable>()

    @AfterEach
    fun tearDown() {
        opened.reversed().forEach { runCatching { it.close() } }
    }

    private fun controller(repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL)) =
        GameSessionController(eventRepository = EventRepository(), gameStateRepository = repo, aiGameMaster = AiGameMaster(MockLlmEngine()))
            .also { opened += it; opened += repo }

    private fun GameSessionController.playTo(turn: Int) {
        while (engine.state.turn < turn) {
            if (sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) assertTrue(continueCampaign())
            else advanceTurn()
        }
    }

    @Test
    fun korChangesGovernmentAtT38AndT98WithANoticeAndAHoneymoon() {
        val c = controller()
        c.startSession("KOR", gameSeed = 7L)
        assertEquals("김대중 (Kim Dae-jung)", c.sessionState.value.playerLeaderName)

        c.playTo(37)
        assertEquals("김대중 (Kim Dae-jung)", c.sessionState.value.playerLeaderName)
        assertFalse(c.briefingState.value.previousTurnAudit.contains("정권 교체"))
        val ideologyKim = c.governmentIdeology

        c.advanceTurn()
        assertEquals(38, c.engine.state.turn)
        assertEquals("노무현 (Roh Moo-hyun)", c.sessionState.value.playerLeaderName)
        assertEquals("노무현 (Roh Moo-hyun)", c.dashboardState.value.header.leaderName)
        assertTrue(
            c.briefingState.value.previousTurnAudit.contains("정권 교체: 김대중 (Kim Dae-jung) → 노무현 (Roh Moo-hyun)"),
            c.briefingState.value.previousTurnAudit
        )
        assertNotEquals(ideologyKim, c.governmentIdeology, "the government's leaning comes from the new leader's profile")

        c.advanceTurn()
        val honeymoon = c.engine.lastStepBreakdown!!.terms.getValue("op_honeymoon")
        assertTrue(honeymoon < 0.0 && honeymoon >= -5.0, "one-time −5 in the month the new government takes office: $honeymoon")
        assertFalse(c.briefingState.value.previousTurnAudit.contains("정권 교체"), "the notice is shown once")
        c.advanceTurn()
        assertEquals(0.0, c.engine.lastStepBreakdown!!.terms.getValue("op_honeymoon"))

        c.playTo(98)
        assertEquals("이명박 (Lee Myung-bak)", c.sessionState.value.playerLeaderName)
        assertTrue(c.briefingState.value.previousTurnAudit.contains("정권 교체: 노무현 (Roh Moo-hyun) → 이명박 (Lee Myung-bak)"))
    }

    @Test
    fun saveLoadMidCampaignKeepsTheRulingLeader() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val a = controller(repo)
        a.startSession("KOR", gameSeed = 11L)
        a.playTo(37)
        assertTrue(a.saveSession(1, "before-roh"))
        a.playTo(50)
        assertTrue(a.saveSession(2, "roh"))
        assertEquals("노무현 (Roh Moo-hyun)", repo.loadSaveGame(2)!!.saveGame.playerLeader)

        val b = controller(repo)
        b.startSession("USA", gameSeed = 1L)
        assertTrue(b.loadSession(2))
        assertEquals("노무현 (Roh Moo-hyun)", b.sessionState.value.playerLeaderName)
        assertEquals("노무현 (Roh Moo-hyun)", b.worldState.leaders[NationId.KOR])

        assertTrue(b.loadSession(1))
        assertEquals("김대중 (Kim Dae-jung)", b.sessionState.value.playerLeaderName)
        b.advanceTurn()
        assertEquals("노무현 (Roh Moo-hyun)", b.sessionState.value.playerLeaderName)
        assertTrue(b.briefingState.value.previousTurnAudit.contains("정권 교체"))
    }

    @Test
    fun sameSeedGivesTheSamePlayerSuccessorAndItSurvivesSaveLoad() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val a = controller(repo)
        a.startSession("KOR", gameSeed = 21L)
        a.playTo(125)
        assertTrue(a.saveSession(3, "extended"))
        a.playTo(135)

        val b = controller()
        b.startSession("KOR", gameSeed = 21L)
        b.playTo(135)
        assertEquals(a.worldState.leaders, b.worldState.leaders)
        assertEquals(a.worldState.leaderTerms, b.worldState.leaderTerms)
        assertEquals(a.engine.state.stability, b.engine.state.stability, 1e-9)

        val c = controller(repo)
        assertTrue(c.loadSession(3))
        val successor = c.sessionState.value.playerLeaderName
        assertEquals(a.worldState.leaders[NationId.KOR], successor)
        c.playTo(135)
        assertEquals(a.worldState.leaderTerms, c.worldState.leaderTerms)
        assertEquals(successor, c.sessionState.value.playerLeaderName, "no player election before P3")
    }
}
