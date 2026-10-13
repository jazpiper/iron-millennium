package com.ironmillennium.core.ui.wireframe

import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.model.BriefingReportState
import com.ironmillennium.core.ui.model.TurnClock
import java.util.Locale

/**
 * Presenter that formats monthly confidential briefing dossiers for View 2.
 * Strictly adheres to docs/UI_UX_SPEC.md §5.2 and docs/ARCHITECTURE.md §2.
 */
object BriefingReportPresenter {

    fun present(
        state: SimulationState,
        report: TurnNarrativeReport?,
        persona: AiPersona = AiPersona.SATIRICAL_CYNIC,
        isSigned: Boolean = false,
        betrayalAlert: String? = null,
        scheduledEventNews: String? = null,
        lastActionSummary: String? = null,
        isAiGenerated: Boolean = false,
        sealLabel: String = "대한민국 (KOR)"
    ): BriefingReportState {
        val (year, month) = TurnClock.yearMonth(state.turn)
        val dateFormatted = TurnClock.korean(state.turn)
        val folderCode = String.format(Locale.US, "NSC-%04d-%02d-CONFIDENTIAL", year, month)

        val defaultWorldNews = if (report != null && report.worldNews.isNotBlank()) {
            report.worldNews
        } else if (!scheduledEventNews.isNullOrBlank()) {
            scheduledEventNews
        } else {
            getDefaultWorldNewsForTurn(year, month, state.turn)
        }

        val baseAudit = if (report != null && report.previousTurnEvaluation.isNotBlank()) {
            report.previousTurnEvaluation
        } else {
            getDefaultAudit(state)
        }

        val finalAudit = if (!lastActionSummary.isNullOrBlank()) {
            "$baseAudit\n$lastActionSummary"
        } else {
            baseAudit
        }

        // Evaluate Betrayal Hazard Index (BHI) warning
        val warning = betrayalAlert ?: report?.betrayalAlert ?: when {
            state.deterrenceGapMonths >= 10 ->
                "기밀 감청 경보: 억제력 격차 장기화로 우방국 외교 당국의 이탈 및 방위 공약 철회 징후 포착."
            state.bilateralRelations < 20.0 ->
                "외교 동향 경보: 핵심 동맹국과의 신뢰도가 위험 수위로 저하되었습니다."
            else -> null
        }

        return BriefingReportState(
            folderCode = folderCode,
            title = "국가안전보장회의(NSC) 월간 종합 정세 평가",
            classificationLabel = "TOP SECRET // EYES ONLY",
            dateFormatted = dateFormatted,
            turnNumber = state.turn,
            worldNews = defaultWorldNews,
            previousTurnAudit = finalAudit,
            betrayalHazardWarning = warning,
            personaSeed = persona.seedTag,
            personaDisplayName = persona.displayName,
            personaTone = persona.toneDescription,
            isSigned = isSigned,
            streamingCharCount = defaultWorldNews.length,
            isStreamingComplete = true,
            isAiGenerated = isAiGenerated,
            sealLabel = sealLabel
        )
    }

    /** Template world news used when neither an AI report nor a scheduled event supplies one. */
    fun defaultWorldNewsForTurn(turn: Int): String =
        getDefaultWorldNewsForTurn(TurnClock.year(turn), TurnClock.month(turn), turn)

    private fun getDefaultWorldNewsForTurn(year: Int, month: Int, turn: Int): String {
        return when (turn) {
            1 -> "2000년 1월 1일 자정, 전 세계가 우려했던 Y2K 밀레니엄 버그 대혼란은 선제적 전산망 보수로 무사히 넘겼습니다. 그러나 글로벌 IT 벤처 열풍 속에서 막대한 자금이 나스닥과 코스닥으로 유입되며 신자유주의적 금융화와 산업 체질 전환의 중대한 기로에 섰습니다."
            3 -> "2000년 3월, 미국 나스닥 기술주 지수가 역사적 고점(5,048pt)을 찍은 후 급격한 조정 국면에 진입했습니다. 닷컴 버블 붕괴 우려가 고조되며 아시아 신흥국 금융시장에도 긴장감이 고조되고 있습니다."
            6 -> "2000년 6월, 평양에서 역사적인 제1차 남북정상회담이 성사되어 6·15 남북공동선언이 발표되었습니다. 한반도 군사적 긴장이 완화되고 화해 협력의 새로운 지평이 열리고 있습니다."
            21 -> "2001년 9월 11일, 미국 뉴욕 세계무역센터와 국방부 펜타곤에 대한 미증유의 9·11 테러가 발생했습니다. 부시 미 행정부는 '테러와의 전쟁'을 선포하고 글로벌 안보 질서가 급변하고 있습니다."
            else -> "${year}년 ${month}월, 국제 정세는 다극화된 이해관계와 경제적 불확실성 속에서 긴박하게 전개되고 있습니다. 주변 강대국들의 군비 경쟁과 자원 외교가 격화되는 가운데 국정 최고 통치권자의 냉철한 전략적 판단이 요구됩니다."
        }
    }

    private fun getDefaultAudit(state: SimulationState): String {
        val gdpB = state.gdp / 1e9
        val debtB = state.debt / 1e9
        return String.format(
            Locale.US,
            "전월 통치 행정 사후 감사: 명목 GDP $%.1fB, 국가 채무 $%.1fB (부채비율 %.1f%%). 국정 지지율 %.1f%% 및 국내 안정도 %.1f%% 기록. 군사 보급태세는 %.0f%% 수준으로 유지 중입니다.",
            gdpB, debtB, (state.debt / state.gdp) * 100, state.publicOpinion, state.stability, state.supplyLevel
        )
    }
}
