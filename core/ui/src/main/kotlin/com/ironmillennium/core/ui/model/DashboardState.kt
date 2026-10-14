package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.Difficulty

/**
 * UI State representations for the Bunker Situation Room Dashboard
 * Conforms to docs/UI_UX_SPEC.md §4 & §5.1.
 */

data class DashboardHeaderState(
    val year: Int,
    val month: Int,
    val turn: Int,
    val dateFormatted: String,
    val defcon: Int,
    val treasuryDisplay: String,
    val stability: Double,
    val publicOpinion: Double,
    val politicalPower: Double,
    val nationId: String = "KOR",
    val nationName: String = "대한민국",
    val leaderName: String = "김대중",
    val governmentLabel: String = "민주주의",
    /** Ruling government's leaning label (온건/중도/강경); null when the caller has no leader profile. */
    val leaderLeaning: String? = null,
    val theaterLabel: String = "동아시아",
    val difficulty: Difficulty = Difficulty.NORMAL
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

data class MacroIndicatorsState(
    val gdpDisplay: String = "$570.0B",
    val monthlyGrowthFormatted: String = "+0.45%",
    val annualizedGrowthFormatted: String = "+5.4%",
    val inflationFormatted: String = "2.8%",
    val unemploymentFormatted: String = "4.1%",
    val nationalDebtDisplay: String = "$105.5B",
    val debtToGdpRatioFormatted: String = "18.5%"
)

data class MilitaryPostureState(
    val combatPowerFormatted: String = "2,450 CP",
    val supplyLevelFormatted: String = "90%",
    val totalManpowerFormatted: String = "520,000",
    val isAtWar: Boolean = false,
    val warMonths: Int = 0,
    val casualtiesTurn: Int = 0,
    val totalCasualties: Int = 0,
    val armisticePressureFormatted: String = "0.0 / 100",
    val activeDoctrine: String = "MANEUVER"
)

data class DiplomaticPostureState(
    val alliesCount: Int = 2,
    val bilateralRelationsFormatted: String = "+65.0",
    val rivalThreatFormatted: String = "7,500 RTI",
    val deterrenceRatioFormatted: String = "1.35x",
    val coercionRiskFormatted: String = "0.0%",
    val lastCoercionEvent: String = ""
)

data class DashboardUiState(
    val header: DashboardHeaderState,
    val resources: List<ResourceGaugeState>,
    val activeCrisis: ActiveCrisisDisplay?,
    val ministries: List<MinistrySummary>,
    val screenAlertMode: String, // "NORMAL", "AMBER_WARNING", "DEFCON_RED", "RED_ALERT_STEADY"
    val macro: MacroIndicatorsState = MacroIndicatorsState(),
    val military: MilitaryPostureState = MilitaryPostureState(),
    val diplomacy: DiplomaticPostureState = DiplomaticPostureState()
)
