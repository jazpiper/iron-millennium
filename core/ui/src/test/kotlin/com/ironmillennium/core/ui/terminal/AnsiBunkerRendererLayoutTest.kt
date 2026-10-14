package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.model.ActiveCovertOpItem
import com.ironmillennium.core.ui.model.AdvisorLineState
import com.ironmillennium.core.ui.model.LetterState
import com.ironmillennium.core.ui.model.LettersState
import com.ironmillennium.core.ui.model.PressArticleState
import com.ironmillennium.core.ui.model.PressState
import com.ironmillennium.core.ui.model.BriefingReportState
import com.ironmillennium.core.ui.model.CovertOpsUiState
import com.ironmillennium.core.ui.model.CrisisChoiceState
import com.ironmillennium.core.ui.model.CrisisModalState
import com.ironmillennium.core.ui.model.DiplomacyMatrixUiState
import com.ironmillennium.core.ui.model.ModifierDiffChipState
import com.ironmillennium.core.ui.model.EraChapterState
import com.ironmillennium.core.ui.model.EraParagraphState
import com.ironmillennium.core.ui.model.ExtendedReign
import com.ironmillennium.core.ui.model.ReignRecords
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.TechNodeDisplayItem
import com.ironmillennium.core.ui.model.TechNodeStatus
import com.ironmillennium.core.ui.model.TechTreeUiState
import com.ironmillennium.core.ui.session.SaveSlotMetadata
import com.ironmillennium.core.ui.wireframe.BriefingReportPresenter
import com.ironmillennium.core.ui.wireframe.CommandConsolePresenter
import com.ironmillennium.core.ui.wireframe.DashboardPresenter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val ansi = Regex("\u001B\\[[;\\d]*m")

internal fun stripAnsi(text: String): String = ansi.replace(text, "")

/** Every non-empty line of a rendered screen, ANSI stripped, is exactly the 69-column frame. */
internal fun assertAllLinesAre69Columns(screen: String, output: String) {
    val lines = stripAnsi(output).lines().filter { it.isNotEmpty() }
    assertTrue(lines.isNotEmpty(), "$screen rendered nothing")
    for (line in lines) {
        assertEquals(69, TerminalText.visibleWidth(line), "[$screen] wrong width for line: '$line'")
    }
}

class AnsiBunkerRendererLayoutTest {

