package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.fitWidth
import java.util.Locale

/** Renders the DiplomacyMatrix screen using the shared [AnsiPalette]. */
internal class DiplomacyMatrixRenderer(private val palette: AnsiPalette) {

    fun render(state: DiplomacyMatrixUiState): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("        $BOLD[10-NATION GLOBAL DIPLOMACY & TREATY MATRIX]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  [${state.playerNationId}] ${state.playerNationName} 상황실 | ${state.dateFormatted} | 외교관계 및 조약 현황")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  국가  관계도    상태       주요 조약/협정     BHI위험  위협"))
        sb.appendLine("|$BORDER_LINE|")

        if (state.relations.isEmpty()) sb.appendLine(boxLine("  (외교 관계 데이터 없음)"))

        for (rel in state.relations) {
            val scoreColor = when {
                rel.relationScore >= 75.0 -> RADAR_GREEN
                rel.relationScore >= 30.0 -> CYAN
                rel.relationScore >= -29.0 -> TEXT_PRIMARY
                rel.relationScore >= -69.0 -> AMBER_WARN
                else -> DEFCON_RED
            }
            val threatColor = when (rel.threatLevel.uppercase()) {
                "CRIT", "CRITICAL" -> DEFCON_RED
                "HI", "HIGH" -> AMBER_WARN
                "MED", "MEDIUM" -> TEXT_PRIMARY
                else -> RADAR_GREEN
            }
            val bhiColor = when {
                rel.betrayalRisk >= 70.0 -> DEFCON_RED
                rel.betrayalRisk >= 35.0 -> AMBER_WARN
                else -> RADAR_GREEN
            }

            val scoreStr = String.format(Locale.US, "%+5.1f", rel.relationScore.coerceIn(-100.0, 100.0))
            val treatiesStr = if (rel.treaties.isEmpty()) "없음" else rel.treaties.joinToString(", ")

            val nationPart = fitWidth(rel.nationId, 4)
            val scorePart = fitWidth(scoreStr, 7)
            val statusPart = fitWidth("[${rel.statusLabel}]", 10)
            val treatyPart = fitWidth(treatiesStr, 22)
            val bhiPart = fitWidth(String.format(Locale.US, "%4.1f%%", rel.betrayalRisk), 8)
            val threatPart = fitWidth(rel.threatLevel, 4)

            sb.appendLine(
                boxLine("  $BOLD$nationPart$RESET  $scoreColor$scorePart$RESET  $statusPart  $treatyPart  $bhiColor$bhiPart$RESET  $threatColor$threatPart$RESET")
            )
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $BOLD[UN 안보리 및 국제기구 제재 결의안 현황]$RESET"))
        if (state.unResolutions.isEmpty()) {
            sb.appendLine(boxLine("  • (현재 대기 중인 긴급 안보리 제재 결의안 없음)"))
        } else {
            for (res in state.unResolutions) {
                sb.appendLine(
                    boxLine(
                        String.format(
                            Locale.US,
                            "  • %s: %s (%s, 이행률 %.0f%%)",
                            res.resId,
                            fitWidth(res.title, 18),
                            res.status,
                            res.globalCoverage
                        )
                    )
                )
            }
        }

        val vetoStr = if (state.p5VetoCount.isEmpty()) {
            "USA(0), RUS(0), CHN(0), GBR(0), FRA(0)"
        } else {
            state.p5VetoCount.entries.joinToString(", ") { "${it.key}(${it.value})" }
        }
        sb.appendLine(boxLine("  • P5 거부권: $vetoStr"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $CYAN[D] 대시보드 복귀$RESET | $AMBER_WARN[C] 외교 전문 발송$RESET | $RADAR_GREEN[N] 차기 턴 진행$RESET")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
