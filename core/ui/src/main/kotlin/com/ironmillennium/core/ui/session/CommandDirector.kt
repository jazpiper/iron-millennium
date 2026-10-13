package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.command.FilterVerdict
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.ai.service.CommandContext
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.model.CommandFeedbackState
import com.ironmillennium.core.ui.wireframe.CommandConsolePresenter
import kotlinx.coroutines.runBlocking
import kotlin.math.max
import kotlin.math.min

/** [modelWritten]: the feedback text came from the on-device model (reportable AI content). */
data class DirectiveOutcome(val feedback: CommandFeedbackState, val modelWritten: Boolean)

/**
 * Free-text presidential directives: interpretation (deterministic filter, then the model), conversion into a
 * national project under the shared cap/funds rules, and the immediate stability/money/PP modifiers.
 */
class CommandDirector(private val aiGameMaster: AiGameMaster, private val projects: NationalProjectManager) {

    /** Blocks via runBlocking for the model's deadline: call off the UI thread. */
    fun execute(commandText: String, state: SimulationState, nationId: String): DirectiveOutcome {
        val context = CommandContext(techTier = state.techTier, nationId = nationId)
        val modelInterpreted = RealismFilter.screen(commandText, context.techTier, context.nationId) is FilterVerdict.NeedsInterpretation
        val result = runBlocking { aiGameMaster.interpretCommand(commandText, context) }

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

    private fun applyImmediateModifiers(result: CommandInterpretationResult, state: SimulationState) {
        val im = result.immediateModifiers
        state.stability = max(0.0, min(100.0, state.stability + im.stabilityDelta))
        state.money = max(0.0, state.money + im.moneyDelta)
        if (im.politicalPowerDelta != 0) CrisisDirector.adjustPoliticalPower(state, im.politicalPowerDelta.toDouble())
    }
}