    private fun renderAllScreens(renderer: AnsiBunkerRenderer): Map<String, String> {
        val sim = SimulationState(turn = 7, gdp = 570_000_000_000.0, money = 85_000_000_000.0, stability = 42.0)

        val longText = "전 세계적인 유가 급등과 전략물자 품귀 현상이 심화되고 있으며 동북아 안보 환경이 급변하고 있습니다. " +
            "초광대역전산망 ".repeat(10)
        // Content that already carries ANSI color codes must not shift the frame.
        val coloredText = "\u001B[31;1m[긴급속보]\u001B[0m " + "\u001B[38;2;0;255;102m초광대역전산망\u001B[0m ".repeat(5)
        val briefing = BriefingReportState(
            folderCode = "NSC-2000-07-CONFIDENTIAL",
            dateFormatted = "2000.07",
            turnNumber = 7,
            worldNews = "$longText $coloredText",
            previousTurnAudit = longText,
            betrayalHazardWarning = "동맹국의 비밀 군사협정 파기 첩보 입수"
        )
        val crisis = CrisisModalState(
            eventId = "CRISIS_01",
            title = "동해상 미확인 잠수함 침투 사태와 연쇄 외교 마찰 발생",
            category = "군사 충돌",
            defconLevel = 2,
            isBlackSwan = true,
            description = longText,
            dateFormatted = "2000.07",
            choices = listOf(
                CrisisChoiceState(
                    choiceId = "A",
                    optionKey = "[선택지 A]",
                    label = "격침 명령 하달",
                    expectedImpact = "안정도 하락, 억제력 상승",
                    ministerQuip = "국방부: 결단이 필요한 때입니다.",
                    costSummary = "비용: 정치력 40 PP",
                    diffChips = listOf(ModifierDiffChipState("안정도", "-5.0", "%", false))
                )
            ),
            selectedChoiceId = "A"
        )
        val scorecard = ScorecardResult(
            totalScore = 912.5,
            grade = HistoryGrade.S,
            title = "한강의 기적을 넘은 지도자",
            subScores = mapOf("경제 성장" to 91.0, "국가 안보" to 88.5)
        )
        val techTree = TechTreeUiState(
            currentTier = 2,
            nodesByDiscipline = mapOf(
                "MIL" to listOf(
                    TechNodeDisplayItem("tech_mil_t1_jdam", "MIL", 1, "JDAM 정밀유도키트", TechNodeStatus.AVAILABLE, 10, 500_000_000L, listOf("tech_a", "tech_b")),
                    TechNodeDisplayItem("tech_mil_t3_x", "MIL", 3, "탄소나노튜브 복합재", TechNodeStatus.LOCKED, 24, 2_000_000_000L, listOf("tech_mat_t2_nano"))
                )
            )
        )
        val covert = CovertOpsUiState(
            intelTier = 2,
            counterIntelLevel = 75.5,
            activeOps = listOf(
                ActiveCovertOpItem("op1", "PRK", "휴민트 공작", "SIGINT/HUMINT", 1, 50, 2, 50_000_000.0, 65.0, 12.0, "LOW", "북한 군사 통신망 감청 거점 확보"),
            ),
            networks = emptyList(),
            maxConcurrentOps = 3,
            isSweepActive = true
        )
        val chapters = listOf(
            EraChapterState(1, "제1장 · 포화의 시대", "2000.01~2009.12", listOf(
                EraParagraphState(longText, true), EraParagraphState(null, false), EraParagraphState(coloredText, false), EraParagraphState("짧은 결산.", false)
            )),
            EraChapterState(2, "제2장 · 교체의 시대", "2010.01~2019.12", List(4) { EraParagraphState(longText, false) })
        )
        val slots = listOf(
            SaveSlotMetadata(0, "AUTOSAVE", 1700000000000L, "KOR", 14, 4, 85.0, 75.0),
            SaveSlotMetadata(5, "DEFCON-1-Crisis", 1700002000000L, "KOR", 42, 1, 45.0, 38.0),
            SaveSlotMetadata(7, "수동저장-전시작전", 1700003000000L, "USA", 120, 4, 2500.0, 95.0)
        )

        return mapOf(
            "dashboard" to renderer.renderDashboard(DashboardPresenter.present(sim)),
            "briefing" to renderer.renderBriefing(briefing),
            "briefing-signed" to renderer.renderBriefing(briefing.copy(isSigned = true)),
            "briefing-long-classification" to renderer.renderBriefing(
                briefing.copy(classificationLabel = "TOP SECRET // NOFORN // " + "A".repeat(100))
            ),
            "briefing-presenter" to renderer.renderBriefing(BriefingReportPresenter.present(sim, null)),
            "crisis" to renderer.renderCrisisModal(crisis),
            "crisis-standby" to renderer.renderCrisisModal(null),
            "crisis-advisors" to renderer.renderCrisisModal(
                crisis.copy(advisors = listOf(
                    AdvisorLineState("국방 장관 표진우", "[선택지 A]", "지난번 제 조언을 따르지 않으셨지만, 다시 말씀드립니다. $longText", true),
                    AdvisorLineState("외교 장관 하서림", "[선택지 B]", "조용히 말씀드리면, '대화'입니다.", false)
                ))
            ),
            "press" to renderer.renderPress(
                PressState("2000.07", "여론조사 지지율 54.2% (전월 대비 -1.3) · 안정도 61.0 · 성장률 3.1%", listOf(
                    PressArticleState("보루신보", "강경", "[단독] 국방 장관 표진우, 정부 노선과 거리 두기 $longText", longText, true, true),
                    PressArticleState("들불저널", "온건", "짧은 헤드라인", coloredText, false, false)
                ))
            ),
            "press-off" to renderer.renderPress(PressState("2000.07", null, emptyList(), unavailable = "파일 없음 $longText")),
            "letters" to renderer.renderLetters(
                LettersState("2000.07", listOf(LetterState("중국 지도자 가상인물", "통고 서한", "표적 제재", longText, true)))
            ),
            "letters-empty" to renderer.renderLetters(LettersState("2000.07", emptyList())),
            "letters-off" to renderer.renderLetters(LettersState("2000.07", emptyList(), unavailable = "파일 없음 $longText")),
            "crisis-advisors-off" to renderer.renderCrisisModal(crisis.copy(advisorsUnavailable = "파일 없음 $longText")),
            "console" to renderer.renderCommandConsole(CommandConsolePresenter.present(sim)),
            "scorecard" to renderer.renderScorecard(scorecard, 120),
            "scorecard-era" to renderer.renderScorecard(scorecard, 120, SessionPhase.CAMPAIGN_COMPLETE, chapters = chapters.take(1)),
            "history-writing" to renderer.renderEraChapter(chapters, 0),
            "history" to renderer.renderEraChapter(chapters, 1),
            "diplomacy-fallback" to renderer.renderDiplomacyMatrix(
                DiplomacyMatrixUiState("KOR", "대한민국", "2000.07", emptyList(), emptyList(), emptyMap())
            ),
            "covert" to renderer.renderCovertOpsBoard(covert),
            "techtree" to renderer.renderTechTree(techTree),
            "saveslots" to renderer.renderSaveSlots(slots)
        )
    }

