package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.bar
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.fitWidth
import java.util.Locale

/** Renders the CovertOpsBoard screen using the shared [AnsiPalette]. */
internal class CovertOpsRenderer(private val palette: AnsiPalette) {

    fun render(state: CovertOpsUiState): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("        $BOLD[NATIONAL INTELLIGENCE SERVICE: COVERT OPS]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  [INTEL T%d] 첩보 역량 | 방첩(CI): %.1f | 동시 공작: %d/%d",
                    state.intelTier,
                    state.counterIntelLevel,
                    state.activeOps.size,
                    state.maxConcurrentOps
                )
            )
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $BOLD[진행 중인 대외 비밀 공작 (Active Covert Operations)]$RESET"))

        if (state.activeOps.isEmpty()) {
            sb.appendLine(boxLine("  (현재 전개 중인 비밀 대외 공작 없음 - intel <target> <tier>로 착수)"))
        } else {
            state.activeOps.forEachIndexed { idx, op ->
                val pBar = bar(op.progressPercent.toDouble(), 100.0, 10)
                val blowbackColor = when (op.blowbackSeverity.uppercase()) {
                    "CRIT", "CRITICAL" -> DEFCON_RED
                    "HI", "HIGH" -> AMBER_WARN
                    else -> RADAR_GREEN
                }
                sb.appendLine(boxLine("  " + fitWidth("#${idx + 1}. [${op.targetCountry}] ${op.opNameKo} (${op.opType}) [TIER ${op.tier}]", 63)))
                sb.appendLine(
                    boxLine(
                        String.format(
                            Locale.US,
                            "      - 진척: [%s%s%s] %3d%% (잔여 %d개월, 월 $%.0fM)",
                            RADAR_GREEN,
                            pBar,
                            RESET,
                            op.progressPercent,
                            op.remainingMonths,
                            op.monthlyCost / 1e6
                        )
                    )
                )
                sb.appendLine(
                    boxLine(
                        String.format(
                            Locale.US,
                            "      - 성공률: %.1f%% | 피탐 위험: %.1f%% | 역풍: %s%s%s",
                            op.successRate,
                            op.detectionRisk,
                            blowbackColor,
                            op.blowbackSeverity,
                            RESET
                        )
                    )
                )
                if (op.description.isNotBlank()) {
                    sb.appendLine(boxLine("      - 목적: " + fitWidth(op.description, 50)))
                }
            }
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $BOLD[주요 대상국 첩보망 구축 현황 (Intelligence Network N_i,j)]$RESET"))

        val effectiveNetworks = state.networks
        if (effectiveNetworks.isEmpty()) sb.appendLine(boxLine("  • (구축된 첩보망 없음)"))

        for (chunk in effectiveNetworks.chunked(2)) {
            val left = chunk[0]
            val leftBar = bar(left.networkStrength.toDouble(), left.maxStrength.toDouble().coerceAtLeast(1.0), 8)
            val leftStr = "${left.targetCountry}: [$leftBar] ${left.networkStrength}/${left.maxStrength} (${left.statusLabel})"
            if (chunk.size > 1) {
                val right = chunk[1]
                val rightBar = bar(right.networkStrength.toDouble(), right.maxStrength.toDouble().coerceAtLeast(1.0), 8)
                val rightStr = "${right.targetCountry}: [$rightBar] ${right.networkStrength}/${right.maxStrength} (${right.statusLabel})"
                sb.appendLine(boxLine("  • ${fitWidth(leftStr, 28)} | ${fitWidth(rightStr, 28)}"))
            } else {
                val sweepText = if (state.isSweepActive) "${RADAR_GREEN}활성화 (SWEEP ACTIVE)$RESET" else "${TEXT_SEC}대기 (STANDBY)$RESET"
                sb.appendLine(boxLine("  • ${fitWidth(leftStr, 28)} | 방첩 소탕: $sweepText"))
            }
        }

        if (effectiveNetworks.size % 2 == 0) {
            val sweepText = if (state.isSweepActive) "${RADAR_GREEN}활성화 (SWEEP ACTIVE)$RESET" else "${TEXT_SEC}대기 (STANDBY)$RESET"
            sb.appendLine(boxLine("  • 방첩 소탕 작전 상태: $sweepText"))
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $CYAN[intel <tgt> <tier>] 공작 착수$RESET | [D] 대시보드 | [N] 차기 턴 진행")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
