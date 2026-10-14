package com.ironmillennium.app

import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.ui.model.WarRoomScreenView

/** One parsed situation-room input line. Argument payloads stay raw; their handlers validate them. */
sealed class CliCommand {
    data object Quit : CliCommand()
    data object Help : CliCommand()
    data class Navigate(val view: WarRoomScreenView) : CliCommand()
    data object Sign : CliCommand()
    data class SelectMinistry(val key: String) : CliCommand()
    data class Policy(val args: String) : CliCommand()

    /** [key] is A..D, 1..4 or a choice id; only produced while a crisis is pending and unresolved. */
    data class ChooseCrisis(val key: String) : CliCommand()
    data object NoPendingCrisis : CliCommand()
    data class Directive(val text: String) : CliCommand()
    data class Project(val args: String) : CliCommand()
    data class Intel(val args: String) : CliCommand()
    data class Research(val techId: String) : CliCommand()
    data class Crash(val arg: String) : CliCommand()
    data class Save(val args: String) : CliCommand()
    data class Load(val args: String) : CliCommand()
    data object Next : CliCommand()

    /** [arg] is empty (list the narration model options) or the option number to choose. */
    data class Settings(val arg: String) : CliCommand()

    /** Scorecard choices after T120: keep ruling into the extended reign, or end the session. */
    data object Continue : CliCommand()
    data object Retire : CliCommand()
    data class Auto(val turns: Int) : CliCommand()
    data class Report(val reason: AiReportReason, val note: String?) : CliCommand()

    /** Reports the AI paragraphs of an era chapter; [chapter] is null (the latest) or numbered as `history` shows it. */
    data class ReportHistory(val chapter: Int?, val reason: AiReportReason, val note: String?) : CliCommand()
    data object ReportCount : CliCommand()

    /** The fictional cast and the latest chronicle lines (NARRATIVE_PLAN N2). */
    data object Cast : CliCommand()

    /** The month's press and the summit-letter box (NARRATIVE_PLAN N4). */
    data object Press : CliCommand()
    data object Letters : CliCommand()

    /** A free-text message to a major nation's leader (NARRATIVE_PLAN N5); [target] is an ISO code or Korean name. */
    data class Diplomacy(val target: String, val text: String) : CliCommand()

    /** An era chapter ("역사책", NARRATIVE_PLAN N6); [arg] is empty (the latest) or the chapter number. */
    data class History(val arg: String) : CliCommand()
    data class ReportExport(val path: String) : CliCommand()

    /** Recognised command with missing/invalid arguments; [message] is the usage line to print. */
    data class Usage(val message: String) : CliCommand()
    data class Unknown(val raw: String) : CliCommand()
}

object CliCommandParser {

    const val DEFAULT_AUTO_TURNS = 3

    private val REPORT_REASONS: Map<String, AiReportReason> = mapOf(
        "offensive" to AiReportReason.OFFENSIVE, "불쾌" to AiReportReason.OFFENSIVE,
        "hateful" to AiReportReason.HATEFUL, "혐오" to AiReportReason.HATEFUL,
        "sexual" to AiReportReason.SEXUAL, "선정" to AiReportReason.SEXUAL,
        "violent" to AiReportReason.VIOLENT, "폭력" to AiReportReason.VIOLENT,
        "misinformation" to AiReportReason.MISINFORMATION, "허위" to AiReportReason.MISINFORMATION,
        "real_person" to AiReportReason.REAL_PERSON, "실존인물" to AiReportReason.REAL_PERSON,
        "other" to AiReportReason.OTHER, "기타" to AiReportReason.OTHER
    )

    const val REPORT_USAGE =
        "[-] Usage: report|신고 [history|역사 [N]] <offensive|hateful|sexual|violent|misinformation|real_person|other> [메모] " +
            "(한글: 불쾌|혐오|선정|폭력|허위|실존인물|기타)"

    const val DIPLO_USAGE = "[-] Usage: diplo <USA|CHN|RUS|JPN|DEU|GBR|FRA|IND|BRA|KOR> <서한 내용> (외교)"

    fun reportReason(token: String): AiReportReason? = REPORT_REASONS[token.trim().lowercase()]

    /**
     * Parses [input] in the context of [view]. Crisis shortcuts (`1`–`4` in the crisis modal, `opt <A-D>`)
     * select a choice only when [crisisPending]; otherwise `1`–`4` fall through to the normal commands.
     * Returns null for blank input.
     */
    fun parse(input: String, view: WarRoomScreenView, crisisPending: Boolean): CliCommand? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split("\\s+".toRegex(), limit = 2)
        val cmd = parts[0].lowercase()
        val arg = parts.getOrNull(1)?.trim().orEmpty()

        if (view == WarRoomScreenView.COMMAND_CONSOLE && cmd in setOf("1", "2", "3", "4", "5")) return CliCommand.SelectMinistry(cmd)
        if (view == WarRoomScreenView.CRISIS_MODAL && crisisPending && cmd in setOf("1", "2", "3", "4")) return CliCommand.ChooseCrisis(cmd)