    @Test
    fun everyScreenLineIsExactly69ColumnsWithAndWithoutColor() {
        for (color in listOf(true, false)) {
            for ((screen, output) in renderAllScreens(AnsiBunkerRenderer(enableAnsiColor = color))) {
                assertAllLinesAre69Columns(screen, output)
            }
        }
    }

    @Test
    fun dashboardShowsTreasuryAndShortNavDock() {
        val sim = SimulationState(turn = 1, money = 85_000_000_000.0)
        val state = DashboardPresenter.present(sim)
        val output = ansi.replace(AnsiBunkerRenderer(enableAnsiColor = true).renderDashboard(state), "")

        assertTrue(output.contains("국고: ${state.header.treasuryDisplay}"), "treasury must be visible")
        assertTrue(output.contains("[DEFCON ${state.header.defcon}]"))
        assertTrue(output.contains("[1]브리핑 [2]위기 [3]콘솔 [N]다음턴"))
    }

    @Test
    fun boxLineKeepsFull67InnerColumns() {
        val content = "가".repeat(33) + "AB" // 66 + 2 = 68 columns, must be cut to 67
        val line = TerminalText.boxLine(content)
        assertEquals(69, TerminalText.visibleWidth(line))
        assertEquals("|" + "가".repeat(33) + "A|", line)

        val exact = "x".repeat(67)
        assertEquals("|$exact|", TerminalText.boxLine(exact))
    }

    @Test
    fun fullwidthFormsCountAsTwoColumns() {
        assertEquals(2, TerminalText.charWidth('Ａ')) // U+FF21
        assertEquals(2, TerminalText.charWidth('！')) // U+FF01
        assertEquals(2, TerminalText.charWidth('｠')) // U+FF60
        assertEquals(2, TerminalText.charWidth('￠')) // U+FFE0
        assertEquals(2, TerminalText.charWidth('￦')) // U+FFE6
        assertEquals(1, TerminalText.charWidth('A'))
        assertEquals(1, TerminalText.charWidth('｡')) // U+FF61 halfwidth
        assertEquals(6, TerminalText.visibleWidth("ＡＢ한"))
    }

    @Test
    fun defconPaletteMatchesSpec() {
        val palette = AnsiPalette(enabled = true)
        assertEquals(palette.RADAR_GREEN, palette.defcon(5))
        assertEquals(palette.CYAN, palette.defcon(4))
        assertEquals(palette.AMBER_WARN, palette.defcon(3))
        assertEquals("\u001B[38;2;255;140;0m", palette.defcon(2))
        assertEquals(palette.DEFCON_RED, palette.defcon(1))
        assertEquals("", AnsiPalette(enabled = false).defcon(2))
    }

    @Test
    fun extendedScorecardKeepsFullTitleAndDifficulty() {
        val card = ScorecardResult(610.7, HistoryGrade.B, "Pragmatic Guardian", mapOf("economy" to 156.7))
        val output = AnsiBunkerRenderer(enableAnsiColor = false).renderScorecard(card, 360, SessionPhase.ENDED, Difficulty.HARD)
        assertAllLinesAre69Columns("scorecard-extended", output)
        assertTrue(output.contains("연장 통치 240턴 | 난이도: ${Difficulty.HARD.labelKo}"))
        assertTrue(output.contains("B 등급 (Pragmatic Guardian)"))
    }

