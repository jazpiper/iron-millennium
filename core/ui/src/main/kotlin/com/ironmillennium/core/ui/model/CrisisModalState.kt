package com.ironmillennium.core.ui.model

/**
 * UI State representations for View 3: Crisis Choice Dialog / Modal.
 * Strictly adheres to docs/UI_UX_SPEC.md §5.3 and docs/ARCHITECTURE.md §2.
 */

data class ModifierDiffChipState(
    val label: String,
    val deltaFormatted: String,
    val unit: String,
    val isPositive: Boolean
)

data class CrisisChoiceState(
    val choiceId: String,
    val optionKey: String, // e.g. "[선택지 A]"
    val label: String,
    val expectedImpact: String,
    val ministerQuip: String? = null,
    val isAffordable: Boolean = true,
    val costSummary: String = "",
    val diffChips: List<ModifierDiffChipState> = emptyList(),
    val rawModifiers: Map<String, Any> = emptyMap()
)

data class CrisisModalState(
    val eventId: String,
    val title: String,
    val category: String, // "경제 위기", "군사 충돌", "외교 위기", "사회", "기술"
    val defconLevel: Int = 3,
    val alertHeader: String = "긴급 국가안보 위기 경보 (CRISIS ALERT)",
    val description: String,
    val dateFormatted: String,
    val imageAssetPath: String? = null,
    val imageFallbackKey: String? = "fallback_general",
    val sfxCue: String? = "alarm_siren",
    val isBlackSwan: Boolean = false,
    val timeRemainingSeconds: Int = 20,
    val choices: List<CrisisChoiceState> = emptyList(),
    val selectedChoiceId: String? = null,
    val isResolved: Boolean = false,
    /** The cabinet's advisor debate (N4); empty until the modal is opened and the lines are settled. */
    val advisors: List<AdvisorLineState> = emptyList(),
    /** Why the crisis has no debate although it would hold one (advisor data missing or unreadable). */
    val advisorsUnavailable: String? = null
)
