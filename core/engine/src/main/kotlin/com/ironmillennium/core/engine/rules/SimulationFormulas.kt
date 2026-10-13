package com.ironmillennium.core.engine.rules

import com.ironmillennium.core.engine.model.*
import kotlin.math.*

object SimulationConstants {
    // Default pressure seed for engine-only runs; sessions pass their game seed (BALANCE_PLAN.md B4).
    const val EXTERNAL_PRESSURE_SEED = 20000101L
    // Each nation's rival threat starts at 0.9 × its own starting combat power (BALANCE_PLAN.md B4).
    const val RIVAL_THREAT_START_RATIO = 0.9
    // Per turn (×1.95 by T120): outpaces tech-driven combat power growth, so deterrence slips below 1 late in the campaign.
    const val RIVAL_THREAT_GROWTH = 0.008
    const val ALLIANCE_UMBRELLA_PER_ALLY = 900.0
    const val COERCION_P_MAX = 0.35
    const val COERCION_K = 0.5
    const val COERCION_EXPONENT = 1.5
    const val OVERMATCH_THRESHOLD = 1.5
    const val SECURITY_DILEMMA_SLOPE = 0.25
    const val SECURITY_DILEMMA_MAX_DRIFT = 0.5

    // Strategic resources (SIMULATION_FORMULAS.md §3.2)
    const val STOCKPILE_CAP = 2_000_000.0
    const val STOCKPILE_DEPRECIATION_MONTHLY = 0.005
    const val STORAGE_COST_RATE_MONTHLY = 0.005
    val RESOURCE_UNIT_COST: Map<String, Double> = mapOf(
        "oil" to 1_200.0,
        "steel" to 800.0,
        "rare_earth" to 5_000.0,
        "electronics" to 3_500.0
    )
    const val ELEC_SHORTAGE_AIR_NAVAL_PENALTY = 0.4
    const val RARE_SHORTAGE_RESEARCH_PENALTY = 0.6

    // UN P5 veto halves the monthly armistice pressure increment (MILITARY_AND_WARFARE.md §4.5)
    val UN_P5_MEMBERS: Set<String> = setOf("USA", "CHN", "RUS", "GBR", "FRA")
    const val P5_VETO_APS_MULTIPLIER = 0.5

    // Legacy KOR absolute trade figures re-expressed as fractions of monthly GDP. Denominators are
    // KOR's monthly GDP over each window in the reference 120-turn run (≈$49B, $70B, $74B, $79B; $63B mid-campaign).
    const val BASE_TRADE_JSON_SCALE = 0.1 // KOR JSON trade_balance 12e9 -> legacy $1.2B/mo treasury inflow
    const val SHOCK_DOTCOM_GDP_FRACTION = 0.4e9 / 49.0e9
    const val SHOCK_COMMODITY_GDP_FRACTION = 0.6e9 / 70.0e9
    const val SHOCK_SUBPRIME_GDP_FRACTION = 0.4e9 / 74.0e9
    const val SHOCK_GFC_GDP_FRACTION = 1.2e9 / 79.0e9
    const val SHOCK_EXTORTION_GDP_FRACTION = 1.5e9 / 63.0e9

