package com.ironmillennium.app

import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.AudioEngineService
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import com.ironmillennium.core.ui.model.GovernmentChangeCause
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.RegimeTransition
import com.ironmillennium.core.ui.wireframe.CrisisModalPresenter
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TurnDriverTest {

    /** Records SFX dispatched while playback was not suppressed. */
    private class SuppressionProbe(private val inner: MockAudioEngineService = MockAudioEngineService()) : AudioEngineService by inner {
        val unsuppressed = mutableListOf<AudioClipId>()
        override fun playSfx(clip: AudioClipId) {
            if (!suppressPlayback) unsuppressed += clip
            inner.playSfx(clip)
        }
        override fun playSfx(cue: String?) = playSfx(AudioClipId.fromCue(cue))
    }

    private val controllers = mutableListOf<GameSessionController>()

    private fun newController(audio: AudioEngineService = MockAudioEngineService()): GameSessionController =
        GameSessionController(audioService = audio).also {
            controllers += it
            it.startSession("KOR")
        }

    @AfterEach
    fun tearDown() = controllers.forEach { it.close() }

    private fun clearCrisis(controller: GameSessionController, driver: TurnDriver) {
        if (driver.hasPendingCrisis()) assertNotNull(driver.autoResolveCrisis())
    }

    @Test
    fun stopRulePriority() {
        assertNull(TurnDriver.stopReasonAfterStep(gameOver = false, crisisPending = false, deficit = false, defconBefore = 4, defconAfter = 4))
        assertEquals(AutoStopReason.PENDING_CRISIS, TurnDriver.stopReasonAfterStep(false, crisisPending = true, deficit = false, defconBefore = 4, defconAfter = 4))
        assertEquals(AutoStopReason.RESOURCE_DEFICIT, TurnDriver.stopReasonAfterStep(false, crisisPending = true, deficit = true, defconBefore = 4, defconAfter = 4))
        assertEquals(AutoStopReason.DEFCON_CHANGED, TurnDriver.stopReasonAfterStep(false, crisisPending = true, deficit = true, defconBefore = 4, defconAfter = 3))
        assertEquals(AutoStopReason.DEFCON_CHANGED, TurnDriver.stopReasonAfterStep(false, crisisPending = false, deficit = false, defconBefore = 3, defconAfter = 4))
        assertEquals(AutoStopReason.GAME_OVER, TurnDriver.stopReasonAfterStep(true, crisisPending = true, deficit = true, defconBefore = 4, defconAfter = 1))
    }

    @Test
    fun nextIsBlockedByAPendingCrisisAndDoesNotResolveIt() {
        val controller = newController()
        val driver = TurnDriver(controller)
        assertTrue(driver.hasPendingCrisis(), "KOR turn 1 opens with the Y2K crisis")

        assertEquals(NextResult.BlockedByCrisis, driver.next())
        assertEquals(1, controller.engine.state.turn)
        assertFalse(controller.crisisState.value!!.isResolved)

        clearCrisis(controller, driver)
        assertTrue(driver.next() is NextResult.Advanced)
        assertEquals(2, controller.engine.state.turn)
    }

    @Test
    fun autoStopsBeforeAPendingCrisisWithoutResolvingIt() {
        val controller = newController()
        val result = TurnDriver(controller).auto(3)
        assertEquals(0, result.turnsAdvanced)
        assertEquals(AutoStopReason.PENDING_CRISIS, result.stopReason)
        assertFalse(controller.crisisState.value!!.isResolved)
        assertEquals(1, controller.engine.state.turn)
    }

    @Test
    fun autoIsCappedUnlessDebug() {
        val controller = newController()
        assertEquals(TurnDriver.AUTO_CAP, TurnDriver(controller).auto(50).allowed)
        assertEquals(50, TurnDriver(controller, debug = true).auto(50).allowed)
    }

    @Test
    fun autoStopsAfterATurnEndingInResourceDeficit() {
        val controller = newController()
        val driver = TurnDriver(controller, debug = true)
        clearCrisis(controller, driver)
        controller.engine.state.stockpiles.keys.toList().forEach { controller.engine.state.stockpiles[it] = 0.0 }
        controller.updatePolicy(oilImport = 0.0, steelImport = 0.0)

        val result = driver.auto(10)
        assertEquals(1, result.turnsAdvanced, "must stop right after the first turn: $result")
        assertNotEquals(AutoStopReason.COMPLETED, result.stopReason)
        assertTrue(driver.hasResourceDeficit())
    }

    @Test
    fun autoRunsAllAllowedTurnsWhenNothingTriggers() {
        val controller = newController()
        val driver = TurnDriver(controller)
        clearCrisis(controller, driver)
        val result = driver.auto(3)
        if (result.stopReason == AutoStopReason.COMPLETED) {
            assertEquals(3, result.turnsAdvanced)
        } else {
            assertTrue(result.turnsAdvanced in 1..3, "a stop rule ends the run early: $result")
        }
        assertEquals(1 + result.turnsAdvanced, controller.engine.state.turn)
    }

    @Test
    fun autoResolvePicksTheFirstAffordableChoice() {
        val controller = newController()
        val driver = TurnDriver(controller)
        val expected = controller.crisisState.value!!.choices.first { it.isAffordable }.choiceId
        assertEquals(expected, driver.autoResolveCrisis())
        assertTrue(controller.crisisState.value!!.isResolved)
        assertNull(driver.autoResolveCrisis(), "an already resolved crisis is not re-applied")
    }

    @Test
    fun autoResolveWithAnEmptyTreasuryPrefersAnAffordableChoice() {
        val controller = newController()
        val driver = TurnDriver(controller)
        controller.engine.state.money = 0.0 // the modal's affordability flags are now stale
        val modal = controller.crisisState.value!!
        val liveAffordable = modal.choices.filter { CrisisModalPresenter.isAffordable(it.rawModifiers, controller.engine.state) }
        val picked = driver.autoResolveCrisis()
        assertNotNull(picked, "a pending crisis is always resolvable")
        assertTrue(controller.crisisState.value!!.isResolved)
        if (liveAffordable.isNotEmpty()) {
            assertTrue(liveAffordable.any { it.choiceId == picked }, "an affordable choice exists, so a costly one is refused: $picked")
        }
    }

    @Test
    fun aCrisisWithNoAffordableChoiceNeverLocksTheTurnLoop() {
        val events = EventRepository().apply {
            loadEvents(
                listOf(
                    HistoricalEvent(
                        id = "event_all_costly", title = "전부 유료 위기", description = "d", category = "군사",
                        trigger = EventTrigger(year = 2000, month = 1),
                        choices = listOf(
                            EventChoice("costly_a", "A", "i", mapOf("money_delta" to -600_000_000.0)),
                            EventChoice("costly_b", "B", "i", mapOf("money_delta" to -900_000_000.0, "political_power_delta" to -10))
                        )
                    )
                )
            )
        }
        val controller = GameSessionController(eventRepository = events, audioService = MockAudioEngineService()).also {
            controllers += it
            it.startSession("KOR")
        }
        val state = controller.engine.state
        state.money = 0.0
        val debt = state.debt
        val driver = TurnDriver(controller)

        assertEquals(NextResult.BlockedByCrisis, driver.next())
        assertEquals(AutoStopReason.PENDING_CRISIS, driver.auto(3).stopReason)
        assertTrue(handleCrisisChoice(controller, "A"), "the player can still decide; the shortfall is deficit-financed")
        assertEquals(debt + 600_000_000.0, controller.engine.state.debt, 1e-3)
        assertTrue(driver.next() is NextResult.Advanced)
        assertEquals(2, controller.engine.state.turn)
    }

    @Test
    fun playthroughResolvesCrisesAndSuppressesAudioForTheWholeRun() {
        val probe = SuppressionProbe()
        val controller = newController(probe)
        val before = probe.unsuppressed.size
        val played = TurnDriver(controller).playthrough(6)

        assertEquals(6, played)
        assertEquals(7, controller.engine.state.turn)
        assertTrue(controller.sessionState.value.totalCrisesResolved >= 1)
        assertEquals(before, probe.unsuppressed.size, "no SFX may play during a headless run")
        assertFalse(probe.suppressPlayback, "suppression is restored afterwards")
        assertEquals(true, controller.lastCommitSucceeded)
    }

    @Test
    fun fullAutoPlaythroughGradesStayInTheirBalanceBands() {
        // Seed 42 is fixed; each set is the nation's grade spread over the harness's 10 seeds (BALANCE_PLAN §7 T3).
        // USA/GBR top the table, so no S anywhere follows.
        val expected = mapOf("USA" to setOf("A", "B"), "GBR" to setOf("A", "B"), "RUS" to setOf("B", "C", "D"), "IND" to setOf("B", "C"))
        for ((nation, allowed) in expected) {
            val controller = GameSessionController(aiGameMaster = AiGameMaster(UnavailableLlmEngine())).also { controllers += it }
            controller.startSession(nation, null, null, 42L)
            assertEquals(GameSessionController.CAMPAIGN_TURNS, TurnDriver(controller).playthrough(GameSessionController.CAMPAIGN_TURNS))
            val card = checkNotNull(controller.sessionState.value.finalScorecard) { "$nation finished without a scorecard" }
            assertTrue(card.grade.name in allowed, "$nation graded ${card.grade.name} (${card.totalScore}), expected one of $allowed")
        }
    }

    @Test
    fun headlessPlaythroughContinuesPastTheScorecardIntoTheExtendedReign() {
        val controller = GameSessionController(aiGameMaster = AiGameMaster(UnavailableLlmEngine())).also { controllers += it }
        controller.startSession("KOR", null, null, 42L)
        var official: ScorecardResult? = null
        val played = TurnDriver(controller).playthrough(130) { t, _ ->
            if (t == GameSessionController.CAMPAIGN_TURNS) official = controller.sessionState.value.finalScorecard
        }
        assertEquals(130, played)
        assertEquals(SessionPhase.EXTENDED, controller.sessionState.value.phase)
        assertEquals(131, controller.engine.state.turn)
        assertNotNull(official)
        assertEquals(official, controller.sessionState.value.finalScorecard, "the T120 grade stays frozen")
        assertEquals(true, controller.lastCommitSucceeded)
        // An interactive `next` still halts on the scorecard; only the headless run continues by itself.
        controller.startSession("KOR", null, null, 42L)
        TurnDriver(controller).playthrough(GameSessionController.CAMPAIGN_TURNS)
        assertEquals(SessionPhase.CAMPAIGN_COMPLETE, controller.sessionState.value.phase)
        assertEquals(NextResult.GameOver, TurnDriver(controller).next())
    }

    @Test
    fun autoSuppressesAudioAndRestoresIt() {
        val probe = SuppressionProbe()
        val controller = newController(probe)
        val driver = TurnDriver(controller)
        clearCrisis(controller, driver)
        val before = probe.unsuppressed.size
        driver.auto(3)
        assertEquals(before, probe.unsuppressed.size)
        assertFalse(probe.suppressPlayback)
    }

    @Test
    fun headlessPlaythroughTakesTheFirstRegimeChoiceAndInteractiveAdvanceWaits() {
        val controller = newController().apply { startSession("KOR", gameSeed = 7L) }
        val driver = TurnDriver(controller)
        assertEquals(122, driver.playthrough(122))
        clearCrisis(controller, driver)
        // POLITICS_PLAN P4: an extended collapse raises the regime crisis; interactive advances wait for the player.
        controller.engine.state.stability = 0.0
        assertTrue(driver.next() is NextResult.Advanced)
        assertTrue(controller.regimeCrisisPending)
        assertEquals(NextResult.BlockedByCrisis, driver.next())
        assertEquals(AutoStopReason.PENDING_CRISIS, driver.auto(3).stopReason)

        // The headless auto-player takes the first listed choice (군부 집권) and plays on.
        assertEquals(2, driver.playthrough(2))
        assertEquals(SessionPhase.EXTENDED, controller.sessionState.value.phase)
        val change = controller.reignRecords.governmentChanges.single()
        assertEquals(GovernmentChangeCause.MILITARY_TAKEOVER, change.cause)
        assertEquals(124, change.turn)
        assertEquals(RegimeTransition.Choice.MILITARY.target(change.from), controller.government)
    }
}
