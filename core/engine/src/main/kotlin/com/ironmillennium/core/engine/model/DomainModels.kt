package com.ironmillennium.core.engine.model

import com.ironmillennium.core.engine.rules.SimulationConstants
import java.util.Collections

enum class Act(val displayName: String) {
    ACT_1_FRAGILE_DAWN("Act 1: The Fragile Dawn (T1~36, 2000.01-2002.12)"),
    ACT_2_IMPERIAL_OVERSTRETCH("Act 2: Imperial Overstretch (T37~72, 2003.01-2005.12)"),
    ACT_3_GREAT_UNRAVELING("Act 3: The Great Unraveling (T73~104, 2006.01-2008.08)"),
    ACT_4_CRUCIBLE_OF_HEGEMONY("Act 4: Crucible of Hegemony (T105~120, 2008.09-2009.12)"),
    /** Extended reign past the campaign; has no act checkpoint slot. */
    EXTENDED("Act 5: 대체 역사 (T121~, 2010.01-)")
}

enum class TacticalDoctrine {
    MANEUVER,
    FIREPOWER,
    SPECIAL_OPS,
    DEEP_DEFENSE
}

enum class HistoryGrade {
    S, A, B, C, D
}

data class UnitArchetype(
    val code: String,
    val name: String,
    val category: String,
    val baseStr: Double,
    val manpower: Int,
    val monthlyCost: Double,
    val oilUpkeep: Double,
    val steelUpkeep: Double,
    val elecUpkeep: Double,
    val rareUpkeep: Double,
    val mobility: Int,
    val description: String
)