    // Domestic opinion/stability model (BALANCE_PLAN.md B1); mirrored in scripts/verify_game_balance.py.
    // OPINION_NEUTRAL is the only level knob: every other calm-state term is zero at default policy.
    const val OPINION_NEUTRAL = 69.0
    const val OPINION_MEAN_REVERSION = 0.10
    const val OPINION_GROWTH_SURPRISE_COEF = 0.3 // per pp of annualized growth surprise
    const val OPINION_INFLATION_COEF = 0.8
    const val OPINION_UNEMPLOYMENT_COEF = 1.0
    const val OPINION_SOCIAL_COEF = 1.0
    const val STABILITY_SOCIAL_COEF = 0.35
    const val DEFAULT_SOCIAL_SHARE = 0.20
    const val UNEMPLOYMENT_MEAN_REVERSION = 0.30 // per year
    const val FISCAL_PUSH_CAP = 0.04
    const val OPPOSITION_DECAY_MONTHLY = 0.05
    const val OPPOSITION_STABILITY_COEF = 0.05
    // Wartime inflow; a long war drives the stock to the old wartime constant 40 (2.0 / 0.05).
    const val OPPOSITION_WAR_INFLOW = 2.0
    const val OPPOSITION_KOR_SUMMIT = 15.0
    // New government's honeymoon (POLITICS_PLAN §3.2): one-time relief in the month a scheduled successor takes office.
    const val OPPOSITION_HONEYMOON = 5.0
    // POLITICS_PLAN P3: crisis opposition costs of a choice on the government's side / the other side.
    const val OPPOSITION_ALIGNED_MUL = 0.7
    const val OPPOSITION_OPPOSED_MUL = 1.3
    // ΔR_leaning per month = coef · (1 − 2|x_player − x_other|); against the 2% drift it moves the resting relation ±2.5.
    const val LEANING_AFFINITY_MONTHLY = 0.05
    // WORLD_AI §3.5 POWER_STRUGGLE: months of one diplomatic action per month and halved player relation shocks.
    const val POWER_STRUGGLE_TURNS = 3
    const val POWER_STRUGGLE_RELATION_MUL = 0.5
    // Revolutionary government (POLITICS_PLAN §3.3): growth −1pp a year for 6 months.
    const val REGIME_GROWTH_DRAG_ANNUAL = 0.01
    const val REGIME_GROWTH_DRAG_TURNS = 6
    // Leaving democracy: one-time relation hit with every democratic major (both directions).
    const val DEMOCRACY_EXIT_RELATION_DELTA = -10.0
    // Opinion war weariness min(cap, 0.5·warMonths): cap 1.5 rests wartime stability near 46 (cap 6 rests it near 1).
    const val WAR_WEARINESS_CAP = 1.5

    // AI war on the player (BALANCE_PLAN.md B4/T2, WORLD_AI_DIPLOMACY_INTEL.md §2.9 WAR_CRISIS).
    // Runs see 0-3 coercions, so two of them (+10 → −55 → about −100) must open the crisis; −10 never reached −70.
    const val COERCION_RIVAL_RELATION_DELTA = -65.0
    const val WAR_CRISIS_RELATION = -70.0
    const val WAR_CRISIS_TURNS = 3
    // The rival declares at U_war >= this; CHN on Act 4 KOR (one US pact, risk-averse leader) sits near −0.27.
    const val PLAYER_WAR_UTILITY_THRESHOLD = -0.3
    // After a truce the next crisis again needs two coercions (0 → −65 → −100).
    const val TRUCE_RIVAL_RELATION = 0.0
    // A war ends at once below this stability: an Act 4 war on KOR's financial-crisis trough otherwise collapses the regime.
    const val FORCED_ARMISTICE_STABILITY = 30.0
    // A rival only declares above this: the 5-point gap keeps a regime hovering near 30 from flipping war on and off.
    const val WAR_DECLARATION_MIN_STABILITY = 35.0
    // §9.7 coercion damping ramps 0.5 → 1.0 over stability 25..35; the old cliff at 30 doubled coercion for +1 stability.
    const val COERCION_DAMPING_FLOOR = 0.5
    const val COERCION_DAMPING_LOW_STABILITY = 25.0
    const val COERCION_DAMPING_HIGH_STABILITY = 35.0

    // Economic shocks (BALANCE_PLAN.md B3); mirrored in scripts/verify_game_balance.py.
    const val TECH_GROWTH_PER_TIER_MONTHLY = 0.0003 // per tier gained since the start (start tier is in baseGrowth)
    const val POTENTIAL_GDP_START_MULTIPLIER = 1.0
    const val SHOCK_GFC_MONTHLY = 0.012 // scaled by the nation's tradeExposure, like every global shock
    const val SHOCK_G20_RELIEF_MONTHLY = 0.003
    // Deliverable oil imports = target × (1 − cut·oilShockFactor); 0.5/0.3 shrank the reference militarist below A3's 1.0x.
    const val OIL_SHOCK_IMPORT_CUT = 0.2
    const val SHOCK_WORLD_MARKET_PURCHASE_SHARE = 0.7 // share of a rare earth / electronics shortfall buyable in shock months

