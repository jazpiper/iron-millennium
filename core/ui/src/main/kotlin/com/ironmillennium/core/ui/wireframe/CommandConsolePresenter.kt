package com.ironmillennium.core.ui.wireframe

import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.model.*
import java.util.Locale
import kotlin.math.abs

/**
 * Presenter that coordinates the Command Console (View 4), evaluating player natural language
 * directives with RealismFilter and providing instant ministerial feedback.
 * Strictly adheres to docs/UI_UX_SPEC.md §5.4 and docs/ARCHITECTURE.md §2 & §3.3.
 */
object CommandConsolePresenter {

    val DEFAULT_MINISTERS: Map<String, MinisterProfileState> = mapOf(
        "DEFENSE" to MinisterProfileState(
            ministryKey = "DEFENSE",
            ministryTitle = "국방부",
            ministerName = "조성태",
            quote = "\"적 도발 시 즉각 응징할 화력 태세 완비\"",
            loyalty = 85,
            stance = "강경 억제책",
            personaSeed = "[SEED:P2_HAWK]"
        ),
        "FINANCE" to MinisterProfileState(
            ministryKey = "FINANCE",
            ministryTitle = "재정경제부",
            ministerName = "이헌재",
            quote = "\"국가 신인도 수호와 재정 건전성 확보가 최우선\"",
            loyalty = 80,
            stance = "재정 건전화 및 개혁",
            personaSeed = "[SEED:P1_CYNIC]"
        ),
        "FOREIGN" to MinisterProfileState(
            ministryKey = "FOREIGN",
            ministryTitle = "외교통상부",
            ministerName = "이정빈",
            quote = "\"한미동맹 공조 및 대북 포용 정책 병행\"",
            loyalty = 78,
            stance = "실용 외교",
            personaSeed = "[SEED:P3_DIPLOMAT]"
        ),
        "INTEL" to MinisterProfileState(
            ministryKey = "INTEL",
            ministryTitle = "국가정보원",
            ministerName = "임동원",
            quote = "\"한반도 평화 프로세스 막후 정보 역량 집중\"",
            loyalty = 90,
            stance = "대북 대화 촉진",
            personaSeed = "[SEED:P3_DIPLOMAT]"
        ),
        "SCIENCE_TECH" to MinisterProfileState(
            ministryKey = "SCIENCE_TECH",
            ministryTitle = "과학기술부",
            ministerName = "서정욱",
            quote = "\"초고속 인터넷과 첨단 IT가 21세기 국력의 원천\"",
            loyalty = 82,
            stance = "기술 드라이브",
            personaSeed = "[SEED:P5_TECHNOCRAT]"
        )
    )

    fun present(
        state: SimulationState,
        policyControls: PolicyControls? = null,
        selectedMinistry: String = "DEFENSE",
        lastFeedback: CommandFeedbackState? = null,
        activeProjects: List<NationalProjectState> = emptyList(),
        commandInputText: String = ""
    ): CommandConsoleState {
        val politicalPower = state.stability * 0.8 + state.publicOpinion * 0.2
        val cabinetSupport = (state.stability + state.publicOpinion) / 2.0

        val policyState = if (policyControls != null) {
            PolicyAdjustmentState(
                defenseShare = policyControls.defenseShare,
                infraShare = policyControls.infraShare,
                rdShare = policyControls.rdShare,
                socialShare = policyControls.socialShare,
                oilImportTarget = policyControls.oilImportTarget,
                steelImportTarget = policyControls.steelImportTarget,
                targetDoctrine = policyControls.targetDoctrine.name
            )
        } else {
            PolicyAdjustmentState()
        }

        return CommandConsoleState(
            politicalPower = politicalPower,
            cabinetSupportRate = cabinetSupport,
            selectedMinistry = selectedMinistry,
            ministers = DEFAULT_MINISTERS,
            policy = policyState,
            commandInputText = commandInputText,
            lastFeedback = lastFeedback,
            activeProjects = activeProjects,
            isExecuting = false
        )
    }

    /**
     * Evaluates a player free-text directive using RealismFilter and packages the result into UI feedback.
     */
    fun evaluateCommand(
        command: String,
        state: SimulationState
    ): CommandFeedbackState {
        val result = RealismFilter.evaluate(command, state.techTier)

        val dispositionBadge = when (result.disposition) {
            CommandDisposition.APPROVED_DIRECT -> "[즉시 집행 승인]"
            CommandDisposition.ADAPTED_PROJECT -> "[다년도 R&D 전환]"
            CommandDisposition.REJECTED_IMPOSSIBLE -> "[명령 집행 불가]"
            CommandDisposition.COUNTER_EFFECT -> "[포퓰리즘 역풍 경보]"
            CommandDisposition.POLICY_PROHIBITED -> "[위헌·국제법 위반 반려]"
        }

        val chips = mutableListOf<ModifierDiffChipState>()
        val im = result.immediateModifiers

        if (im.stabilityDelta != 0) {
            chips.add(
                ModifierDiffChipState(
                    label = "안정도",
                    deltaFormatted = if (im.stabilityDelta > 0) "+${im.stabilityDelta}" else "${im.stabilityDelta}",
                    unit = "%",
                    isPositive = im.stabilityDelta > 0
                )
            )
        }

        if (im.moneyDelta != 0.0) {
            val amountFormatted = DashboardPresenter.formatCurrency(abs(im.moneyDelta))
            val sign = if (im.moneyDelta > 0) "+" else "-"
            chips.add(
                ModifierDiffChipState(
                    label = "국고",
                    deltaFormatted = "$sign$amountFormatted",
                    unit = "",
                    isPositive = im.moneyDelta > 0
                )
            )
        }

        if (im.politicalPowerDelta != 0) {
            chips.add(
                ModifierDiffChipState(
                    label = "정치력",
                    deltaFormatted = if (im.politicalPowerDelta > 0) "+${im.politicalPowerDelta}" else "${im.politicalPowerDelta}",
                    unit = " PP",
                    isPositive = im.politicalPowerDelta > 0
                )
            )
        }

        val converted = result.projectConversion?.let { p ->
            NationalProjectState(
                projectId = "proj_${System.currentTimeMillis() % 10000}",
                projectName = p.projectName,
                durationMonths = p.durationMonths,
                remainingMonths = p.durationMonths,
                monthlyCost = p.monthlyCost,
                requiredTechTier = p.requiredTechTier,
                progressPercent = 0
            )
        }

        val isSuccess = result.disposition == CommandDisposition.APPROVED_DIRECT ||
                result.disposition == CommandDisposition.ADAPTED_PROJECT

        return CommandFeedbackState(
            rawCommand = command,
            disposition = result.disposition.name,
            dispositionBadge = dispositionBadge,
            ministerTitle = result.ministerTitle,
            officialReport = result.officialReport,
            convertedProject = converted,
            appliedModifiers = chips,
            isSuccess = isSuccess
        )
    }
}
