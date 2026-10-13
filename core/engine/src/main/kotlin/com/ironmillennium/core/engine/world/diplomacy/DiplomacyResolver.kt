package com.ironmillennium.core.engine.world.diplomacy

import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.CandidateAction
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfile
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import kotlin.math.tanh

enum class ProposalOutcome {
    ACCEPT,
    COUNTER_OFFER,
    REJECT,
    INSULTING_REJECT
}

/**
 * DiplomacyResolver handles AI proposal evaluation, acceptance scoring,
 * alliance call-to-arms commitments, and Betrayal Hazard Index (BHI) calculations.
 * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §5.3, §5.7.
 */
object DiplomacyResolver {

    /**
     * AI Acceptance Score calculation:
     * Score_j(d) = 35 * (R_{j,i}/100) + 25 * V_j(d) + 15 * ((Trust_{j,i}-50)/50)
     *              - 20 * RivalPen_j(d) + 10 * Pull_{j,i} + 10 * G_{r,t} * H_j(d)
     *              + Pers_j(d) - DomVeto_j(d) - Fatigue_{j,i}(d)
     */
    fun calculateAcceptanceScore(
        responder: NationId,
        proposer: NationId,
        deal: CandidateAction,
        bilateralRelation: Double,
        netValueV: Double,
        trust: Double = 50.0,
        rivalPenalty: Double = 0.0,
        pullFactor: Double = 0.0,
        historicalFitH: Double = 0.0,
        regionalGravity: Double = 0.80,
        fatigueCount: Int = 0,
        turn: Int = 1,
        leader: LeaderProfile = LeaderProfileCatalog.getProfile(responder, turn)
    ): Double {
        val p = leader.personality

        val termR = 35.0 * (bilateralRelation.coerceIn(-100.0, 100.0) / 100.0)
        val termV = 25.0 * tanh(netValueV)
        val termTrust = 15.0 * ((trust.coerceIn(0.0, 100.0) - 50.0) / 50.0)
        val termRival = -20.0 * rivalPenalty.coerceIn(0.0, 1.0)
        val termPull = 10.0 * pullFactor.coerceIn(-1.0, 1.0)
        val termH = 10.0 * regionalGravity * historicalFitH.coerceIn(-0.5, 1.0)

        // Personality modifier:
        val pers = when (deal.key) {
            ActionKey.HOST_MULTILATERAL_TALKS, ActionKey.JOINT_STATEMENT -> 10.0 * p.multilateralism
            ActionKey.DEFENSE_PACT -> -15.0 * (1.0 - p.riskTolerance)
            ActionKey.SUMMIT -> 5.0 * p.prestige
            else -> 0.0
        }

        // Domestic veto (democratic opposition penalty)
        val domVeto = if (leader.isDemocracy && deal.key == ActionKey.FTA) 8.0 else 0.0
        val fatigue = (fatigueCount * 5.0).coerceAtMost(20.0)

        return termR + termV + termTrust + termRival + termPull + termH + pers - domVeto - fatigue
    }

    /**
     * Determines the outcome of a diplomatic proposal based on acceptance score and threshold.
     */
    fun evaluateProposal(
        score: Double,
        threshold: Double
    ): ProposalOutcome {
        return when {
            score >= threshold -> ProposalOutcome.ACCEPT
            score >= threshold - 15.0 -> ProposalOutcome.COUNTER_OFFER
            score < threshold - 40.0 -> ProposalOutcome.INSULTING_REJECT
            else -> ProposalOutcome.REJECT
        }
    }

    /**
     * Resolves defensive alliance obligations (Call to Arms) under Article 5.
     * U_{honor} = 60*F + 0.3*R_{n,X} + 20*Stake - 30*Cost - 15*Weariness
     * >= 50 -> HONOR_FULL
     * 20..49 -> HONOR_LIMITED
     * < 20 -> DECLINE
     */
    fun resolveCallToArms(
        ally: NationId,
        warVictim: NationId,
        bilateralRelation: Double,
        fidelityF: Double,
        stake: Double = 0.50,
        costEstimate: Double = 0.30,
        warWeariness: Double = 0.0
    ): AllianceResponse {
        val uHonor = 60.0 * fidelityF + 0.30 * bilateralRelation + 20.0 * stake - 30.0 * costEstimate - 15.0 * warWeariness
        return when {
            uHonor >= 50.0 -> AllianceResponse.HONOR_FULL
            uHonor >= 20.0 -> AllianceResponse.HONOR_LIMITED
            else -> AllianceResponse.DECLINE
        }
    }

    /**
     * Betrayal Hazard Index (BHI) calculation:
     * BHI = (100 - AlliedMilitaryCommitment) * 0.40 + RivalTradeVolume * 0.30 + PlayerWeaknessFactor * 0.30
     * Normalized in [0.0, 100.0].
     */
    fun calculateBhi(
        alliedMilitaryCommitment: Double,
        rivalTradeVolumePercent: Double,
        playerWeaknessFactor: Double
    ): Double {
        val termCommitment = (100.0 - alliedMilitaryCommitment.coerceIn(0.0, 100.0)) * 0.40
        val termTrade = rivalTradeVolumePercent.coerceIn(0.0, 100.0) * 0.30
        val termWeakness = playerWeaknessFactor.coerceIn(0.0, 100.0) * 0.30
        return (termCommitment + termTrade + termWeakness).coerceIn(0.0, 100.0)
    }
}
