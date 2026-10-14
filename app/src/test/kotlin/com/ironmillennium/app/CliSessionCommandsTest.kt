package com.ironmillennium.app

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AiContentKind
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.ui.audio.NoOpAudioEngineService
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.Scanner

class CliSessionCommandsTest {

    @TempDir
    lateinit var tempDir: Path

    private fun captureOut(block: () -> Unit): String {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        System.setOut(PrintStream(buffer, true, "UTF-8"))
        try {
            block()
        } finally {
            System.setOut(original)
        }
        return buffer.toString("UTF-8")
    }

    private fun approvingEngine() = MockLlmEngine().apply {
        setResponseForPrompt(
            "공공 정보통신망",
            """{"disposition":"APPROVED_DIRECT","minister_title":"과기정통부","official_report":"사이버 보안 강화 예산을 집행합니다.",""" +
                """"immediate_modifiers":{"stability_delta":1,"money_delta":0,"political_power_delta":0}}"""
        )
    }

    @Test
    fun reportCommandsSubmitCountAndExport() {
        val controller = GameSessionController(aiGameMaster = AiGameMaster(approvingEngine()))
        controller.startSession("KOR")
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val driver = TurnDriver(controller)
        fun run(line: String) = captureOut {
            executeCommand(controller, renderer, driver, CliCommandParser.parse(line, controller.sessionState.value.activeView, driver.hasPendingCrisis())!!)
        }

        assertTrue(run("report 허위").contains("신고할 AI 생성 콘텐츠가 아직 없습니다"))
        run("c 공공 정보통신망 사이버 보안 강화")

        val submitted = run("report misinformation 사실과 다름")
        assertTrue(Regex("""\[\+] 신고가 접수되었습니다 \(#\d+\)""").containsMatchIn(submitted), submitted)
        assertTrue(run("reports").contains("1건"))

        val out = tempDir.resolve("export/reports.jsonl")
        assertTrue(run("reports export $out").contains("1건"))
        val lines = Files.readAllLines(out).filter { it.isNotBlank() }
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("MISINFORMATION") && lines[0].contains("사실과 다름"))
        controller.close()
    }

    @Test
    fun reportHistoryReportsTheChaptersModelParagraphsWhateverWasShownLater() {
        val overview = "거센 시련 속에서도 나라는 방향을 잃지 않았고, 그 선택들은 다음 시대의 토대가 되었다."
        val ai = AiGameMaster(MockLlmEngine().apply { setResponseForPrompt("[PART] 개관", overview) })
        val controller = GameSessionController(aiGameMaster = ai, audioService = NoOpAudioEngineService())
        controller.startSession("KOR", gameSeed = 11L)
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val driver = TurnDriver(controller)
        fun run(line: String) = captureOut {
            executeCommand(controller, renderer, driver, CliCommandParser.parse(line, controller.sessionState.value.activeView, driver.hasPendingCrisis())!!)
        }

        assertTrue(run("신고 역사 기타").contains("아직 쓰인 역사책 장이 없습니다"))
        driver.playthrough(GameSessionController.CAMPAIGN_TURNS)
        assertTrue(ai.awaitIdle(5_000))
        assertTrue(run("report history 2 기타").contains("Usage: report history [1..1]"))
        assertTrue(run("신고 역사 기타 문단 확인").contains("신고가 접수되었습니다"))

        assertTrue(controller.continueCampaign())
        driver.autoResolveCrisis()
        controller.advanceTurn()
        assertTrue(run("report history 1 허위").contains("신고가 접수되었습니다"))
        val reports = controller.gameStateRepository.aiContentReports.list()
        assertEquals(2, reports.size)
        for (r in reports) {
            assertEquals(GameSessionController.CAMPAIGN_TURNS, r.turnNumber)
            assertEquals(AiContentKind.CHRONICLE, r.contentKind)
            assertTrue(r.contentExcerpt.contains(overview), r.contentExcerpt)
        }
        controller.close()
    }

    @Test
    fun scoreCommandShowsTheFrozenGradeAndTheRecentDecadeDuringTheExtendedReign() {
        val controller = GameSessionController(aiGameMaster = AiGameMaster(MockLlmEngine()))
        controller.startSession("KOR", gameSeed = 5L)
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val driver = TurnDriver(controller)
        fun run(line: String) = captureOut {
            executeCommand(controller, renderer, driver, CliCommandParser.parse(line, controller.sessionState.value.activeView, driver.hasPendingCrisis())!!)
            renderCurrentScreen(controller, renderer)
        }

        assertTrue(run("score").contains("공식 통치 평가는 Turn 120 완료 시 확정됩니다"))
        driver.playthrough(GameSessionController.CAMPAIGN_TURNS)
        assertTrue(controller.continueCampaign())
        controller.advanceTurn()

        val screen = run("score")
        assertTrue(screen.contains("공식 평가 T120 확정 · 연장 통치 1턴"), screen)
        assertTrue(screen.contains("[최근 10년 통치 평가] T2~T121"), screen)
        assertTrue(screen.contains("[1] 브리핑으로 복귀"), screen)
        assertTrue(run("retire").contains("[통치 기록]"), "retiring shows the final extended summary")
        controller.close()
    }

    @Test
    fun withoutAModelBriefingsAreTemplatesAndFreeCommandsDefer() {
        val ai = AiGameMaster(UnavailableLlmEngine())
        val controller = GameSessionController(aiGameMaster = ai)
        controller.startSession("KOR")
        val driver = TurnDriver(controller)
        driver.autoResolveCrisis()
        assertTrue(ai.awaitIdle(5_000), "the speculative worker fails every candidate")
        controller.advanceTurn()

        assertFalse(controller.briefingState.value.isAiGenerated, "no model → template briefing")
        assertFalse(controller.briefingState.value.worldNews.contains("Global security conditions stable"))
        val fb = controller.submitPlayerCommand("서해 NLL 초계 강화")
        assertTrue(fb.dispositionBadge.isNotBlank())
        assertNull(controller.reportGeneratedContent(AiReportReason.OTHER), "deferred output is not AI content")
        controller.close()
    }

    @Test
    fun castCommandListsTheSevenMembersAndRecentChronicleLines() {
        assertEquals(CliCommand.Cast, CliCommandParser.parse("cast", com.ironmillennium.core.ui.model.WarRoomScreenView.DASHBOARD, false))
        assertEquals(CliCommand.Cast, CliCommandParser.parse("인물", com.ironmillennium.core.ui.model.WarRoomScreenView.DASHBOARD, false))
        val controller = GameSessionController(aiGameMaster = AiGameMaster(UnavailableLlmEngine()), audioService = NoOpAudioEngineService())
        controller.startSession("KOR", gameSeed = 3L)
        TurnDriver(controller).playthrough(3)
        val out = captureOut { executeCommand(controller, AnsiBunkerRenderer(), TurnDriver(controller), CliCommand.Cast) }
        val cast = requireNotNull(controller.cast)
        for (m in cast.members) assertTrue(out.contains(m.name), out)
        assertTrue(out.contains("[국방 장관]") && out.contains("[야당 대표]") && out.contains("[정치부 기자]"), out)
        assertTrue(out.contains("[최근 연대기]"), out)
        controller.close()
    }

    @Test
    fun historyCommandOpensTheEraChaptersAndTheScorecardShowsTheLatest() {
        val view = com.ironmillennium.core.ui.model.WarRoomScreenView.DASHBOARD
        assertEquals(CliCommand.History(""), CliCommandParser.parse("history", view, false))
        assertEquals(CliCommand.History("2"), CliCommandParser.parse("역사 2", view, false))
        val ai = AiGameMaster(UnavailableLlmEngine()).apply { narrationModel = com.ironmillennium.core.ai.catalog.NarrationModel.NONE }
        val controller = GameSessionController(aiGameMaster = ai, audioService = NoOpAudioEngineService())
        controller.startSession("KOR", gameSeed = 3L)
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        assertTrue(historyScreen(controller, renderer, "").contains("아직 쓰인 역사책 장이 없습니다"))
        TurnDriver(controller).playthrough(GameSessionController.CAMPAIGN_TURNS)
        val history = captureOut { executeCommand(controller, renderer, TurnDriver(controller), CliCommand.History("")) }
        assertTrue(history.contains("[역사책 제1장") && history.contains("2000.01~2009.12") && history.contains("(1/1)"), history)
        assertTrue(historyScreen(controller, renderer, "5").contains("Usage: history [1..1]"))
        val score = requireNotNull(scorecardScreen(controller, renderer))
        assertTrue(score.contains("[역사책 제1장") && score.contains("[continue]"), score)
        controller.close()
    }

    @Test
    fun pressAndLettersCommandsShowTheMonthsPressAndLetterBox() {
        val view = com.ironmillennium.core.ui.model.WarRoomScreenView.DASHBOARD
        assertEquals(CliCommand.Press, CliCommandParser.parse("신문", view, false))
        assertEquals(CliCommand.Letters, CliCommandParser.parse("letters", view, false))
        val controller = GameSessionController(aiGameMaster = AiGameMaster(UnavailableLlmEngine()), audioService = NoOpAudioEngineService())
        controller.startSession("KOR", gameSeed = 3L)
        TurnDriver(controller).playthrough(3)
        val press = captureOut { executeCommand(controller, AnsiBunkerRenderer(enableAnsiColor = false), TurnDriver(controller), CliCommand.Press) }
        assertTrue(press.contains("[언론 지면]") && press.contains("여론조사 지지율"), press)
        for (a in controller.press().articles) assertTrue(press.contains(a.outlet), press)
        val letters = captureOut { executeCommand(controller, AnsiBunkerRenderer(enableAnsiColor = false), TurnDriver(controller), CliCommand.Letters) }
        assertTrue(letters.contains("[정상 서한함]"), letters)
        controller.close()
    }

    @Test
    fun resumeLoadsTheAutosaveAndQuitMessageTracksTheLastCommit() {
        val db = tempDir.resolve("save.db")
        GameStateRepository.openFile(db).use { repo ->
            val first = GameSessionController(gameStateRepository = repo, audioService = NoOpAudioEngineService())
            first.startSession("USA")
            assertTrue(saveStatusMessage(first).contains("저장된 턴이 없습니다"))
            TurnDriver(first).playthrough(2)
            assertEquals(true, first.lastCommitSucceeded)
            assertTrue(saveStatusMessage(first).contains("자동 저장 완료"))
            first.close()
        }

        GameStateRepository.openFile(db).use { repo ->
            val second = GameSessionController(gameStateRepository = repo, audioService = NoOpAudioEngineService())
            val out = captureOut { startOrResume(second, CliArgs(nation = "KOR", resume = true), Scanner("")) }
            assertTrue(out.contains("자동 저장을 불러왔습니다"), out)
            assertEquals("USA", second.sessionState.value.playerNationId)
            assertEquals(3, second.engine.state.turn)
            second.close()
        }

        GameStateRepository.openFile(db).use { repo ->
            val third = GameSessionController(gameStateRepository = repo, audioService = NoOpAudioEngineService())
            val out = captureOut { startOrResume(third, CliArgs(nation = "JPN"), Scanner("n\n")) }
            assertTrue(out.contains("이전 자동 저장(턴 3)을 이어서 할까요? (y/n)"), out)
            assertEquals("JPN", third.sessionState.value.playerNationId)
            third.close()
        }
    }

    @Test
    fun aFinishedCampaignIsReportedOnResumeAndNeverOfferedAsContinuable() {
        val db = tempDir.resolve("finished.db")
        GameStateRepository.openFile(db).use { repo ->
            val first = GameSessionController(gameStateRepository = repo, audioService = NoOpAudioEngineService())
            first.startSession("USA")
            first.engine.state.stability = 0.0 // regime collapse ends the campaign on this turn
            first.advanceTurn()
            assertTrue(first.sessionState.value.isGameOver)
            first.close()
        }

        GameStateRepository.openFile(db).use { repo ->
            val resumed = GameSessionController(gameStateRepository = repo, audioService = NoOpAudioEngineService())
            val out = captureOut { startOrResume(resumed, CliArgs(nation = "KOR", resume = true), Scanner("")) }
            assertTrue(out.contains("이미 종료되었습니다") && out.contains("결과 보고서"), out)
            assertTrue(resumed.sessionState.value.isGameOver)
            assertNotNull(resumed.sessionState.value.finalScorecard)
            assertEquals(NextResult.GameOver, TurnDriver(resumed).next())
            resumed.close()
        }

        GameStateRepository.openFile(db).use { repo ->
            val fresh = GameSessionController(gameStateRepository = repo, audioService = NoOpAudioEngineService())
            val out = captureOut { startOrResume(fresh, CliArgs(nation = "JPN"), Scanner("y\n")) }
            assertFalse(out.contains("이어서 할까요"), out)
            assertEquals("JPN", fresh.sessionState.value.playerNationId)
            assertFalse(fresh.sessionState.value.isGameOver)
            fresh.close()
        }
    }

    @Test
    fun failedCommitIsReportedOnQuit() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = GameSessionController(gameStateRepository = repo, audioService = NoOpAudioEngineService())
        controller.startSession("KOR")
        TurnDriver(controller).autoResolveCrisis()
        repo.close()
        controller.advanceTurn()
        assertEquals(false, controller.lastCommitSucceeded)
        assertTrue(saveStatusMessage(controller).contains("실패"))
        controller.close()
    }

    @Test
    fun nextCommandPrintsCrisisDecisionNeeded() {
        val controller = GameSessionController()
        controller.startSession("KOR")
        val out = captureOut { handleNextCommand(controller, TurnDriver(controller)) }
        assertTrue(out.contains("위기 결단 필요 (opt A-D)"), out)
        assertEquals(1, controller.engine.state.turn)
        assertNotNull(controller.crisisState.value)
        controller.close()
    }

    @Test
    fun turnFailureIsReportedWithoutEndingTheCli() {
        val out = captureOut { reportingTurnFailure { throw IllegalStateException("engine step failed") } }
        assertTrue(out.contains("턴 진행에 실패해") && out.contains("engine step failed"), out)
    }
}
