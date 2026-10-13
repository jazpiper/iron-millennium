package com.ironmillennium.core.engine.rules

import com.ironmillennium.core.engine.model.*
import kotlin.math.*

object SimulationConstants {
    const val EXTERNAL_PRESSURE_SEED = 20000101L
    const val RIVAL_THREAT_BASE = 7500.0
    const val RIVAL_THREAT_GROWTH = 0.004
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
        techTier: Int,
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

        val techContrib = 0.0003 * techTier
        val stabilityContrib = 0.0015 * ((stability - 50.0) / 50.0)
        val tradeContrib = 0.0008 * max(-0.5, min(0.5, tradeBalanceRatio))
        val manpowerDrain = (0.0015 * (manpower / 100000.0)) / 12.0
        val oilPenalty = 0.012 * oilDeficitRatio

        val netGrowth = baseMonthly + techContrib + stabilityContrib + tradeContrib + growthBonusMonthly -
            crisisShock - manpowerDrain - oilPenalty
        return max(-0.015, min(0.008, netGrowth))
    }

    fun calculateUnemployment(
        currentUnemployment: Double,
        annualizedGrowth: Double,
        baseGrowth: Double,
        naturalUnemployment: Double = 3.5
    ): Double {
        val growthGap = annualizedGrowth - baseGrowth
        val meanReversion = -0.05 * (currentUnemployment - naturalUnemployment)
        val deltaU = -0.35 * (growthGap * 100.0) + meanReversion
        val newU = currentUnemployment + (deltaU / 12.0)
        return max(1.5, min(35.0, newU))
    }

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
        val fiscalPush = 0.15 * min(1.0, max(0.0, deficitRatio))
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

    fun calculateRivalThreatIndex(turn: Int): Double {
        var rti = SimulationConstants.RIVAL_THREAT_BASE * (1.0 + SimulationConstants.RIVAL_THREAT_GROWTH * (turn - 1))
        if (turn in 36..48) {
            rti *= 1.15
        }
        if (turn in 108..115) {
            rti *= 1.20
        }
        return rti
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

    fun calculateEndingScorecard(
        initialGdp: Double,
        finalGdp: Double,
        initialMoney: Double,
        finalMoney: Double,
        initialDebtRatio: Double,
        finalDebtRatio: Double,
        victories: Int,
        defeats: Int,
        avgSupply: Double,
        techTier: Int,
        avgStability: Double,
        avgOpinion: Double,
        riotsCount: Int,
        alliesCount: Int,
        avgRelations: Double,
        unlockedTechs: Int,
        avgDeterrence: Double = 1.0
    ): ScorecardResult {
        val gdpMult = finalGdp / max(1.0, initialGdp)
        val reserveMult = finalMoney / max(1.0, initialMoney)
        val debtPenalty = 50.0 * max(0.0, (finalDebtRatio - initialDebtRatio) / 0.50)
        val sEcon = max(0.0, min(250.0, 100.0 * gdpMult + 50.0 * min(2.0, reserveMult) - debtPenalty))

        val credibility = max(0.0, min(1.0, avgDeterrence))
        val sMil = max(0.0, min(200.0,
            50.0 * victories - 100.0 * defeats + credibility * (50.0 * (avgSupply / 100.0) + 50.0 * (techTier - 1))
        ))

        val sStab = max(0.0, min(250.0,
            1.5 * avgStability + 1.0 * avgOpinion - 30.0 * riotsCount
        ))

        val sDiplo = max(0.0, min(150.0,
            30.0 * alliesCount + 0.5 * max(0.0, avgRelations)
        ))

        val sTech = max(0.0, min(150.0,
            30.0 * techTier + 10.0 * unlockedTechs
        ))

        val totalScore = sEcon + sMil + sStab + sDiplo + sTech

        val (grade, title) = when {
            totalScore >= 900.0 -> Pair(HistoryGrade.S, "Immortal Founding Father (불멸의 국부)")
            totalScore >= 750.0 -> Pair(HistoryGrade.A, "Resilient Statesman (위대한 정치가)")
            totalScore >= 600.0 -> Pair(HistoryGrade.B, "Pragmatic Leader (실용적 행정가)")
            totalScore >= 450.0 -> Pair(HistoryGrade.C, "Ordinary Regime (과도기 정권)")
            else -> Pair(HistoryGrade.D, "Failed Administration (실패한 지도자)")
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
