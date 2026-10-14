package com.ironmillennium.core.ui.wireframe

import com.ironmillennium.core.ai.command.FilterVerdict
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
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

    /** Name shown in a seat the fictional cast does not fill (cast data off): a placeholder, never a real person (A7). */
    const val ACTING_MINISTER = "직무대행"

    val DEFAULT_MINISTERS: Map<String, MinisterProfileState> = mapOf(
        "DEFENSE" to MinisterProfileState(
            ministryKey = "DEFENSE",
            ministryTitle = "국방부",
            ministerName = ACTING_MINISTER,
            quote = "\"적 도발 시 즉각 응징할 화력 태세 완비\"",
            loyalty = 85,
            stance = "강경 억제책",
            personaSeed = "[SEED:P2_HAWK]"
        ),
        "FINANCE" to MinisterProfileState(
            ministryKey = "FINANCE",
            ministryTitle = "재정경제부",
            ministerName = ACTING_MINISTER,
            quote = "\"국가 신인도 수호와 재정 건전성 확보가 최우선\"",
            loyalty = 80,
            stance = "재정 건전화 및 개혁",
            personaSeed = "[SEED:P1_CYNIC]"
        ),
        "FOREIGN" to MinisterProfileState(
            ministryKey = "FOREIGN",
            ministryTitle = "외교통상부",
            ministerName = ACTING_MINISTER,
            quote = "\"한미동맹 공조 및 대북 포용 정책 병행\"",
            loyalty = 78,
            stance = "실용 외교",
            personaSeed = "[SEED:P3_DIPLOMAT]"
        ),
        "INTEL" to MinisterProfileState(
            ministryKey = "INTEL",
            ministryTitle = "국가정보원",
            ministerName = ACTING_MINISTER,
            quote = "\"한반도 평화 프로세스 막후 정보 역량 집중\"",
            loyalty = 90,
            stance = "대북 대화 촉진",
            personaSeed = "[SEED:P3_DIPLOMAT]"
        ),
        "SCIENCE_TECH" to MinisterProfileState(
            ministryKey = "SCIENCE_TECH",
            ministryTitle = "과학기술부",
            ministerName = ACTING_MINISTER,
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
        commandInputText: String = "",
        ministers: Map<String, MinisterProfileState> = DEFAULT_MINISTERS
    ): CommandConsoleState {
        val politicalPower = state.politicalPower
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
            ministers = ministers,
            policy = policyState,
            commandInputText = commandInputText,
            lastFeedback = lastFeedback,
            activeProjects = activeProjects,
            isExecuting = false
        )
    }

    /**
     * Synchronous preview with the deterministic RealismFilter stage only: commands that need the model
     * come back DEFERRED. The live session routes commands through AiGameMaster.interpretCommand instead.
     */
    fun evaluateCommand(
        command: String,
        state: SimulationState
    ): CommandFeedbackState {
        val result = when (val verdict = RealismFilter.screen(command, state.techTier, state.nationIso)) {
            is FilterVerdict.Final -> verdict.result
            is FilterVerdict.NeedsInterpretation -> RealismFilter.deferredResult()
        }
        return feedbackFor(command, result, convertedProjectId = "proj_preview")
    }

    fun dispositionOf(result: CommandInterpretationResult): UiCommandDisposition =
        if (result.deferred) UiCommandDisposition.DEFERRED else UiCommandDisposition.from(result.disposition)

    fun badgeFor(disposition: UiCommandDisposition): String = when (disposition) {
        UiCommandDisposition.APPROVED_DIRECT -> "[즉시 집행 승인]"
        UiCommandDisposition.ADAPTED_PROJECT -> "[다년도 R&D 전환]"
        UiCommandDisposition.REJECTED_IMPOSSIBLE -> "[명령 집행 불가]"
        UiCommandDisposition.COUNTER_EFFECT -> "[포퓰리즘 역풍 경보]"
        UiCommandDisposition.POLICY_PROHIBITED -> "[위헌·국제법 위반 반려]"
        UiCommandDisposition.DEFERRED -> "[보류 — 해석 대기]"
    }

    /** Packages an interpretation result into UI feedback; [convertedProjectId] names an ADAPTED_PROJECT conversion. */
    fun feedbackFor(
        command: String,
        result: CommandInterpretationResult,
        convertedProjectId: String
    ): CommandFeedbackState {
        val disposition = dispositionOf(result)
        val dispositionBadge = badgeFor(disposition)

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
                projectId = convertedProjectId,
                projectName = p.projectName,
                durationMonths = p.durationMonths,
                remainingMonths = p.durationMonths,
                monthlyCost = p.monthlyCost,
                requiredTechTier = p.requiredTechTier,
                progressPercent = 0
            )
        }

        val isSuccess = disposition == UiCommandDisposition.APPROVED_DIRECT ||
                disposition == UiCommandDisposition.ADAPTED_PROJECT

        return CommandFeedbackState(
            rawCommand = command,
            disposition = disposition.name,
            dispositionBadge = dispositionBadge,
            ministerTitle = result.ministerTitle,
            officialReport = result.officialReport,
            convertedProject = converted,
            appliedModifiers = chips,
            isSuccess = isSuccess
        )
    }
}

/** [CommandDisposition] plus the UI-only DEFERRED state (command awaiting model interpretation, no effect). */
enum class UiCommandDisposition {
    APPROVED_DIRECT,
    ADAPTED_PROJECT,
    REJECTED_IMPOSSIBLE,
    COUNTER_EFFECT,
    POLICY_PROHIBITED,
    DEFERRED;

    companion object {
        fun from(disposition: CommandDisposition): UiCommandDisposition = when (disposition) {
            CommandDisposition.APPROVED_DIRECT -> APPROVED_DIRECT
            CommandDisposition.ADAPTED_PROJECT -> ADAPTED_PROJECT
            CommandDisposition.REJECTED_IMPOSSIBLE -> REJECTED_IMPOSSIBLE
            CommandDisposition.COUNTER_EFFECT -> COUNTER_EFFECT
            CommandDisposition.POLICY_PROHIBITED -> POLICY_PROHIBITED
        }
    }
}
