package com.ironmillennium.core.ui

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.ui.model.ReignRecords
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.advancePastRegimeCrisis
import com.ironmillennium.core.ui.session.TurnStateCodec
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import com.ironmillennium.core.ui.terminal.TerminalText
import org.json.JSONObject
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** EXTENDED_RULE_PLAN A6: frozen official grade, "최근 10년 통치 평가" and reign records past T120. */
class ExtendedScorecardTest {

    private val opened = mutableListOf<AutoCloseable>()

    private fun newController(repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL)): GameSessionController {
        val controller = GameSessionController(eventRepository = EventRepository(), gameStateRepository = repo, aiGameMaster = AiGameMaster(MockLlmEngine()))
        opened += controller
        opened += repo
        return controller
    }

    @AfterEach
    fun tearDown() {
        opened.reversed().forEach { runCatching { it.close() } }
    }

    @Test
    fun officialGradeStaysFrozenThrough240ExtendedTurnsWhileTheRecentDecadeIsRescored() {
        val controller = newController()
        controller.startSession("KOR", gameSeed = 23L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        val official = requireNotNull(controller.sessionState.value.finalScorecard)
        assertNull(controller.extendedReign(), "no recent-decade section on the T120 scorecard")
        assertTrue(controller.continueCampaign())

        repeat(240) { controller.advancePastRegimeCrisis() }
        val session = controller.sessionState.value
        assertEquals(SessionPhase.EXTENDED, session.phase)
        assertEquals(360, session.turnsCompleted)
        assertEquals(official, session.finalScorecard, "the T120 grade is never recomputed")

        val extended = requireNotNull(controller.extendedReign())
        assertEquals(controller.engine.getEndingScorecard(), extended.windowScorecard)
        assertEquals(241, controller.engine.history.first().turn)
        val records = extended.records
        assertTrue(records.peakGdpTurn in 1..360)
        assertTrue(records.peakGdp >= controller.engine.history.maxOf { it.gdp })
        assertTrue(records.longestPeaceStreak in records.peaceStreak..360)

        val screen = AnsiBunkerRenderer(enableAnsiColor = false)
            .renderScorecard(official, session.turnsCompleted, session.phase, controller.engine.difficulty, extended)
        println(screen)
        screen.lines().filter { it.isNotEmpty() }.forEach { assertEquals(69, TerminalText.visibleWidth(it), "'$it'") }
        assertTrue(screen.contains("공식 통치 평가: ${official.grade} 등급"))
        assertTrue(screen.contains("[최근 10년 통치 평가] T241~T360 (2020.01~2029.12)"))

        assertTrue(controller.retire())
        assertEquals(official, controller.sessionState.value.finalScorecard)
        assertEquals(extended, controller.extendedReign(), "retiring shows the same final extended summary")
    }

    @Test
    fun reignRecordsAndTheWindowCardSurviveSaveAndLoad() {
        val controller = newController()
        controller.startSession("KOR", gameSeed = 7L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        assertTrue(controller.continueCampaign())
        repeat(15) { controller.advancePastRegimeCrisis() }
        val extended = requireNotNull(controller.extendedReign())
        assertTrue(controller.saveSession(1, "T136"))
        repeat(3) { controller.advancePastRegimeCrisis() }

        assertTrue(controller.loadSession(1))
        assertEquals(extended, controller.extendedReign())
    }

    @Test
    fun savesWithoutRecordsRebuildThemFromTheEngineHistory() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = newController(repo)
        controller.startSession("KOR")
        repeat(6) { controller.advanceTurn() }
        val live = controller.reignRecords
        assertTrue(controller.saveSession(1, "pre-A6"))
        val full = requireNotNull(repo.loadSaveGame(1))
        val extras = JSONObject(full.saveGame.sessionExtrasJson!!).apply { remove("reignRecords") }.toString()
        repo.saveGame(full.saveGame.copy(sessionExtrasJson = extras), full.nations, full.cabinet, full.techProgress)

        assertTrue(controller.loadSession(1))
        assertEquals(ReignRecords.fromHistory(controller.engine.history), controller.reignRecords)
        assertEquals(live, controller.reignRecords, "the whole reign is still inside the 120-turn history")
    }

    @Test
    fun recordsTrackPeakGdpAndPeaceStreaks() {
        val controller = newController()
        controller.startSession("KOR")
        val base = controller.advanceTurn()
        val turns = listOf(100.0 to false, 300.0 to false, 200.0 to true, 250.0 to false, 260.0 to false, 270.0 to false, 280.0 to false)
        val records = ReignRecords.fromHistory(turns.mapIndexed { i, (gdp, war) -> base.copy(turn = i + 1, gdp = gdp, isAtWar = war) })
        assertEquals(ReignRecords(peakGdp = 300.0, peakGdpTurn = 2, peaceStreak = 4, longestPeaceStreak = 4), records)
        assertEquals(0, records.after(base.copy(turn = 8, isAtWar = true)).peaceStreak)
        assertEquals(4, records.after(base.copy(turn = 8, isAtWar = true)).longestPeaceStreak)
    }

    @Test
    fun snapshotsWithoutWindowBaselinesDecodeAsMissing() {
        val controller = newController()
        controller.startSession("KOR")
        val snapshot = controller.advanceTurn()
        val encoded = TurnStateCodec.encodeHistory(listOf(snapshot))
        assertEquals(listOf(snapshot), TurnStateCodec.decodeHistory(encoded))
        assertTrue(snapshot.hasWindowBaseline)

        val beforeRepeatables = TurnStateCodec.encodeHistory(listOf(snapshot.copy(repeatableLevels = 3)))
        beforeRepeatables.getJSONObject(0).remove("repeatableLevels")
        assertEquals(0, TurnStateCodec.decodeHistory(beforeRepeatables).single().repeatableLevels)

        listOf("potentialGdp", "victories", "defeats", "techTier", "techsResearched").forEach { encoded.getJSONObject(0).remove(it) }
        assertFalse(TurnStateCodec.decodeHistory(encoded).single().hasWindowBaseline)
    }
}