object UnitRegistry {
    val REGISTRY: Map<String, UnitArchetype> = mapOf(
        "INFANTRY_DIV" to UnitArchetype(
            code = "INFANTRY_DIV", name = "Infantry Division", category = "Land",
            baseStr = 100.0, manpower = 14000, monthlyCost = 12000000.0,
            oilUpkeep = 1.0, steelUpkeep = 1.0, elecUpkeep = 0.0, rareUpkeep = 0.0,
            mobility = 2, description = "Rugged defense and urban fortifications"
        ),
        "MECHANIZED_DIV" to UnitArchetype(
            code = "MECHANIZED_DIV", name = "Mechanized Infantry Division", category = "Land",
            baseStr = 180.0, manpower = 12000, monthlyCost = 18000000.0,
            oilUpkeep = 2.5, steelUpkeep = 2.0, elecUpkeep = 0.5, rareUpkeep = 0.0,
            mobility = 4, description = "Balanced firepower and rapid tactical maneuver"
        ),
        "ARMORED_DIV" to UnitArchetype(
            code = "ARMORED_DIV", name = "Armored Division", category = "Land",
            baseStr = 240.0, manpower = 10000, monthlyCost = 25000000.0,
            oilUpkeep = 4.0, steelUpkeep = 3.5, elecUpkeep = 1.0, rareUpkeep = 0.0,
            mobility = 5, description = "Main spearhead breakthrough formation"
        ),
        "AIR_ASSAULT_BGD" to UnitArchetype(
            code = "AIR_ASSAULT_BGD", name = "Air Assault / Airborne Brigade", category = "Land",
            baseStr = 130.0, manpower = 5000, monthlyCost = 15000000.0,
            oilUpkeep = 2.0, steelUpkeep = 0.0, elecUpkeep = 1.0, rareUpkeep = 0.5,
            mobility = 5, description = "Vertical envelopment and rapid behind-lines shock"
        ),
        "MARINE_BGD" to UnitArchetype(
            code = "MARINE_BGD", name = "Marine Expeditionary Brigade", category = "Land",
            baseStr = 140.0, manpower = 6500, monthlyCost = 16000000.0,
            oilUpkeep = 2.0, steelUpkeep = 1.5, elecUpkeep = 0.5, rareUpkeep = 0.0,
            mobility = 4, description = "Amphibious assault and littoral littoral footholds"
        ),
        "CARRIER_STRIKE_GROUP" to UnitArchetype(
            code = "CARRIER_STRIKE_GROUP", name = "Carrier Strike Group (CSG)", category = "Sea",
            baseStr = 450.0, manpower = 7500, monthlyCost = 65000000.0,
            oilUpkeep = 8.0, steelUpkeep = 5.0, elecUpkeep = 3.0, rareUpkeep = 1.5,
            mobility = 4, description = "Global expeditionary power projection & ASR bonus"
        ),
        "SURFACE_ACTION_GROUP" to UnitArchetype(
            code = "SURFACE_ACTION_GROUP", name = "Surface Action Group (SAG)", category = "Sea",
            baseStr = 280.0, manpower = 3200, monthlyCost = 35000000.0,
            oilUpkeep = 4.5, steelUpkeep = 3.5, elecUpkeep = 2.0, rareUpkeep = 0.0,
            mobility = 4, description = "Fleet air defense umbrella & Tomahawk salvo delivery"
        ),
        "SUBMARINE_SQUADRON" to UnitArchetype(
            code = "SUBMARINE_SQUADRON", name = "Attack Submarine Squadron (SSN)", category = "Sea",
            baseStr = 220.0, manpower = 800, monthlyCost = 28000000.0,
            oilUpkeep = 1.5, steelUpkeep = 2.0, elecUpkeep = 2.0, rareUpkeep = 0.0,
            mobility = 3, description = "Stealth sea interdiction & carrier hunter-killer"
        ),
        "AIR_SUPERIORITY_WING" to UnitArchetype(
            code = "AIR_SUPERIORITY_WING", name = "Air Superiority Fighter Wing", category = "Air",
            baseStr = 200.0, manpower = 1800, monthlyCost = 30000000.0,
            oilUpkeep = 4.0, steelUpkeep = 0.0, elecUpkeep = 2.5, rareUpkeep = 1.0,
            mobility = 5, description = "Dominance fighter formation (F-15 / Su-27 / Eurofighter)"
        ),
        "STEALTH_STRIKE_WING" to UnitArchetype(
            code = "STEALTH_STRIKE_WING", name = "Stealth Strike Wing", category = "Air",
            baseStr = 320.0, manpower = 1200, monthlyCost = 55000000.0,
            oilUpkeep = 3.5, steelUpkeep = 0.0, elecUpkeep = 4.0, rareUpkeep = 2.5,
            mobility = 5, description = "Deep penetration precision strikes against C4ISR"
        ),
        "MARITIME_PATROL_WING" to UnitArchetype(
            code = "MARITIME_PATROL_WING", name = "Maritime Patrol / ASW Wing", category = "Air",
            baseStr = 110.0, manpower = 1000, monthlyCost = 18000000.0,
            oilUpkeep = 2.5, steelUpkeep = 0.0, elecUpkeep = 2.5, rareUpkeep = 0.5,
            mobility = 4, description = "Submarine detection, surveillance, and coastal mining"
        ),
        "STRATEGIC_BOMBER_WING" to UnitArchetype(
            code = "STRATEGIC_BOMBER_WING", name = "Strategic Bomber Wing", category = "Air",
            baseStr = 300.0, manpower = 2200, monthlyCost = 48000000.0,
            oilUpkeep = 6.0, steelUpkeep = 2.5, elecUpkeep = 2.0, rareUpkeep = 0.0,
            mobility = 5, description = "Heavy infrastructure standoff bombing platform"
        ),
        "SPECIAL_FORCES_BGD" to UnitArchetype(
            code = "SPECIAL_FORCES_BGD", name = "Special Operations Brigade (SOF)", category = "Asymmetric",
            baseStr = 150.0, manpower = 2500, monthlyCost = 14000000.0,
            oilUpkeep = 0.5, steelUpkeep = 0.0, elecUpkeep = 1.5, rareUpkeep = 0.5,
            mobility = 5, description = "Behind-the-lines sabotage, reconnaissance, and strike"
        ),
        "CYBER_OFFENSIVE_UNIT" to UnitArchetype(
            code = "CYBER_OFFENSIVE_UNIT", name = "Cyber Warfare Unit", category = "Asymmetric",
            baseStr = 120.0, manpower = 500, monthlyCost = 10000000.0,
            oilUpkeep = 0.0, steelUpkeep = 0.0, elecUpkeep = 3.0, rareUpkeep = 1.0,
            mobility = 5, description = "C4ISR disruption and integrated air defense paralysis"
        ),
        "BMD_AIR_DEFENSE_BGD" to UnitArchetype(
            code = "BMD_AIR_DEFENSE_BGD", name = "Integrated BMD / Air Defense Brigade", category = "Asymmetric",
            baseStr = 160.0, manpower = 1500, monthlyCost = 22000000.0,
            oilUpkeep = 0.0, steelUpkeep = 2.0, elecUpkeep = 3.5, rareUpkeep = 1.5,
            mobility = 1, description = "Theater ballistic missile defense and anti-access umbrella"
        )
    )

