package com.ironmillennium.core.ui.compose

import com.ironmillennium.core.ui.model.*

/**
 * Presentation contracts for the 4 core screens specified in docs/ARCHITECTURE.md §2
 * and docs/UI_UX_SPEC.md §5. Designed for 1-to-1 binding with Jetpack Compose composables
 * or desktop UI renderers.
 */

/**
 * Screen 1 Contract: National Dashboard Screen (docs/UI_UX_SPEC.md §5.1)
 */
interface NationalDashboardViewContract {
    fun render(state: DashboardUiState)
    fun setOnOpenBriefingListener(listener: () -> Unit)
    fun setOnOpenCabinetListener(listener: () -> Unit)
    fun setOnEndTurnListener(listener: () -> Unit)
}

/**
 * Screen 2 Contract: Monthly Confidential Intelligence Briefing Report (docs/UI_UX_SPEC.md §5.2)
 */
interface ClassifiedBriefingViewContract {
    fun render(state: BriefingReportState)
    fun setOnSignAndDismissListener(listener: () -> Unit)
    fun setOnReturnToDashboardListener(listener: () -> Unit)
}

/**
 * Screen 3 Contract: Crisis Choice Dialog / Modal (docs/UI_UX_SPEC.md §5.3)
 */
interface CrisisChoiceModalContract {
    fun render(state: CrisisModalState)
    fun setOnChoiceSelectedListener(listener: (choiceId: String) -> Unit)
    fun setOnDismissListener(listener: () -> Unit)
}

/**
 * Screen 4 Contract: Ministry Council & Command Console (docs/UI_UX_SPEC.md §5.4)
 */
interface MinistryCouncilViewContract {
    fun render(state: CommandConsoleState)
    fun setOnSelectMinistryListener(listener: (ministryKey: String) -> Unit)
    fun setOnSubmitCommandListener(listener: (commandText: String) -> Unit)
    fun setOnUpdatePolicyListener(listener: (policy: PolicyAdjustmentState) -> Unit)
    fun setOnReturnToDashboardListener(listener: () -> Unit)
}
