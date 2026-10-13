package com.ironmillennium.core.engine.tech

import kotlin.math.exp

/**
 * Aggregated view of all active technology bonuses and flags.
 */
data class AggregatedTechModifiers(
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
    val highestTier: TechTier = TechTier.TIER_1,
    val completedCount: Int = 0,
    val specialActionFlags: Set<String> = emptySet()
)

/**
 * Pipeline to calculate and hook aggregated technology modifiers into simulation equations:
 * - Macroeconomic growth, trade balance, electronics production
 * - Military combat power, armor defense, air superiority
 * - Deterrence ratio and rival threat mitigation
 * - Scorecard evaluation
 */
object TechModifierPipeline {

    /**
     * Aggregates modifiers across all completed technologies plus repeatable research levels
     * (which leave [AggregatedTechModifiers.highestTier] and [AggregatedTechModifiers.completedCount] untouched).
     */
    fun aggregateModifiers(
        completedTechs: Set<String>,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES,
        repeatLevels: Map<Discipline, Int> = emptyMap()
    ): AggregatedTechModifiers {
        if (completedTechs.isEmpty() && repeatLevels.isEmpty()) return AggregatedTechModifiers()

        var gdpGrowth = 0.0
        var tradeBalance = 0L
        var electronics = 0
        var stability = 0
        var opinion = 0
        var combatEff = 0.0
        var armorDef = 0.0
        var airSup = 0.0
        var stealth = 0.0
        var cyberCap = 0
        var intelTier = 0
        var deterrence = 0.0
        var supply = 0
        var researchSpeed = 0.0
        var highestTier = TechTier.TIER_1
        val flags = mutableSetOf<String>()

        var validCount = 0
        for (techId in completedTechs) {
            val node = catalog[techId] ?: continue
            validCount++
            if (node.tier.level > highestTier.level) {
                highestTier = node.tier
            }
            val m = node.modifiers
            gdpGrowth += m.gdpGrowthBonus
            tradeBalance += m.monthlyTradeBalanceBonus
            electronics += m.monthlyElectronicsDelta
            stability += m.stabilityDelta
            opinion += m.publicOpinionDelta
            combatEff += m.combatEfficiencyBonus
            armorDef += m.armorDefenseBonus
            airSup += m.airSuperiorityBonus
            stealth += m.stealthFactorBonus
            cyberCap += m.cyberCapacityDelta
            intelTier += m.intelligenceTierDelta
            deterrence += m.deterrencePowerBonus
            supply += m.supplyLevelBonus
            researchSpeed += m.techResearchSpeedBonus
            flags.addAll(m.specialActionFlags)
        }
        for ((discipline, level) in repeatLevels) {
            if (level <= 0) continue
            val f = RepeatableResearch.cumulativeFactor(level)
            val m = RepeatableResearch.LEVEL_ONE_EFFECT.getValue(discipline)
            gdpGrowth += m.gdpGrowthBonus * f
            combatEff += m.combatEfficiencyBonus * f
            armorDef += m.armorDefenseBonus * f
            airSup += m.airSuperiorityBonus * f
        }

        return AggregatedTechModifiers(
            gdpGrowthBonus = gdpGrowth,
            monthlyTradeBalanceBonus = tradeBalance,
            monthlyElectronicsDelta = electronics,
            stabilityDelta = stability,
            publicOpinionDelta = opinion,
            combatEfficiencyBonus = combatEff,
            armorDefenseBonus = armorDef,
            airSuperiorityBonus = airSup,
            stealthFactorBonus = stealth,
            cyberCapacityDelta = cyberCap,
            intelligenceTierDelta = intelTier,
            deterrencePowerBonus = deterrence,
            supplyLevelBonus = supply,
            techResearchSpeedBonus = researchSpeed,
            highestTier = highestTier,
            completedCount = validCount,
            specialActionFlags = flags
        )
    }

