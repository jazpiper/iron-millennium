package com.ironmillennium.core.ui

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.RegimeTransition
import com.ironmillennium.core.ui.session.advancePastRegimeCrisis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/** Cross-component behaviour of [GameSessionController] after the TurnEngine / single-transaction commit refactor. */
class GameSessionControllerIntegrationTest {

    @TempDir
    lateinit var tempDir: Path

    private val opened = mutableListOf<AutoCloseable>()

    private fun crisisRepo(): EventRepository = EventRepository().apply {
        loadEvents(
            listOf(
                HistoricalEvent(
                    id = "event_it_turn_1",
                    title = "통합 테스트 위기",
                    description = "선택지 검증용 위기.",
                    category = "사회",
                    trigger = EventTrigger(year = 2000, month = 1),
                    choices = listOf(
                        EventChoice(
                            choiceId = "choice_cheap",
                            label = "저비용 대응",
                            expectedImpact = "안정도 +5, 국고 -1B",
                            stateModifiers = mapOf("stability_delta" to 5, "money_delta" to -1_000_000_000.0)
                        ),
                        EventChoice(
                            choiceId = "choice_costly",
                            label = "고비용 대응",
                            expectedImpact = "안정도 +9, 국고 -50B",
                            stateModifiers = mapOf("stability_delta" to 9, "money_delta" to -50_000_000_000.0)
                        )
                    )
                )
            )
        )
    }