    // Seed variance (BALANCE_PLAN.md §7 T3): AR(1) business cycle on growth and per-campaign shock magnitudes.
    const val BUSINESS_CYCLE_PERSISTENCE = 0.9 // monthly AR(1) coefficient (half-life ~6.6 months)
    // 1.2pp gave worst-mode collapses 6/100 (target <= 5%); 1.0pp keeps the per-nation score sd ~30 (target 20-40).
    const val BUSINESS_CYCLE_SD_ANNUAL = 0.010 // stationary sd of the cycle's annualized growth deviation
    const val BUSINESS_CYCLE_WINDOW = 36 // AR(1) summed over this many past months (0.9^36 ≈ 0.02)
    // Pre-GFC shocks scale by U(1 − j, 1 + j) per campaign; dates stay fixed and the GFC keeps its calibrated size.
    const val SHOCK_MAGNITUDE_JITTER = 0.10

    // Extended phase T121+ (EXTENDED_RULE_PLAN.md §3.2 and the extended-macro result block).
    const val EXTENDED_START_TURN = 121
    // The rival threat's turn term stops here; afterwards it follows the rival's economy relative to the player's.
    const val RIVAL_THREAT_GROWTH_LAST_TURN = 120
    const val RIVAL_THREAT_REGIONAL_WAR_MULT = 1.15
    // Extended threat weight = clamp((rival trend index / player GDP index since T120)^elasticity, 1, cap).
    const val EXT_RIVAL_WEIGHT_ELASTICITY = 3.0
    const val EXT_RIVAL_WEIGHT_CAP = 2.2
    // Trend growth decays from baseGrowth toward min(baseGrowth, steady) with this e-folding time (catch-up convergence).
    const val EXT_TREND_STEADY_ANNUAL = 0.015
    const val EXT_TREND_CONVERGENCE_TURNS = 240.0
    // Output-gap pull per year on ln(gdp/potential): tech and project bonuses become level gains, not permanent growth.
    const val EXT_GAP_CORRECTION_ANNUAL = 1.5
    // Recession trade loss per unit of monthly drag, the GFC's ratio.
    const val EXT_RECESSION_TRADE_LOSS_PER_DRAG = SHOCK_GFC_GDP_FRACTION / SHOCK_GFC_MONTHLY
    val EXT_SHOCKS: Map<ExtendedMacroShocks.Kind, ShockSpec> = mapOf(
        ExtendedMacroShocks.Kind.GLOBAL_RECESSION to ShockSpec(0.15, 6..12, 0.007..0.014),
        ExtendedMacroShocks.Kind.NATIONAL_RECESSION to ShockSpec(0.15, 4..9, 0.006..0.012),
        ExtendedMacroShocks.Kind.COMMODITY to ShockSpec(0.08, 6..12, 0.25..0.50)
    )
}

object SimulationFormulas {

    val DOCTRINE_AFFINITY: Map<TacticalDoctrine, Map<TacticalDoctrine, Double>> = mapOf(
        TacticalDoctrine.MANEUVER to mapOf(
            TacticalDoctrine.MANEUVER to 1.00,
            TacticalDoctrine.FIREPOWER to 0.80,
            TacticalDoctrine.SPECIAL_OPS to 1.10,
            TacticalDoctrine.DEEP_DEFENSE to 1.25
        ),
        TacticalDoctrine.FIREPOWER to mapOf(
            TacticalDoctrine.MANEUVER to 1.25,
            TacticalDoctrine.FIREPOWER to 1.00,
            TacticalDoctrine.SPECIAL_OPS to 0.80,
            TacticalDoctrine.DEEP_DEFENSE to 1.10
        ),
        TacticalDoctrine.SPECIAL_OPS to mapOf(
            TacticalDoctrine.MANEUVER to 0.90,
            TacticalDoctrine.FIREPOWER to 1.25,
            TacticalDoctrine.SPECIAL_OPS to 1.00,
            TacticalDoctrine.DEEP_DEFENSE to 0.80
        ),
        TacticalDoctrine.DEEP_DEFENSE to mapOf(
            TacticalDoctrine.MANEUVER to 0.80,
            TacticalDoctrine.FIREPOWER to 0.90,
            TacticalDoctrine.SPECIAL_OPS to 1.25,
            TacticalDoctrine.DEEP_DEFENSE to 1.00
        )
    )

