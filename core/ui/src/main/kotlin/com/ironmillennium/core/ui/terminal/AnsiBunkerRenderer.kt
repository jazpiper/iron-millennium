package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.wireframe.DashboardPresenter
import java.util.Locale

/**
 * ANSI Terminal Renderer that produces high-density War Room Situation Room displays.
 * Strictly conforms to ASCII wireframes in docs/UI_UX_SPEC.md §5 and DEFCON color standards.
 * Guarantees pixel/column border alignment across both ASCII and CJK characters.
 */
class AnsiBunkerRenderer(
    val enableAnsiColor: Boolean = true
) {

    // ANSI Colors matching BunkerColors
    private val RESET = if (enableAnsiColor) "\u001B[0m" else ""
    private val BOLD = if (enableAnsiColor) "\u001B[1m" else ""
    private val DIM = if (enableAnsiColor) "\u001B[2m" else ""
    private val RADAR_GREEN = if (enableAnsiColor) "\u001B[38;2;0;255;102m" else ""
    private val AMBER_WARN = if (enableAnsiColor) "\u001B[38;2;255;179;0m" else ""
    private val DEFCON_RED = if (enableAnsiColor) "\u001B[38;2;255;30;39m" else ""
    private val CRIMSON = if (enableAnsiColor) "\u001B[38;2;198;40;40m" else ""
    private val TEXT_PRIMARY = if (enableAnsiColor) "\u001B[38;2;224;230;237m" else ""
    private val TEXT_SEC = if (enableAnsiColor) "\u001B[38;2;140;155;174m" else ""
    private val CYAN = if (enableAnsiColor) "\u001B[38;2;0;200;255m" else ""
    private val BG_NAVY = if (enableAnsiColor) "\u001B[48;2;11;17;27m" else ""

    // -------------------------------------------------------------------------
    // View 1: Situation Room Dashboard (docs/UI_UX_SPEC.md §5.1)
    // -------------------------------------------------------------------------
    fun renderDashboard(state: DashboardUiState): String {
        val h = state.header
        val m = state.macro
        val mil = state.military
        val dip = state.diplomacy
        val defconColor = when (h.defcon) {
            1, 2 -> DEFCON_RED
            3, 4 -> AMBER_WARN
            else -> RADAR_GREEN
        }

        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine(" $BOLD$RADAR_GREEN[${h.nationId}] ${h.nationName}$RESET $TEXT_PRIMARY| ${h.dateFormatted} (Turn ${h.turn}/${h.maxTurns}) | $defconColor$BOLD[DEFCON ${h.defcon}]$RESET $TEXT_PRIMARY| PP: ${h.politicalPower.toInt()} PP | 국고: ${h.treasuryDisplay}$RESET")
        )
        sb.appendLine("+$BORDER_LINE+")

        // Stability & Public Opinion Gauges
        val stabBar = renderProgressBar(h.stability, 100.0, 10)
        val opBar = renderProgressBar(h.publicOpinion, 100.0, 10)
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
        sb.appendLine(boxLine("                $BOLD 한반도 및 동아시아 작전 상황 지도$RESET"))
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
            boxLine(" $CYAN[1] 월간 브리핑$RESET | $AMBER_WARN[2] 돌발 위기$RESET | $RADAR_GREEN[3] 국정 콘솔$RESET | $BOLD>>> [N] 차기 턴 진행 >>>$RESET")
        )
        sb.appendLine("+$BORDER_LINE+")
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // View 2: Monthly Confidential Intelligence Briefing Report (docs/UI_UX_SPEC.md §5.2)
    // -------------------------------------------------------------------------
    fun renderBriefing(state: BriefingReportState): String {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $BOLD[FOLDER: ${state.folderCode}]$RESET                    $RADAR_GREEN[AUDIO: ■ ON]$RESET")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $CRIMSON$BOLD${state.classificationLabel}$RESET"))
        sb.appendLine(boxLine("  $BOLD${state.title}$RESET (${state.dateFormatted})"))
        sb.appendLine(boxLine("  분석관 성향: $AMBER_WARN${state.personaDisplayName}$RESET (${state.personaSeed})"))
        sb.appendLine("|-------------------------------------------------------------------|")

        sb.appendLine(boxLine("  $AMBER_WARN$BOLD[1] 세계 정세 및 나비효과 (World News Briefing)$RESET"))
        wrapText(state.worldNews, 60).forEach { line ->
            sb.appendLine(boxLine("  █ $line"))
        }
        sb.appendLine(boxLine(""))

        sb.appendLine(boxLine("  $RADAR_GREEN$BOLD[2] 지난달 통치 명령 사후 감사 (Declassified Audit)$RESET"))
        wrapText(state.previousTurnAudit, 60).forEach { line ->
            sb.appendLine(boxLine("  - $line"))
        }

        if (state.betrayalHazardWarning != null) {
            sb.appendLine(boxLine(""))
            sb.appendLine(boxLine("  $DEFCON_RED$BOLD[!] 막후 외교 배신 및 기밀 감청 경보$RESET"))
            wrapText(state.betrayalHazardWarning, 60).forEach { line ->
                sb.appendLine(boxLine("  $DEFCON_RED★ $line$RESET"))
            }
        }

        sb.appendLine(boxLine(""))
        sb.appendLine(boxLine("                $CYAN[ SEAL: REPUBLIC OF KOREA ]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            if (state.isSigned) {
                boxLine("  $RADAR_GREEN[ 통치권자 서명 및 결재 완료 ]$RESET                     [D] 대시보드 복귀")
            } else {
                boxLine("  $BOLD$RADAR_GREEN[S] 통치권자 열람 완료 및 결재 서명$RESET                 [D] 대시보드 복귀")
            }
        )
        sb.appendLine("+$BORDER_LINE+")
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // View 3: Crisis Choice Dialog / Modal (docs/UI_UX_SPEC.md §5.3)
    // -------------------------------------------------------------------------
    fun renderCrisisModal(state: CrisisModalState?): String {
        if (state == null) {
            val sb = StringBuilder()
            sb.appendLine("+$BORDER_LINE+")
            sb.appendLine(boxLine("       $RADAR_GREEN[STATUS: NORMAL] 현재 대기 중인 긴급 돌발 위기 없음$RESET"))
            sb.appendLine("+$BORDER_LINE+")
            sb.appendLine(boxLine("  국정 전반에 즉각적인 안보/경제 돌발 사태가 보고되지 않았습니다."))
            sb.appendLine(boxLine("  상황판([D]) 및 국정 콘솔([3])에서 정책을 점검하고 [N] 턴을 진행하십시오."))
            sb.appendLine("+$BORDER_LINE+")
            sb.appendLine(boxLine("  [D] 대시보드 복귀                                 [N] 차기 턴 진행"))
            sb.appendLine("+$BORDER_LINE+")
            return sb.toString()
        }

        val alertColor = if (state.isBlackSwan) DEFCON_RED else AMBER_WARN
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $alertColor$BOLD${state.alertHeader}$RESET        [DEFCON ${state.defconLevel}]")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  [RECON FOOTAGE: $CYAN● REC 00:24:11$RESET] 배너: ${state.imageFallbackKey}")
        )
        sb.appendLine(
            boxLine("  카테고리: $AMBER_WARN[${state.category}]$RESET | 발생일시: ${state.dateFormatted} | $BOLD${state.title}$RESET")
        )
        sb.appendLine(boxLine("  내용:"))
        wrapText(state.description, 60).forEach { line ->
            sb.appendLine(boxLine("    $line"))
        }
        sb.appendLine("+$BORDER_LINE+")

        state.choices.forEach { choice ->
            val selMark = if (choice.choiceId == state.selectedChoiceId) "$RADAR_GREEN[선택됨]$RESET " else ""
            sb.appendLine(boxLine("  $BOLD${choice.optionKey}$RESET $selMark${choice.label}"))
            sb.appendLine(boxLine("    >> 효과: ${choice.expectedImpact}"))
            if (choice.ministerQuip != null) {
                sb.appendLine(boxLine("    >> $TEXT_SEC${choice.ministerQuip}$RESET"))
            }

            // Diff chips line
            val chipsStr = choice.diffChips.joinToString("  ") { chip ->
                val cColor = if (chip.isPositive) RADAR_GREEN else DEFCON_RED
                "[$cColor${chip.label} ${chip.deltaFormatted}${chip.unit}$RESET]"
            }
            if (chipsStr.isNotBlank()) {
                sb.appendLine(boxLine("    >> $chipsStr"))
            }
            sb.appendLine(boxLine("    >> ${choice.costSummary}"))
            sb.appendLine("|-------------------------------------------------------------------|")
        }

        sb.appendLine(
            boxLine("  $CYAN[A/B/C/D] 선택지 번호 입력 결단$RESET                      [D] 대시보드 복귀")
        )
        sb.appendLine("+$BORDER_LINE+")
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // View 4: Ministry Council & Command Console (docs/UI_UX_SPEC.md §5.4)
    // -------------------------------------------------------------------------
    fun renderCommandConsole(state: CommandConsoleState): String {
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
                    renderSlider(p.defenseShare, 0.5, 12),
                    p.defenseShare * 100
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  2. 인프라 건설 예산:    [%s] %4.1f%% of Tax Rev",
                    renderSlider(p.infraShare, 0.5, 12),
                    p.infraShare * 100
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  3. 첨단 R&D 기술 예산:  [%s] %4.1f%% of Tax Rev",
                    renderSlider(p.rdShare, 0.5, 12),
                    p.rdShare * 100
                )
            )
        )
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  4. 복지 사회보장 예산:  [%s] %4.1f%% of Tax Rev",
                    renderSlider(p.socialShare, 0.5, 12),
                    p.socialShare * 100
                )
            )
        )
        sb.appendLine("+$BORDER_LINE+")

        // Active Projects
        if (state.activeProjects.isNotEmpty()) {
            sb.appendLine(boxLine("  [진행 중인 국책 R&D 프로젝트]"))
            for (proj in state.activeProjects) {
                val pBar = renderProgressBar(proj.progressPercent.toDouble(), 100.0, 10)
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
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // Final Governance Scorecard (Turn 120 / Game Over)
    // -------------------------------------------------------------------------
    fun renderScorecard(result: ScorecardResult, turn: Int): String {
        val gradeColor = when (result.grade) {
            HistoryGrade.S -> RADAR_GREEN
            HistoryGrade.A -> CYAN
            HistoryGrade.B -> AMBER_WARN
            HistoryGrade.C -> TEXT_PRIMARY
            HistoryGrade.D -> DEFCON_RED
        }

        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("           $BOLD[10-YEAR HISTORICAL GOVERNANCE SCORECARD]$RESET"))
        sb.appendLine(
            boxLine("  세션 완주: $turn/120 턴 | 최종 통치 평가: $gradeColor$BOLD${result.grade} 등급$RESET ($BOLD${result.title}$RESET)")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine(
                String.format(
                    Locale.US,
                    "  종합 거버넌스 평점: %s%6.1f / 1,000.0 점%s",
                    gradeColor,
                    result.totalScore,
                    RESET
                )
            )
        )
        sb.appendLine("|-------------------------------------------------------------------|")
        sb.appendLine(boxLine("  [5대 평가 영역 세부 채점표]"))
        for ((sub, score) in result.subScores) {
            sb.appendLine(
                boxLine(
                    String.format(Locale.US, "  • %-26s: %6.1f 점", sub, score)
                )
            )
        }
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  $RADAR_GREEN[ENTER] 세션 종료 및 기록 보관$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        return sb.toString()
    }

    fun renderProgressBar(value: Double, max: Double, barLength: Int): String {
        val clamped = (value / max).coerceIn(0.0, 1.0)
        val filled = (clamped * barLength).toInt()
        val empty = barLength - filled
        return "█".repeat(filled) + "░".repeat(empty)
    }

    fun renderSlider(value: Double, max: Double, barLength: Int): String {
        val clamped = (value / max).coerceIn(0.0, 1.0)
        val pos = (clamped * (barLength - 1)).toInt()
        val sb = StringBuilder()
        for (i in 0 until barLength) {
            if (i == pos) sb.append("●") else sb.append("=")
        }
        return sb.toString()
    }

    fun visibleWidth(str: String): Int {
        val stripped = str.replace("\u001B\\[[;\\d]*m".toRegex(), "")
        var w = 0
        for (ch in stripped) {
            val code = ch.code
            w += if (code in 0x1100..0x11FF || code in 0x2E80..0x9FFF ||
                code in 0xAC00..0xD7AF || code in 0xF900..0xFAFF ||
                code in 0xFE30..0xFE4F) 2 else 1
        }
        return w
    }

    fun boxLine(content: String, innerWidth: Int = 67): String {
        val vw = visibleWidth(content)
        val pad = maxOf(0, innerWidth - vw)
        return "|$content${" ".repeat(pad)}|"
    }

    fun wrapText(text: String, maxWidth: Int = 60): List<String> {
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<String>()

        for (paragraph in text.split("\n")) {
            val trimmedPara = paragraph.trim()
            if (trimmedPara.isEmpty()) {
                result.add("")
                continue
            }

            var current = StringBuilder()
            var currentWidth = 0

            for (word in trimmedPara.split("\\s+".toRegex())) {
                if (word.isEmpty()) continue
                val wordW = visibleWidth(word)

                if (wordW > maxWidth) {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current = StringBuilder()
                        currentWidth = 0
                    }
                    var chunkSb = StringBuilder()
                    var chunkW = 0
                    for (ch in word) {
                        val chW = if (ch.code in 0x1100..0x11FF || ch.code in 0x2E80..0x9FFF ||
                            ch.code in 0xAC00..0xD7AF || ch.code in 0xF900..0xFAFF ||
                            ch.code in 0xFE30..0xFE4F) 2 else 1
                        if (chunkW + chW > maxWidth) {
                            result.add(chunkSb.toString())
                            chunkSb = StringBuilder().append(ch)
                            chunkW = chW
                        } else {
                            chunkSb.append(ch)
                            chunkW += chW
                        }
                    }
                    if (chunkSb.isNotEmpty()) {
                        current = chunkSb
                        currentWidth = chunkW
                    }
                } else if (currentWidth + (if (current.isNotEmpty()) 1 else 0) + wordW > maxWidth) {
                    if (current.isNotEmpty()) result.add(current.toString())
                    current = StringBuilder(word)
                    currentWidth = wordW
                } else {
                    if (current.isNotEmpty()) {
                        current.append(" ")
                        currentWidth += 1
                    }
                    current.append(word)
                    currentWidth += wordW
                }
            }
            if (current.isNotEmpty()) result.add(current.toString())
        }
        return result
    }

    companion object {
        const val BORDER_LINE = "-------------------------------------------------------------------"
    }
}
