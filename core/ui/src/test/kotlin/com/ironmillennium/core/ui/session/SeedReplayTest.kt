package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** BALANCE_PLAN.md §7 T3: crises, business cycle and shock sizes follow the game seed, so a seed replays exactly. */
class SeedReplayTest {

    private val files = mutableListOf<File>()
    private val repos = mutableListOf<GameStateRepository>()
    private val sessions = mutableListOf<GameSessionController>()

    @AfterEach
    fun tearDown() {
        sessions.forEach { it.close() }
        repos.forEach { it.close() }
        files.forEach { it.delete() }
    }

    private fun session(seed: Long): GameSessionController {
        val file = File.createTempFile("iron_seed_replay_", ".db").also { files += it }
        val repo = GameStateRepository("jdbc:sqlite:${file.absolutePath}").also { repos += it }
        return GameSessionController(eventRepository = EventRepository(), gameStateRepository = repo, audioService = MockAudioEngineService())
            .also { sessions += it }
            .apply { startSession("KOR", gameSeed = seed) }
    }

    /** One player turn: the first affordable crisis choice, then advance; returns the turn's crisis id and snapshot. */
    private fun play(c: GameSessionController): Pair<String?, TurnSnapshot> {
        c.signBriefing()
        val crisis = c.crisisState.value?.takeIf { !it.isResolved }
        crisis?.let { modal -> modal.choices.firstOrNull { c.selectCrisisChoice(it.choiceId) } }
        return crisis?.eventId to c.advanceTurn()
    }

    @Test
    fun `same seed replays identical crises and turns, another seed does not`() {
        val first = session(7L)
        val second = session(7L)
        val other = session(8L)
        val runFirst = List(40) { play(first) }
        val runSecond = List(40) { play(second) }
        val runOther = List(40) { play(other) }
        assertEquals(runFirst, runSecond)
        assertNotEquals(runFirst.map { it.second.gdp }, runOther.map { it.second.gdp }, "another seed should change the economy")
    }

    @Test
    fun `crisis choice among same-tier candidates follows the seed`() {
        fun generic(id: String) = HistoricalEvent(
            id = id, title = id, description = id, category = "정치", trigger = EventTrigger(requiredFlags = listOf("flag_x")),
            choices = listOf(EventChoice("a", "a", "a", emptyMap()))
        )
        val scheduled = HistoricalEvent(
            id = "dated", title = "dated", description = "dated", category = "정치", trigger = EventTrigger(year = 2000, month = 1),
            choices = listOf(EventChoice("a", "a", "a", emptyMap()))
        )
        val repo = EventRepository().apply { loadEvents(listOf(generic("g1"), generic("g2"), generic("g3"), scheduled)) }
        fun pick(seed: Long, turn: Int) = CrisisDirector(repo).selectEvent(turn, "KOR", setOf("flag_x"), seed)?.id

        assertEquals("dated", pick(5L, 1), "a scheduled event outranks generic ones regardless of seed")
        val picks = (1L..30L).map { pick(it, 2) }
        assertEquals(picks, (1L..30L).map { pick(it, 2) })
        assertEquals(setOf("g1", "g2", "g3"), picks.toSet())
    }

    @Test
    fun `mid-game save and load replays the same turns as an uninterrupted run`() {
        val uninterrupted = session(2026L)
        val reloaded = session(2026L)
        repeat(30) {
            play(uninterrupted)
            play(reloaded)
        }
        assertTrue(reloaded.saveSession(3, "T31"))
        assertTrue(reloaded.loadSession(3))
        assertEquals(2026L, reloaded.gameSeed)

        assertEquals(List(30) { play(uninterrupted) }, List(30) { play(reloaded) })
        assertEquals(uninterrupted.engine.state, reloaded.engine.state)
        assertEquals(uninterrupted.engine.history, reloaded.engine.history)
    }
}