    fun calculateMonthlyGdpGrowth(
        basePotentialAnnual: Double,
        techTiersGained: Int,
        stability: Double,
        tradeBalanceRatio: Double,
        currentGdp: Double,
        potentialGdp: Double,
        crisisShock: Double = 0.0,
        manpower: Int = 0,
        oilDeficitRatio: Double = 0.0,
        growthBonusMonthly: Double = 0.0
    ): Double {
        val capacityRatio = min(currentGdp / max(potentialGdp, 1.0), 1.5)
        val dampening = max(0.2, 1.0 - 0.5 * max(0.0, capacityRatio - 0.8))
        val baseMonthly = (basePotentialAnnual / 12.0) * dampening

        val techContrib = SimulationConstants.TECH_GROWTH_PER_TIER_MONTHLY * techTiersGained
        // Centred on the calm-state stability so a calm nation's GDP carries no stability bonus.
        val stabilityContrib = 0.0015 * ((stability - SimulationConstants.OPINION_NEUTRAL) / 40.0)
        val tradeContrib = 0.0008 * max(-0.5, min(0.5, tradeBalanceRatio))
        val manpowerDrain = (0.0015 * (manpower / 100000.0)) / 12.0
        val oilPenalty = 0.012 * oilDeficitRatio

        val netGrowth = baseMonthly + techContrib + stabilityContrib + tradeContrib + growthBonusMonthly -
            crisisShock - manpowerDrain - oilPenalty
        return max(-0.015, min(0.008, netGrowth))
    }

    /** Okun's law on the growth surprise (actual minus trend, annualized), so calm growth leaves U at its natural rate. */
    fun calculateUnemployment(
        currentUnemployment: Double,
        growthSurpriseAnnual: Double,
        naturalUnemployment: Double
    ): Double {
        val meanReversion = -SimulationConstants.UNEMPLOYMENT_MEAN_REVERSION * (currentUnemployment - naturalUnemployment)
        val deltaU = -0.35 * (growthSurpriseAnnual * 100.0) + meanReversion
        val newU = currentUnemployment + (deltaU / 12.0)
        return max(1.5, min(35.0, newU))
    }

    fun fiscalPush(deficitRatio: Double): Double =
        min(SimulationConstants.FISCAL_PUSH_CAP, 0.15 * min(1.0, max(0.0, deficitRatio)))

    fun calculateInflation(
        currentUnemployment: Double,
        naturalUnemployment: Double,
        deficitRatio: Double,
        oilDeficitRatio: Double,
        oilShockFactor: Double = 0.0,
        expectedInflation: Double = 0.025
    ): Double {
        val uGap = (currentUnemployment - naturalUnemployment) / 100.0
        val demandPull = -0.25 * uGap
        val fiscalPush = fiscalPush(deficitRatio)
        val oilCostPush = 0.04 * max(oilDeficitRatio, oilShockFactor)
        val piT = expectedInflation + demandPull + fiscalPush + oilCostPush
        return max(-0.05, min(0.30, piT))
    }

    fun calculateCreditSpread(debtToGdp: Double): Double {
        return if (debtToGdp <= 0.60) {
            0.0
        } else if (debtToGdp <= 1.00) {
            0.03 * (debtToGdp - 0.60)
        } else {
            val clampedExcess = min(3.0, max(0.0, debtToGdp - 1.00))
            min(0.18, 0.012 + 0.10 * (clampedExcess.pow(2.0)))
        }
    }

