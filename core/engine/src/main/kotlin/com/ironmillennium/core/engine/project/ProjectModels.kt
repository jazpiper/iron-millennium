package com.ironmillennium.core.engine.project

enum class ProjectDiscipline(val code: String, val displayName: String) {
    MIL("MIL", "Military & Defense"),
    IT("IT", "Information & Cyber"),
    MAT("MAT", "Advanced Materials & Manufacturing"),
    AERO("AERO", "Aerospace & Satellites"),
    INFRA("INFRA", "National Transportation & Infrastructure"),
    ENERGY("ENERGY", "Strategic Energy & Nuclear"),
    ECON("ECON", "Economy & Financial Markets"),
    SOCIAL("SOCIAL", "Public Health & Biodefense")
}

data class ProjectRewards(
    val stabilityDelta: Double = 0.0,
    val publicOpinionDelta: Double = 0.0,
    val gdpGrowthAnnualDelta: Double = 0.0,
    val combatPowerDelta: Double = 0.0,
    val supplyLevelDelta: Double = 0.0,
    val deterrenceRatioDelta: Double = 0.0,
    val cyberTierDelta: Int = 0,
    val unlockedTechsDelta: Int = 0,
    val industrialTierDelta: Int = 0,
    val baseOilProductionDelta: Double = 0.0,
    val baseElectronicsProductionDelta: Double = 0.0,
    val oilStockpileDelta: Double = 0.0,
    val annualTradeBalanceDelta: Double = 0.0,
    val unlockedUnits: List<String> = emptyList(),
    val bonusUnits: Map<String, Int> = emptyMap(),
    val eventFlag: String? = null,
    val description: String = ""
)

data class CanonicalNationalProject(
    val id: String,
    val name: String,
    val discipline: ProjectDiscipline,
    val durationMonths: Int,
    val monthlyCost: Double,
    val requiredTier: Int,
    val treasuryRefundRate: Double = 0.0,
    val politicalPowerRefundRate: Double = 0.50,
    val rewards: ProjectRewards,
    val description: String = ""
)

data class NationalProjectInstance(
    val project: CanonicalNationalProject,
    // Setters stay public only because app e2e tests still mutate them directly; prefer advanceMonth().
    var progressMonths: Int = 0,
    var remainingMonths: Int = project.durationMonths,
    var isPaused: Boolean = false
) {
    val isComplete: Boolean
        get() = remainingMonths <= 0

    /** Advances one month of construction unless paused or already complete. */
    fun advanceMonth() {
        if (isPaused || isComplete) return
        progressMonths += 1
        remainingMonths -= 1
    }

    val progressPercent: Int
        get() = if (project.durationMonths > 0) {
            (((project.durationMonths - remainingMonths) * 100) / project.durationMonths).coerceIn(0, 100)
        } else 100
}
