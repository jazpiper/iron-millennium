package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.bar
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.slider
import com.ironmillennium.core.ui.terminal.TerminalText.wrapText
import com.ironmillennium.core.ui.wireframe.DashboardPresenter
import java.util.Locale

/** Renders the CommandConsole screen using the shared [AnsiPalette]. */
internal class CommandConsoleRenderer(private val palette: AnsiPalette) {

    fun render(state: CommandConsoleState): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $BOLD[국무회의 콘솔]$RESET 가용 정치력: $AMBER_WARN${state.politicalPower.toInt()} PP$RESET | 내각 지지도: $RADAR_GREEN${state.cabinetSupportRate.toInt()}%$RESET")
        )
        sb.appendLine("+$BORDER_LINE+")

        // 5 Ministry Tabs with Numbers
        val tabs = listOf(
            "DEFENSE" to "1. 국방부",
            "FINANCE" to "2. 재정경제부",
            "FOREIGN" to "3. 외교통상부",
            "INTEL" to "4. 국정원",
            "SCIENCE_TECH" to "5. 과기부"
        )
        val tabLine = tabs.joinToString(" | ") { (k, name) ->
            if (state.selectedMinistry == k) "$RADAR_GREEN$BOLD[$name]$RESET" else "$TEXT_SEC$name$RESET"
        }
        sb.appendLine(boxLine("  $tabLine"))
        sb.appendLine("+$BORDER_LINE+")

        // Minister Profile
        val prof = state.ministers[state.selectedMinistry]
        if (prof != null) {
            sb.appendLine(boxLine("  [장관 프로필] ${prof.ministryTitle} 장관 ${BOLD}${prof.ministerName}${RESET} (충성도: ${prof.loyalty}%)"))
            sb.appendLine(boxLine("  성향: $AMBER_WARN${prof.stance}$RESET | ${prof.quote}"))
            sb.appendLine("+$BORDER_LINE+")
        }

        // Policy Sliders with reactive dots
        val p = state.policy
        sb.appendLine(boxLine("  [핵심 정책 지출 비중 슬라이더]"))
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  1. 국방비 지출 비중:    [%s] %4.1f%% of Tax Rev",
                    slider(p.defenseShare, 0.5, 12),
                    p.defenseShare * 100
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  2. 인프라 건설 예산:    [%s] %4.1f%% of Tax Rev",
                    slider(p.infraShare, 0.5, 12),
                    p.infraShare * 100
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  3. 첨단 R&D 기술 예산:  [%s] %4.1f%% of Tax Rev",
                    slider(p.rdShare, 0.5, 12),
                    p.rdShare * 100
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  4. 복지 사회보장 예산:  [%s] %4.1f%% of Tax Rev",
                    slider(p.socialShare, 0.5, 12),
                    p.socialShare * 100
                )
            )
        )
        sb.appendLine("+$BORDER_LINE+")

        // Active Projects
        if (state.activeProjects.isNotEmpty()) {
            sb.appendLine(boxLine("  [진행 중인 국책 R&D 프로젝트]"))
            for (proj in state.activeProjects) {
                val pBar = bar(proj.progressPercent.toDouble(), 100.0, 10)
                sb.appendLine(
                    boxLine(
                        String.format(
                            Locale.US,
                            "  • %-16s: [%s] %3d%% (잔여 %2d개월, 월 %s)",
                            proj.projectName,
                            pBar,
                            proj.progressPercent,
                            proj.remainingMonths,
                            DashboardPresenter.formatCurrency(proj.monthlyCost)
                        )
                    )
                )
            }
            sb.appendLine("+$BORDER_LINE+")
        }

        // Last Directive Feedback
        if (state.lastFeedback != null) {
            val fb = state.lastFeedback
            val fbColor = if (fb.isSuccess) RADAR_GREEN else DEFCON_RED
            sb.appendLine(boxLine("  $BOLD[직전 하달 명령 실무 집행 보고]$RESET"))
            sb.appendLine(boxLine("  명령: \"${fb.rawCommand}\""))
            sb.appendLine(boxLine("  판정: $fbColor$BOLD${fb.dispositionBadge}$RESET [${fb.disposition}]"))
            sb.appendLine(boxLine("  보고: ${fb.ministerTitle}"))
            wrapText(fb.officialReport, 60).forEach { line ->
                sb.appendLine(boxLine("    $line"))
            }
            if (fb.convertedProject != null) {
                val cp = fb.convertedProject
                sb.appendLine(
                    boxLine(
                        "    >> $CYAN[국책 R&D 등록]$RESET ${cp.projectName} (${cp.durationMonths}개월 소요, 월 ${DashboardPresenter.formatCurrency(cp.monthlyCost)})"
                    )
                )
            }
            if (fb.appliedModifiers.isNotEmpty()) {
                val chipsStr = fb.appliedModifiers.joinToString("  ") { chip ->
                    val cColor = if (chip.isPositive) RADAR_GREEN else DEFCON_RED
                    "[$cColor${chip.label} ${chip.deltaFormatted}${chip.unit}$RESET]"
                }
                sb.appendLine(boxLine("    >> $chipsStr"))
            }
            sb.appendLine("+$BORDER_LINE+")
        }

        sb.appendLine(
            boxLine("  $CYAN[1-5] 부처전환$RESET | $AMBER_WARN[C] 자유명령$RESET | $RADAR_GREEN[P] 정책조정$RESET | [D] 대시보드")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