    fun calculateTaxRevenue(
        monthlyGdp: Double,
        taxRate: Double,
        stability: Double,
        corruptionTier: Int,
        baseEvasion: Double = 0.08
    ): Pair<Double, Double> {
        val evasionRate = min(0.50, max(0.05,
            baseEvasion + 0.15 * (1.0 - stability / 100.0) + 0.05 * corruptionTier
        ))
        val revenue = monthlyGdp * taxRate * (1.0 - evasionRate)
        return Pair(revenue, evasionRate)
    }

    fun calculateCombatExchange(
        cpAttacker: Double,
        cpDefender: Double,
        supplyAtt: Double,
        supplyDef: Double,
        lethality: Double = 0.06
    ): CombatExchangeResult {
        val fAtt = 1.0 / (1.0 + exp(-0.08 * (supplyAtt - 45.0)))
        val fDef = 1.0 / (1.0 + exp(-0.08 * (supplyDef - 45.0)))

        val effAtt = max(1.0, cpAttacker * fAtt)
        val effDef = max(1.0, cpDefender * fDef)

        val dmgDef = lethality * (effAtt.pow(1.15)) / ((effDef.pow(0.15)) + 10.0)
        val dmgAtt = lethality * (effDef.pow(1.15)) / ((effAtt.pow(0.15)) + 10.0)

        val casDef = round(dmgDef * 85.0).toInt()
        val casAtt = round(dmgAtt * 85.0).toInt()

        return CombatExchangeResult(dmgDef, dmgAtt, casDef, casAtt)
    }

    fun updateArmisticePressure(
        currentAps: Double,
        casualtiesTurn: Int,
        warDurationMonths: Int,
        stability: Double,
        isAtWar: Boolean,
        vetoMultiplier: Double = 1.0
    ): Pair<Double, Double> {
        if (!isAtWar) {
            val newAps = max(0.0, currentAps - 1.5)
            return Pair(newAps, newAps - currentAps)
        }
        val casFactor = 0.0004 * casualtiesTurn
        val durFactor = 0.25 * warDurationMonths
        val stabFactor = 0.04 * (100.0 - stability)
        val deltaRaw = casFactor + durFactor + stabFactor

        val deltaAps = min(5.0, max(0.5, deltaRaw)) * vetoMultiplier
        val newAps = min(100.0, currentAps + deltaAps)
        return Pair(newAps, deltaAps)
    }

    /**
     * [base] is the nation's T1 threat (`SimulationState.rivalThreatBase`); past T120 the turn term is frozen and
     * [economicWeight] ([rivalEconomicWeight]) scales it instead.
     */
    fun calculateRivalThreatIndex(turn: Int, base: Double, regionalWar: Boolean = false, economicWeight: Double = 1.0): Double {
        val growthTurns = min(turn, SimulationConstants.RIVAL_THREAT_GROWTH_LAST_TURN) - 1
        var rti = base * (1.0 + SimulationConstants.RIVAL_THREAT_GROWTH * growthTurns)
        if (turn in 36..48) {
            rti *= 1.15
        }
        if (turn in 108..115) {
            rti *= 1.20
        }
        if (turn > SimulationConstants.RIVAL_THREAT_GROWTH_LAST_TURN) {
            rti *= economicWeight
            if (regionalWar) rti *= SimulationConstants.RIVAL_THREAT_REGIONAL_WAR_MULT
        }
        return rti
    }

    /** Growth factor of the extended trend path ([extendedTrendGrowth]) over the months T121 .. [turn] − 1. */
    fun extendedTrendIndex(baseGrowth: Double, turn: Int): Double {
        var index = 1.0
        for (t in SimulationConstants.EXTENDED_START_TURN until turn) index *= 1.0 + extendedTrendGrowth(baseGrowth, t) / 12.0
        return index
    }

    /**
     * Extended threat weight at the start of [turn]: the rival's trend growth since T120 over the player's actual GDP growth
     * (player trend index × potential/gdp, since potential was reset to GDP at T121), to the elasticity, within [1, cap].
     * 1 without a rival or before T122 (the T121 potential reset has not happened yet when the threat is read).
     */
    fun rivalEconomicWeight(turn: Int, rivalBaseGrowth: Double?, playerBaseGrowth: Double, gdp: Double, potentialGdp: Double): Double {
        if (rivalBaseGrowth == null || turn <= SimulationConstants.EXTENDED_START_TURN) return 1.0
        val relative = extendedTrendIndex(rivalBaseGrowth, turn) / extendedTrendIndex(playerBaseGrowth, turn) * potentialGdp / gdp
        return relative.pow(SimulationConstants.EXT_RIVAL_WEIGHT_ELASTICITY).coerceIn(1.0, SimulationConstants.EXT_RIVAL_WEIGHT_CAP)
    }

