package com.ironmillennium.core.engine.world.intel

import com.ironmillennium.core.engine.world.Confidence
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.math.DeterministicRng
import kotlin.math.max
import kotlin.math.min

/**
 * Fog of War Knowledge Engine:
 * Computes knowledge score K^{score}, levels K0..K4, and generates quarter-stable bounded ranges.
 * Reference: docs/WORLD_AI_DIPLOMACY_INTEL.md §7.
 */
object FogOfWarEngine {

    /**
     * Knowledge score calculation:
     * K^{score}_{i,j,f} = 12 * Tier_i + 0.40 * N_{i,j} + 10 * I[Embassy] + Share_{i,j} + Bonus_{op} - Diff_f
     */
    fun calculateKnowledgeScore(
        observerTier: Int,
        networkPoints: Int,
        hasEmbassy: Boolean,
        allianceSharedBonus: Double = 0.0,
        opBonus: Double = 0.0,
        field: IntelField
    ): Double {
        val embassyTerm = if (hasEmbassy) 10.0 else 0.0
        val raw = 12.0 * observerTier + 0.40 * networkPoints + embassyTerm + allianceSharedBonus + opBonus - field.difficulty
        return raw.coerceIn(0.0, 100.0)
    }

    /**
     * Maps K^{score} to KnowledgeLevel:
     * K0: < 20 (Unknown)
     * K1: 20..39 (Qualitative)
     * K2: 40..59 (+/- 30% range)
     * K3: 60..79 (+/- 10% range)
     * K4: >= 80 (Exact truth)
     */
    fun getKnowledgeLevel(score: Double): KnowledgeLevel = when {
        score >= 80.0 -> KnowledgeLevel.K4
        score >= 60.0 -> KnowledgeLevel.K3
        score >= 40.0 -> KnowledgeLevel.K2
        score >= 20.0 -> KnowledgeLevel.K1
        else -> KnowledgeLevel.K0
    }

    /**
     * Generates an ObservedValue for numeric metrics under Fog of War.
     * Quarter-stable seed: uses floor(turn / 3) to prevent month-to-month oscillation while stopping reverse engineering.
     * Deception: if target is running DECEPTION and observer has K <= K2, shifts range by +/- 15%.
     */
    fun observeValue(
        trueValue: Double,
        level: KnowledgeLevel,
        observer: NationId,
        target: NationId,
        field: IntelField,
        turn: Int,
        seed: Long,
        isTargetDeceiving: Boolean = false
    ): ObservedValue {
        if (level == KnowledgeLevel.K4) {
            return ObservedValue(
                low = trueValue,
                high = trueValue,
                level = KnowledgeLevel.K4,
                confidence = Confidence.A,
                exactValue = trueValue
            )
        }

        if (level == KnowledgeLevel.K0) {
            return ObservedValue(
                low = 0.0,
                high = 0.0,
                level = KnowledgeLevel.K0,
                confidence = Confidence.C,
                qualitativeText = "알 수 없음 (???)"
            )
        }

        if (level == KnowledgeLevel.K1) {
            val qualText = when {
                trueValue < 50.0 -> "소규모"
                trueValue < 120.0 -> "보통"
                else -> "대규모"
            }
            return ObservedValue(
                low = 0.0,
                high = 0.0,
                level = KnowledgeLevel.K1,
                confidence = Confidence.C,
                qualitativeText = qualText
            )
        }

        // Bounded range width: e = 0.60 for K2 (+/- 30%), e = 0.20 for K3 (+/- 10%)
        val e = if (level == KnowledgeLevel.K2) 0.60 else 0.20
        val quarter = turn / 3
        val rng = DeterministicRng.fromSeed(seed, observer.ordinal.toLong(), target.ordinal.toLong(), field.ordinal.toLong(), quarter.toLong())
        val u = 0.15 + 0.70 * rng.nextDouble() // u in [0.15, 0.85]

        var low = trueValue * (1.0 - e * u)
        var high = trueValue * (1.0 + e * (1.0 - u))

        var deceptionShifted = false
        var conf = if (level == KnowledgeLevel.K3) Confidence.A else Confidence.B

        if (isTargetDeceiving && level <= KnowledgeLevel.K2) {
            val shiftDirection = if (rng.nextDouble() > 0.5) 1.15 else 0.85
            low *= shiftDirection
            high *= shiftDirection
            deceptionShifted = true
            conf = Confidence.C
        }

        return ObservedValue(
            low = min(low, high),
            high = max(low, high),
            level = level,
            confidence = conf,
            deceptionDetected = deceptionShifted
        )
    }
}
