package com.ironmillennium.core.ui.wireframe

import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.rules.DefconCalculator
import com.ironmillennium.core.ui.model.CrisisChoiceState
import com.ironmillennium.core.ui.model.CrisisModalState
import com.ironmillennium.core.ui.model.ModifierDiffChipState
import com.ironmillennium.core.ui.model.TurnClock
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Presenter that formats crisis events into high-tension visual modal states.
 * Strictly adheres to docs/UI_UX_SPEC.md §5.3 and docs/ARCHITECTURE.md §2.
 */
object CrisisModalPresenter {

    fun present(
        event: HistoricalEvent,
        state: SimulationState,
        selectedChoiceId: String? = null
    ): CrisisModalState {
        val dateFormatted = TurnClock.korean(state.turn)

        val baseDefcon = DefconCalculator.of(state)
        // A black swan raises the alert to at least DEFCON 2.
        val defcon = if (event.isBlackSwan) minOf(baseDefcon, 2) else baseDefcon

        val alertHeader = if (event.isBlackSwan) {
            "!! 비상 안보 비상사태 (BLACK SWAN EMERGENCY) !!"
        } else {
            "! 긴급 국가안보 위기 경보 (CRISIS ALERT) !"
        }

        val optionLetters = listOf("A", "B", "C", "D", "E")
        val choices = event.choices.mapIndexed { index, choice ->
            val letter = if (index < optionLetters.size) optionLetters[index] else "${index + 1}"
            val diffChips = buildDiffChips(choice.stateModifiers)

            val moneyReq = (choice.stateModifiers["money_delta"] as? Number)?.toDouble() ?: 0.0
            val ppReq = (choice.stateModifiers["political_power_delta"] as? Number)?.toInt() ?: 0
            val isAffordable = isAffordable(choice.stateModifiers, state)

            val costSummary = when {
                moneyReq < 0.0 && ppReq < 0 ->
                    String.format(Locale.US, "소모: 국고 %s | 정치력 %d PP", DashboardPresenter.formatCurrency(abs(moneyReq)), abs(ppReq))
                moneyReq < 0.0 ->
                    String.format(Locale.US, "소모: 국고 %s", DashboardPresenter.formatCurrency(abs(moneyReq)))
                ppReq < 0 ->
                    String.format(Locale.US, "소모: 정치력 %d PP", abs(ppReq))
                else -> "비용: 통상 행정 집행"
            }

            CrisisChoiceState(
                choiceId = choice.choiceId,
                optionKey = "[선택지 $letter]",
                label = choice.label,
                expectedImpact = choice.expectedImpact,
                ministerQuip = choice.ministerQuip ?: generateMinisterQuip(choice.choiceId, event.category),
                isAffordable = isAffordable,
                costSummary = costSummary,
                diffChips = diffChips,
                rawModifiers = choice.stateModifiers
            )
        }

        return CrisisModalState(
            eventId = event.id,
            title = event.title,
            category = event.category,
            defconLevel = defcon,
            alertHeader = alertHeader,
            description = event.description,
            dateFormatted = dateFormatted,
            imageAssetPath = event.imageAssetPath,
            imageFallbackKey = event.imageFallbackKey ?: "fallback_${event.category.lowercase()}",
            sfxCue = event.sfxCue ?: "alarm_siren",
            isBlackSwan = event.isBlackSwan,
            timeRemainingSeconds = 20,
            choices = choices,
            selectedChoiceId = selectedChoiceId,
            isResolved = selectedChoiceId != null
        )
    }

    /** A choice is affordable when the treasury and political power cover its negative money/PP deltas. */
    fun isAffordable(modifiers: Map<String, Any>, state: SimulationState): Boolean {
        val moneyReq = (modifiers["money_delta"] as? Number)?.toDouble() ?: 0.0
        val ppReq = (modifiers["political_power_delta"] as? Number)?.toInt() ?: 0
        return (moneyReq >= 0.0 || state.money >= abs(moneyReq)) &&
            (ppReq >= 0 || state.politicalPower >= abs(ppReq))
    }

    private fun buildDiffChips(modifiers: Map<String, Any>): List<ModifierDiffChipState> {
        val chips = mutableListOf<ModifierDiffChipState>()

        // Difficulty-scaled deltas are fractional; chips show them rounded.
        val stabDelta = (modifiers["stability_delta"] as? Number)?.toDouble()?.roundToInt() ?: 0
        if (stabDelta != 0) {
            chips.add(
                ModifierDiffChipState(
                    label = "안정도",
                    deltaFormatted = if (stabDelta > 0) "+$stabDelta" else "$stabDelta",
                    unit = "%",
                    isPositive = stabDelta > 0
                )
            )
        }

        val moneyDelta = (modifiers["money_delta"] as? Number)?.toDouble() ?: 0.0
        if (moneyDelta != 0.0) {
            val amountFormatted = DashboardPresenter.formatCurrency(abs(moneyDelta))
            val sign = if (moneyDelta > 0) "+" else "-"
            chips.add(
                ModifierDiffChipState(
                    label = "국고",
                    deltaFormatted = "$sign$amountFormatted",
                    unit = "",
                    isPositive = moneyDelta > 0
                )
            )
        }

        val ppDelta = (modifiers["political_power_delta"] as? Number)?.toInt() ?: 0
        if (ppDelta != 0) {
            chips.add(
                ModifierDiffChipState(
                    label = "정치력",
                    deltaFormatted = if (ppDelta > 0) "+$ppDelta" else "$ppDelta",
                    unit = " PP",
                    isPositive = ppDelta > 0
                )
            )
        }

        val opDelta = (modifiers["opinion_delta"] as? Number)?.toDouble()?.roundToInt() ?: 0
        if (opDelta != 0) {
            chips.add(
                ModifierDiffChipState(
                    label = "지지율",
                    deltaFormatted = if (opDelta > 0) "+$opDelta" else "$opDelta",
                    unit = "%",
                    isPositive = opDelta > 0
                )
            )
        }

        // Opposition pressure is a cost: a rise is shown as negative.
        val oppDelta = (modifiers["opposition_delta"] as? Number)?.toDouble()?.roundToInt() ?: 0
        if (oppDelta != 0) {
            chips.add(
                ModifierDiffChipState(
                    label = "야당 압력",
                    deltaFormatted = if (oppDelta > 0) "+$oppDelta" else "$oppDelta",
                    unit = "",
                    isPositive = oppDelta < 0
                )
            )
        }

        val milReadiness = (modifiers["military_readiness_delta"] as? Number)?.toInt() ?: 0
        if (milReadiness != 0) {
            chips.add(
                ModifierDiffChipState(
                    label = "군비태세",
                    deltaFormatted = if (milReadiness > 0) "+$milReadiness" else "$milReadiness",
                    unit = "%",
                    isPositive = milReadiness > 0
                )
            )
        }

        return chips
    }

    private fun generateMinisterQuip(_choiceId: String, category: String): String {
        return when (category) {
            "군사" -> "국방장관: \"결단이 늦어지면 전선 전술적 우위를 상실할 수 있습니다.\""
            "경제" -> "재정경제부: \"시장 신뢰 회복과 재정 건전성 사이의 최적 균형이 시급합니다.\""
            "외교" -> "외교통상부: \"우방국과의 공조 체제를 유지하면서 국익을 방어해야 합니다.\""
            "정치", "사회" -> "행정자치부: \"국민적 혼란을 최소화하고 헌정 질서를 수호해야 합니다.\""
            else -> "관계부처 실무위원회: \"즉각적인 행정 결재 및 예산 집행 준비를 마쳤습니다.\""
        }
    }
}