    /** Extended-phase trend growth: baseGrowth converging toward min(baseGrowth, the steady rate) from T121 on. */
    fun extendedTrendGrowth(baseGrowth: Double, turn: Int): Double {
        val steady = min(baseGrowth, SimulationConstants.EXT_TREND_STEADY_ANNUAL)
        val elapsed = max(0, turn - SimulationConstants.EXTENDED_START_TURN)
        return steady + (baseGrowth - steady) * exp(-elapsed / SimulationConstants.EXT_TREND_CONVERGENCE_TURNS)
    }

    fun calculateDeterrenceRatio(
        combatPower: Double,
        alliesCount: Int,
        bilateralRelations: Double,
        rivalThreat: Double
    ): Double {
        val umbrella = alliesCount * SimulationConstants.ALLIANCE_UMBRELLA_PER_ALLY * max(0.0, bilateralRelations) / 100.0
        return (combatPower + umbrella) / max(1.0, rivalThreat)
    }

    fun calculateCoercionProbability(deterrenceRatio: Double): Double {
        val gap = max(0.0, 1.0 - deterrenceRatio)
        return min(SimulationConstants.COERCION_P_MAX, SimulationConstants.COERCION_K * (gap.pow(SimulationConstants.COERCION_EXPONENT)))
    }

    /** §9.7 anti-dogpile multiplier on the coercion chance: linear from the floor at low stability to 1.0 at high. */
    fun coercionDamping(stability: Double): Double {
        val low = SimulationConstants.COERCION_DAMPING_LOW_STABILITY
        val t = ((stability - low) / (SimulationConstants.COERCION_DAMPING_HIGH_STABILITY - low)).coerceIn(0.0, 1.0)
        return SimulationConstants.COERCION_DAMPING_FLOOR + (1.0 - SimulationConstants.COERCION_DAMPING_FLOOR) * t
    }

    fun calculateSecurityDilemmaDrift(deterrenceRatio: Double): Double {
        return if (deterrenceRatio > SimulationConstants.OVERMATCH_THRESHOLD) {
            -min(
                SimulationConstants.SECURITY_DILEMMA_MAX_DRIFT,
                SimulationConstants.SECURITY_DILEMMA_SLOPE * (deterrenceRatio - SimulationConstants.OVERMATCH_THRESHOLD)
            )
        } else {
            0.0
        }
    }

    /**
     * Economy (max 250): output against the nation's own potential path, plus reserves as a share of GDP.
     * [startTrendRatio] is the same gdp-vs-trend ratio at the scored period's start (1 at campaign start).
     */
    fun economyScore(
        finalGdp: Double,
        finalPotentialGdp: Double,
        finalMoney: Double,
        initialDebtRatio: Double,
        finalDebtRatio: Double,
        startTrendRatio: Double = 1.0
    ): Double {
        // The potential path starts at gdp × POTENTIAL_GDP_START_MULTIPLIER, so this ratio is gdpMult / trendMult.
        val vsTrend = trendRatio(finalGdp, finalPotentialGdp) / startTrendRatio
        val growth = max(0.0, min(200.0, 150.0 + 200.0 * ln(max(1e-6, vsTrend))))
        val reserves = 50.0 * max(0.0, min(1.0, finalMoney / max(1.0, finalGdp) / 0.50))
        val debtPenalty = 50.0 * max(0.0, (finalDebtRatio - initialDebtRatio) / 0.50)
        return max(0.0, min(250.0, growth + reserves - debtPenalty))
    }

    /** GDP against its potential path, normalised so the campaign start is 1. */
    fun trendRatio(gdp: Double, potentialGdp: Double): Double =
        gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER / max(1.0, potentialGdp)

