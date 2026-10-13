package com.ironmillennium.core.engine.tech

import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Post-Tier-4 repeatable research, one track per discipline (EXTENDED_RULE_PLAN §3.2, A5).
 *
 * A track opens in the extended era (turn > Tier 4's last turn) once every Tier 4 node of its discipline is done.
 * Level N costs the discipline's average Tier 4 node × [COST_GROWTH]^(N-1) over the same average duration, and adds
 * [EFFECT_DECAY]^(N-1) of the level-1 effect, so a track's total effect stays below 1/(1-[EFFECT_DECAY]) × level 1.
 */
object RepeatableResearch {

    const val ID_PREFIX = "tech_repeat_"
    const val COST_GROWTH = 1.25
    const val EFFECT_DECAY = 0.8

    /** Level-1 effect per discipline; GDP terms are annual rates like the catalog's, summing to 0.002 (ceiling 0.010). */
    val LEVEL_ONE_EFFECT: Map<Discipline, TechModifiers> = mapOf(
        Discipline.MIL to TechModifiers(gdpGrowthBonus = 0.0003, combatEfficiencyBonus = 0.02),
        Discipline.IT to TechModifiers(gdpGrowthBonus = 0.0008),
        Discipline.MAT to TechModifiers(gdpGrowthBonus = 0.0006, armorDefenseBonus = 0.02),
        Discipline.AERO to TechModifiers(gdpGrowthBonus = 0.0003, airSuperiorityBonus = 0.02)
    )

    fun idOf(discipline: Discipline): String = ID_PREFIX + discipline.code.lowercase()

    fun disciplineOf(techId: String): Discipline? = Discipline.values().firstOrNull { idOf(it) == techId }

    fun isUnlocked(discipline: Discipline, completedTechs: Set<String>, turn: Int, nodes: Map<String, TechNode>): Boolean =
        turn > TechTier.TIER_4.turnsRange.last &&
            nodes.values.filter { it.discipline == discipline && it.tier == TechTier.TIER_4 }
                .let { tier4 -> tier4.isNotEmpty() && tier4.all { it.id in completedTechs } }

    /** Synthetic node for researching [level] (1-based) of [discipline]'s track; its modifiers stay empty (see [cumulativeFactor]). */
    fun nodeFor(discipline: Discipline, level: Int, nodes: Map<String, TechNode>): TechNode {
        val tier4 = nodes.values.filter { it.discipline == discipline && it.tier == TechTier.TIER_4 }
        val scale = COST_GROWTH.pow(level - 1)
        return TechNode(
            id = idOf(discipline),
            discipline = discipline,
            tier = TechTier.TIER_4,
            nameKo = "${discipline.code} 연구 반복 Lv.$level",
            nameEn = "${discipline.code} Repeatable Research Lv.$level",
            description = "Tier 4 이후 ${discipline.displayNameKo} 분야 반복 연구",
            costs = TechCosts(
                moneyUsd = (tier4.map { it.costMoneyUsd.toDouble() }.average() * scale).roundToLong(),
                electronics = (tier4.map { it.costElectronics }.average() * scale).roundToInt(),
                rareEarth = (tier4.map { it.costRareEarth }.average() * scale).roundToInt(),
                steel = (tier4.map { it.costSteel }.average() * scale).roundToInt()
            ),
            baseDurationMonths = tier4.map { it.baseDurationMonths }.average().roundToInt()
        )
    }

    /** Sum of level-1 multiples over [level] completed levels: (1 - d^L) / (1 - d). */
    fun cumulativeFactor(level: Int): Double = (1.0 - EFFECT_DECAY.pow(level)) / (1.0 - EFFECT_DECAY)
}
