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
        // The first EXTENDED_GRACE_TURNS extended turns (the campaign's T120 trough) do not count toward the streak.
        while (extended.engine.state.turn <= GameSessionController.CAMPAIGN_TURNS + CrisisDirector.EXTENDED_GRACE_TURNS) {
            underTwentyFor(extended, 1)
            assertEquals(0, extended.reignRecords.lowStabilityStreak, "grace turn ${extended.engine.state.turn - 1}")
        }
        assertFalse(extended.regimeCrisisPending)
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
        controller.engine.state.publicOpinion = 12.0
        val ideologyBefore = controller.governmentIdeology

        assertTrue(controller.selectCrisisChoice(military))
        val state = controller.engine.state
        assertEquals(Government.MILITARY, controller.government)
        assertEquals(40.0, state.stability)
        assertEquals(40.0, state.publicOpinion, "new-regime support lifts opinion to the stability reset")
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
        controller.engine.state.publicOpinion = 50.0
        assertTrue(controller.selectCrisisChoice(revolution))
        val state = controller.engine.state
        assertEquals(Government.ONE_PARTY, controller.government)
        assertEquals(35.0, state.stability)
        assertEquals(50.0, state.publicOpinion, "opinion above the reset is kept")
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
        controller.engine.state.publicOpinion = 8.0
        assertTrue(controller.selectCrisisChoice(martialLaw))
        assertEquals(Government.ONE_PARTY, controller.government)
        assertEquals(25.0, controller.engine.state.stability)
        assertEquals(8.0, controller.engine.state.publicOpinion, "martial law gains no support")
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

    private fun GameSessionController.playTo(turn: Int) {
        while (engine.state.turn < turn) {
            if (sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) assertTrue(continueCampaign())
            else advanceTurn()
        }
    }

    /** P3 × P4: KOR seed 21 holds its first extended presidential election at the end of T158. */
    @Test
    fun electionAndCollapseInOneTurnKeepBothNoticesAndTheNewLeaderStartsAFreshTerm() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = newController(repo)
        controller.startSession("KOR", gameSeed = 21L)
        controller.playTo(158)
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
        assertNotNull(controller.lastPlayerSuccession, "the election is held in the collapse turn")
        assertTrue(controller.regimeCrisisPending)
        val audit = controller.briefingState.value.previousTurnAudit
        assertTrue(audit.contains("대통령 선거:"), audit)
        assertFalse(audit.contains("이번 달 말 대통령 선거"), audit)
        assertTrue(controller.saveSession(1, "election-collapse"))

        val loaded = newController(repo)
        assertTrue(loaded.loadSession(1))
        assertTrue(loaded.regimeCrisisPending)
        assertEquals(RegimeTransition.EVENT_ID, loaded.crisisState.value?.eventId)
        assertTrue(loaded.briefingState.value.previousTurnAudit.contains("대통령 선거:"), "the election notice survives the load")

        val elected = loaded.worldState.leaderTerms.getValue(NationId.KOR)
        assertTrue(loaded.selectCrisisChoice(military))
        val seized = loaded.worldState.leaderTerms.getValue(NationId.KOR)
        val rule = requireNotNull(LeaderSuccession.RULES[NationId.KOR])
        assertEquals(elected.generation + 1, seized.generation)
        assertEquals(159 + rule.termMonths, seized.nextElectionTurn, "the seized leader's term replaces the elected one's")
        assertTrue(loaded.saveSession(2, "after-crisis"))
        loaded.advanceTurn()
        assertTrue(loaded.briefingState.value.previousTurnAudit.contains("체제 전환(군부 집권)"))

        val reloaded = newController(repo)
        assertTrue(reloaded.loadSession(2))
        assertEquals(seized, reloaded.worldState.leaderTerms.getValue(NationId.KOR))
        assertEquals(loaded.reignRecords.governmentChanges, reloaded.reignRecords.governmentChanges)
    }

    @Test
    fun aCrisisPendingInTheElectionMonthComesFirst() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = newController(repo)
        controller.startSession("KOR", gameSeed = 21L)
        controller.playTo(157)
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
        assertTrue(controller.regimeCrisisPending)
        assertFalse(controller.briefingState.value.previousTurnAudit.contains("이번 달 말 대통령 선거"), "no election notice under a pending crisis")
        assertTrue(controller.saveSession(1, "crisis-in-election-month"))

        // A new leader's fresh term replaces the due election.
        controller.selectCrisisChoice(military)
        controller.advanceTurn()
        assertEquals(null, controller.lastPlayerSuccession)

        // Martial law keeps the incumbent's term, so the due election is held at the end of the crisis month.
        val kept = newController(repo)
        assertTrue(kept.loadSession(1))
        assertTrue(kept.selectCrisisChoice(martialLaw))
        kept.advanceTurn()
        assertNotNull(kept.lastPlayerSuccession)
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