    /** Military (max 200): share of turns with credible deterrence (ratio >= 1), readiness, and war outcomes. */
    fun militaryScore(deterredShare: Double, avgSupply: Double, victories: Int, defeats: Int): Double =
        max(0.0, min(200.0, 125.0 * deterredShare + 50.0 * (avgSupply / 100.0) + 50.0 * victories - 100.0 * defeats))

    /** Stability (max 250): per-turn weight — 50-85 band 1, >85 0.5, 35-50 0.25, 25-35 −0.5, riot (<25) −1. */
    fun stabilityScore(stabilityHistory: List<Double>): Double {
        if (stabilityHistory.isEmpty()) return 0.0
        val weight = stabilityHistory.sumOf { s ->
            when {
                s < 25.0 -> -1.0
                s < 35.0 -> -0.5
                s < 50.0 -> 0.25
                s <= 85.0 -> 1.0
                else -> 0.5
            }
        }
        return max(0.0, min(250.0, 250.0 * weight / stabilityHistory.size))
    }

    fun diplomacyScore(alliesCount: Int, avgRelations: Double): Double =
        max(0.0, min(150.0, 30.0 * alliesCount + 0.5 * max(0.0, avgRelations)))

    /**
     * Tech (max 150): tiers climbed above the start tier and techs researched beyond the starting set.
     * [repeatableLevels] (repeatable research levels gained, EXTENDED_RULE_PLAN A5) adds 5 each, at most 100.
     */
    fun techScore(tiersGained: Int, techsResearched: Int, repeatableLevels: Int = 0): Double =
        max(0.0, min(150.0, 50.0 * tiersGained + 1.0 * techsResearched + min(100.0, 5.0 * repeatableLevels)))

    /** [startTrendRatio] and [repeatableLevels]: see [economyScore] and [techScore]. */
    fun calculateEndingScorecard(
        finalGdp: Double,
        finalPotentialGdp: Double,
        finalMoney: Double,
        initialDebtRatio: Double,
        finalDebtRatio: Double,
        victories: Int,
        defeats: Int,
        avgSupply: Double,
        deterredShare: Double,
        stabilityHistory: List<Double>,
        alliesCount: Int,
        avgRelations: Double,
        tiersGained: Int,
        techsResearched: Int,
        startTrendRatio: Double = 1.0,
        repeatableLevels: Int = 0
    ): ScorecardResult {
        val sEcon = economyScore(finalGdp, finalPotentialGdp, finalMoney, initialDebtRatio, finalDebtRatio, startTrendRatio)
        val sMil = militaryScore(deterredShare, avgSupply, victories, defeats)
        val sStab = stabilityScore(stabilityHistory)
        val sDiplo = diplomacyScore(alliesCount, avgRelations)
        val sTech = techScore(tiersGained, techsResearched, repeatableLevels)

        val totalScore = sEcon + sMil + sStab + sDiplo + sTech

        val (grade, title) = when {
            // Titles follow GDD.md §8.2.
            totalScore >= 900.0 -> Pair(HistoryGrade.S, "Immortal Architect (세기의 명군)")
            totalScore >= 750.0 -> Pair(HistoryGrade.A, "Resilient Statesman (위대한 정치가)")
            totalScore >= 600.0 -> Pair(HistoryGrade.B, "Pragmatic Guardian (실용적 행정가)")
            totalScore >= 450.0 -> Pair(HistoryGrade.C, "Stagnant Caretaker (미완의 통치자)")
            else -> Pair(HistoryGrade.D, "Disgraced Ruler (실패한 정권)")
        }

        val subScores = mapOf(
            "economy" to sEcon,
            "military" to sMil,
            "stability" to sStab,
            "diplomacy" to sDiplo,
            "tech" to sTech
        )

        return ScorecardResult(totalScore, grade, title, subScores)
    }
}

data class CombatExchangeResult(
    val damageDefender: Double,
    val damageAttacker: Double,
    val casualtiesDefender: Int,
    val casualtiesAttacker: Int
)
