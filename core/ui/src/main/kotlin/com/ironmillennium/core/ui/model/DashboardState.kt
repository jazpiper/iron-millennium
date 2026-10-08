package com.ironmillennium.core.ui.model

/**
 * UI State representations for the Bunker Situation Room Dashboard
 * Conforms to docs/UI_UX_SPEC.md §4.
 */

data class DashboardHeaderState(
    val year: Int,
    val month: Int,
    val turn: Int,
    val maxTurns: Int = 120,
    val dateFormatted: String,
    val defcon: Int,
    val treasuryDisplay: String,
    val stability: Double,
    val publicOpinion: Double,
    val politicalPower: Double
)

data class ResourceGaugeState(
    val id: String,
    val name: String,
    val stockpile: Double,
    val monthlyDelta: Double,
    val isDeficit: Boolean,
    val statusLabel: String
)

data class CrisisChoiceItem(
    val choiceId: String,
    val label: String,
    val expectedImpact: String,
    val isAffordable: Boolean,
    val costSummary: String,
    val stateModifiers: Map<String, Any>
)

data class ActiveCrisisDisplay(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val choices: List<CrisisChoiceItem>,
    val imageAssetPath: String,
    val fallbackKey: String,
    val sfxCue: String
)

data class MinistrySummary(
    val ministryName: String,
    val keyMetric: String,
    val statusText: String,
    val alertLevel: String // "NORMAL", "WARNING", "CRITICAL"
)

data class DashboardUiState(
    val header: DashboardHeaderState,
    val resources: List<ResourceGaugeState>,
    val activeCrisis: ActiveCrisisDisplay?,
    val ministries: List<MinistrySummary>,
    val screenAlertMode: String // "NORMAL", "AMBER_WARNING", "DEFCON_RED"
)