    @Test
    fun extendedScorecardAtTurn360ShowsFrozenGradeThenRecentDecadeAndRecords() {
        val official = ScorecardResult(610.7, HistoryGrade.B, "Pragmatic Guardian (실용적 행정가)", mapOf("economy" to 156.7))
        val window = ScorecardResult(
            945.2, HistoryGrade.S, "Immortal Architect (세기의 명군)",
            mapOf("economy" to 250.0, "military" to 200.0, "stability" to 250.0, "diplomacy" to 150.0, "tech" to 95.2)
        )
        val records = ReignRecords(peakGdp = 12_345.6e9, peakGdpTurn = 328, peaceStreak = 0, longestPeaceStreak = 287)
        val renderer = AnsiBunkerRenderer(enableAnsiColor = true)
        for (phase in listOf(SessionPhase.EXTENDED, SessionPhase.ENDED)) {
            val output = renderer.renderScorecard(official, 360, phase, Difficulty.NORMAL, ExtendedReign(window, records))
            assertAllLinesAre69Columns("scorecard-T360-$phase", output)
            val plain = ansi.replace(output, "")
            assertTrue(plain.indexOf("공식 통치 평가: B 등급") < plain.indexOf("[최근 10년 통치 평가] T241~T360 (2020.01~2029.12)"))
            assertTrue(plain.contains("평가 등급: S 등급 (Immortal Architect (세기의 명군))"))
            assertTrue(plain.contains("diplomacy 150.0 · tech 95.2"))
            assertTrue(plain.contains("통치 기간: 30년 (360턴) · 연장 20년"))
            assertTrue(plain.contains("최고 GDP: $12,345.6B (2027.04, T328)"))
            assertTrue(plain.contains("최장 평화: 287턴 · 현재 전쟁 중"))
        }
        val extended = ansi.replace(renderer.renderScorecard(official, 245, SessionPhase.EXTENDED, extended = ExtendedReign(window, records)), "")
        assertTrue(extended.contains("[1] 브리핑으로 복귀  [retire]"), "the in-reign scorecard leads back to the briefing")
        assertTrue(extended.contains("통치 기간: 20년 5개월 (245턴) · 연장 10년 5개월"))
    }

    @Test
    fun auditNoticesKeepOneMarkerAndIndentTheirContinuations() {
        val audit = "전월 감사 요약.\n- 정상 서한 도착: 미국 지도자 가상인물(답신). 서한함에서 열람하십시오. 긴 줄이 이어지면 다음 줄로 넘어갑니다.\n- 직전 위기 결단: 대화 조치 채택."
        val output = stripAnsi(AnsiBunkerRenderer(enableAnsiColor = false).renderBriefing(
            BriefingReportState(folderCode = "NSC", dateFormatted = "2000.02", turnNumber = 2, worldNews = "정세.", previousTurnAudit = audit)
        ))
        assertAllLinesAre69Columns("briefing-notices", output)
        assertTrue(!output.contains("- - "), output)
        assertTrue(output.contains("|  - 정상 서한 도착") && output.contains("|  - 직전 위기 결단") && output.contains("|    "), output)
    }

    @Test
    fun resultScreenShowsTheLatestChapterAndHistoryPagesThroughAll() {
        val chapters = listOf(
            EraChapterState(1, "제1장 · 포화의 시대", "2000.01~2009.12", listOf(EraParagraphState("첫 문단.", true), EraParagraphState(null, false))),
            EraChapterState(2, "제2장 · 인내의 시대", "2010.01~2019.12", listOf(EraParagraphState("둘째 장 문단.", false)))
        )
        val card = ScorecardResult(610.7, HistoryGrade.B, "Pragmatic Guardian", mapOf("economy" to 156.7))
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val score = renderer.renderScorecard(card, 240, SessionPhase.EXTENDED, chapters = chapters)
        assertTrue(score.contains("[역사책 제2장 · 인내의 시대] (2/2)") && score.contains("둘째 장 문단.") && !score.contains("첫 문단."), score)
        assertTrue(score.contains("역사책 목록: 제1장 2000.01~2009.12 · 제2장 2010.01~2019.12"), score)
        assertTrue(score.indexOf("역사책 목록") < score.indexOf("[1] 브리핑으로 복귀"))
        val first = renderer.renderEraChapter(chapters, 0)
        assertTrue(first.contains("(1/2) [AI 생성 문단 포함]") && first.contains("(집필 중…"), first)
    }

    @Test
    fun techTreeHeaderUsesStateNodeCount() {
        val output = AnsiBunkerRenderer(enableAnsiColor = false).renderTechTree(TechTreeUiState(totalNodeCount = 44))
        assertTrue(output.contains("(44 NODES)"))
        val other = AnsiBunkerRenderer(enableAnsiColor = false).renderTechTree(TechTreeUiState(totalNodeCount = 12))
        assertTrue(other.contains("(12 NODES)"))
    }
}
