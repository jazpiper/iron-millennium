package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.ui.model.GovernmentChangeCause
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** POLITICS_PLAN.md P4: extended collapses raise the regime-transition crisis (max 2), the single government-change path. */
class RegimeTransitionTest {

    private val opened = mutableListOf<AutoCloseable>()
    private val military = RegimeTransition.Choice.MILITARY.id
    private val revolution = RegimeTransition.Choice.REVOLUTION.id
    private val martialLaw = RegimeTransition.Choice.MARTIAL_LAW.id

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

    private fun extendedController(repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL)): GameSessionController {
        val controller = newController(repo)
        controller.startSession("KOR", gameSeed = 7L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        assertTrue(controller.continueCampaign())
        repeat(3) { controller.advanceTurn() }
        return controller
    }

    private fun collapse(controller: GameSessionController) {
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
    }

    private fun relationsWithPlayer(controller: GameSessionController): Map<NationId, Double> =
        (NationId.MAJOR_NATIONS - NationId.KOR).associateWith { controller.worldState.getRelation(it, NationId.KOR) }

    @Test
    fun extendedCollapseRaisesTheCrisisAndBlocksTheTurnUntilAChoiceIsTaken() {
        val controller = extendedController()
        collapse(controller)
        assertEquals(SessionPhase.EXTENDED, controller.sessionState.value.phase)
        assertTrue(controller.regimeCrisisPending)
        val modal = requireNotNull(controller.crisisState.value)
        assertEquals(RegimeTransition.EVENT_ID, modal.eventId)
        assertEquals(listOf(military, revolution, martialLaw), modal.choices.map { it.choiceId })
        assertTrue(modal.choices.all { it.isAffordable }, "no choice can be refused for its cost")
        assertFalse(modal.isResolved)
        assertTrue(modal.choices[1].expectedImpact.contains("민주주의 → 일당제"))

        assertThrows<IllegalStateException> { controller.advanceTurn() }
        assertFalse(controller.selectCrisisChoice("not_a_choice"))
        assertTrue(controller.regimeCrisisPending)

        assertTrue(controller.selectCrisisChoice(martialLaw))
        assertFalse(controller.regimeCrisisPending)
        assertFalse(controller.selectCrisisChoice(military), "resolved once")
        controller.advanceTurn()
        assertEquals(SessionPhase.EXTENDED, controller.sessionState.value.phase)
    }

    @Test
    fun threeTurnsUnderTwentyCollapseOnlyInTheExtendedReign() {
        fun underTwentyFor(controller: GameSessionController, turns: Int) = repeat(turns) {
            controller.engine.state.stability = 12.0
            controller.engine.state.publicOpinion = 10.0
            controller.advanceTurn()
        }
        val campaign = newController()
        campaign.startSession("KOR", gameSeed = 7L)
        repeat(5) { campaign.advanceTurn() }
        underTwentyFor(campaign, 4)
        assertEquals(SessionPhase.CAMPAIGN, campaign.sessionState.value.phase, "the campaign keeps stability <= 0 as its only collapse")
        assertFalse(campaign.regimeCrisisPending)
        assertEquals(0, campaign.reignRecords.lowStabilityStreak)

        val extended = extendedController()
        extended.engine.state.stability = 60.0
        extended.advanceTurn()
        assertEquals(0, extended.reignRecords.lowStabilityStreak)
        underTwentyFor(extended, 2)
        assertFalse(extended.regimeCrisisPending)
        assertEquals(2, extended.reignRecords.lowStabilityStreak)
        underTwentyFor(extended, 1)
        assertTrue(extended.engine.state.stability > 0.0)
        assertTrue(extended.regimeCrisisPending, "the third turn under 20 is a collapse")
        assertEquals(SessionPhase.EXTENDED, extended.sessionState.value.phase)

        assertTrue(extended.selectCrisisChoice(military))
        assertEquals(0, extended.reignRecords.lowStabilityStreak, "the new regime starts a fresh count")
    }

    @Test
    fun militaryTakeoverResetsStabilityCostsRelationsAndSeatsAFictionalLeader() {
        val controller = extendedController()
        collapse(controller)
        val before = relationsWithPlayer(controller)
        val leaderBefore = controller.sessionState.value.playerLeaderName
        val generationBefore = controller.worldState.leaderTerms.getValue(NationId.KOR).generation
        controller.engine.state.opposition = 30.0
        val ideologyBefore = controller.governmentIdeology

        assertTrue(controller.selectCrisisChoice(military))
        val state = controller.engine.state
        assertEquals(Government.MILITARY, controller.government)
        assertEquals(40.0, state.stability)
        assertEquals(0.0, state.opposition)
        for ((nation, relation) in relationsWithPlayer(controller)) {
            val democratic = NationStateFactory.startingGovernment(nation.name) == Government.DEMOCRACY
            val expected = RegimeTransition.MILITARY_RELATION_DELTA + if (democratic) SimulationConstants.DEMOCRACY_EXIT_RELATION_DELTA else 0.0
            assertEquals((before.getValue(nation) + expected).coerceIn(-100.0, 100.0), relation, 1e-9, "$nation")
        }
        val term = controller.worldState.leaderTerms.getValue(NationId.KOR)
        assertEquals(generationBefore + 1, term.generation)
        assertNotEquals(leaderBefore, term.name)
        assertEquals(term.name, controller.sessionState.value.playerLeaderName)
        assertEquals(term.name, controller.worldState.leaders[NationId.KOR])
        val rule = requireNotNull(LeaderSuccession.RULES[NationId.KOR])
        val hawkish = maxOf(ideologyBefore, GovernmentChangeCause.MILITARY_LEADER_MIN_IDEOLOGY).coerceIn(rule.ideologyMin, rule.ideologyMax)
        assertEquals(hawkish, term.ideology, 1e-9)

        val change = controller.reignRecords.governmentChanges.single()
        assertEquals(Government.DEMOCRACY, change.from)
        assertEquals(Government.MILITARY, change.to)
        assertEquals(GovernmentChangeCause.MILITARY_TAKEOVER, change.cause)
        assertEquals(term.name, change.leader)

        controller.advanceTurn()
        assertTrue(controller.briefingState.value.previousTurnAudit.contains("체제 전환(군부 집권): 민주주의 → 군정, 지도자 ${term.name}."))
        assertEquals(term.name, controller.worldState.leaders[NationId.KOR], "the world step keeps the seized leader")
    }

    @Test
    fun revolutionAndMartialLawApplyTheirOwnCosts() {
        val controller = extendedController()
        collapse(controller)
        val money = controller.engine.state.money
        val ideology = controller.governmentIdeology
        assertTrue(controller.selectCrisisChoice(revolution))
        val state = controller.engine.state
        assertEquals(Government.ONE_PARTY, controller.government)
        assertEquals(35.0, state.stability)
        assertEquals(money * (1.0 - RegimeTransition.REVOLUTION_TREASURY_LOSS), state.money, 1e-3)
        assertEquals(SimulationConstants.REGIME_GROWTH_DRAG_TURNS, state.regimeGrowthDragTurns)
        val rule = requireNotNull(LeaderSuccession.RULES[NationId.KOR])
        assertEquals((1.0 - ideology).coerceIn(rule.ideologyMin, rule.ideologyMax), controller.governmentIdeology, 1e-9)

        controller.advanceTurn()
        collapse(controller)
        val choices = controller.crisisState.value!!.choices
        assertTrue(choices[1].expectedImpact.contains("일당제 → 민주주의"), "a one-party state's revolution democratizes")
        val leader = controller.sessionState.value.playerLeaderName
        val opposition = controller.engine.state.opposition
        assertTrue(controller.selectCrisisChoice(martialLaw))
        assertEquals(Government.ONE_PARTY, controller.government)
        assertEquals(25.0, controller.engine.state.stability)
        assertEquals(opposition + RegimeTransition.MARTIAL_LAW_OPPOSITION, controller.engine.state.opposition, 1e-9)
        assertEquals(leader, controller.sessionState.value.playerLeaderName, "martial law keeps the incumbent")
        assertEquals(
            listOf(GovernmentChangeCause.REVOLUTION, GovernmentChangeCause.MARTIAL_LAW),
            controller.reignRecords.governmentChanges.map { it.cause }
        )
    }

    @Test
    fun twoCrisesAtMostThenTheThirdCollapseEndsTheReign() {
        val controller = extendedController()
        collapse(controller)
        assertTrue(controller.selectCrisisChoice(martialLaw))
        controller.advanceTurn()

        collapse(controller)
        val second = controller.crisisState.value!!
        assertEquals(listOf(military, revolution), second.choices.map { it.choiceId }, "martial law is unavailable the next time")
        assertFalse(controller.selectCrisisChoice(martialLaw))
        assertTrue(controller.selectCrisisChoice(military))
        controller.advanceTurn()
        assertEquals(2, controller.reignRecords.regimeCrises)

        collapse(controller)
        val session = controller.sessionState.value
        assertEquals(SessionPhase.ENDED, session.phase)
        assertFalse(controller.regimeCrisisPending)
        val screen = AnsiBunkerRenderer(enableAnsiColor = false).renderScorecard(
            requireNotNull(session.finalScorecard), session.turnsCompleted, session.phase, controller.engine.difficulty, controller.extendedReign()
        )
        assertTrue(screen.contains("체제 전환 위기: 2회 (최대 2회, 다음 붕괴는 종료)"), screen)
        assertTrue(screen.contains("계엄 선포: 민주주의 → 민주주의"), screen)
        assertTrue(screen.contains("군부 집권: 민주주의 → 군정"), screen)
    }

    @Test
    fun aPendingCrisisSurvivesSaveAndLoad() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = extendedController(repo)
        collapse(controller)
        assertTrue(controller.selectCrisisChoice(revolution))
        controller.advanceTurn()
        collapse(controller)
        val pending = requireNotNull(controller.crisisState.value)
        assertTrue(controller.saveSession(1, "mid-crisis"))
        val records = controller.reignRecords

        for (slot in listOf(0, 1)) {
            val loaded = newController(repo)
            assertTrue(loaded.loadSession(slot), "slot $slot")
            assertTrue(loaded.regimeCrisisPending, "slot $slot")
            val modal = requireNotNull(loaded.crisisState.value)
            assertEquals(pending.choices.map { it.choiceId }, modal.choices.map { it.choiceId })
            assertEquals(pending.choices.map { it.expectedImpact }, modal.choices.map { it.expectedImpact })
            assertFalse(modal.isResolved)
            assertEquals(records, loaded.reignRecords)
            assertEquals(Government.ONE_PARTY, loaded.government)
            assertThrows<IllegalStateException> { loaded.advanceTurn() }
        }

        val loaded = newController(repo)
        assertTrue(loaded.loadSession(1))
        assertTrue(loaded.selectCrisisChoice(revolution))
        assertEquals(Government.DEMOCRACY, loaded.government)
        assertEquals(SimulationConstants.REGIME_GROWTH_DRAG_TURNS, loaded.engine.state.regimeGrowthDragTurns)
        assertTrue(loaded.saveSession(2, "after"))
        val reloaded = newController(repo)
        assertTrue(reloaded.loadSession(2))
        assertFalse(reloaded.regimeCrisisPending)
        assertEquals(loaded.reignRecords, reloaded.reignRecords)
        assertEquals(SimulationConstants.REGIME_GROWTH_DRAG_TURNS, reloaded.engine.state.regimeGrowthDragTurns)
        assertTrue(reloaded.crisisState.value!!.isResolved, "a mid-turn save after the choice shows it resolved")
        reloaded.advanceTurn()
    }

    @Test
    fun campaignCollapseStillEndsTheSession() {
        val controller = newController()
        controller.startSession("KOR", gameSeed = 7L)
        repeat(3) { controller.advanceTurn() }
        collapse(controller)
        assertEquals(SessionPhase.ENDED, controller.sessionState.value.phase)
        assertFalse(controller.regimeCrisisPending)
    }
}
