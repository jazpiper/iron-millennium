package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.persona.PersonaOrchestrator
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.loader.EventJsonLoader
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticActionCatalog
import com.ironmillennium.core.ui.model.SessionPhase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** POLITICS_PLAN P3 in the session: election notices, save/load across an election, leaning effects, power struggle. */
class PlayerElectionSessionTest {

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
    fun korElectionAtT158IsAnnouncedHeldAndReplayedAfterLoad() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val a = controller(repo)
        a.startSession("KOR", gameSeed = 21L)
        a.playTo(158)
        assertTrue(a.briefingState.value.previousTurnAudit.contains("이번 달 말 대통령 선거"), a.briefingState.value.previousTurnAudit)
        val incumbent = a.sessionState.value.playerLeaderName
        assertTrue(a.saveSession(1, "election-month"))

        a.advanceTurn()
        val held = requireNotNull(a.lastPlayerSuccession)
        val notice = a.briefingState.value.previousTurnAudit
        assertTrue(notice.contains("대통령 선거:") && notice.contains("여당 득표율"), notice)
        assertEquals(held.next.name, a.sessionState.value.playerLeaderName)
        assertTrue(held.next.name != incumbent, "KOR's single term always seats a new president")
        assertTrue(a.saveSession(2, "after-election"))

        // Same seed and saved state → the same election result.
        val b = controller(repo)
        assertTrue(b.loadSession(1))
        b.advanceTurn()
        assertEquals(held, b.lastPlayerSuccession)
        assertEquals(notice, b.briefingState.value.previousTurnAudit)

        // A save from after the election restores its notice and the new government.
        val c = controller(repo)
        assertTrue(c.loadSession(2))
        assertTrue(c.briefingState.value.previousTurnAudit.contains("대통령 선거:"))
        assertEquals(held.next.name, c.sessionState.value.playerLeaderName)
        assertEquals(held.next.ideology, c.governmentIdeology, 1e-12)
        c.advanceTurn()
        a.advanceTurn()
        assertEquals(a.engine.state.stability, c.engine.state.stability, 1e-9)
    }

    @Test
    fun opinionCostsScaleWithTheGovernmentsLeaning() {
        val hawkish = mapOf("stability_delta" to -2, "political_power_delta" to 15, "opposition_delta" to 10)
        val dovish = mapOf("stability_delta" to -2, "political_power_delta" to -10, "opposition_delta" to 10)
        val armed = mapOf("political_power_delta" to -5, "military_readiness_delta" to 5, "opposition_delta" to 10)
        assertEquals(Leaning.HAWKISH, CrisisDirector.choiceLeaning(hawkish))
        assertEquals(Leaning.DOVISH, CrisisDirector.choiceLeaning(dovish))
        assertEquals(Leaning.HAWKISH, CrisisDirector.choiceLeaning(armed), "readiness decides before political power")

        fun cost(mods: Map<String, Any>, gov: Leaning) = (CrisisDirector.leaningScaled(mods, gov)["opposition_delta"] as Number).toDouble()
        assertEquals(7.0, cost(hawkish, Leaning.HAWKISH), 1e-9)
        assertEquals(13.0, cost(hawkish, Leaning.DOVISH), 1e-9)
        assertEquals(7.0, cost(dovish, Leaning.DOVISH), 1e-9)
        assertEquals(10.0, cost(dovish, Leaning.CENTRIST), 1e-9)
        // Opposition relief (negative deltas) is never scaled.
        assertEquals(-5.0, cost(dovish + ("opposition_delta" to -5), Leaning.DOVISH), 1e-9)

        // The selected crisis already carries the scaled cost, so the modal and the applied delta agree.
        val event = HistoricalEvent(
            id = "leaning_test", title = "t", description = "d", category = "정치", trigger = EventTrigger(year = 2000, month = 1),
            choices = listOf(EventChoice("hawk", "강경", "x", hawkish), EventChoice("dove", "온건", "x", dovish))
        )
        val director = CrisisDirector(EventRepository().apply { loadEvents(listOf(event)) }, governmentIdeology = { 0.1 })
        val picked = director.selectEvent(1, "KOR", emptySet(), 1L)!!
        assertEquals(13.0, (picked.choices.first { it.choiceId == "hawk" }.stateModifiers["opposition_delta"] as Number).toDouble(), 1e-9)
        val state = SimulationState(opposition = 0.0)
        director.resolve("dove", state)
        assertEquals(7.0, state.opposition, 1e-9)
    }

    @Test
    fun powerStruggleChoiceLimitsDiplomacyToOneActionPerMonth() {
        val state = SimulationState()
        CrisisDirector(EventRepository()).applyStateModifiers(mapOf(CrisisDirector.POWER_STRUGGLE_TURNS_KEY to 3), state)
        assertEquals(3, state.powerStruggleTurns)

        val c = controller()
        c.startSession("CHN", gameSeed = 3L)
        val action = DiplomaticActionCatalog.CATALOG.keys.first()
        c.engine.state.powerStruggleTurns = 3
        assertTrue(c.queueDiplomaticAction(NationId.USA, action))
        assertFalse(c.queueDiplomaticAction(NationId.JPN, action), "one diplomatic slot during a power struggle")
        c.advanceTurn()
        assertEquals(2, c.engine.state.powerStruggleTurns)
    }

    @Test
    fun theProceduralPowerStruggleTemplateNeedsTheP1FlagAndCarriesTheEffect() {
        val event = EventJsonLoader.loadAllFromDirectory(File("../../data/events")).firstOrNull { it.id == "event_proc_pol_power_struggle" }
        assertNotNull(event)
        assertTrue(CrisisDirector.POWER_STRUGGLE_FLAG in event!!.trigger.requiredFlags)
        assertTrue(event.recurrence?.extendedOnly == true, "campaign unchanged")
        assertTrue(event.choices.all { (it.stateModifiers[CrisisDirector.POWER_STRUGGLE_TURNS_KEY] as Number).toInt() == 3 })
    }

    @Test
    fun personaToneLeansWithTheGovernment() {
        val calm = PersonaMetrics(tensionIndex = 40.0, stability = 60.0)
        val hawk = PersonaOrchestrator.calculateWeights(calm.copy(governmentIdeology = 1.0))
        val dove = PersonaOrchestrator.calculateWeights(calm.copy(governmentIdeology = 0.0))
        val neutral = PersonaOrchestrator.calculateWeights(calm)
        assertEquals(neutral.hawk + PersonaOrchestrator.LEANING_TONE, hawk.hawk, 1e-9)
        assertEquals(neutral.dove + PersonaOrchestrator.LEANING_TONE, dove.dove, 1e-9)
        assertTrue(hawk.hawk - hawk.dove > dove.hawk - dove.dove)
    }
}
