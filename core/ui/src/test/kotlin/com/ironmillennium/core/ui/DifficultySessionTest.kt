package com.ironmillennium.core.ui

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.model.SaveGameRecord
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.SaveSlotService
import org.json.JSONObject
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DifficultySessionTest {

    private val event = HistoricalEvent(
        id = "event_difficulty_probe",
        title = "예산 감사",
        description = "감사 결과 발표",
        category = "사회",
        trigger = EventTrigger(year = 2000, month = 1),
        choices = listOf(EventChoice("audit", "예산 환수", "안정도 하락", mapOf("stability_delta" to -2, "money_delta" to 500000000.0)))
    )
    private val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
    private val controllers = mutableListOf<GameSessionController>()

    private fun controller(): GameSessionController =
        GameSessionController(eventRepository = EventRepository().apply { loadEvents(listOf(event)) }, gameStateRepository = repo)
            .also { controllers += it }

    @AfterEach
    fun tearDown() {
        controllers.forEach { it.close() }
        repo.close()
    }

    private fun stabilityDelta(c: GameSessionController): Double =
        (requireNotNull(c.crisisState.value).choices.single().rawModifiers["stability_delta"] as Number).toDouble()

    @Test
    fun `a new session runs on the chosen difficulty and shows it`() {
        val c = controller()
        c.startSession("KOR", difficulty = Difficulty.HARD)

        assertEquals(Difficulty.HARD, c.engine.difficulty)
        assertEquals(Difficulty.HARD, c.dashboardState.value.header.difficulty)
        assertEquals(-2 * Difficulty.HARD.eventSeverityMul, stabilityDelta(c), 1e-9)
    }

    @Test
    fun `difficulty survives manual save, autosave commit and load`() {
        val first = controller()
        first.startSession("KOR", difficulty = Difficulty.EASY)
        assertTrue(first.saveSession(1, "easy run"))
        first.signBriefing()
        assertTrue(first.selectCrisisChoice("audit"))
        first.advanceTurn()

        val second = controller()
        second.startSession("USA")
        assertEquals(Difficulty.NORMAL, second.engine.difficulty)
        assertTrue(second.loadSession(1))
        assertEquals(Difficulty.EASY, second.engine.difficulty)
        assertEquals(-2 * Difficulty.EASY.eventSeverityMul, stabilityDelta(second), 1e-9)

        val third = controller()
        assertTrue(third.loadSession(SaveGameRecord.AUTOSAVE_SLOT))
        assertEquals(Difficulty.EASY, third.engine.difficulty)
    }

    @Test
    fun `extras without a difficulty decode as NORMAL`() {
        val c = controller()
        c.startSession("KOR", difficulty = Difficulty.HARD)
        assertTrue(c.saveSession(2, "hard run"))
        val json = requireNotNull(repo.loadSaveGame(2)).saveGame.sessionExtrasJson
        assertEquals(Difficulty.HARD, SaveSlotService.decodeExtras(json)?.difficulty)

        val legacy = JSONObject(json).apply { remove("difficulty") }.toString()
        assertEquals(Difficulty.NORMAL, SaveSlotService.decodeExtras(legacy)?.difficulty)
    }
}
