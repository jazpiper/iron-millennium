package com.ironmillennium.core.engine.world.intel

import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.math.DeterministicRng
import kotlin.math.max
import kotlin.math.min

/**
 * 5-Tier Covert Operations Engine:
 * Resolves success, detection risk, attribution, 4-tier blowback, CI adaptation, and intelligence network updates.
 * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §6.
 */
object CovertOpsEngine {

    val INITIAL_TIERS: Map<NationId, Int> = mapOf(
        NationId.USA to 5,
        NationId.RUS to 4,
        NationId.GBR to 4,
        NationId.CHN to 3,
        NationId.FRA to 3,
        NationId.DEU to 3,
        NationId.JPN to 2,
        NationId.IND to 2,
        NationId.PAK to 3,
        NationId.PRK to 2,
        NationId.TWN to 2,
        NationId.IRN to 2,
        NationId.KOR to 1,
        NationId.BRA to 1,
        NationId.IRQ to 1,
        NationId.GEO to 1
    )

    fun getConcurrentOpsCap(tier: Int): Int = tier.coerceIn(1, 5)

    fun getNetworkCap(tier: Int): Int = when (tier.coerceIn(1, 5)) {
        1 -> 40
        2 -> 60
        3 -> 75
        4 -> 90
        else -> 100
    }

    fun isOpUnlocked(op: ActionKey, tier: Int): Boolean = when (op) {
        ActionKey.HUMINT_RECRUIT, ActionKey.COUNTER_INTEL_SWEEP, ActionKey.STRATEGIC_LEAK -> tier >= 1
        ActionKey.SIGINT_INTERCEPT, ActionKey.BACKCHANNEL_CONTACT, ActionKey.DISINFORMATION -> tier >= 2
        ActionKey.TECH_ACQUISITION, ActionKey.CYBER_INTRUSION -> tier >= 3
        ActionKey.INDUSTRIAL_DISRUPTION, ActionKey.POLITICAL_INFLUENCE, ActionKey.DECEPTION -> tier >= 4
        else -> false
    }

    /**
     * Target Counter-Intelligence defense:
     * CI_j = Tier_j + RegimeBonus_j + SweepBonus_j + Adapt_j
     */
    fun calculateTargetCi(
        targetTier: Int,
        isAuthoritarian: Boolean,
        isClosedState: Boolean,
        isSweepActive: Boolean,
        adaptScore: Double
    ): Double {
        val regimeBonus = when {
            isClosedState -> 1.00
            isAuthoritarian -> 0.50
            else -> 0.00
        }
        val sweepBonus = if (isSweepActive) 1.00 else 0.00
        val clampedAdapt = adaptScore.coerceIn(0.0, 1.50)
        return targetTier + regimeBonus + sweepBonus + clampedAdapt
    }

    fun getBaseSuccessRate(type: ActionKey): Double = when (type) {
        ActionKey.HUMINT_RECRUIT -> 0.45
        ActionKey.SIGINT_INTERCEPT -> 0.55
        ActionKey.BACKCHANNEL_CONTACT -> 0.60
        ActionKey.DISINFORMATION -> 0.40
        ActionKey.STRATEGIC_LEAK -> 0.70
        ActionKey.TECH_ACQUISITION -> 0.35
        ActionKey.CYBER_INTRUSION -> 0.50
        ActionKey.INDUSTRIAL_DISRUPTION -> 0.30
        ActionKey.POLITICAL_INFLUENCE -> 0.25
        ActionKey.DECEPTION -> 0.45
        else -> 0.40
    }

    fun getBaseDetectionRate(type: ActionKey): Double = when (type) {
        ActionKey.HUMINT_RECRUIT -> 0.20
        ActionKey.SIGINT_INTERCEPT -> 0.10
        ActionKey.BACKCHANNEL_CONTACT -> 0.15
        ActionKey.DISINFORMATION -> 0.25
        ActionKey.STRATEGIC_LEAK -> 1.00 // Strategic leak is an intentional disclosure
        ActionKey.TECH_ACQUISITION -> 0.30
        ActionKey.CYBER_INTRUSION -> 0.20
        ActionKey.INDUSTRIAL_DISRUPTION -> 0.40
        ActionKey.POLITICAL_INFLUENCE -> 0.45
        ActionKey.DECEPTION -> 0.20
        else -> 0.25
    }