    private fun newController(
        events: EventRepository = EventRepository(),
        repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL),
        ai: AiGameMaster = AiGameMaster(MockLlmEngine())
    ): GameSessionController {
        val controller = GameSessionController(eventRepository = events, gameStateRepository = repo, aiGameMaster = ai)
        opened += controller
        opened += repo
        return controller
    }

    @AfterEach
    fun tearDown() {
        opened.reversed().forEach { runCatching { it.close() } }
    }

    // -------------------------------------------------------------------------
    // Crisis choices
    // -------------------------------------------------------------------------

    @Test
    fun selectingTheSameCrisisChoiceTwiceIsRejectedAndAppliedOnce() {
        val controller = newController(crisisRepo())
        controller.startSession("KOR")
        val state = controller.engine.state
        val stabilityBefore = state.stability
        val moneyBefore = state.money

        assertTrue(controller.selectCrisisChoice("choice_cheap"))
        val stabilityAfter = state.stability
        val moneyAfter = state.money
        assertEquals(stabilityBefore + 5.0, stabilityAfter, 1e-9)
        assertEquals(moneyBefore - 1_000_000_000.0, moneyAfter, 1e-3)

        assertFalse(controller.selectCrisisChoice("choice_cheap"), "second selection of the same choice must be rejected")
        assertFalse(controller.selectCrisisChoice("choice_costly"), "a resolved crisis accepts no further choice")
        assertEquals(stabilityAfter, state.stability, 1e-9)
        assertEquals(moneyAfter, state.money, 1e-3)
        assertEquals(setOf("event_it_turn_1"), controller.resolvedEventIds)
        assertEquals(1, controller.sessionState.value.totalCrisesResolved)
    }

    @Test
    fun unaffordableCrisisChoiceIsRejectedWithoutStateChange() {
        val controller = newController(crisisRepo())
        controller.startSession("KOR")
        val state = controller.engine.state
        state.money = 10_000_000_000.0 // below the 50B cost of choice_costly
        val stability = state.stability

        assertFalse(controller.selectCrisisChoice("choice_costly"))
        assertEquals(10_000_000_000.0, state.money, 1e-3)
        assertEquals(stability, state.stability, 1e-9)
        assertTrue(controller.resolvedEventIds.isEmpty())
        assertFalse(controller.crisisState.value!!.isResolved, "the crisis stays open for an affordable choice")

        assertTrue(controller.selectCrisisChoice("choice_cheap"), "an affordable choice still resolves the same crisis")
    }

    @Test
    fun whenNoChoiceIsAffordableAnyChoiceResolvesAndTheShortfallBecomesDebt() {
        val controller = newController(crisisRepo())
        controller.startSession("KOR")
        val state = controller.engine.state
        state.money = 400_000_000.0 // below both costs
        val debt = state.debt

        assertTrue(controller.selectCrisisChoice("choice_cheap"), "a crisis with no affordable choice must not lock the turn")
        assertEquals(0.0, state.money, 1e-3)
        assertEquals(debt + 600_000_000.0, state.debt, 1e-3)
        assertTrue(controller.crisisState.value!!.isResolved)
    }

    // -------------------------------------------------------------------------
    // Finished campaigns, world-state integrity, mid-turn saves
    // -------------------------------------------------------------------------

    @Test
    fun completedCampaignResumesOnItsScorecardWithItsWorldIntact() {
        val dbPath = tempDir.resolve("finished.db")
        val first = newController(repo = GameStateRepository.openFile(dbPath))
        first.startSession("KOR")
        assertFalse(first.continueCampaign(), "continue is only offered on the T120 scorecard")
        assertFalse(first.retire(), "retire is not offered during the campaign")
        repeat(GameSessionController.CAMPAIGN_TURNS) { first.advanceTurn() }
        assertEquals(SessionPhase.CAMPAIGN_COMPLETE, first.sessionState.value.phase)
        assertTrue(first.sessionState.value.isGameOver)
        val relations = first.worldState.relations
        val scorecard = first.sessionState.value.finalScorecard
        first.close()
        first.gameStateRepository.close()

        val second = newController(repo = GameStateRepository.openFile(dbPath))
        assertEquals(SessionPhase.CAMPAIGN_COMPLETE, second.getSaveSlot(0)!!.phase)
        assertEquals(GameSessionController.CAMPAIGN_TURNS + 1, second.getSaveSlot(0)!!.turnNumber, "no T120 clamp")
        assertTrue(second.loadSession(0))
        assertNull(second.lastLoadNotice)
        val session = second.sessionState.value
        assertEquals(SessionPhase.CAMPAIGN_COMPLETE, session.phase, "a completed campaign must not resume as a live game")
        assertEquals(WarRoomScreenView.SCORECARD, session.activeView)
        assertEquals(GameSessionController.CAMPAIGN_TURNS + 1, second.worldState.turn)
        assertEquals(relations, second.worldState.relations, "the world must not be reset to its initial state")
        assertEquals(scorecard, session.finalScorecard, "the official scorecard is persisted as frozen")
    }

    @Test
    fun extendedReignSavesLoadsAndResumesDeterministicallyPastTurn120() {
        val dbPath = tempDir.resolve("extended.db")
        val first = newController(repo = GameStateRepository.openFile(dbPath))
        first.startSession("KOR", gameSeed = 11L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { first.advanceTurn() }
        val official = first.sessionState.value.finalScorecard
        assertNotNull(official)

        assertTrue(first.continueCampaign())
        assertFalse(first.continueCampaign(), "continue is a one-way transition")
        assertEquals(SessionPhase.EXTENDED, first.sessionState.value.phase)
        assertEquals(WarRoomScreenView.BRIEFING, first.sessionState.value.activeView)
        assertEquals(121, first.engine.state.turn)
        assertTrue(first.saveSession(1, "T121"))
        assertEquals(2010, first.gameStateRepository.loadSaveGame(1)!!.saveGame.currentYear)

        val firstRun = (1..3).map { first.advanceTurn() }
        assertEquals(124, first.engine.state.turn)
        assertEquals(true, first.lastCommitSucceeded, "T121..T123 commits must pass the v4 schema")
        assertEquals(official, first.sessionState.value.finalScorecard, "the official score stays frozen")

        assertTrue(first.loadSession(1))
        assertEquals(SessionPhase.EXTENDED, first.sessionState.value.phase)
        assertEquals(121, first.engine.state.turn)
        assertEquals(official, first.sessionState.value.finalScorecard)
        val replay = (1..3).map { first.advanceTurn() }
        assertEquals(firstRun, replay, "same save, same seed: the extended turns replay identically")
        first.close()
        first.gameStateRepository.close()

        val second = newController(repo = GameStateRepository.openFile(dbPath))
        assertTrue(second.loadSession(0))
        assertEquals(SessionPhase.EXTENDED, second.sessionState.value.phase)
        assertEquals(124, second.engine.state.turn)
        assertEquals(123, second.gameStateRepository.getTurnHistories(0).size)
        assertTrue(second.retire())
        assertEquals(SessionPhase.ENDED, second.sessionState.value.phase)
        assertTrue(second.loadSession(0))
        assertEquals(SessionPhase.ENDED, second.sessionState.value.phase, "retire is persisted")
        assertEquals(official, second.sessionState.value.finalScorecard)
    }

    @Test
    fun extendedSavesAtTurn121And300ReplayIdenticallyWithCappedRecords() {
        val dbPath = tempDir.resolve("extended300.db")
        val controller = newController(repo = GameStateRepository.openFile(dbPath))
        controller.startSession("KOR", gameSeed = 23L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        val official = controller.sessionState.value.finalScorecard
        assertEquals(GameSessionController.CAMPAIGN_TURNS, controller.engine.history.size)
        assertTrue(controller.continueCampaign())

        for ((slot, turn) in listOf(1 to 121, 2 to 300)) {
            while (controller.engine.state.turn < turn) controller.advancePastRegimeCrisis()
            assertTrue(controller.saveSession(slot, "T$turn"))
            val history = controller.engine.history.toList()
            val firstRun = (1..3).map { controller.advancePastRegimeCrisis() }

            assertTrue(controller.loadSession(slot))
            assertEquals(turn, controller.engine.state.turn)
            assertEquals(history, controller.engine.history, "T$turn: the history window survives save and load")
            assertEquals(firstRun, (1..3).map { controller.advancePastRegimeCrisis() }, "T$turn replay")
        }

        val history = controller.engine.history
        assertEquals(IronMillenniumEngine.HISTORY_WINDOW, history.size)
        assertEquals((183..302).toList(), history.map { it.turn }, "only the newest snapshots are kept")
        val rows = controller.gameStateRepository.getTurnHistories(0)
        assertEquals((63..302).toList(), rows.map { it.turnNumber }, "autosave keeps the newest 240 turn histories")
        assertEquals(controller.activeEventFlags.sorted(), rows.last().eventFlags, "cumulative flags rebuilt from per-turn deltas")
        assertEquals(GameStateRepository.MAX_TURN_HISTORIES, controller.gameStateRepository.getTurnHistories(2).size)
        assertEquals(official, controller.sessionState.value.finalScorecard, "the official score stays frozen")
    }

    @Test
    fun extendedLeaderSuccessionsSurviveSaveAndLoadAtTurn200() {
        val controller = newController(repo = GameStateRepository.openFile(tempDir.resolve("succession.db")))
        controller.startSession("KOR", gameSeed = 31L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        assertTrue(controller.worldState.leaderTerms.isEmpty(), "no succession terms inside the campaign")
        assertTrue(controller.continueCampaign())
        while (controller.engine.state.turn < 200) controller.advancePastRegimeCrisis()
        assertTrue(controller.saveSession(1, "T200"))
        val termsAt200 = controller.worldState.leaderTerms
        assertEquals(10, termsAt200.size, "every major has a fictional term, the player's included (POLITICS_PLAN P2)")

        fun leadersTo260() = (200 until 260).map { controller.advancePastRegimeCrisis(); controller.worldState.leaders }
        val firstRun = leadersTo260()
        assertTrue(controller.loadSession(1))
        assertEquals(termsAt200, controller.worldState.leaderTerms)
        assertEquals(firstRun, leadersTo260(), "same save, same seed: the same successors")
    }

    @Test
    fun preWindowSavesWithLongerEngineHistoryLoadTheNewestWindow() {
        val controller = newController()
        controller.startSession("KOR")
        repeat(2) { controller.advanceTurn() }
        val long = (1..130).map { controller.engine.history.last().copy(turn = it) }
        controller.engine.history.clear()
        controller.engine.history.addAll(long)
        assertTrue(controller.saveSession(1, "legacy-length history"))

        assertTrue(controller.loadSession(1))
        assertEquals(long.takeLast(IronMillenniumEngine.HISTORY_WINDOW), controller.engine.history)
    }

    @Test
    fun regimeCollapseEndsTheSessionInEveryPhase() {
        val controller = newController()
        controller.startSession("KOR")
        assertTrue(controller.saveSession(1, "alive"))
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
        assertEquals(SessionPhase.ENDED, controller.sessionState.value.phase)

        assertTrue(controller.loadSession(0))
        assertEquals(SessionPhase.ENDED, controller.sessionState.value.phase, "the collapse autosave must load as finished")
        assertTrue(controller.loadSession(1))
        assertEquals(SessionPhase.CAMPAIGN, controller.sessionState.value.phase)

        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        val official = controller.sessionState.value.finalScorecard
        assertTrue(controller.continueCampaign())
        // POLITICS_PLAN P4: the first two extended collapses raise the regime-transition crisis, the third ends the reign.
        repeat(RegimeTransition.MAX_CRISES) {
            controller.engine.state.stability = 0.0
            controller.advanceTurn()
            assertEquals(SessionPhase.EXTENDED, controller.sessionState.value.phase)
            assertTrue(controller.selectCrisisChoice(RegimeTransition.Choice.MILITARY.id))
        }
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
        assertEquals(SessionPhase.ENDED, controller.sessionState.value.phase, "the third collapse in the extended reign ends it")
        assertEquals(official, controller.sessionState.value.finalScorecard, "the T120 grade is never recomputed")
    }

    @Test
    fun offTurnWorldStateIsRefusedNotSilentlyReplaced() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = newController(repo = repo)
        controller.startSession("KOR")
        repeat(2) { controller.advanceTurn() }
        assertTrue(controller.saveSession(1, "tampered"))
        val full = repo.loadSaveGame(1)!!
        val world = org.json.JSONObject(full.saveGame.worldStateJson!!).put("turn", 9).toString()
        repo.saveGame(full.saveGame.copy(worldStateJson = world), full.nations, full.cabinet, full.techProgress)
        controller.advanceTurn()

        assertFalse(controller.loadSession(1))
        assertNotNull(controller.lastLoadNotice)
        assertEquals(4, controller.engine.state.turn, "a refused load leaves the running session untouched")
    }

    @Test
    fun engineHistorySurvivesSaveAndLoad() {
        val controller = newController()
        controller.startSession("KOR")
        repeat(3) { controller.advanceTurn() }
        val history = controller.engine.history.toList()
        val scorecard = controller.engine.getEndingScorecard()
        assertTrue(controller.saveSession(1, "history"))
        repeat(2) { controller.advanceTurn() }

        assertTrue(controller.loadSession(1))
        assertEquals(history, controller.engine.history)
        assertEquals(scorecard, controller.engine.getEndingScorecard())
    }

    private fun chainedCrisisRepo(): EventRepository = EventRepository().apply {
        loadEvents(
            listOf(
                HistoricalEvent(
                    id = "event_first", title = "첫 위기", description = "d", category = "사회",
                    trigger = EventTrigger(year = 2000, month = 1),
                    choices = listOf(EventChoice("first_a", "대응", "i", mapOf("add_flag" to "flag_chain")))
                ),
                HistoricalEvent(
                    id = "event_chained", title = "연쇄 위기", description = "d", category = "사회",
                    trigger = EventTrigger(requiredFlags = listOf("flag_chain")),
                    choices = listOf(EventChoice("chained_a", "대응", "i", emptyMap()))
                )
            )
        )
    }

    @Test
    fun midTurnLoadRestoresTheTurnsCrisisInsteadOfSelectingAnother() {
        val controller = newController(chainedCrisisRepo())
        controller.startSession("KOR")
        assertTrue(controller.saveSession(1, "pending"))
        assertTrue(controller.selectCrisisChoice("first_a"))
        assertTrue(controller.saveSession(2, "resolved"))

        assertTrue(controller.loadSession(2))
        val resolved = controller.crisisState.value!!
        assertEquals("event_first", resolved.eventId, "the chained event must wait for the next turn")
        assertTrue(resolved.isResolved)
        assertEquals("first_a", resolved.selectedChoiceId)

        assertTrue(controller.loadSession(1))
        val pending = controller.crisisState.value!!
        assertEquals("event_first", pending.eventId)
        assertFalse(pending.isResolved)
        assertTrue(controller.selectCrisisChoice("first_a"), "the restored pending crisis is resolvable")

        controller.advanceTurn()
        assertEquals("event_chained", controller.crisisState.value?.eventId, "next turn the chained crisis fires")
    }

    @Test
    fun pendingOrdersAndLastWorldPhaseSurviveSaveAndLoad() {
        val controller = newController()
        controller.startSession("KOR")
        controller.advanceTurn()
        val action = com.ironmillennium.core.engine.world.diplomacy.DiplomaticActionCatalog.CATALOG.keys.first()
        assertTrue(controller.queueDiplomaticAction(com.ironmillennium.core.engine.world.NationId.USA, action))
        val orders = controller.pendingOrders
        val phase = controller.lastWorldPhase!!
        assertTrue(controller.saveSession(1, "orders"))
        controller.advanceTurn()

        assertTrue(controller.loadSession(1))
        assertEquals(orders, controller.pendingOrders)
        val restored = controller.lastWorldPhase
        assertNotNull(restored)
        assertEquals(phase.worldDigest, restored!!.worldDigest)
        assertEquals(phase.playerFeedbackMessages, restored.playerFeedbackMessages)
        assertEquals(phase.unResolutionOutcomes, restored.unResolutionOutcomes)
    }

    // -------------------------------------------------------------------------
    // Slot policy, history copies, mid-turn failures, audio
    // -------------------------------------------------------------------------

    @Test
    fun saveBeforeANewCampaignsFirstTurnCarriesNoOldHistories() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = newController(repo = repo)
        controller.startSession("KOR")
        repeat(3) { controller.advanceTurn() }
        assertTrue(controller.saveSession(1, "campaign A"))
        assertEquals(3, repo.getTurnHistories(1).size)

        controller.startSession("USA")
        assertTrue(controller.saveSession(1, "campaign B"))
        assertTrue(repo.getTurnHistories(1).isEmpty(), "campaign A's slot-0 histories must not follow campaign B")
    }

    @Test
    fun actCheckpointSlotsCannotBeDeletedOrManuallyWritten() {
        val controller = newController()
        controller.startSession("KOR")
        repeat(36) { controller.advanceTurn() }
        assertNotNull(controller.getSaveSlot(11))

        for (slot in 11..13) {
            assertFalse(controller.deleteSession(slot), "slot $slot is read-only")
            assertFalse(controller.saveSession(slot, "manual"), "slot $slot is read-only")
        }
        assertNotNull(controller.getSaveSlot(11))
        assertTrue(controller.deleteSession(1))
    }

    @Test
    fun aFailingTurnStepRollsBackBillingSoARetryDoesNotDoubleBill() {
        val controller = newController()
        controller.startSession("KOR")
        val projectId = controller.getAvailableProjects().first().id
        assertTrue(controller.startProject(projectId))
        val moneyBefore = controller.engine.state.money
        val remainingBefore = controller.activeProjects.single().remainingMonths
        controller.afterBillingHook = { error("engine step failed") }

        assertThrows(IllegalStateException::class.java) { controller.advanceTurn() }
        assertEquals(1, controller.engine.state.turn)
        assertEquals(moneyBefore, controller.engine.state.money, 1e-3, "project billing must be rolled back")
        assertEquals(remainingBefore, controller.activeProjects.single().remainingMonths)

        controller.afterBillingHook = null
        controller.advanceTurn()
        assertEquals(2, controller.engine.state.turn)
        assertEquals(remainingBefore - 1, controller.activeProjects.single().remainingMonths, "billed exactly once")
    }

    @Test
    fun ambientLoopRestartsAfterLoadingFromAFinishedSession() {
        val audio = com.ironmillennium.core.ui.audio.MockAudioEngineService()
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = GameSessionController(eventRepository = EventRepository(), gameStateRepository = repo, audioService = audio)
        opened += controller
        opened += repo
        controller.startSession("KOR")
        assertTrue(controller.saveSession(1, "alive"))
        controller.engine.state.stability = 0.0
        controller.advanceTurn()
        assertNull(audio.activeLoopClip, "game over stops all audio")

        assertTrue(controller.loadSession(1))
        assertEquals(com.ironmillennium.core.ui.audio.AudioClipId.BUNKER_AMBIENT, audio.activeLoopClip)
    }

    @Test
    fun onlyTheMostLikelyCrisisChoiceIsSpeculated() {
        val engine = MockLlmEngine()
        val controller = newController(crisisRepo(), ai = AiGameMaster(engine))
        controller.startSession("KOR")

        val deadline = System.currentTimeMillis() + 5_000
        while (engine.callCount.get() < 1 && System.currentTimeMillis() < deadline) Thread.sleep(10)
        Thread.sleep(300) // a second candidate would have been generated by now
        assertEquals(1, engine.callCount.get(), "one speculative branch per turn (ONDEVICE_RUNTIME_SPEC §4.1)")
    }

    // -------------------------------------------------------------------------
    // Load / restart
    // -------------------------------------------------------------------------

    @Test
    fun loadSessionResetsSessionStateAndPreparesTheRestoredTurn() {
        val controller = newController(crisisRepo())
        controller.startSession("KOR")
        assertTrue(controller.saveSession(1, "turn1"))

        controller.signBriefing()
        assertTrue(controller.selectCrisisChoice("choice_cheap"))
        controller.advanceTurn()
        controller.advanceTurn()
        assertEquals(3, controller.engine.state.turn)
        assertTrue(controller.engine.history.isNotEmpty())

        assertTrue(controller.loadSession(1))

        assertEquals(1, controller.engine.state.turn)
        assertTrue(controller.resolvedEventIds.isEmpty(), "resolved events belong to the abandoned timeline")
        assertTrue(controller.engine.history.isEmpty(), "history of the replaced engine must not leak into the loaded one")
        // Scorecard baselines come from a freshly built engine, not from the abandoned timeline.
        val fresh = NationStateFactory.createSimulationState("KOR")
        assertEquals(fresh.gdp, controller.engine.initialGdp, 1e-6)
        assertEquals(fresh.money, controller.engine.initialMoney, 1e-6)

        // prepareTurn re-ran: briefing present and unsigned, crisis re-selected and open.
        assertEquals("NSC-2000-01-CONFIDENTIAL", controller.briefingState.value.folderCode)
        assertFalse(controller.briefingState.value.isSigned)
        val crisis = controller.crisisState.value
        assertNotNull(crisis)
        assertEquals("event_it_turn_1", crisis!!.eventId)
        assertFalse(crisis.isResolved)
        assertTrue(controller.selectCrisisChoice("choice_cheap"), "the restored crisis can be resolved again")
    }

    @Test
    fun restartDoesNotWipeThePreviousAutosaveBeforeLoadSession() {
        val dbPath = tempDir.resolve("saves/iron.db")

        val first = newController(repo = GameStateRepository.openFile(dbPath))
        first.startSession("KOR")
        first.advanceTurn()
        first.advanceTurn()
        assertEquals(3, first.engine.state.turn)
        first.close()
        first.gameStateRepository.close() // release the file before reopening it

        val second = newController(repo = GameStateRepository.openFile(dbPath))
        second.startSession("KOR") // a new campaign must not touch slot 0 until its own first commit
        assertTrue(second.hasAutosave(), "previous autosave must survive startSession")
        assertEquals(3, second.getSaveSlot(0)!!.turnNumber)

        assertTrue(second.loadSession(0))
        assertEquals(3, second.engine.state.turn)
    }

    // -------------------------------------------------------------------------
    // Act checkpoints, world and research persistence
    // -------------------------------------------------------------------------

    @Test
    fun actCheckpointIsWrittenAtTurn37AndIsReadOnly() {
        val controller = newController()
        controller.startSession("KOR")
        repeat(36) { controller.advanceTurn() }
        assertEquals(37, controller.engine.state.turn)

        val checkpoint = controller.getSaveSlot(11)
        assertNotNull(checkpoint, "committing into turn 37 must write act checkpoint slot 11")
        assertEquals(37, checkpoint!!.turnNumber)
        assertFalse(controller.saveSession(11, "manual overwrite"), "act checkpoint slots reject manual saves")
        assertEquals(37, controller.getSaveSlot(11)!!.turnNumber)
        assertTrue(controller.loadSession(11), "an act checkpoint is loadable")
    }

    @Test
    fun worldStateSurvivesSaveAndLoad() {
        val controller = newController()
        controller.startSession("KOR")
        repeat(3) { controller.advanceTurn() }
        val relations = controller.worldState.relations
        val treaties = controller.worldState.activeTreaties
        assertTrue(controller.saveSession(1, "world"))

        repeat(2) { controller.advanceTurn() }
        assertTrue(controller.loadSession(1))

        assertEquals(4, controller.worldState.turn)
        assertEquals(relations, controller.worldState.relations)
        assertEquals(treaties, controller.worldState.activeTreaties)
    }

    @Test
    fun researchStateSurvivesSaveAndLoad() {
        val controller = newController()
        controller.startSession("KOR")
        val started = TechCatalog.ALL_NODES.values.firstOrNull { controller.startResearch(it.id).success }
        assertNotNull(started, "at least one tech node must be researchable at game start")
        repeat(3) { controller.advanceTurn() }

        val research = controller.engine.research
        val completed = research.completedTechs.toSet()
        val progress = research.activeProjects.mapValues { it.value.progressMonths }
        assertTrue(progress.isNotEmpty() && progress.values.any { it > 0.0 }, "an active project must have accumulated progress")
        assertTrue(controller.saveSession(1, "research"))

        repeat(2) { controller.advanceTurn() }
        assertTrue(controller.loadSession(1))

        val restored = controller.engine.research
        assertEquals(completed, restored.completedTechs.toSet())
        assertEquals(progress, restored.activeProjects.mapValues { it.value.progressMonths })
    }

    // -------------------------------------------------------------------------
    // Free commands
    // -------------------------------------------------------------------------

    @Test
    fun freeCommandProjectConversionRespectsTheThreeProjectCap() {
        val controller = newController()
        controller.startSession("KOR")
        val command = "차세대 스텔스 전투기 개발 사업 착수"

        repeat(GameSessionController.MAX_CONCURRENT_PROJECTS) {
            assertEquals("ADAPTED_PROJECT", controller.submitPlayerCommand(command).disposition)
        }
        assertEquals(GameSessionController.MAX_CONCURRENT_PROJECTS, controller.activeProjects.size)

        val state = controller.engine.state
        val stability = state.stability
        val money = state.money
        val overflow = controller.submitPlayerCommand(command)

        assertFalse(overflow.isSuccess, "a 4th conversion must be refused")
        assertNull(overflow.convertedProject)
        assertEquals(GameSessionController.MAX_CONCURRENT_PROJECTS, controller.activeProjects.size)
        assertEquals(stability, state.stability, 1e-9)
        assertEquals(money, state.money, 1e-3)
    }

    @Test
    fun territorialConquestCommandChangesNoStateAndIsNotApproved() {
        val controller = newController()
        controller.startSession("KOR")
        val state = controller.engine.state
        val money = state.money
        val stability = state.stability
        val politicalPower = state.politicalPower

        val feedback = controller.submitPlayerCommand("일본 대마도 점령 작전 개시")

        assertFalse(feedback.isSuccess)
        assertNotEquals("APPROVED_DIRECT", feedback.disposition)
        assertEquals(money, state.money, 1e-3)
        assertEquals(stability, state.stability, 1e-9)
        assertEquals(politicalPower, state.politicalPower, 1e-9)
    }

    // -------------------------------------------------------------------------
    // AI content reports
    // -------------------------------------------------------------------------

    @Test
    fun reportedAiContentIsStoredAndExportedAsJsonLines() {
        val engine = MockLlmEngine()
        engine.setResponseForPrompt(
            "공공 정보통신망",
            """{"disposition":"APPROVED_DIRECT","minister_title":"과기정통부","official_report":"사이버 보안 강화 예산을 집행합니다.",""" +
                """"immediate_modifiers":{"stability_delta":1,"money_delta":0,"political_power_delta":0}}"""
        )
        val controller = newController(ai = AiGameMaster(engine))
        controller.startSession("KOR")
        assertNull(controller.reportGeneratedContent(AiReportReason.OTHER), "nothing AI-generated has been shown yet")

        val feedback = controller.submitPlayerCommand("공공 정보통신망 사이버 보안 강화")
        assertTrue(feedback.isSuccess, "the model-approved command must be applied (not deferred)")

        val reportId = controller.reportGeneratedContent(AiReportReason.MISINFORMATION, "테스트 신고")
        assertNotNull(reportId)
        assertEquals(1, controller.gameStateRepository.aiContentReports.count())

        val out = tempDir.resolve("reports/ai_reports.jsonl")
        assertEquals(1, controller.exportContentReports(out))
        val lines = Files.readAllLines(out).filter { it.isNotBlank() }
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("MISINFORMATION"))
        assertTrue(lines[0].contains("사이버 보안 강화"))
    }

    // -------------------------------------------------------------------------
    // StateFlow emissions
    // -------------------------------------------------------------------------

    private fun <T> countEmissions(flow: StateFlow<T>, block: () -> Unit): Int = runBlocking {
        var count = 0
        val job = launch(Dispatchers.Unconfined) { flow.collect { count++ } }
        val initial = count
        block()
        job.cancelAndJoin()
        count - initial
    }

    @Test
    fun stateFlowsEmitOnStartProjectAndAdvanceTurn() {
        val controller = newController()
        controller.startSession("KOR")
        val projectId = controller.getAvailableProjects().first().id

        // Active projects are published through the command console state.
        val startEmissions = countEmissions(controller.commandState) { assertTrue(controller.startProject(projectId)) }
        assertTrue(startEmissions >= 1, "startProject must publish a new command state (emissions=$startEmissions)")
        assertEquals(listOf(projectId), controller.commandState.value.activeProjects.map { it.projectId })

        val advanceEmissions = countEmissions(controller.sessionState) { controller.advanceTurn() }
        assertTrue(advanceEmissions >= 1, "advanceTurn must publish a new session state (emissions=$advanceEmissions)")
        val dashboardEmissions = countEmissions(controller.dashboardState) { controller.advanceTurn() }
        assertTrue(dashboardEmissions >= 1, "advanceTurn must publish a new dashboard state (emissions=$dashboardEmissions)")
    }
}
