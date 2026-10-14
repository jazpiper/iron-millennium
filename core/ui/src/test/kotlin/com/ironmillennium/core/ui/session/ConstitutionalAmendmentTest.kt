package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.GovernmentChangeCause
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** POLITICS_PLAN.md P5: the constitutional-amendment project and the dashboard's government/leader line. */
class ConstitutionalAmendmentTest {

    private val opened = mutableListOf<AutoCloseable>()
    private val authoritarian = ConstitutionalAmendment.projectId(Government.AUTHORITARIAN)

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

    /** KOR seed 7 at T124 (three extended turns played). */
    private fun extendedController(repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL)): GameSessionController {
        val controller = newController(repo)
        controller.startSession("KOR", gameSeed = 7L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        assertTrue(controller.continueCampaign())
        repeat(3) { controller.advanceTurn() }
        return controller
    }

    /** Advances with stability held well above the collapse lines, so the extended reign cannot raise a regime crisis. */
    private fun advanceSteady(controller: GameSessionController, turns: Int) = repeat(turns) {
        holdSteady(controller)
        controller.advanceTurn()
    }

    private fun holdSteady(controller: GameSessionController) {
        controller.engine.state.stability = 70.0
        controller.engine.state.publicOpinion = 60.0
    }

    private fun dashboard(controller: GameSessionController): String =
        AnsiBunkerRenderer(enableAnsiColor = false).renderDashboard(controller.dashboardState.value)

    @Test
    fun theAmendmentIsExtendedOnlyAndNeverACatalogProject() {
        val controller = newController()
        controller.startSession("KOR", gameSeed = 7L)
        assertEquals(emptyList<Government>(), controller.amendmentTargets())
        assertEquals(ProjectStartResult.NOT_EXTENDED, controller.startAmendment(Government.AUTHORITARIAN))
        assertNull(controller.activeAmendment)
        // The headless player only starts catalog projects, so it never starts an amendment.
        assertTrue(controller.getAvailableProjects().none { ConstitutionalAmendment.targetOf(it.id) != null })
        assertTrue(NationalProjectCatalog.getAll().none { ConstitutionalAmendment.targetOf(it.id) != null })
    }

    @Test
    fun managerBillsAddsOppositionSharesTheCapAndCompletesWithoutTheCompletedSet() {
        val manager = NationalProjectManager()
        val state = SimulationState(money = 1e12)
        assertEquals(ProjectStartResult.INVALID_TARGET, manager.startAmendment(Government.DEMOCRACY, Government.MILITARY, state))
        assertEquals(ProjectStartResult.INVALID_TARGET, manager.startAmendment(Government.DEMOCRACY, Government.DEMOCRACY, state))
        state.politicalPowerOffset = -100.0
        assertEquals(ProjectStartResult.INSUFFICIENT_POLITICAL_POWER, manager.startAmendment(Government.DEMOCRACY, Government.ONE_PARTY, state))
        state.politicalPowerOffset = 0.0

        assertEquals(ProjectStartResult.STARTED, manager.startAmendment(Government.DEMOCRACY, Government.ONE_PARTY, state))
        assertEquals(-ConstitutionalAmendment.POLITICAL_POWER_COST, state.politicalPowerOffset)
        assertEquals("개헌: 민주주의 → 일당제", manager.activeAmendment?.projectName)
        assertEquals(ProjectStartResult.ALREADY_ACTIVE, manager.startAmendment(Government.DEMOCRACY, Government.AUTHORITARIAN, state))

        val moneyBefore = state.money
        val month = manager.advanceMonth(state)
        assertNull(month.amendedTo)
        assertEquals(moneyBefore - ConstitutionalAmendment.MONTHLY_COST, state.money)
        assertEquals(ConstitutionalAmendment.OPPOSITION_MONTHLY, state.opposition)

        repeat(ConstitutionalAmendment.DURATION_MONTHS - 2) { assertNull(manager.advanceMonth(state).amendedTo) }
        assertEquals(1, manager.activeAmendment?.remainingMonths)
        assertEquals(Government.ONE_PARTY, manager.advanceMonth(state).amendedTo)
        assertNull(manager.activeAmendment)
        assertTrue(manager.completedProjectIds.isEmpty(), "amendments are repeatable")
        assertEquals(ConstitutionalAmendment.DURATION_MONTHS * ConstitutionalAmendment.OPPOSITION_MONTHLY, state.opposition, 1e-9)

        // Shares the three-project cap with catalog projects.
        val catalog = NationalProjectCatalog.getAvailableForTier(5).take(NationalProjectManager.MAX_CONCURRENT_PROJECTS)
        state.techTier = 5
        catalog.forEach { assertEquals(ProjectStartResult.STARTED, manager.start(it.id, state)) }
        assertEquals(ProjectStartResult.CAP_REACHED, manager.startAmendment(Government.DEMOCRACY, Government.ONE_PARTY, state))
    }

    @Test
    fun startCancelAndRegimeCrisisRules() {
        val controller = extendedController()
        assertEquals(listOf(Government.AUTHORITARIAN, Government.ONE_PARTY), controller.amendmentTargets())
        assertEquals(ProjectStartResult.INVALID_TARGET, controller.startAmendment(Government.MILITARY))

        // Seed 7 leaves T124 in the T120 trough (political power 18): too weak a government to amend.
        assertEquals(ProjectStartResult.INSUFFICIENT_POLITICAL_POWER, controller.startAmendment(Government.AUTHORITARIAN))
        holdSteady(controller)
        val offset = controller.engine.state.politicalPowerOffset
        assertEquals(ProjectStartResult.STARTED, controller.startAmendment(Government.AUTHORITARIAN))
        assertEquals(offset - ConstitutionalAmendment.POLITICAL_POWER_COST, controller.engine.state.politicalPowerOffset, 1e-9)
        assertTrue(controller.activeProjects.any { it.projectId == authoritarian })
        assertTrue(controller.commandState.value.activeProjects.any { it.projectId == authoritarian }, "listed with the other projects")
        assertEquals(emptyList<Government>(), controller.amendmentTargets(), "one amendment at a time")
        assertEquals(ProjectStartResult.ALREADY_ACTIVE, controller.startAmendment(Government.ONE_PARTY))

        // Cancel behaves like any project: removed with the standard refund, the government untouched.
        val opinion = controller.engine.state.publicOpinion
        assertTrue(controller.cancelProject(authoritarian))
        assertNull(controller.activeAmendment)
        assertEquals(Government.DEMOCRACY, controller.government)
        assertTrue(controller.engine.state.publicOpinion > opinion)
        assertEquals(ProjectStartResult.STARTED, controller.startAmendment(Government.AUTHORITARIAN))

        // Not during a pending regime crisis; martial law keeps the amendment, a transition voids it.
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
        assertTrue(controller.regimeCrisisPending)
        assertEquals(ProjectStartResult.REGIME_CRISIS_PENDING, controller.startAmendment(Government.ONE_PARTY))
        assertEquals(emptyList<Government>(), controller.amendmentTargets())
        assertTrue(controller.selectCrisisChoice(RegimeTransition.Choice.MARTIAL_LAW.id))
        assertNotNull(controller.activeAmendment)
        controller.advanceTurn()
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
        assertTrue(controller.selectCrisisChoice(RegimeTransition.Choice.MILITARY.id))
        assertNull(controller.activeAmendment, "the junta voids the amendment of the old constitution")
        assertEquals(Government.MILITARY, controller.government)
    }

    @Test
    fun completionChangesTheGovernmentThroughTheSinglePathAndSurvivesSaveLoad() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = extendedController(repo)
        val leader = controller.sessionState.value.playerLeaderName
        assertTrue(dashboard(controller).contains("체제: 민주주의 | 지도자: $leader · 성향 "), dashboard(controller))
        holdSteady(controller)
        assertEquals(ProjectStartResult.STARTED, controller.startAmendment(Government.AUTHORITARIAN))
        val startTurn = controller.engine.state.turn
        advanceSteady(controller, 1)
        assertTrue(controller.briefingState.value.previousTurnAudit.contains("개헌 착수: 민주주의 → 권위주의"), controller.briefingState.value.previousTurnAudit)

        advanceSteady(controller, ConstitutionalAmendment.DURATION_MONTHS - 2)
        assertEquals(1, controller.activeAmendment?.remainingMonths)
        assertEquals(Government.DEMOCRACY, controller.government)
        assertTrue(controller.saveSession(1, "amendment-last-month"))

        val loaded = newController(repo)
        assertTrue(loaded.loadSession(1))
        assertEquals(controller.activeAmendment, loaded.activeAmendment, "an in-progress amendment survives save/load")
        val counterfactual = newController(repo)
        assertTrue(counterfactual.loadSession(1))
        assertTrue(counterfactual.cancelProject(authoritarian))

        val term = loaded.worldState.leaderTerms.getValue(NationId.KOR)
        advanceSteady(loaded, 1)
        advanceSteady(counterfactual, 1)
        assertEquals(Government.AUTHORITARIAN, loaded.government)
        assertEquals(Government.DEMOCRACY, counterfactual.government)
        assertEquals(startTurn + ConstitutionalAmendment.DURATION_MONTHS - 1, loaded.reignRecords.governmentChanges.single().turn)
        val change = loaded.reignRecords.governmentChanges.single()
        assertEquals(GovernmentChangeCause.AMENDMENT, change.cause)
        assertEquals(Government.DEMOCRACY, change.from)
        assertEquals(term.name, change.leader, "no new leader")
        assertEquals(term, loaded.worldState.leaderTerms.getValue(NationId.KOR))
        assertEquals(0, loaded.reignRecords.regimeCrises, "an amendment is not a regime crisis")
        assertNull(loaded.activeAmendment)
        assertEquals(listOf(Government.DEMOCRACY, Government.ONE_PARTY), loaded.amendmentTargets())

        // Leaving democracy carries P4's one-time relation drop with every democratic major, through the same path.
        for (nation in NationId.MAJOR_NATIONS - NationId.KOR) {
            val diff = loaded.worldState.getRelation(nation, NationId.KOR) - counterfactual.worldState.getRelation(nation, NationId.KOR)
            if (NationStateFactory.startingGovernment(nation.name) == Government.DEMOCRACY) {
                assertEquals(SimulationConstants.DEMOCRACY_EXIT_RELATION_DELTA, diff, 1.0, "$nation")
            } else {
                assertEquals(0.0, diff, 1.0, "$nation")
            }
        }

        val audit = loaded.briefingState.value.previousTurnAudit
        assertTrue(audit.contains("개헌 발효: 민주주의 → 권위주의, 지도자 ${term.name} 유임."), audit)
        assertTrue(dashboard(loaded).contains("체제: 권위주의 | 지도자: ${term.name}"), dashboard(loaded))

        assertTrue(loaded.saveSession(2, "after"))
        val reloaded = newController(repo)
        assertTrue(reloaded.loadSession(2))
        assertEquals(loaded.reignRecords, reloaded.reignRecords)
        assertEquals(Government.AUTHORITARIAN, reloaded.government)

        val screen = AnsiBunkerRenderer(enableAnsiColor = false).renderScorecard(
            reloaded.engine.getEndingScorecard(), reloaded.engine.state.turn - 1,
            reloaded.sessionState.value.phase, reloaded.engine.difficulty, reloaded.extendedReign()
        )
        assertTrue(screen.contains("체제 전환 위기: 0회"), screen)
        assertTrue(screen.contains("개헌: 1회"), screen)
        assertTrue(screen.contains("개헌: 민주주의 → 권위주의, ${term.name}"), screen)
    }

    @Test
    fun campaignDashboardHeaderShowsGovernmentLeaderAndLeaning() {
        val controller = newController()
        controller.startSession("CHN", gameSeed = 7L)
        val header = controller.dashboardState.value.header
        assertEquals("일당제", header.governmentLabel)
        assertNotNull(header.leaderLeaning)
        val line = "체제: 일당제 | 지도자: ${controller.sessionState.value.playerLeaderName} · 성향 ${header.leaderLeaning}"
        assertTrue(dashboard(controller).contains(line), dashboard(controller))
    }
}
