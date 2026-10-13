package com.ironmillennium.core.engine.world.agent

import com.ironmillennium.core.engine.world.*
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchor
import com.ironmillennium.core.engine.world.math.DeterministicRng
import kotlin.math.max
import kotlin.math.min

/**
 * Autonomous utility decision engine for the 9 NPC major nations.
 * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §2.
 */
class MajorNationAgent(
    val nationId: NationId
) {

    /**
     * Computes bilateral Threat index in [0.0, 100.0]:
     * Threat_{n,j} = clamp(40 * MS_j / (MS_n + MS_j) + 0.4 * max(0, -R_{n,j}) + 0.25 * Infamy_j + 15 * I[SameRegion] - 20 * I[DefensePact], 0, 100)
     */
    fun calculateThreat(
        target: NationId,
        msSelf: Double,
        msTarget: Double,
        relation: Double,
        infamyTarget: Double = 0.0,
        sameRegion: Boolean = false,
        hasDefensePact: Boolean = false
    ): Double {
        val totalMs = max(1.0, msSelf + msTarget)
        val msShare = 40.0 * (msTarget / totalMs)
        val relTerm = 0.40 * max(0.0, -relation)
        val infamyTerm = 0.25 * infamyTarget.coerceIn(0.0, 100.0)
        val regionTerm = if (sameRegion) 15.0 else 0.0
        val pactTerm = if (hasDefensePact) 20.0 else 0.0

        return (msShare + relTerm + infamyTerm + regionTerm - pactTerm).coerceIn(0.0, 100.0)
    }

    /**
     * Computes Aggression score in [0.0, 100.0]:
     * Aggression_{n->j} = clamp(60 * A_n * MS_n / (MS_n + MS_j) + 0.3 * max(0, -R_{n,j}) + 0.3 * Gr_{n,j} + 20 * I[GoalConflict] + Hazard_j, 0, 100)
     */
    fun calculateAggression(
        target: NationId,
        aggressionA: Double,
        msSelf: Double,
        msTarget: Double,
        relation: Double,
        grievance: Double = 0.0,
        hasGoalConflict: Boolean = false,
        peaceHazard: Double = 0.0
    ): Double {
        val totalMs = max(1.0, msSelf + msTarget)
        val msShare = 60.0 * aggressionA * (msSelf / totalMs)
        val relTerm = 0.30 * max(0.0, -relation)
        val grTerm = 0.30 * grievance.coerceIn(0.0, 100.0)
        val goalTerm = if (hasGoalConflict) 20.0 else 0.0
        val hazardTerm = peaceHazard.coerceIn(0.0, 30.0)

        return (msShare + relTerm + grTerm + goalTerm + hazardTerm).coerceIn(0.0, 100.0)
    }

    /**
     * Comprehensive multi-attribute action utility scoring: U_n(a).
     * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §2.4.
     */
    fun scoreAction(
        action: CandidateAction,
        turn: Int,
        profile: LeaderProfile,
        relationWithTarget: Double,
        threatFromTarget: Double,
        regionalGravity: Double,
        activeAnchors: List<HistoricalAnchor>,
        grievance: Double = 0.0,
        goodwill: Double = 0.0,
        availablePp: Int = 100,
        treasuryBillions: Double = 50.0,
        rng: DeterministicRng
    ): ScoredAction {
        val w = profile.utilityWeights
        val target = action.target

        // 1. Security feature f_sec in [-1, 1]
        val fSec = when (action.key) {
            ActionKey.DEFENSE_PACT -> 0.70
            ActionKey.BASING_RIGHTS -> 0.50
            ActionKey.NON_AGGRESSION_PACT -> 0.30
            ActionKey.SANCTIONS_COMPREHENSIVE, ActionKey.DECLARE_WAR -> if (threatFromTarget > 50.0) 0.60 else 0.10
            ActionKey.COUNTER_INTEL_SWEEP -> 0.40
            ActionKey.POSTURE_MOBILIZED -> 0.50
            ActionKey.POSTURE_ALERT -> 0.30
            else -> 0.0
        }

        // 2. Economic feature f_econ in [-1, 1]
        val fEcon = when (action.key) {
            ActionKey.FTA -> 0.60
            ActionKey.ECONOMIC_AID -> -0.20
            ActionKey.SANCTIONS_COMPREHENSIVE -> -0.30
            ActionKey.CURRENCY_SWAP -> 0.40
            ActionKey.TECH_ACQUISITION -> 0.50
            else -> 0.0
        }

        // 3. Prestige feature f_pres in [-1, 1]
        val fPres = when (action.key) {
            ActionKey.SUMMIT -> 0.60
            ActionKey.HOST_MULTILATERAL_TALKS -> 0.80
            ActionKey.UN_RESOLUTION -> 0.50
            ActionKey.CIVIL_NUCLEAR_TREATY -> 0.40
            else -> 0.10
        }

        // 4. Relations feature f_rel in [-1, 1]
        val fRel = when (action.key) {
            ActionKey.ENVOY, ActionKey.SUMMIT, ActionKey.JOINT_STATEMENT, ActionKey.FTA -> 0.50
            ActionKey.ECONOMIC_AID -> 0.60
            ActionKey.DENOUNCE, ActionKey.EXPEL_DIPLOMATS -> -0.40
            ActionKey.SANCTIONS_TARGETED -> -0.60
            ActionKey.SANCTIONS_COMPREHENSIVE, ActionKey.DECLARE_WAR -> -0.90
            else -> 0.0
        }

        // 5. Domestic feature f_dom in [-1, 1]
        val fDom = when (action.key) {
            ActionKey.DENOUNCE -> if (profile.personality.aggression > 0.5) 0.30 else 0.0
            ActionKey.SUMMIT -> 0.40
            ActionKey.DECLARE_WAR -> if (profile.personality.aggression < 0.3) -0.50 else 0.20
            else -> 0.10
        }

        // 6. Strategic Goals alignment: sum_g omega_g * f_{goal,g}
        var goalScore = 0.0
        for ((idx, goal) in profile.goals.take(4).withIndex()) {
            val weight = GOAL_OMEGA_WEIGHTS.getOrElse(idx) { 0.2 }
            val match = evaluateGoalMatch(action.key, target, goal, turn)
            goalScore += weight * match
        }

        // 7. Risk feature f_risk in [0, 2]
        val fRisk = when (action.key) {
            ActionKey.DECLARE_WAR -> 1.50
            ActionKey.POLITICAL_INFLUENCE, ActionKey.INDUSTRIAL_DISRUPTION -> 0.80
            ActionKey.TECH_ACQUISITION, ActionKey.CYBER_INTRUSION -> 0.50
            ActionKey.SANCTIONS_COMPREHENSIVE -> 0.40
            else -> 0.10
        }

        // 8. Treaty breach feature f_breach in [0, 1]
        val fBreach = when (action.key) {
            ActionKey.WITHDRAW_TREATY -> 0.40
            ActionKey.DECLARE_WAR -> if (relationWithTarget > 0.0) 0.80 else 0.0
            else -> 0.0
        }

        // 9. Opportunism feature f_opp in [0, 1]
        val fOpp = if (threatFromTarget < 20.0 && profile.personality.opportunism > 0.40 && (action.key == ActionKey.SANCTIONS_TARGETED || action.key == ActionKey.CYBER_INTRUSION)) {
            0.50
        } else 0.0

        // 10. Tit-for-tat reaction f_react in [-1, 1]
        val fReact = when {
            grievance > 40.0 && (action.key == ActionKey.SANCTIONS_TARGETED || action.key == ActionKey.DENOUNCE || action.key == ActionKey.EXPEL_DIPLOMATS) -> 0.60
            goodwill > 30.0 && (action.key == ActionKey.ECONOMIC_AID || action.key == ActionKey.SUMMIT || action.key == ActionKey.JOINT_STATEMENT) -> 0.40
            grievance > 50.0 && (action.key == ActionKey.ECONOMIC_AID || action.key == ActionKey.FTA) -> -0.30
            else -> 0.0
        }

        // 11. Cost penalty c(a)
        val ppCostTerm = 0.50 * (action.ppCost.toDouble() / max(1.0, availablePp.toDouble()))
        val cashCostTerm = 0.50 * (action.moneyCost / max(1.0, treasuryBillions))
        val costPenalty = ppCostTerm + cashCostTerm

        // 12. Historical Anchor matching: G_{r,t} * s_k * H_k(a)
        var anchorBonus = 0.0
        for (anchor in activeAnchors) {
            val h = anchor.match(action, nationId, turn)
            if (h != 0.0) {
                anchorBonus += regionalGravity * anchor.strength * h
            }
        }

        // 13. Stochastic noise: epsilon in [-0.05, 0.05]
        val epsilon = rng.nextDouble() * 0.10 - 0.05

        // Total Utility:
        val u = (w.wSec * fSec) + (w.wEcon * fEcon) + (w.wPres * fPres) +
                (w.wRel * fRel) + (w.wDom * fDom) + goalScore -
                (w.wRisk * fRisk) - (w.wFid * fBreach) + (w.wOpp * fOpp) +
                fReact - costPenalty + anchorBonus + epsilon

        // Extract top rationale contributors:
        val rationale = mutableListOf<RationaleTag>()
        if (anchorBonus > 0.4) rationale.add(RationaleTag.HISTORICAL_TREND)
        if (fReact > 0.3) rationale.add(RationaleTag.RETALIATION)
        if (goalScore > 0.4) {
            if (profile.goals.contains(StrategicGoal.NONPROLIFERATION)) rationale.add(RationaleTag.NONPROLIF)
            else if (profile.goals.contains(StrategicGoal.COUNTER_TERROR)) rationale.add(RationaleTag.COUNTER_TERROR)
            else rationale.add(RationaleTag.REGIONAL_STABILITY)
        }
        if (w.wSec * fSec > 0.3 && !rationale.contains(RationaleTag.NONPROLIF)) rationale.add(RationaleTag.ALLIANCE_DUTY)
        if (w.wPres * fPres > 0.3) rationale.add(RationaleTag.PRESTIGE)
        if (w.wEcon * fEcon > 0.3) rationale.add(RationaleTag.TRADE)
        if (rationale.isEmpty()) rationale.add(RationaleTag.DOMESTIC)

        return ScoredAction(
            action = action,
            utility = u,
            rationale = rationale.take(2)
        )
    }

    private fun evaluateGoalMatch(action: ActionKey, target: NationId?, goal: StrategicGoal, turn: Int): Double {
        return when (goal) {
            StrategicGoal.NONPROLIFERATION -> {
                if (target == NationId.PRK || target == NationId.IRN) {
                    if (action in NONPROLIF_ACTIONS) 0.80 else 0.0
                } else 0.0
            }
            StrategicGoal.COUNTER_TERROR -> {
                if (turn >= 21 && action in COUNTER_TERROR_ACTIONS) 0.90 else 0.0
            }
            StrategicGoal.REGIME_CHANGE_IRQ -> {
                if (target == NationId.IRQ && action == ActionKey.DECLARE_WAR) 1.0 else 0.0
            }
            StrategicGoal.TAIWAN_DETERRENCE -> {
                if (target == NationId.TWN && action in TAIWAN_DETERRENCE_ACTIONS) 0.80 else 0.0
            }
            StrategicGoal.US_ALLIANCE -> {
                if (target == NationId.USA && action in US_ALLIANCE_ACTIONS) 0.80 else 0.0
            }
            StrategicGoal.EU_INTEGRATION -> {
                if (target in EU_CORE && action in EU_INTEGRATION_ACTIONS) 0.70 else 0.0
            }
            StrategicGoal.NEAR_ABROAD -> {
                if (target == NationId.GEO && action in NEAR_ABROAD_ACTIONS) 0.80 else 0.0
            }
            StrategicGoal.ENERGY_LEVERAGE -> {
                if (action == ActionKey.EMBARGO_RESOURCE) 0.80 else 0.0
            }
            StrategicGoal.SUNSHINE_ENGAGEMENT -> {
                if (target == NationId.PRK && action in SUNSHINE_ACTIONS) 0.90 else 0.0
            }
            StrategicGoal.FREE_TRADE, StrategicGoal.ECON_RISE -> {
                if (action in FREE_TRADE_ACTIONS) 0.70 else 0.0
            }
            else -> 0.10
        }
    }

    /**
     * Budget smoothing (1st-order lag):
     * d* = G * d^hist + (1 - G) * d^model, smoothed over tau_lag = 4 (factor 0.25).
     */
    fun calculateBlendedDefenseShare(
        historicalTarget: Double,
        modelTarget: Double,
        gravity: Double,
        previousShare: Double
    ): Double {
        val target = (gravity * historicalTarget + (1.0 - gravity) * modelTarget).coerceIn(0.05, 0.65)
        val smoothed = previousShare + 0.25 * (target - previousShare)
        return smoothed.coerceIn(0.05, 0.65)
    }

    /**
     * Determines theater posture based on threat level and war status.
     */
    fun determineTheaterPosture(threat: Double, isAtWar: Boolean): ActionKey {
        return when {
            isAtWar -> ActionKey.POSTURE_WAR
            threat > 80.0 -> ActionKey.POSTURE_MOBILIZED
            threat > 60.0 -> ActionKey.POSTURE_ALERT
            else -> ActionKey.POSTURE_PEACE
        }
    }

    /**
     * War Decision Gate (NPC War Gate).
     * Strictly limits war declarations using fogged utility evaluation.
     * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §2.9.
     *
     * @param aggression Aggression_{n->j} normalized to [0, 1] (calculateAggression / 100); gate 4 fires at >= 0.80.
     */
    fun evaluateWarGate(
        target: NationId,
        turn: Int,
        profile: LeaderProfile,
        relation: Double,
        consecutiveCrisisTurns: Int = 3,
        activeWarAnchor: Boolean = (turn in 38..41 && target == NationId.IRQ),
        isAllianceObligation: Boolean = false,
        isTargetNuclearArmed: Boolean? = null,
        aggression: Double = 0.50,
        predictedCombatGain: Double = 0.50,
        defensePactCountOfDefender: Int = 0,
        p5InterventionRisk: Double = 0.20,
        upkeepRatio: Double = 0.10,
        regionalGravity: Double = 0.80,
        rng: DeterministicRng? = null
    ): Boolean {
        // Exception: KOR-PRK armistice does not trigger automatic war
        if ((nationId == NationId.KOR && target == NationId.PRK) ||
            (nationId == NationId.PRK && target == NationId.KOR)) {
            return false
        }

        // Condition Check: At least one gate trigger must be true
        val gateTriggered = (relation <= -70.0 && consecutiveCrisisTurns >= 3) ||
                activeWarAnchor ||
                isAllianceObligation ||
                (aggression >= 0.80 && target.isMinor)

        if (!gateTriggered) return false

        val uWar = warUtility(
            target, turn, profile, isTargetNuclearArmed, predictedCombatGain, defensePactCountOfDefender,
            p5InterventionRisk, upkeepRatio, if (activeWarAnchor) regionalGravity * 2.0 else 0.0
        )
        val thresholdWar = 1.50 + 1.00 * (1.0 - profile.personality.aggression) - (if (turn >= 105) 0.50 else 0.0)

        return uWar >= thresholdWar
    }

    /** §2.9 U_war; the WAR_CRISIS path against the player declares when it is >= 0 instead of passing θ_war. */
    fun warUtility(
        target: NationId,
        turn: Int,
        profile: LeaderProfile,
        isTargetNuclearArmed: Boolean? = null,
        predictedCombatGain: Double = 0.50,
        defensePactCountOfDefender: Int = 0,
        p5InterventionRisk: Double = 0.20,
        upkeepRatio: Double = 0.10,
        anchorTerm: Double = 0.0
    ): Double {
        // Nuclear state deterrence penalty:
        // NukePenalty = 2.50 for established nuclear powers
        val isNuclearState = isTargetNuclearArmed ?: (target in NUCLEAR_STATES)
        val nukePenalty = when {
            isNuclearState -> 2.50
            target == NationId.PRK -> if (turn >= 82) 1.50 else 0.80
            else -> 0.0
        }

        val w = profile.utilityWeights
        val act4Bonus = if (turn >= 105) 0.25 else 0.0
        val escalation = (defensePactCountOfDefender * 0.40 + p5InterventionRisk * 0.60).coerceAtMost(2.0)
        val cost = upkeepRatio.coerceIn(0.0, 1.5)

        return (w.wSec * predictedCombatGain) - (w.wRisk * escalation) - cost - nukePenalty + anchorTerm + act4Bonus
    }

    private companion object {
        val GOAL_OMEGA_WEIGHTS: List<Double> = listOf(1.0, 0.7, 0.5, 0.3)
        val NONPROLIF_ACTIONS: Set<ActionKey> = setOf(
            ActionKey.SUSPEND_AID, ActionKey.SANCTIONS_TARGETED, ActionKey.UN_RESOLUTION, ActionKey.HOST_MULTILATERAL_TALKS
        )
        val COUNTER_TERROR_ACTIONS: Set<ActionKey> = setOf(
            ActionKey.DECLARE_WAR, ActionKey.EXPEDITIONARY_CONTRIBUTION, ActionKey.CYBER_INTRUSION
        )
        val TAIWAN_DETERRENCE_ACTIONS: Set<ActionKey> = setOf(ActionKey.DENOUNCE, ActionKey.POSTURE_MOBILIZED)
        val US_ALLIANCE_ACTIONS: Set<ActionKey> = setOf(
            ActionKey.SUMMIT, ActionKey.JOINT_STATEMENT, ActionKey.DEFENSE_PACT, ActionKey.EXPEDITIONARY_CONTRIBUTION
        )
        val EU_CORE: Set<NationId> = setOf(NationId.DEU, NationId.FRA, NationId.GBR)
        val EU_INTEGRATION_ACTIONS: Set<ActionKey> = setOf(ActionKey.FTA, ActionKey.SUMMIT, ActionKey.JOINT_STATEMENT)
        val NEAR_ABROAD_ACTIONS: Set<ActionKey> = setOf(ActionKey.DECLARE_WAR, ActionKey.EMBARGO_RESOURCE, ActionKey.DENOUNCE)
        val SUNSHINE_ACTIONS: Set<ActionKey> = setOf(ActionKey.SUMMIT, ActionKey.ECONOMIC_AID, ActionKey.ENVOY)
        val FREE_TRADE_ACTIONS: Set<ActionKey> = setOf(ActionKey.FTA, ActionKey.CURRENCY_SWAP)
        val NUCLEAR_STATES: Set<NationId> = setOf(
            NationId.USA, NationId.RUS, NationId.CHN, NationId.GBR, NationId.FRA, NationId.IND, NationId.PAK
        )
    }
}
