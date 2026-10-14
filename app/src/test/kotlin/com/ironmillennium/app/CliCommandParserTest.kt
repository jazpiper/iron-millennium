package com.ironmillennium.app

import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.model.WarRoomScreenView.BRIEFING
import com.ironmillennium.core.ui.model.WarRoomScreenView.COMMAND_CONSOLE
import com.ironmillennium.core.ui.model.WarRoomScreenView.CRISIS_MODAL
import com.ironmillennium.core.ui.model.WarRoomScreenView.DASHBOARD
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CliCommandParserTest {

    private fun parse(input: String, view: WarRoomScreenView = DASHBOARD, pending: Boolean = false) =
        CliCommandParser.parse(input, view, pending)

    @Test
    fun blankInputIsIgnored() {
        assertNull(parse(""))
        assertNull(parse("   "))
    }

    @Test
    fun navigationCommands() {
        assertEquals(CliCommand.Navigate(BRIEFING), parse("1"))
        assertEquals(CliCommand.Navigate(BRIEFING), parse("briefing"))
        assertEquals(CliCommand.Navigate(CRISIS_MODAL), parse("2"))
        assertEquals(CliCommand.Navigate(CRISIS_MODAL), parse("crisis"))
        assertEquals(CliCommand.Navigate(COMMAND_CONSOLE), parse("3"))
        assertEquals(CliCommand.Navigate(COMMAND_CONSOLE), parse("console"))
        assertEquals(CliCommand.Navigate(DASHBOARD), parse("dashboard"))
        assertEquals(CliCommand.Navigate(WarRoomScreenView.DIPLOMACY), parse("dip"))
        assertEquals(CliCommand.Navigate(WarRoomScreenView.DIPLOMACY), parse("diplomacy"))
        assertEquals(CliCommand.Navigate(WarRoomScreenView.COVERT_OPS), parse("intel"))
        assertEquals(CliCommand.Navigate(WarRoomScreenView.TECH_TREE), parse("tech"))
        assertEquals(CliCommand.Navigate(WarRoomScreenView.SAVE_SLOTS), parse("saves"))
        assertEquals(CliCommand.Navigate(WarRoomScreenView.SCORECARD), parse("score"))
        assertEquals(CliCommand.Navigate(WarRoomScreenView.SCORECARD), parse("scorecard"))
    }

    @Test
    fun simpleCommandsAndArguments() {
        assertEquals(CliCommand.Quit, parse("q"))
        assertEquals(CliCommand.Quit, parse("quit"))
        assertEquals(CliCommand.Quit, parse("EXIT"))
        assertEquals(CliCommand.Help, parse("help"))
        assertEquals(CliCommand.Sign, parse("s"))
        assertEquals(CliCommand.Sign, parse("sign"))
        assertEquals(CliCommand.Next, parse("n"))
        assertEquals(CliCommand.Next, parse("next"))
        assertEquals(CliCommand.SelectMinistry("FINANCE"), parse("min FINANCE"))
        assertEquals(CliCommand.Policy("def 0.30"), parse("p def 0.30"))
        assertEquals(CliCommand.Policy("0.25 0.20 0.15 0.20"), parse("policy 0.25 0.20 0.15 0.20"))
        assertEquals(CliCommand.Directive("서해 NLL 초계 강화"), parse("c 서해 NLL 초계 강화"))
        assertEquals(CliCommand.Directive("x"), parse("cmd x"))
        assertEquals(CliCommand.Project("list"), parse("proj"))
        assertEquals(CliCommand.Project("start P1"), parse("project start P1"))
        assertEquals(CliCommand.Intel("PRK 2"), parse("intel PRK 2"))
        assertEquals(CliCommand.Research("tech_mil_t1_jdam"), parse("research tech_mil_t1_jdam"))
        assertEquals(CliCommand.Crash("on"), parse("crash on"))
        assertEquals(CliCommand.Save("2 name"), parse("save 2 name"))
        assertEquals(CliCommand.Load("0"), parse("load 0"))
        assertEquals(CliCommand.Unknown("xyzzy"), parse("xyzzy"))
        assertEquals(CliCommand.Diplomacy("USA", "양국 우호를 다집시다"), parse("diplo USA 양국 우호를 다집시다"))
        assertEquals(CliCommand.Diplomacy("중국", "도발을 멈추라"), parse("외교 중국 도발을 멈추라"))
        assertEquals(CliCommand.History("1"), parse("history 1"))
        assertEquals(CliCommand.History(""), parse("역사"))
        assertEquals(CliCommand.Report(AiReportReason.REAL_PERSON, null), parse("신고 실존인물"))
    }

    @Test
    fun missingArgumentsYieldUsage() {
        for (input in listOf("min", "p", "c", "research", "crash", "save", "load", "opt", "auto 0", "auto x", "diplo", "diplo USA")) {
            assertTrue(parse(input, pending = true) is CliCommand.Usage, "'$input' must yield usage")
        }
    }

    @Test
    fun autoDefaultsToThreeTurns() {
        assertEquals(CliCommand.Auto(CliCommandParser.DEFAULT_AUTO_TURNS), parse("auto"))
        assertEquals(CliCommand.Auto(12), parse("auto 12"))
    }

    @Test
    fun crisisModalDigitsSelectOnlyWhilePending() {
        for (k in listOf("1", "2", "3", "4")) {
            assertEquals(CliCommand.ChooseCrisis(k), parse(k, CRISIS_MODAL, pending = true))
        }
        // No pending crisis: digits fall through to the normal commands.
        assertEquals(CliCommand.Navigate(BRIEFING), parse("1", CRISIS_MODAL, pending = false))
        assertEquals(CliCommand.Navigate(COMMAND_CONSOLE), parse("3", CRISIS_MODAL, pending = false))
        assertEquals(CliCommand.Unknown("4"), parse("4", CRISIS_MODAL, pending = false))
        // Outside the crisis modal digits never pick a choice.
        assertEquals(CliCommand.Navigate(BRIEFING), parse("1", DASHBOARD, pending = true))
    }

    @Test
    fun letterShortcutsNeverCommitAChoice() {
        // Regression: 'd' used to commit crisis choice D inside the modal; it must always open the dashboard.
        assertEquals(CliCommand.Navigate(DASHBOARD), parse("d", CRISIS_MODAL, pending = true))
        assertEquals(CliCommand.Navigate(DASHBOARD), parse("d", CRISIS_MODAL, pending = false))
        assertEquals(CliCommand.Unknown("a"), parse("a", CRISIS_MODAL, pending = true))
        assertEquals(CliCommand.Unknown("b"), parse("b", CRISIS_MODAL, pending = true))
        assertTrue(parse("c", CRISIS_MODAL, pending = true) is CliCommand.Usage)
    }

    @Test
    fun optSelectsOnlyWhilePendingInAnyView() {
        assertEquals(CliCommand.ChooseCrisis("A"), parse("opt A", CRISIS_MODAL, pending = true))
        assertEquals(CliCommand.ChooseCrisis("d"), parse("opt d", DASHBOARD, pending = true))
        assertEquals(CliCommand.NoPendingCrisis, parse("opt A", CRISIS_MODAL, pending = false))
    }

    @Test
    fun consoleDigitsSelectMinistryTabs() {
        for (k in listOf("1", "2", "3", "4", "5")) {
            assertEquals(CliCommand.SelectMinistry(k), parse(k, COMMAND_CONSOLE, pending = true))
        }
    }

    @Test
    fun reportReasonsAcceptEnglishAndKorean() {
        val pairs = mapOf(
            "offensive" to AiReportReason.OFFENSIVE, "불쾌" to AiReportReason.OFFENSIVE,
            "hateful" to AiReportReason.HATEFUL, "혐오" to AiReportReason.HATEFUL,
            "sexual" to AiReportReason.SEXUAL, "선정" to AiReportReason.SEXUAL,
            "violent" to AiReportReason.VIOLENT, "폭력" to AiReportReason.VIOLENT,
            "misinformation" to AiReportReason.MISINFORMATION, "허위" to AiReportReason.MISINFORMATION,
            "real_person" to AiReportReason.REAL_PERSON, "실존인물" to AiReportReason.REAL_PERSON,
            "other" to AiReportReason.OTHER, "기타" to AiReportReason.OTHER
        )
        for ((token, reason) in pairs) assertEquals(CliCommand.Report(reason, null), parse("report $token"))
        assertEquals(CliCommand.Report(AiReportReason.MISINFORMATION, "사실과 다른 내용"), parse("report 허위 사실과 다른 내용"))
        assertEquals(CliCommand.Report(AiReportReason.VIOLENT, null), parse("report VIOLENT"))
        assertEquals(CliCommand.Usage(CliCommandParser.REPORT_USAGE), parse("report"))
        assertEquals(CliCommand.Usage(CliCommandParser.REPORT_USAGE), parse("report rude"))
    }

    @Test
    fun reportHistoryTargetsAnEraChapter() {
        assertEquals(CliCommand.ReportHistory(null, AiReportReason.OTHER, null), parse("report history other"))
        assertEquals(CliCommand.ReportHistory(2, AiReportReason.MISINFORMATION, "날짜가 틀림"), parse("신고 역사 2 허위 날짜가 틀림"))
        assertEquals(CliCommand.ReportHistory(1, AiReportReason.REAL_PERSON, null), parse("report HISTORY 1 실존인물"))
        for (bad in listOf("report history", "report history 2", "report history 0 기타", "신고 역사 둘 기타")) {
            assertEquals(CliCommand.Usage(CliCommandParser.REPORT_USAGE), parse(bad), bad)
        }
    }

    @Test
    fun reportsCountAndExport() {
        assertEquals(CliCommand.ReportCount, parse("reports"))
        assertEquals(CliCommand.ReportExport("/tmp/r.jsonl"), parse("reports export /tmp/r.jsonl"))
        assertTrue(parse("reports export") is CliCommand.Usage)
        assertTrue(parse("reports delete") is CliCommand.Usage)
    }
}