    /** Units that require a national project unlock unless already fielded in the starting order of battle. */
    val PROJECT_GATED_UNITS: Set<String> = setOf("STEALTH_STRIKE_WING", "CARRIER_STRIKE_GROUP")

    fun defaultUnlockedUnits(orderOfBattle: Map<String, Int>): MutableSet<String> =
        REGISTRY.keys.filterTo(mutableSetOf()) { it !in PROJECT_GATED_UNITS || (orderOfBattle[it] ?: 0) > 0 }

    fun isAirOrNaval(unit: UnitArchetype): Boolean = unit.category == "Air" || unit.category == "Sea"
}

data class PolicyControls(
    val defenseShare: Double,
    val infraShare: Double,
    val rdShare: Double,
    val socialShare: Double,
    val targetDoctrine: TacticalDoctrine,
    val oilImportTarget: Double,
    val steelImportTarget: Double,
    val recruitUnits: Map<String, Int> = emptyMap(),
    val disarmUnits: Map<String, Int> = emptyMap()
)

data class SimulationState(
    var turn: Int = 1,
    var gdp: Double = 570000000000.0,
    // Capacity level; starts at POTENTIAL_GDP_START_MULTIPLIER × GDP and grows at baseGrowth each month
    var potentialGdp: Double = gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER,
    var debt: Double = 105450000000.0,
    // Campaign-start debt/GDP; the ending scorecard's debt penalty is measured from it, so saves persist it
    var initialDebtRatio: Double = debt / gdp,
    var money: Double = 85000000000.0,
    var taxRate: Double = 0.22,
    var unemployment: Double = 4.0,
    var inflation: Double = 0.023,
    var stability: Double = 75.0,
    var publicOpinion: Double = 68.0,
    var supplyLevel: Double = 90.0,
    var techTier: Int = 1,
    // Tier at campaign start (already priced into baseGrowth); only tiers above it add GDP growth
    var startTechTier: Int = 1,
    var corruptionTier: Int = 1,
    var industrialTier: Int = 3,
    var isAtWar: Boolean = false,
    var warMonths: Int = 0,
    var armisticePressure: Double = 0.0,
    var totalCasualties: Int = 0,
    var victories: Int = 0,
    var defeats: Int = 0,
    var alliesCount: Int = 2,
    var bilateralRelations: Double = 65.0,
    var riotsCount: Int = 0,
    var unlockedTechs: Int = 2,
    var coercionEvents: Int = 0,
    var borderProvocations: Int = 0,
    var tradeExtortions: Int = 0,
    var alliesLost: Int = 0,
    var tributePaid: Double = 0.0,
    var deterrenceGapMonths: Int = 0,
    var severeGapMonths: Int = 0,
    // T1 rival threat (0 = derive from the starting combat power when the engine is built).
    var rivalThreatBase: Double = 0.0,
    // Last step's deterrence ratio, and the world coupling's rival relation / regional-war flag: DEFCON threat band inputs.
    var deterrenceRatio: Double = 1.0,
    var rivalRelation: Double = 0.0,
    var regionalWar: Boolean = false,
    // The world coupling's current rival (null: none, or an engine-only run); its trend drives the extended threat.
    var rivalNationIso: String? = null,
    val forces: MutableMap<String, Int> = mutableMapOf(
        "INFANTRY_DIV" to 18,
        "MECHANIZED_DIV" to 6,
        "ARMORED_DIV" to 2,
        "MARINE_BGD" to 2,
        "SURFACE_ACTION_GROUP" to 3,
        "SUBMARINE_SQUADRON" to 4,
        "AIR_SUPERIORITY_WING" to 10,
        "MARITIME_PATROL_WING" to 2,
        "SPECIAL_FORCES_BGD" to 3,
        "CYBER_OFFENSIVE_UNIT" to 1,
        "BMD_AIR_DEFENSE_BGD" to 1
    ),
    val stockpiles: MutableMap<String, Double> = mutableMapOf(
        "oil" to 1200.0,
        "steel" to 400.0,
        "rare_earth" to 100.0,
        "electronics" to 200.0
    ),
    val baseProduction: MutableMap<String, Double> = mutableMapOf(
        "oil" to 0.5,
        "steel" to 30.0,
        "rare_earth" to 0.2,
        "electronics" to 25.0
    ),
    val nationIso: String = "KOR",
    var baseGrowth: Double = 0.045,
    // Nation's structural unemployment (%), equal to the start rate as in NationStateFactory. Opinion judges unemployment relative to it.
    var naturalUnemployment: Double = 4.0,
    var baseTradeBalanceMonthly: Double = 1_200_000_000.0,
    // Scales global shocks (GDP drag and trade loss) by trade openness, in [0.5, 1.3]
    var tradeExposure: Double = 1.0,
    // Accumulated national-project rewards (NationalProjectCatalog.applyRewards)
    var bonusGrowthAnnual: Double = 0.0,
    var bonusCombatPower: Double = 0.0,
    var bonusDeterrence: Double = 0.0,
    var bonusTradeMonthly: Double = 0.0,
    // Last settled electronics shortage θ; scales air/naval strength until the next settlement
    var electronicsShortage: Double = 0.0,
    val unlockedUnitCodes: MutableSet<String> = UnitRegistry.defaultUnlockedUnits(forces),
    // Political capital gained/spent by decisions, on top of the stability/opinion-derived base
    var politicalPowerOffset: Double = 0.0,
    // Opposition pressure stock: hard choices and war add to it, it decays monthly and drags stability
    var opposition: Double = 0.0,
    var government: Government = Government.DEMOCRACY,
    // Months left of a power struggle (WORLD_AI §3.5): one diplomatic action per month, player relation shocks halved
    var powerStruggleTurns: Int = 0,
    // Months left of the revolutionary government's growth drag (POLITICS_PLAN §3.3, REGIME_GROWTH_DRAG_ANNUAL)
    var regimeGrowthDragTurns: Int = 0
) {
    val politicalPower: Double get() = (stability * 0.8 + publicOpinion * 0.2 + politicalPowerOffset).coerceAtLeast(0.0)

    /** Stability is under the government's power-struggle threshold (POLITICS_PLAN §3.1); the P4 event reads it. */
    val powerStruggleRisk: Boolean get() = government.powerStruggleBelow?.let { stability < it } ?: false
}