    /**
     * Integrates tech modifiers and crowding out drag into monthly GDP growth,
     * maintaining strict invariant [-0.015, 0.008]. Tech bonus and drag are annual rates (÷12), as in the engine.
     */
    fun calculateEffectiveGdpGrowth(
        baseMonthlyGdpGrowth: Double,
        completedTechs: Set<String>,
        crowdingOutDrag: Double = 0.0,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Double = calculateEffectiveGdpGrowth(baseMonthlyGdpGrowth, aggregateModifiers(completedTechs, catalog), crowdingOutDrag)

    fun calculateEffectiveGdpGrowth(
        baseMonthlyGdpGrowth: Double,
        mods: AggregatedTechModifiers,
        crowdingOutDrag: Double = 0.0
    ): Double {
        val net = baseMonthlyGdpGrowth + (mods.gdpGrowthBonus + crowdingOutDrag) / 12.0
        return net.coerceIn(-0.015, 0.008)
    }

    /**
     * Calculates effective trade balance surplus/deficit including tech IT export modifiers.
     */
    fun calculateEffectiveTradeBalance(
        baseTradeBalance: Double,
        completedTechs: Set<String>,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Double = calculateEffectiveTradeBalance(baseTradeBalance, aggregateModifiers(completedTechs, catalog))

    fun calculateEffectiveTradeBalance(baseTradeBalance: Double, mods: AggregatedTechModifiers): Double =
        baseTradeBalance + mods.monthlyTradeBalanceBonus

    /**
     * Calculates combat power augmented by combat efficiency bonuses.
     */
    fun calculateCombatPowerWithTech(
        rawPower: Double,
        techTier: Int,
        completedTechs: Set<String>,
        supplyLevel: Double,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Double = calculateCombatPowerWithTech(rawPower, techTier, aggregateModifiers(completedTechs, catalog), supplyLevel)

    fun calculateCombatPowerWithTech(
        rawPower: Double,
        techTier: Int,
        mods: AggregatedTechModifiers,
        supplyLevel: Double
    ): Double {
        val techBonus = 1.0 + 0.15 * techTier + mods.combatEfficiencyBonus
        val fSupply = 1.0 / (1.0 + exp(-0.08 * (supplyLevel.coerceIn(0.0, 100.0) - 45.0)))
        return rawPower * techBonus * fSupply
    }

    /**
     * Calculates armor defense multiplier for army formations.
     */
    fun calculateArmorDefenseMultiplier(
        completedTechs: Set<String>,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Double = calculateArmorDefenseMultiplier(aggregateModifiers(completedTechs, catalog))

    fun calculateArmorDefenseMultiplier(mods: AggregatedTechModifiers): Double = 1.0 + mods.armorDefenseBonus

    /**
     * Calculates effective combat power for deterrence purposes including standoff weapon bonuses.
     */
    fun calculateEffectiveDeterrencePower(
        combatPower: Double,
        completedTechs: Set<String>,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Double = calculateEffectiveDeterrencePower(combatPower, aggregateModifiers(completedTechs, catalog))

    fun calculateEffectiveDeterrencePower(combatPower: Double, mods: AggregatedTechModifiers): Double =
        combatPower + mods.deterrencePowerBonus

    /**
     * Evaluates deterrence ratio D_t = (EffectiveCP + Allies * 900 * Relations/100) / RTI.
     */
    fun calculateDeterrenceRatio(
        combatPower: Double,
        alliesCount: Int,
        bilateralRelations: Double,
        rivalThreat: Double,
        completedTechs: Set<String>,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Double = calculateDeterrenceRatio(
        combatPower, alliesCount, bilateralRelations, rivalThreat, aggregateModifiers(completedTechs, catalog)
    )

    fun calculateDeterrenceRatio(
        combatPower: Double,
        alliesCount: Int,
        bilateralRelations: Double,
        rivalThreat: Double,
        mods: AggregatedTechModifiers
    ): Double {
        val effectiveCp = calculateEffectiveDeterrencePower(combatPower, mods)
        val alliesBonus = alliesCount * 900.0 * (bilateralRelations.coerceIn(0.0, 100.0) / 100.0)
        return if (rivalThreat <= 0.0) 1.0 else (effectiveCp + alliesBonus) / rivalThreat
    }

    /**
     * Evaluates scorecard tech score: clamp(30 * Tier + 10 * Count, 0, 150).
     */
    fun calculateTechScorecardPoints(
        completedTechs: Set<String>,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Double = calculateTechScorecardPoints(aggregateModifiers(completedTechs, catalog))

    fun calculateTechScorecardPoints(mods: AggregatedTechModifiers): Double {
        val raw = 30.0 * mods.highestTier.level + 10.0 * mods.completedCount
        return raw.coerceIn(0.0, 150.0)
    }
}
