package com.ironmillennium.core.ui.model

/**
 * UI State representations for View 2: Monthly Confidential Intelligence Briefing Report.
 * Strictly adheres to docs/UI_UX_SPEC.md §5.2 and docs/ARCHITECTURE.md §2.
 */
data class BriefingReportState(
    val folderCode: String,
    val title: String = "국가안전보장회의(NSC) 월간 종합 정세 평가",
    val classificationLabel: String = "TOP SECRET // EYES ONLY",
    val dateFormatted: String,
    val turnNumber: Int,
    val worldNews: String,
    val previousTurnAudit: String,
    val betrayalHazardWarning: String? = null,
    val personaSeed: String = "[SEED:P1_CYNIC]",
    val personaDisplayName: String = "풍자적 냉소주의자",
    val personaTone: String = "부처 간 이기주의와 현실적 딜레마를 가감 없이 비판하는 시각",
    val isSigned: Boolean = false,
    val streamingCharCount: Int = 0,
    val isStreamingComplete: Boolean = true,
    /** True when world news / evaluation came from the on-device model rather than the template path. */
    val isAiGenerated: Boolean = false,
    val sealLabel: String = "대한민국 (KOR)"
)
