package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.command.DirectiveLimiter
import com.ironmillennium.core.ai.command.FilterVerdict
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.ai.service.CommandContext
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.model.CommandFeedbackState
import com.ironmillennium.core.ui.wireframe.CommandConsolePresenter
import com.ironmillennium.core.ui.wireframe.UiCommandDisposition
import kotlinx.coroutines.runBlocking
import kotlin.math.max
import kotlin.math.min

/** [modelWritten]: the feedback text came from the on-device model (reportable AI content). */
data class DirectiveOutcome(val feedback: CommandFeedbackState, val modelWritten: Boolean)

/**
 * Free-text presidential directives: interpretation (deterministic filter, then the model), conversion into a
 * national project under the shared cap/funds rules, and the immediate stability/money/PP modifiers
 * (model output limited by [DirectiveLimiter]).
 */
class CommandDirector(private val aiGameMaster: AiGameMaster, private val projects: NationalProjectManager) {

    /** Budget, caps and diminishing returns of model-interpreted directives; its window is saved with the session. */
    val limiter = DirectiveLimiter()

    /**
     * Blocks via runBlocking for the model's deadline: call off the UI thread. The limiter category is the ministry the
     * model's minister title names, so switching tabs cannot dodge diminishing returns; [category] (selected tab) is the fallback.
     */
    fun execute(commandText: String, state: SimulationState, nationId: String, category: String): DirectiveOutcome {
        val context = CommandContext(techTier = state.techTier, nationId = nationId)
        val modelInterpreted = RealismFilter.screen(commandText, context.techTier, context.nationId) is FilterVerdict.NeedsInterpretation
        if (modelInterpreted && limiter.remaining(state.turn) == 0) return DirectiveOutcome(budgetExhausted(commandText), modelWritten = false)
        val interpreted = runBlocking { aiGameMaster.interpretCommand(commandText, context) }
        // Deterministic filter results keep their designed values; only model output passes the limiter.
        val result = if (!modelInterpreted || interpreted.deferred) interpreted else interpreted.copy(
            immediateModifiers = limiter.admit(
                interpreted.immediateModifiers, interpreted.disposition, ministryOf(interpreted.ministerTitle) ?: category, state.turn, state.gdp
            )
        )

        var feedback = CommandConsolePresenter.feedbackFor(commandText, result, projects.nextCommandProjectId(state.turn))
        if (!result.deferred) {
            val conversion = feedback.convertedProject
            val refusal = if (result.disposition == CommandDisposition.ADAPTED_PROJECT && conversion != null) {
                when (projects.startConverted(conversion, state)) {
                    ProjectStartResult.CAP_REACHED -> "동시 국책사업 한도 초과"
                    ProjectStartResult.INSUFFICIENT_FUNDS -> "국고 부족"
                    else -> null
                }
            } else null

            if (refusal != null) {
                feedback = feedback.copy(
                    isSuccess = false,
                    convertedProject = null,
                    appliedModifiers = emptyList(),
                    officialReport = "각하, $refusal 으로 '${conversion?.projectName}' 사업 전환이 반려되었습니다. 국정 지표 변동은 없습니다."
                )
            } else {
                applyImmediateModifiers(result, state)
            }
        }
        return DirectiveOutcome(feedback, modelWritten = modelInterpreted && !result.deferred)
    }

    companion object {
        /** First match wins: 정보통신·과학 before 정보원, so "정보통신부" is science, not intelligence. */
        private val MINISTRY_KEYWORDS = listOf(
            "SCIENCE_TECH" to listOf("과학", "과기", "정보통신", "기술"),
            "INTEL" to listOf("국가정보원", "국정원", "정보원", "첩보", "안기부"),
            "DEFENSE" to listOf("국방", "합참", "합동참모", "군사"),
            "FOREIGN" to listOf("외교", "통상"),
            "FINANCE" to listOf("재정", "경제", "기획예산", "재무", "금융", "예산", "세제")
        )

        /** Command-console ministry key named in a minister title; null when the title names none of the five. */
        fun ministryOf(ministerTitle: String): String? =
            MINISTRY_KEYWORDS.firstOrNull { (_, words) -> words.any { it in ministerTitle } }?.first
    }

    private fun budgetExhausted(commandText: String) = CommandFeedbackState(
        rawCommand = commandText,
        disposition = UiCommandDisposition.DEFERRED.name,
        dispositionBadge = "[이번 달 지시 한도 소진]",
        ministerTitle = "대통령 비서실장",
        officialReport = "각하, 이번 달 내각 심의 안건 ${DirectiveLimiter.PER_TURN}건을 이미 처리했습니다. " +
            "이 지시는 다음 달에 다시 하달해 주십시오. 국정 지표 변동은 없습니다.",
        isSuccess = false
    )

    private fun applyImmediateModifiers(result: CommandInterpretationResult, state: SimulationState) {
        val im = result.immediateModifiers
        state.stability = max(0.0, min(100.0, state.stability + im.stabilityDelta))
        state.money = max(0.0, state.money + im.moneyDelta)
        if (im.politicalPowerDelta != 0) CrisisDirector.adjustPoliticalPower(state, im.politicalPowerDelta.toDouble())
    }
}