data class TurnSnapshot(
    val turn: Int,
    val year: Int,
    val month: Int,
    val actName: String,
    val gdp: Double,
    val monthlyGdp: Double,
    val gdpGrowthMonthly: Double,
    val annualizedGrowth: Double,
    val debt: Double,
    val debtToGdp: Double,
    val money: Double,
    val taxRevenue: Double,
    val militaryExpense: Double,
    val interestExpense: Double,
    val unemployment: Double,
    val inflation: Double,
    val stability: Double,
    val publicOpinion: Double,
    val supplyLevel: Double,
    val combatPower: Double,
    val isAtWar: Boolean,
    val casualtiesThisTurn: Int,
    val totalCasualties: Int,
    val armisticePressure: Double,
    val deltaAps: Double,
    val oilStockpile: Double,
    val steelStockpile: Double,
    val oilDeficitRatio: Double,
    val steelDeficitRatio: Double,
    val rivalThreat: Double,
    val deterrenceRatio: Double,
    val coercionProbability: Double,
    val coercionEvent: String,
    // Scorecard window baselines past T120 (cumulative values after this turn); -1 when restored from a pre-A6 save.
    val potentialGdp: Double,
    val victories: Int,
    val defeats: Int,
    val techTier: Int,
    val techsResearched: Int,
    /** Repeatable research levels summed over all tracks (EXTENDED_RULE_PLAN A5); 0 in saves written before them. */
    val repeatableLevels: Int = 0
) {
    val hasWindowBaseline: Boolean get() = techTier >= 0
}

/**
 * Named per-term diagnostics of one step (signed opinion changes plus related drivers such as fiscalPush);
 * new terms are added to [terms] and flow into the balance CSV without harness changes.
 * [opinionUnclamped] is public opinion before the 0..100 clamp.
 */
data class StepBreakdown(
    val terms: Map<String, Double>,
    val opinionUnclamped: Double
) {
    val opinionClamped: Boolean get() = opinionUnclamped < 0.0 || opinionUnclamped > 100.0
}

data class ScorecardResult(
    val totalScore: Double,
    val grade: HistoryGrade,
    val title: String,
    val subScores: Map<String, Double>
)

data class WarTarget(
    val enemyCp: Double = 3500.0,
    val enemySupply: Double = 85.0,
    val forcePeace: Boolean = false,
    // MANEUVER default mirrors the default player doctrine (affinity 1.0)
    val enemyDoctrine: TacticalDoctrine = TacticalDoctrine.MANEUVER,
    val targetNationId: String? = null
)
