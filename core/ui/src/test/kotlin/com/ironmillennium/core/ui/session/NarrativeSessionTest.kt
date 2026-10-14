package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativeSource
import com.ironmillennium.core.ai.narrative.NarrativeValidator
import com.ironmillennium.core.ai.narrative.ThermalLevel
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AiContentKind
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.ui.wireframe.BriefingReportPresenter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** NARRATIVE_PLAN N1: a shown AI briefing is stored, replayed after load, reportable and deterministic. */
class NarrativeSessionTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    private fun report(worldNews: String) =
        """{"world_news":"$worldNews","previous_turn_evaluation":"평가: $worldNews","active_crises":[],"suggested_actions":[]}"""

    /** A T1 crisis, so T1 speculates the T2 briefing. */
    private fun t1Crisis() = singleCrisisRepo(
        "event_narrative_t1",
        EventChoice("choice_cheap", "저비용 대응", "i", mapOf("stability_delta" to 1, "money_delta" to -1_000_000.0)),
        EventChoice("choice_costly", "고비용 대응", "i", mapOf("stability_delta" to 2, "money_delta" to -50_000_000_000.0))
    )

    private fun mock(news: String) = MockLlmEngine(defaultResponse = report(news))

    /** Starts a session whose T2 briefing is the AI text [news]; returns the controller at T2. */
    private fun playToTurn2(repo: GameStateRepository, news: String): GameSessionController {
        val ai = AiGameMaster(mock(news))
        val controller = sessions.controller(events = t1Crisis(), repo = repo, ai = ai)
        controller.startSession("KOR", gameSeed = 11L)
        assertTrue(ai.awaitIdle(5_000))
        controller.signBriefing()
        assertTrue(controller.selectCrisisChoice("choice_cheap"))
        controller.advanceTurn()
        assertEquals(2, controller.engine.state.turn)
        assertTrue(controller.briefingState.value.isAiGenerated)
        assertTrue(controller.briefingState.value.worldNews.contains(news))
        return controller
    }

    private fun freshController(repo: GameStateRepository, news: String) =
        sessions.controller(events = t1Crisis(), repo = repo, ai = AiGameMaster(mock(news)))

    @Test
    fun aShownAiBriefingSurvivesAManualSaveAndLoadIntoAControllerWithADifferentModel() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val first = playToTurn2(repo, "첫 판 브리핑")
        val shown = first.briefingState.value
        assertTrue(first.saveSession(1, "n1"))

        val second = freshController(repo, "다른 모델 브리핑")
        assertTrue(second.loadSession(1))
        val replayed = second.briefingState.value
        assertEquals(shown.worldNews, replayed.worldNews)
        // The model's evaluation replays; the session-written "직전 위기 결단" line was never persisted (pre-N1 behaviour).
        assertEquals(shown.previousTurnAudit.lines().first(), replayed.previousTurnAudit.lines().first())
        assertTrue(replayed.isAiGenerated)

        assertNotNull(second.reportGeneratedContent(AiReportReason.MISINFORMATION))
        val stored = repo.aiContentReports.list().single()
        assertEquals(AiContentKind.WORLD_NEWS, stored.contentKind)
        assertEquals(2, stored.turnNumber)
        assertTrue(stored.contentExcerpt.contains("첫 판 브리핑"), stored.contentExcerpt)
    }

    @Test
    fun theAutosaveWrittenAfterAdvanceTurnAlreadyHoldsTheNewTurnsBriefing() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val shown = playToTurn2(repo, "자동 저장 브리핑").briefingState.value

        val second = freshController(repo, "다른 모델 브리핑")
        assertTrue(second.loadSession(0))
        assertEquals(shown.worldNews, second.briefingState.value.worldNews)
        assertTrue(second.briefingState.value.isAiGenerated)
    }

    @Test
    fun reportsTargetAStoredTurnAndOtherwiseTheMostRecentAiText() {
        val engine = mock("신고 대상 브리핑")
        engine.setResponseForPrompt(
            "공공 정보통신망",
            """{"disposition":"APPROVED_DIRECT","minister_title":"과기정통부","official_report":"보안 예산을 집행합니다.",""" +
                """"immediate_modifiers":{"stability_delta":1,"money_delta":0,"political_power_delta":0}}"""
        )
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val ai = AiGameMaster(engine)
        val controller = sessions.controller(events = t1Crisis(), repo = repo, ai = ai)
        controller.startSession("KOR", gameSeed = 11L)
        assertTrue(ai.awaitIdle(5_000))
        assertTrue(controller.selectCrisisChoice("choice_cheap"))
        controller.advanceTurn()
        assertTrue(controller.submitPlayerCommand("공공 정보통신망 사이버 보안 강화").isSuccess)

        controller.reportGeneratedContent(AiReportReason.OTHER)
        controller.reportGeneratedContent(AiReportReason.OTHER, turn = 2, kind = NarrativeKind.BRIEFING)
        assertNull(controller.reportGeneratedContent(AiReportReason.OTHER, turn = 1), "T1 showed a template")
        val kinds = repo.aiContentReports.list().sortedBy { it.reportId }.map { it.contentKind }
        assertEquals(listOf(AiContentKind.COMMAND_FEEDBACK, AiContentKind.WORLD_NEWS), kinds, "same-turn command feedback is the most recent")
    }

    /** Plays [turns] turns, waiting for speculation each turn; returns every briefing's (world news, AI flag). */
    private fun playBriefings(controller: GameSessionController, ai: AiGameMaster, turns: Int): List<Pair<String, Boolean>> {
        val shown = mutableListOf<Pair<String, Boolean>>()
        repeat(turns) {
            assertTrue(ai.awaitIdle(5_000))
            shown += controller.briefingState.value.let { it.worldNews to it.isAiGenerated }
            controller.signBriefing()
            controller.crisisState.value?.takeIf { !it.isResolved }?.let { modal ->
                val (affordable, rest) = modal.choices.partition { it.isAffordable }
                (affordable + rest).firstOrNull { controller.selectCrisisChoice(it.choiceId) }
            }
            controller.advanceTurn()
        }
        return shown
    }

    private fun turnKeyedMock(): MockLlmEngine = MockLlmEngine().apply {
        for (turn in 1..30) setResponseForPrompt(" T$turn ", report("제${turn}차 월간 정세"))
    }

    @Test
    fun sameSeedAndSameModelGiveIdenticalBriefingsOver24Turns() {
        fun run(): List<Pair<String, Boolean>> {
            val ai = AiGameMaster(turnKeyedMock())
            val controller = sessions.controller(ai = ai)
            controller.startSession("KOR", gameSeed = 2026L)
            return playBriefings(controller, ai, 24)
        }
        val a = run()
        val b = run()
        assertEquals(a, b)
        assertTrue(a.count { it.second } >= 3, "AI briefings were shown: ${a.count { it.second }}")
    }

    @Test
    fun narrationOffNeverCallsTheModelAndShowsOnlyTemplates() {
        val engine = turnKeyedMock()
        val ai = AiGameMaster(engine).apply { narrationModel = NarrationModel.NONE }
        val controller = sessions.controller(ai = ai)
        controller.startSession("KOR", gameSeed = 2026L)
        val shown = playBriefings(controller, ai, 24)
        controller.submitPlayerCommand("국가 핵심 기간망 통신 인프라 및 전산 보안 투자")

        assertEquals(0, engine.callCount.get())
        assertTrue(shown.none { it.second })
        // N2 chronicle lines are stored as templates; narration off still counts no budget misses and stores no AI text.
        assertTrue(controller.narrative.misses.isEmpty(), "narration off records no budget misses")
        assertTrue(controller.narrative.entries.none { it.source == NarrativeSource.AI })
    }

    @Test
    fun budgetMissesAreCountedLocallyAndSurviveSaveAndLoad() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val engine = turnKeyedMock()
        val ai = AiGameMaster(engine).apply { thermalLevel = ThermalLevel.SEVERE }
        val controller = sessions.controller(repo = repo, ai = ai)
        controller.startSession("KOR", gameSeed = 2026L)
        val shown = playBriefings(controller, ai, 12)

        val misses = controller.narrative.missCount(NarrativeKind.BRIEFING)
        assertTrue(misses > 0, "crisis turns under SEVERE must miss")
        assertEquals(0, engine.callCount.get())
        assertTrue(shown.none { it.second })
        assertTrue(controller.saveSession(2, "misses"))

        val reloaded = sessions.controller(repo = repo, ai = AiGameMaster(MockLlmEngine()))
        assertTrue(reloaded.loadSession(2))
        assertEquals(misses, reloaded.narrative.missCount(NarrativeKind.BRIEFING))
    }

    @Test
    fun aBudgetMissIsCountedOnceHoweverOftenItsTurnIsSavedAndLoaded() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        fun severe() = AiGameMaster(MockLlmEngine()).apply { thermalLevel = ThermalLevel.SEVERE }
        fun saveAndLoadTwice(start: GameSessionController): GameSessionController {
            var current = start
            repeat(2) {
                assertTrue(current.saveSession(1, "miss"))
                current = sessions.controller(events = t1Crisis(), repo = repo, ai = severe()).also { assertTrue(it.loadSession(1)) }
            }
            return current
        }
        val first = sessions.controller(events = t1Crisis(), repo = repo, ai = severe())
        first.startSession("KOR", gameSeed = 11L)

        // T1 speculates the T2 briefing and the budget rejects it; every load re-runs that speculation.
        val atTurn1 = saveAndLoadTwice(first)
        atTurn1.signBriefing()
        assertTrue(atTurn1.selectCrisisChoice("choice_cheap"))
        atTurn1.advanceTurn()
        assertEquals(1, atTurn1.narrative.missCount(NarrativeKind.BRIEFING))
        assertEquals(1, saveAndLoadTwice(atTurn1).narrative.missCount(NarrativeKind.BRIEFING))
    }

    @Test
    fun briefingTemplateCorpusPassesEveryValidatorRule() {
        val denied = AiBriefingCoordinator.deniedLeaderNames(emptySet())
        val state = NationStateFactory.createSimulationState("KOR")
        val news = (1..30).map(BriefingReportPresenter::defaultWorldNewsForTurn).distinct()
        val warnings = listOf(
            state.apply { deterrenceGapMonths = 12 },
            NationStateFactory.createSimulationState("KOR").apply { bilateralRelations = 10.0 }
        ).mapNotNull { BriefingReportPresenter.present(it, null).betrayalHazardWarning }
        assertEquals(30, news.size)
        assertEquals(2, warnings.size)
        // The audit line (GDP, debt, approval, stability figures) is a numeric dashboard by design; the validator never sees templates.
        for (text in news + warnings) assertNull(NarrativeValidator.check(listOf(text), denied), text)
        assertFalse(news.any { it.contains("%") })
    }
}
