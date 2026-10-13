package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.terminal.TerminalText.BORDER_LINE
import com.ironmillennium.core.ui.terminal.TerminalText.bar
import com.ironmillennium.core.ui.terminal.TerminalText.boxLine
import com.ironmillennium.core.ui.terminal.TerminalText.fitWidth
import java.util.Locale

/** Renders the TechTree screen using the shared [AnsiPalette]. */
internal class TechTreeRenderer(private val palette: AnsiPalette) {

    fun render(state: TechTreeUiState): String = with(palette) {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("        $BOLD[ADVANCED STRATEGIC TECHNOLOGY TREE (${state.totalNodeCount} NODES)]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        val crashBadge = if (state.isCrashProgramActive) "$DEFCON_RED$BOLD[ON: 가속]$RESET" else "$RADAR_GREEN[OFF]$RESET"
        sb.appendLine(
            boxLine("  [테크 TIER ${state.currentTier}] 슬롯: ${state.activeSlotsCount}/${state.maxSlotsAvailable} 가용 | 크래시: $crashBadge")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $BOLD[진행 중인 연구 프로젝트 (Active Research Slots)]$RESET"))

        if (state.activeProjects.isEmpty()) {
            sb.appendLine(boxLine("  (현재 배정된 활성 연구 프로젝트 없음 - research <nodeId>로 배정)"))
        } else {
            state.activeProjects.forEachIndexed { idx, p ->
                val pBar = bar(p.progressPercent, 100.0, 10)
                val crashStatus = if (p.isAccelerated) "${DEFCON_RED}크래시 가속 진행 [CRASH: ON]$RESET" else "${RADAR_GREEN}정상 연구 진행 [CRASH: OFF]$RESET"
                sb.appendLine(boxLine("  [슬롯 ${idx + 1}] ${fitWidth(p.techId, 22)} (${fitWidth(p.techNameKo, 16)}) [${p.discipline}]"))
                sb.appendLine(
                    boxLine(
                        String.format(
                            Locale.US,
                            "      진척: [%s%s%s] %5.1f%% (잔여 %d개월, 월 $%.0fM)",
                            RADAR_GREEN,
                            pBar,
                            RESET,
                            p.progressPercent,
                            p.remainingMonths,
                            p.monthlyCost / 1e6
                        )
                    )
                )
                sb.appendLine(boxLine("      상태: $crashStatus"))
            }
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  4대 연구 분야: MIL(군사) | IT(정보) | MAT(소재) | AERO(항공우주)"))
        sb.appendLine("|$BORDER_LINE|")

        val disciplines = listOf(
            "MIL" to "MIL 군사 무기 및 작전 교리",
            "IT" to "IT 정보통신 및 인공지능",
            "MAT" to "MAT 첨단 소재 및 에너지",
            "AERO" to "AERO 항공우주 및 C4ISR"
        )

        for ((discKey, discTitle) in disciplines) {
            sb.appendLine(boxLine("  $BOLD[$discTitle]$RESET"))
            val nodes = state.nodesByDiscipline[discKey] ?: emptyList()
            if (nodes.isEmpty()) {
                sb.appendLine(boxLine("    (노드 카탈로그 로드 대기 중)"))
            } else {
                for (node in nodes) {
                    val (icon, statusText) = when (node.status) {
                        TechNodeStatus.RESEARCHED -> "$RADAR_GREEN[✓]$RESET" to "완료"
                        TechNodeStatus.IN_PROGRESS -> "$AMBER_WARN[▶]$RESET" to "연구 중"
                        TechNodeStatus.AVAILABLE -> "$CYAN[▶]$RESET" to "연구 가능"
                        TechNodeStatus.LOCKED -> "$DIM[🔒]$RESET" to "선행 미충족"
                    }
                    sb.appendLine(boxLine("    $icon ${fitWidth(node.nodeId, 22)} : ${fitWidth(node.nameKo, 16)} ($statusText)"))
                    if (node.status != TechNodeStatus.RESEARCHED) {
                        val rawPrereq = if (node.prerequisites.isEmpty()) "없음" else node.prerequisites.joinToString(", ")
                        val prereqStr = fitWidth(rawPrereq, 20)
                        sb.appendLine(
                            boxLine(
                                String.format(
                                    Locale.US,
                                    "        - 비용: $%,dM | %d개월 | 선행: %s",
                                    node.costMoneyUsd / 1_000_000,
                                    node.baseDurationMonths,
                                    prereqStr
                                )
                            )
                        )
                    }
                }
            }
            state.repeatables.firstOrNull { it.discipline == discKey }?.let { r ->
                val (icon, statusText) = if (r.isInProgress) "$AMBER_WARN[↻]$RESET" to "연구 중" else "$CYAN[↻]$RESET" to "연구 가능"
                sb.appendLine(boxLine("    $icon ${fitWidth(r.techId, 22)} : 연구 반복 Lv.${r.level} ($statusText)"))
                sb.appendLine(
                    boxLine(
                        String.format(
                            Locale.US,
                            "        - 다음 Lv.%d 비용: $%,dM | %d개월",
                            r.level + 1,
                            r.nextCostMoneyUsd / 1_000_000,
                            r.nextDurationMonths
                        )
                    )
                )
            }
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $CYAN[research <id>] 연구 착수$RESET | $AMBER_WARN[crash on|off] 가속$RESET | [D] 대시보드")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.toString()
    }
}