    fun getBlowbackSeverity(type: ActionKey): BlowbackSeverity = when (type) {
        ActionKey.HUMINT_RECRUIT, ActionKey.SIGINT_INTERCEPT, ActionKey.BACKCHANNEL_CONTACT -> BlowbackSeverity.MINOR
        ActionKey.DISINFORMATION, ActionKey.CYBER_INTRUSION, ActionKey.DECEPTION -> BlowbackSeverity.MODERATE
        ActionKey.TECH_ACQUISITION, ActionKey.INDUSTRIAL_DISRUPTION -> BlowbackSeverity.MAJOR
        ActionKey.POLITICAL_INFLUENCE -> BlowbackSeverity.SEVERE
        else -> BlowbackSeverity.MINOR
    }

    /**
     * Resolves a covert operation deterministically using gameSeed + turn + opId.
     */
    fun resolveOperation(
        op: IntelligenceOperation,
        actorTier: Int,
        targetCi: Double,
        networkPoints: Int,
        rng: DeterministicRng
    ): CovertOpResult {
        val bs = getBaseSuccessRate(op.type)
        val bd = getBaseDetectionRate(op.type)

        // Success probability:
        // P_success = clamp(b_s + 0.08*(Tier_i - CI_j) + 0.004*N_{i,j} + 0.05*I[Tier_i == 5], 0.05, 0.95)
        val tier5Bonus = if (actorTier >= 5) 0.05 else 0.0
        val pSuccess = (bs + 0.08 * (actorTier - targetCi) + 0.004 * networkPoints + tier5Bonus)
            .coerceIn(0.05, 0.95)

        val successRoll = rng.nextDouble()
        val success = (successRoll <= pSuccess)

        // Detection probability:
        // P_detect = clamp(b_d * (1 + 0.15*(CI_j - Tier_i)) * (1 - 0.004*N_{i,j}) * (1.80 if failed else 1.00), 0.02, 0.95)
        val failMultiplier = if (!success) 1.80 else 1.00
        val networkDampener = (1.0 - 0.004 * networkPoints).coerceAtLeast(0.10)
        val ciMultiplier = (1.0 + 0.15 * (targetCi - actorTier)).coerceAtLeast(0.20)
        val pDetect = (bd * ciMultiplier * networkDampener * failMultiplier)
            .coerceIn(0.02, 0.95)

        val detectRoll = rng.nextDouble()
        val detected = (detectRoll <= pDetect)

        // Attribution probability (given detection):
        // P_attribution = clamp(0.50 + 0.10*(CI_j - Tier_i), 0.20, 0.90)
        val attributed = if (detected) {
            val pAttr = (0.50 + 0.10 * (targetCi - actorTier)).coerceIn(0.20, 0.90)
            val attrRoll = rng.nextDouble()
            attrRoll <= pAttr
        } else false

        val severity = if (detected && attributed) getBlowbackSeverity(op.type) else null

        val message = when {
            success && !detected -> "[작전 성공] ${op.instigator} -> ${op.target} ${op.type}: 완전 은밀 성공"
            success && detected && !attributed -> "[성공/미귀속 탐지] ${op.instigator} -> ${op.target} ${op.type}: 효과 달성, 적 탐지(출처 미상)"
            success && detected && attributed -> "[성공/피폭로] ${op.instigator} -> ${op.target} ${op.type}: 목표 달성하였으나 공작 주체 발각!"
            !success && !detected -> "[작전 실패] ${op.instigator} -> ${op.target} ${op.type}: 은밀 실패 (적 미인지)"
            !success && detected && !attributed -> "[실패/미귀속] ${op.instigator} -> ${op.target} ${op.type}: 실패 및 적 경계 강화"
            else -> "[작전 발각] ${op.instigator} -> ${op.target} ${op.type}: 작전 실패 및 공작원 체포·외교적 폭로!"
        }

        return CovertOpResult(
            opId = op.id,
            type = op.type,
            instigator = op.instigator,
            target = op.target,
            success = success,
            detected = detected,
            attributed = attributed,
            blowbackSeverity = severity,
            message = message
        )
    }

    /**
     * Evaluates secret diplomacy / bargain interception gate:
     * P_notice = clamp(0.15 + 0.05*(Tier_o - CI_actor) + 0.003*N_{o,actor}, 0.02, 0.80)
     */
    fun evaluateSecretNotice(
        observerTier: Int,
        actorCi: Double,
        observerNetworkOnActor: Int,
        rng: DeterministicRng
    ): Boolean {
        val pNotice = (0.15 + 0.05 * (observerTier - actorCi) + 0.003 * observerNetworkOnActor)
            .coerceIn(0.02, 0.80)
        return rng.nextDouble() <= pNotice
    }
}
