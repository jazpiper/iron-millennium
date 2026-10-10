package com.ironmillennium.core.engine.tech

/**
 * Resource and fiscal costs required to research a technology node.
 */
data class TechCosts(
    val moneyUsd: Long,
    val electronics: Int = 0,
    val rareEarth: Int = 0,
    val steel: Int = 0,
    val politicalPower: Int = 0
) {
    init {
        require(moneyUsd >= 0) { "Money cost must be non-negative: $moneyUsd" }
        require(electronics >= 0) { "Electronics cost must be non-negative: $electronics" }
        require(rareEarth >= 0) { "Rare earth cost must be non-negative: $rareEarth" }
        require(steel >= 0) { "Steel cost must be non-negative: $steel" }
        require(politicalPower >= 0) { "Political power cost must be non-negative: $politicalPower" }
    }
}

/**
 * Permanent modifiers and strategic capability flags unlocked upon tech completion.
 */
data class TechModifiers(
    val gdpGrowthBonus: Double = 0.0,
    val monthlyTradeBalanceBonus: Long = 0L,
    val monthlyElectronicsDelta: Int = 0,
    val stabilityDelta: Int = 0,
    val publicOpinionDelta: Int = 0,
    val combatEfficiencyBonus: Double = 0.0,
    val armorDefenseBonus: Double = 0.0,
    val airSuperiorityBonus: Double = 0.0,
    val stealthFactorBonus: Double = 0.0,
    val cyberCapacityDelta: Int = 0,
    val intelligenceTierDelta: Int = 0,
    val deterrencePowerBonus: Double = 0.0,
    val supplyLevelBonus: Int = 0,
    val techResearchSpeedBonus: Double = 0.0,
    val unlocksResearchSlot: Boolean = false,
    val specialActionFlags: List<String> = emptyList()
)

/**
 * Canonical node definition in the 44-node Technology Tree DAG.
 */
data class TechNode(
    val id: String,
    val discipline: Discipline,
    val tier: TechTier,
    val nameKo: String,
    val nameEn: String,
    val description: String,
    val prerequisites: List<String> = emptyList(),
    val costs: TechCosts,
    val baseDurationMonths: Int,
    val modifiers: TechModifiers = TechModifiers()
) {
    init {
        require(id.isNotBlank()) { "Tech id cannot be blank" }
        require(baseDurationMonths > 0) { "Base duration must be positive: $baseDurationMonths" }
    }

    val costMoneyUsd: Long get() = costs.moneyUsd
    val costElectronics: Int get() = costs.electronics
    val costRareEarth: Int get() = costs.rareEarth
    val costSteel: Int get() = costs.steel
    val costPoliticalPower: Int get() = costs.politicalPower
}
