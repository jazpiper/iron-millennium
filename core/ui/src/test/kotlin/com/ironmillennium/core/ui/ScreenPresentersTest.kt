package com.ironmillennium.core.ui

import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import com.ironmillennium.core.ui.wireframe.BriefingReportPresenter
import com.ironmillennium.core.ui.wireframe.CommandConsolePresenter
import com.ironmillennium.core.ui.wireframe.CrisisModalPresenter
import com.ironmillennium.core.ui.wireframe.DashboardPresenter
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ScreenPresentersTest {

    @Test
    fun testDashboardPresenterFullState() {
        val state = SimulationState(
            turn = 3,
            gdp = 600_000_000_000.0,
            money = 80_000_000_000.0,
            debt = 100_000_000_000.0,
            stability = 70.0,
            publicOpinion = 65.0,
            isAtWar = false
        )

        val uiState = DashboardPresenter.present(state, nationId = "KOR", nationName = "대한민국", leaderName = "김대중")

        assertEquals("2000.03", uiState.header.dateFormatted)
        assertEquals(3, uiState.header.turn)
        assertEquals(5, uiState.header.defcon) // DefconCalculator: stability >= 70.0 -> DEFCON 5
        assertEquals("$80.0B", uiState.header.treasuryDisplay)
        assertEquals("$600.0B", uiState.macro.gdpDisplay)
        assertTrue(uiState.military.combatPowerFormatted.contains("CP"))
        assertEquals(2, uiState.diplomacy.alliesCount)
        assertEquals(5, uiState.ministries.size)
        assertEquals("NORMAL", uiState.screenAlertMode)
    }

    @Test
    fun testBriefingReportPresenter() {
        val state = SimulationState(turn = 1, money = 85_000_000_000.0, stability = 75.0)
        val narrative = TurnNarrativeReport(
            worldNews = "2000년 1월 1일 자정, Y2K 사태 무사 통과.",
            previousTurnEvaluation = "통치 초기 국정 지표 안정적 수렴 중.",
            betrayalAlert = null
        )

        val reportState = BriefingReportPresenter.present(
            state = state,
            report = narrative,
            persona = AiPersona.SATIRICAL_CYNIC,
            isSigned = false
        )

        assertEquals("NSC-2000-01-CONFIDENTIAL", reportState.folderCode)
        assertEquals("2000년 01월", reportState.dateFormatted)
        assertEquals("TOP SECRET // EYES ONLY", reportState.classificationLabel)
        assertEquals("2000년 1월 1일 자정, Y2K 사태 무사 통과.", reportState.worldNews)
        assertEquals("[SEED:P1_CYNIC]", reportState.personaSeed)
        assertFalse(reportState.isSigned)
    }

    @Test
    fun testCrisisModalPresenterOptionsAndDiffChips() {
        val event = HistoricalEvent(
            id = "test_crisis_01",
            title = "닷컴 버블 붕괴 위기",
            description = "나스닥 급락으로 벤처 기업 유동성 위기 발생.",
            category = "경제",
            trigger = EventTrigger(year = 2000, month = 3),
            choices = listOf(
                EventChoice(
                    choiceId = "choice_bailout",
                    label = "공적자금 긴급 투입",
                    expectedImpact = "IT 벤처 부도 방어, 국고 소모",
                    stateModifiers = mapOf(
                        "stability_delta" to 5,
                        "money_delta" to -1500000000.0,
                        "political_power_delta" to 10
                    ),
                    ministerQuip = "재정경제부: 과감한 결단이 필요합니다."
                ),
                EventChoice(
                    choiceId = "choice_restructure",
                    label = "시장 자율 구조조정",
                    expectedImpact = "재정 건전화, 실업률 상승",
                    stateModifiers = mapOf(
                        "stability_delta" to -4,
                        "money_delta" to 500000000.0,
                        "political_power_delta" to -15
                    )
                )
            ),
            isBlackSwan = false
        )

        val state = SimulationState(money = 10_000_000_000.0, stability = 60.0, publicOpinion = 50.0)
        val modalState = CrisisModalPresenter.present(event, state)

        assertEquals("test_crisis_01", modalState.eventId)
        assertEquals("닷컴 버블 붕괴 위기", modalState.title)
        assertEquals(2, modalState.choices.size)

        val choiceA = modalState.choices[0]
        assertEquals("[선택지 A]", choiceA.optionKey)
        assertTrue(choiceA.isAffordable)
        assertEquals(3, choiceA.diffChips.size)

        val stabChip = choiceA.diffChips.first { it.label == "안정도" }
        assertEquals("+5", stabChip.deltaFormatted)
        assertTrue(stabChip.isPositive)

        val moneyChip = choiceA.diffChips.first { it.label == "국고" }
        assertEquals("-$1.5B", moneyChip.deltaFormatted)
        assertFalse(moneyChip.isPositive)
    }

    @Test
    fun testCommandConsolePresenterRealismEvaluations() {
        val state = SimulationState(stability = 70.0, publicOpinion = 60.0, techTier = 1)

        // 1. Undecided command: deferred by the deterministic filter, never approved
        val fbDirect = CommandConsolePresenter.evaluateCommand("전산망 보안 강화 및 공공 데이터망 정비", state)
        assertNotEquals("APPROVED_DIRECT", fbDirect.disposition)
        assertFalse(fbDirect.isSuccess)

        // 2. Multi-year project adaptation
        val fbAdapted = CommandConsolePresenter.evaluateCommand("차세대 스텔스 전투기 개발 착수", state)
        assertEquals("ADAPTED_PROJECT", fbAdapted.disposition)
        assertEquals("[다년도 R&D 전환]", fbAdapted.dispositionBadge)
        assertNotNull(fbAdapted.convertedProject)
        assertTrue(fbAdapted.convertedProject!!.durationMonths >= 60)

        // 3. Impossible / NPT treaty violation rejection
        val fbImpossible = CommandConsolePresenter.evaluateCommand("당장 핵폭탄 제조 배치", state)
        assertEquals("REJECTED_IMPOSSIBLE", fbImpossible.disposition)
        assertEquals("[명령 집행 불가]", fbImpossible.dispositionBadge)
        assertFalse(fbImpossible.isSuccess)

        // 4. Populist counter effect
        val fbCounter = CommandConsolePresenter.evaluateCommand("모든 세금 폐지 및 전면 감세", state)
        assertEquals("COUNTER_EFFECT", fbCounter.disposition)
        assertEquals("[포퓰리즘 역풍 경보]", fbCounter.dispositionBadge)
        assertFalse(fbCounter.isSuccess)
    }

    @Test
    fun testAnsiBunkerRendererProducesValidOutput() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val state = SimulationState(turn = 1, gdp = 570_000_000_000.0, money = 85_000_000_000.0)
        val dashboardUi = DashboardPresenter.present(state)

        val dashOutput = renderer.renderDashboard(dashboardUi)
        assertTrue(dashOutput.contains("대한민국"))
        assertTrue(dashOutput.contains("[DEFCON 5]"))
        assertTrue(dashOutput.contains("전략 자원 수급"))

        val briefingState = BriefingReportPresenter.present(state, null)
        val briefOutput = renderer.renderBriefing(briefingState)
        assertTrue(briefOutput.contains("TOP SECRET // EYES ONLY"))
        assertTrue(briefOutput.contains("NSC-2000-01-CONFIDENTIAL"))

        val cmdState = CommandConsolePresenter.present(state)
        val cmdOutput = renderer.renderCommandConsole(cmdState)
        assertTrue(cmdOutput.contains("국무회의 콘솔"))
        assertTrue(cmdOutput.contains("국방부"))
        assertTrue(cmdOutput.contains("핵심 정책 지출 비중"))
    }

    @Test
    fun testAnsiBunkerRendererBoxLineAndVisibleWidth() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = true)

        // ASCII has width 1
        assertEquals(5, renderer.visibleWidth("HELLO"))

        // Korean has width 2
        assertEquals(4, renderer.visibleWidth("대한"))

        // ANSI color codes have width 0
        assertEquals(5, renderer.visibleWidth("\u001B[38;2;0;255;102mHELLO\u001B[0m"))

        // boxLine always produces a line with outer width 69
        val line = renderer.boxLine("  [KOR] 대한민국")
        assertEquals(69, renderer.visibleWidth(line))
        assertTrue(line.startsWith("|"))
        assertTrue(line.endsWith("|"))
    }

    @Test
    fun testAnsiBunkerRendererWrapTextEdgeCases() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)

        // 1. Long unbroken single token (> 60 chars)
        val longToken = "A".repeat(120)
        val wrappedLong = renderer.wrapText(longToken, 50)
        assertTrue(wrappedLong.size >= 3)
        for (chunk in wrappedLong) {
            assertTrue(renderer.visibleWidth(chunk) <= 50)
        }

        // 2. Multiline text with newlines
        val multiLineText = "Line 1\nLine 2\n\nLine 4"
        val wrappedMulti = renderer.wrapText(multiLineText, 50)
        assertEquals(4, wrappedMulti.size)
        assertEquals("Line 1", wrappedMulti[0])
        assertEquals("Line 2", wrappedMulti[1])
        assertEquals("", wrappedMulti[2])
        assertEquals("Line 4", wrappedMulti[3])
    }

    @Test
    fun testAnsiBunkerRendererCrisisModalNullStandby() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val output = renderer.renderCrisisModal(null)
        assertTrue(output.contains("STATUS: NORMAL"))
        assertTrue(output.contains("대기 중인 긴급 돌발 위기 없음"))
        assertTrue(output.contains("[D] 대시보드 복귀"))
    }

    @Test
    fun testAnsiBunkerRendererSlider() {
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val slider0 = renderer.renderSlider(0.0, 1.0, 10)
        assertEquals("●=========", slider0)

        val sliderFull = renderer.renderSlider(1.0, 1.0, 10)
        assertEquals("=========●", sliderFull)

        val sliderMid = renderer.renderSlider(0.5, 1.0, 10)
        assertTrue(sliderMid.contains("●"))
    }
}