        return when (cmd) {
            "q", "quit", "exit" -> CliCommand.Quit
            "help" -> CliCommand.Help
            "1", "briefing" -> CliCommand.Navigate(WarRoomScreenView.BRIEFING)
            "2", "crisis" -> CliCommand.Navigate(WarRoomScreenView.CRISIS_MODAL)
            "3", "console" -> CliCommand.Navigate(WarRoomScreenView.COMMAND_CONSOLE)
            "d", "dashboard" -> CliCommand.Navigate(WarRoomScreenView.DASHBOARD)
            "dip", "diplomacy" -> CliCommand.Navigate(WarRoomScreenView.DIPLOMACY)
            "tech" -> CliCommand.Navigate(WarRoomScreenView.TECH_TREE)
            "saves" -> CliCommand.Navigate(WarRoomScreenView.SAVE_SLOTS)
            "score", "scorecard" -> CliCommand.Navigate(WarRoomScreenView.SCORECARD)
            "s", "sign" -> CliCommand.Sign
            "min", "ministry" -> if (arg.isNotEmpty()) CliCommand.SelectMinistry(arg)
                else CliCommand.Usage("[-] Usage: min <1..5|DEFENSE|FINANCE|FOREIGN|INTEL|SCIENCE_TECH>")
            "p", "policy" -> if (arg.isNotEmpty()) CliCommand.Policy(arg)
                else CliCommand.Usage("[-] Usage: p <def|inf|rd|soc> <0.0..1.0 or %> (e.g. 'p def 0.30' or 'p 0.25 0.20 0.15 0.20')")
            "opt" -> when {
                arg.isEmpty() -> CliCommand.Usage("[-] Usage: opt <A|B|C|D>")
                !crisisPending -> CliCommand.NoPendingCrisis
                else -> CliCommand.ChooseCrisis(arg)
            }
            "c", "cmd" -> if (arg.isNotEmpty()) CliCommand.Directive(arg) else CliCommand.Usage("[-] Usage: c <directive text>")
            "proj", "project" -> CliCommand.Project(arg.ifEmpty { "list" })
            "intel" -> if (arg.isEmpty()) CliCommand.Navigate(WarRoomScreenView.COVERT_OPS) else CliCommand.Intel(arg)
            "research" -> if (arg.isNotEmpty()) CliCommand.Research(arg) else CliCommand.Usage("[-] Usage: research <nodeId>")
            "crash" -> if (arg.isNotEmpty()) CliCommand.Crash(arg) else CliCommand.Usage("[-] Usage: crash <on|off>")
            "save" -> if (arg.isNotEmpty()) CliCommand.Save(arg) else CliCommand.Usage("[-] Usage: save <slot: 1..10> <name>")
            "load" -> if (arg.isNotEmpty()) CliCommand.Load(arg) else CliCommand.Usage("[-] Usage: load <slot: 0..13>")
            "settings", "모델", "설정" -> CliCommand.Settings(arg)
            "n", "next" -> CliCommand.Next
            "continue" -> CliCommand.Continue
            "retire" -> CliCommand.Retire
            "auto" -> {
                val n = if (arg.isEmpty()) DEFAULT_AUTO_TURNS else arg.toIntOrNull()
                if (n == null || n < 1) CliCommand.Usage("[-] Usage: auto <N> (N >= 1)") else CliCommand.Auto(n)
            }
            "cast", "인물" -> CliCommand.Cast
            "press", "신문" -> CliCommand.Press
            "letters", "서한" -> CliCommand.Letters
            "diplo", "외교" -> arg.split("\\s+".toRegex(), limit = 2).let { t ->
                if (t.size < 2 || t[1].isBlank()) CliCommand.Usage(DIPLO_USAGE) else CliCommand.Diplomacy(t[0], t[1].trim())
            }
            "history", "역사" -> CliCommand.History(arg)
            "report", "신고" -> parseReport(arg)
            "reports" -> parseReports(arg)
            else -> CliCommand.Unknown(cmd)
        }
    }

    /** `report <reason> [note]`, or `report history [N] <reason> [note]` for an era chapter (reasons are never numbers). */
    private fun parseReport(arg: String): CliCommand {
        val tokens = arg.split("\\s+".toRegex(), limit = 2)
        if (tokens[0].lowercase() !in setOf("history", "역사")) {
            val (reason, note) = reasonAndNote(arg) ?: return CliCommand.Usage(REPORT_USAGE)
            return CliCommand.Report(reason, note)
        }
        val rest = tokens.getOrNull(1)?.trim().orEmpty()
        val head = rest.split("\\s+".toRegex(), limit = 2)
        val chapter = head[0].toIntOrNull()
        val (reason, note) = reasonAndNote(if (chapter == null) rest else head.getOrNull(1)?.trim().orEmpty())
            ?.takeIf { chapter == null || chapter >= 1 } ?: return CliCommand.Usage(REPORT_USAGE)
        return CliCommand.ReportHistory(chapter, reason, note)
    }

    private fun reasonAndNote(arg: String): Pair<AiReportReason, String?>? {
        val tokens = arg.split("\\s+".toRegex(), limit = 2)
        val reason = tokens.firstOrNull()?.takeIf { it.isNotEmpty() }?.let(::reportReason) ?: return null
        return reason to tokens.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun parseReports(arg: String): CliCommand {
        if (arg.isEmpty()) return CliCommand.ReportCount
        val tokens = arg.split("\\s+".toRegex(), limit = 2)
        if (tokens[0].lowercase() != "export") return CliCommand.Usage("[-] Usage: reports [export <path>]")
        val path = tokens.getOrNull(1)?.trim().orEmpty()
        return if (path.isEmpty()) CliCommand.Usage("[-] Usage: reports export <path>") else CliCommand.ReportExport(path)
    }
}
