package com.ironmillennium.core.ui.terminal

import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.session.SaveSlotMetadata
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
        val folderPart = "  [FOLDER: ${fitWidth(state.folderCode, 26)}]"
        val audioPart = "[AUDIO: ■ ON]"
        val spaceHdr = maxOf(1, 65 - visibleWidth(folderPart) - visibleWidth(audioPart))
        sb.appendLine(
            boxLine("  $BOLD[FOLDER: ${fitWidth(state.folderCode, 26)}]$RESET${" ".repeat(spaceHdr)}$RADAR_GREEN[AUDIO: ■ ON]$RESET")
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
                boxLine("  $RADAR_GREEN[ 통치권자 서명 및 결재 완료 ]$RESET               [D] 대시보드 복귀")
            } else {
                boxLine("  $BOLD$RADAR_GREEN[S] 통치권자 열람 완료 및 결재 서명$RESET             [D] 대시보드 복귀")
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
            sb.appendLine(boxLine("  [D] 대시보드 복귀                           [N] 차기 턴 진행"))
            sb.appendLine("+$BORDER_LINE+")
            return sb.toString()
        }

        val alertColor = if (state.isBlackSwan) DEFCON_RED else AMBER_WARN
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        val alertPart = fitWidth(state.alertHeader, 50)
        val defconPart = "[DEFCON ${state.defconLevel}]"
        val spacesAlert = maxOf(1, 65 - 2 - visibleWidth(alertPart) - visibleWidth(defconPart))
        sb.appendLine(
            boxLine("  $alertColor$BOLD$alertPart$RESET${" ".repeat(spacesAlert)}$defconPart")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  [RECON FOOTAGE: $CYAN● REC 00:24:11$RESET] 배너: ${fitWidth(state.imageFallbackKey ?: "", 26)}")
        )
        val catStr = fitWidth(state.category, 6)
        val prefix = "  카테고리: [$catStr] | 발생: ${state.dateFormatted} | "
        val availTitle = maxOf(10, 65 - visibleWidth(prefix))
        val titleStr = fitWidth(state.title, availTitle)
        sb.appendLine(
            boxLine("  카테고리: $AMBER_WARN[$catStr]$RESET | 발생: ${state.dateFormatted} | $BOLD$titleStr$RESET")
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
            boxLine("  $CYAN[A/B/C/D] 선택지 번호 입력 결단$RESET             [D] 대시보드 복귀")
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

    // -------------------------------------------------------------------------
    // View: 10-Nation Global Diplomacy & Treaty Matrix
    // -------------------------------------------------------------------------
    fun renderDiplomacyMatrix(state: DiplomacyMatrixUiState): String {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("        $BOLD[10-NATION GLOBAL DIPLOMACY & TREATY MATRIX]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  [${state.playerNationId}] ${state.playerNationName} 상황실 | ${state.dateFormatted} | 외교관계 및 조약 현황")
        )
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  국가  관계도    상태       주요 조약/협정     BHI위험  위협"))
        sb.appendLine("|-------------------------------------------------------------------|")

        val effectiveRelations = if (state.relations.isNotEmpty()) {
            state.relations
        } else {
            listOf(
                NationRelationItem("USA", "미국", 85.0, "ALLIANCE", listOf("상호방위조약", "한미연합사"), 15.2, "LOW"),
                NationRelationItem("JPN", "일본", 55.0, "FRIENDLY", listOf("비공개 정보공유약정"), 28.4, "MED"),
                NationRelationItem("CHN", "중국", 35.0, "NEUTRAL", listOf("전략적 협력 동반자"), 42.0, "MED"),
                NationRelationItem("RUS", "러시아", 20.0, "NEUTRAL", listOf("에너지 경협 협정"), 38.5, "MED"),
                NationRelationItem("DEU", "독일", 60.0, "FRIENDLY", listOf("기술협력 양해각서"), 10.5, "LOW"),
                NationRelationItem("GBR", "영국", 70.0, "FRIENDLY", listOf("다자 안보공조 협정"), 12.0, "LOW"),
                NationRelationItem("FRA", "프랑스", 55.0, "FRIENDLY", listOf("문화 및 방산 협력"), 14.0, "LOW"),
                NationRelationItem("IND", "인도", 40.0, "NEUTRAL", listOf("포괄적 경제협정"), 22.0, "MED"),
                NationRelationItem("BRA", "브라질", 30.0, "NEUTRAL", listOf("자원 수급 양해각서"), 18.0, "LOW"),
                NationRelationItem("PRK", "북한", -65.0, "HOSTILE", listOf("정전협정 (비무장지대)"), 85.0, "CRIT")
            )
        }

        for (rel in effectiveRelations) {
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
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // View: National Intelligence Service: Covert Operations Status Board
    // -------------------------------------------------------------------------
    fun renderCovertOpsBoard(state: CovertOpsUiState): String {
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
                val pBar = renderProgressBar(op.progressPercent.toDouble(), 100.0, 10)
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

        val effectiveNetworks = if (state.networks.isNotEmpty()) {
            state.networks
        } else {
            listOf(
                IntelNetworkItem("PRK", 48, 60, "MED"),
                IntelNetworkItem("CHN", 35, 60, "MED"),
                IntelNetworkItem("JPN", 58, 60, "HI"),
                IntelNetworkItem("USA", 25, 60, "LOW"),
                IntelNetworkItem("RUS", 20, 60, "LOW")
            )
        }

        for (chunk in effectiveNetworks.chunked(2)) {
            val left = chunk[0]
            val leftBar = renderProgressBar(left.networkStrength.toDouble(), left.maxStrength.toDouble().coerceAtLeast(1.0), 8)
            val leftStr = "${left.targetCountry}: [$leftBar] ${left.networkStrength}/${left.maxStrength} (${left.statusLabel})"
            if (chunk.size > 1) {
                val right = chunk[1]
                val rightBar = renderProgressBar(right.networkStrength.toDouble(), right.maxStrength.toDouble().coerceAtLeast(1.0), 8)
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
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // View: Advanced Strategic Technology Tree Browser
    // -------------------------------------------------------------------------
    fun renderTechTree(state: TechTreeUiState): String {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("        $BOLD[ADVANCED STRATEGIC TECHNOLOGY TREE (44 NODES)]$RESET"))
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
                val pBar = renderProgressBar(p.progressPercent, 100.0, 10)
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
        sb.appendLine("|-------------------------------------------------------------------|")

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
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $CYAN[research <id>] 연구 착수$RESET | $AMBER_WARN[crash on|off] 가속$RESET | [D] 대시보드")
        )
        sb.appendLine("+$BORDER_LINE+")
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // View: War Room Strategic Archives & Save Slots
    // -------------------------------------------------------------------------
    fun renderSaveSlots(slots: List<SaveSlotMetadata>): String {
        val sb = StringBuilder()
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("        $BOLD[WAR ROOM STRATEGIC ARCHIVES & SAVE SLOTS]$RESET"))
        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(boxLine("  슬롯  세이브 명칭     국가 Turn/연월       DEFCON     일시   "))
        sb.appendLine("|-------------------------------------------------------------------|")

        val slotsById = slots.associateBy { it.slotId }

        for (i in 0..10) {
            val slot = slotsById[i]
            if (slot == null || slot.saveName.isBlank()) {
                val slotBadge = if (i == 0) "[ 0]*" else String.format(Locale.US, "[%2d] ", i)
                sb.appendLine(boxLine("  $slotBadge $TEXT_SEC[EMPTY]$RESET"))
            } else {
                val slotBadge = if (i == 0) "[ 0]*" else String.format(Locale.US, "[%2d] ", i)
                val defconColor = when (slot.defconLevel) {
                    1, 2 -> DEFCON_RED
                    3, 4 -> AMBER_WARN
                    else -> RADAR_GREEN
                }
                val y = 2000 + (slot.turnNumber - 1) / 12
                val m = ((slot.turnNumber - 1) % 12) + 1
                val turnStr = String.format(Locale.US, "Turn %2d(%04d.%02d)", slot.turnNumber, y, m)

                val sdf = java.text.SimpleDateFormat("MM-dd HH:mm", Locale.US)
                val timeStr = sdf.format(java.util.Date(slot.savedAtTimestamp))

                val slotPart = fitWidth(slotBadge, 5)
                val namePart = fitWidth(slot.saveName, 16)
                val nationPart = fitWidth(slot.nationCode, 4)
                val turnPart = fitWidth(turnStr, 14)
                val defconPart = fitWidth("[DEFCON ${slot.defconLevel}]", 10)
                val timePart = fitWidth(timeStr, 11)

                sb.appendLine(
                    boxLine("  $BOLD$slotPart$RESET $namePart $nationPart $turnPart $defconColor$defconPart$RESET $TEXT_SEC$timePart$RESET")
                )
            }
        }

        sb.appendLine("+$BORDER_LINE+")
        sb.appendLine(
            boxLine("  $CYAN[save <1-10> <name>] 저장$RESET | $RADAR_GREEN[load <0-10>] 불러오기$RESET | [D] 대시보드")
        )
        sb.appendLine("+$BORDER_LINE+")
        return sb.toString()
    }

    fun fitWidth(text: String, targetWidth: Int, padRight: Boolean = true): String {
        var currentW = 0
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            if (text[i] == '\u001B') {
                val mIdx = text.indexOf('m', i)
                if (mIdx != -1) {
                    val ansiSeq = text.substring(i, mIdx + 1)
                    if (ansiSeq.matches("\u001B\\[[;\\d]*m".toRegex())) {
                        sb.append(ansiSeq)
                        i = mIdx + 1
                        continue
                    }
                }
            }
            val ch = text[i]
            val code = ch.code
            val chW = if (code in 0x1100..0x11FF || code in 0x2E80..0x9FFF ||
                code in 0xAC00..0xD7AF || code in 0xF900..0xFAFF ||
                code in 0xFE30..0xFE4F) 2 else 1
            if (currentW + chW > targetWidth) {
                if (text.contains("\u001B[") && !sb.endsWith(RESET)) {
                    sb.append(RESET)
                }
                break
            }
            sb.append(ch)
            currentW += chW
            i++
        }
        val pad = maxOf(0, targetWidth - currentW)
        return if (padRight) sb.toString() + " ".repeat(pad) else " ".repeat(pad) + sb.toString()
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

    fun boxLine(content: String, padRight: Boolean = true): String {
        val safeContent = if (visibleWidth(content) > 65) fitWidth(content, 65, padRight) else content
        val vw = visibleWidth(safeContent)
        val pad = maxOf(0, 67 - vw)
        return if (padRight) "|$safeContent${" ".repeat(pad)}|" else "|${" ".repeat(pad)}$safeContent|"
    }

    fun boxLine(content: String, innerWidth: Int): String {
        val limit = minOf(65, innerWidth)
        val safeContent = if (visibleWidth(content) > limit) fitWidth(content, limit, true) else content
        val vw = visibleWidth(safeContent)
        val pad = maxOf(0, innerWidth - vw)
        return "|$safeContent${" ".repeat(pad)}|"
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
