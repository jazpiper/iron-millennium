package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.bar
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import java.util.Locale

/** Renders the Dashboard screen using the shared [AnsiPalette]. */
internal class DashboardRenderer(private val palette: AnsiPalette) {

    fun render(state: DashboardUiState): String = with(palette) {
        val h = state.header
        val m = state.macro
        val mil = state.military
        val dip = state.diplomacy
        val defconColor = defcon(h.defcon)

        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine(" $BOLD$RADAR_GREEN[${h.nationId}] ${h.nationName}$RESET $TEXT_PRIMARY| ${h.dateFormatted} (${TurnClock.turnLabel(h.turn)})$RESET")
        )
        sb.appendLine(
            boxLine(" $defconColor$BOLD[DEFCON ${h.defcon}]$RESET $TEXT_PRIMARY| PP: ${h.politicalPower.toInt()} PP | 국고: ${h.treasuryDisplay} | 난이도: ${h.difficulty.labelKo}$RESET")
        )
        sb.appendLine(boxLine(" $TEXT_PRIMARY${governmentLine(h)}$RESET"))
        sb.appendLine("+$BORDER_LINE+")

        // Stability & Public Opinion Gauges
        val stabBar = bar(h.stability, 100.0, 10)
        val opBar = bar(h.publicOpinion, 100.0, 10)
        sb.appendLine(
            boxLine(" [안정도] $RADAR_GREEN[$stabBar]$RESET ${String.format(Locale.US, "%5.1f%%", h.stability)}   |   [지지율] $AMBER_WARN[$opBar]$RESET ${String.format(Locale.US, "%5.1f%%", h.publicOpinion)}")
        )
        sb.appendLine("+$BORDER_LINE+")

        // Strategic Resources Bar
        val oilG = state.resources.firstOrNull { it.id == "oil" }
        val steelG = state.resources.firstOrNull { it.id == "steel" }
        val rareG = state.resources.firstOrNull { it.id == "rare_earth" }
        val elecG = state.resources.firstOrNull { it.id == "electronics" }

        sb.appendLine(boxLine("  $BOLD[전략 자원 수급 및 비축 현황]$RESET"))
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  석유: %s%,.0f%s (%s)  | 철강: %s%,.0f%s (%s)",
                    if (oilG?.isDeficit == true) DEFCON_RED else RADAR_GREEN,
                    oilG?.stockpile ?: 0.0,
                    RESET,
                    oilG?.statusLabel ?: "STABLE",
                    if (steelG?.isDeficit == true) DEFCON_RED else RADAR_GREEN,
                    steelG?.stockpile ?: 0.0,
                    RESET,
                    steelG?.statusLabel ?: "STABLE"
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  희토류: %,.0f (%s)     | 반도체: %,.0f (%s)",
                    rareG?.stockpile ?: 0.0,
                    rareG?.statusLabel ?: "STABLE",
                    elecG?.stockpile ?: 0.0,
                    elecG?.statusLabel ?: "STABLE"
                )
            )
        )
        sb.appendLine("+$BORDER_LINE+")

        // Macro Indicators
        sb.appendLine(boxLine("  $BOLD[거시경제 및 재정 수렴 지표]$RESET"))
        sb.appendLine(
            boxLine(
                "  GDP: ${m.gdpDisplay} (${m.monthlyGrowthFormatted}/mo, ${m.annualizedGrowthFormatted}/yr) | 물가: ${m.inflationFormatted} | 실업률: ${m.unemploymentFormatted}"
            )
        )
        sb.appendLine(
            boxLine(
                "  국가채무: ${m.nationalDebtDisplay} (채무비율: ${m.debtToGdpRatioFormatted}) | 징세 및 재정: 안정 균형"
            )
        )
        sb.appendLine("+$BORDER_LINE+")

        // Military & Tactical Map Area
        sb.appendLine(boxLine("                $BOLD ${h.theaterLabel} 작전 상황 지도$RESET"))
        sb.appendLine(boxLine("          (NATO 전술기호 군사 편제 배치 & 보급 작전선)"))
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  전투력: %s | 보급: %s | 상비군: %s | 상태: %s",
                    mil.combatPowerFormatted,
                    mil.supplyLevelFormatted,
                    mil.totalManpowerFormatted,
                    if (mil.isAtWar) "$DEFCON_RED[전시동원]$RESET" else "$RADAR_GREEN[평시준비]$RESET"
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  동맹국: %d개국 | 신뢰도: %s | 대항위협: %s | 억제비: %s",
                    dip.alliesCount,
                    dip.bilateralRelationsFormatted,
                    dip.rivalThreatFormatted,
                    dip.deterrenceRatioFormatted
                )
            )
        )
        sb.appendLine("+$BORDER_LINE+")

        // 5 Ministries Summaries
        sb.appendLine(boxLine("  $BOLD[내각 5대 부처 핵심 보고 요약]$RESET"))
        for (min in state.ministries) {
            val alertC = when (min.alertLevel) {
                "CRITICAL" -> DEFCON_RED
                "WARNING" -> AMBER_WARN
                else -> RADAR_GREEN
            }
            sb.appendLine(
                boxLine(
                    String.format(
                        Locale.US,
                        "  • %-18s: %s%-12s%s | %s",
                        min.ministryName,
                        alertC,
                        min.keyMetric,
                        RESET,
                        min.statusText
                    )
                )
            )
        }
        sb.appendLine("+$BORDER_LINE+")

        // Bottom Navigation Dock
        sb.appendLine(
            boxLine(" $CYAN[1]브리핑$RESET $AMBER_WARN[2]위기$RESET $RADAR_GREEN[3]콘솔$RESET $BOLD[N]다음턴$RESET")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }

    companion object {
        /** Header's government line (POLITICS_PLAN P5), e.g. "체제: 민주주의 | 지도자: 빈서강 (Bin Seo-gang) · 성향 중도". */
        fun governmentLine(h: DashboardHeaderState): String =
            "체제: ${h.governmentLabel} | 지도자: ${h.leaderName}" + (h.leaderLeaning?.let { " · 성향 $it" } ?: "")
    }
}
