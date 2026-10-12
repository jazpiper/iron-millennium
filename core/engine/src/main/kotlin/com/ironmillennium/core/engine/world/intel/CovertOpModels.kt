package com.ironmillennium.core.engine.world.intel

import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.Confidence
import com.ironmillennium.core.engine.world.NationId

/**
 * Knowledge levels under Fog of War:
 * - K0 (< 20): Completely unknown (???)
 * - K1 (20..39): Qualitative (Small / Medium / Large)
 * - K2 (40..59): Bounded +/- 30% range (Confidence B)
 * - K3 (60..79): Bounded +/- 10% range (Confidence A)
 * - K4 (>= 80): Exact deterministic truth
 */
enum class KnowledgeLevel {
    K0, K1, K2, K3, K4
}

/**
 * Field difficulty tiers for Fog of War calculation.
 */
enum class IntelField(val difficulty: Int) {
    MACRO_ECONOMY(0),
    LEADER_PROFILE(0),
    PUBLIC_TREATIES(0),
    DOMESTIC_STABILITY(0),

    MILITARY_DIVISIONS(10),
    DEFENSE_SPENDING(10),
    DEBT_RATIO(10),

    THEATER_READINESS(20),
    SUPPLY_LEVEL(20),
    RESEARCH_PROJECTS(20),
    RESOURCE_STOCKPILES(20),

    BETRAYAL_HAZARD_INDEX(30),
    SECRET_TREATIES(30),
    COVERT_INTENTIONS(30),
    NUCLEAR_STAGE(30)
}

/**
 * 4-Tier blowback severity classification upon detected & attributed operations.
 */
enum class BlowbackSeverity(
    val relationDelta: Double,
    val credibilityDelta: Double,
    val infamyDelta: Double,
    val description: String
) {
    MINOR(-8.0, -2.0, 1.0, "경미 (외교관 추방, 경고)"),
    MODERATE(-15.0, -5.0, 3.0, "중간 (표적 제재, 대칭 사이버 대응)"),
    MAJOR(-25.0, -10.0, 6.0, "중대 (포괄 제재, 자원 통제)"),
    SEVERE(-35.0, -15.0, 10.0, "심각 (포괄 제재, 동맹 배신 위기)")
}

/**
 * Representation of an active or pending intelligence operation.
 */
data class IntelligenceOperation(
    val id: String,
    val type: ActionKey,
    val instigator: NationId,
    val target: NationId,
    val startTurn: Int,
    val duration: Int,
    var progressMonths: Int = 0,
    val targetField: IntelField? = null
) {
    val isComplete: Boolean get() = progressMonths >= duration
}

/**
 * Deterministic resolution result of a covert operation.
 */
data class CovertOpResult(
    val opId: String,
    val type: ActionKey,
    val instigator: NationId,
    val target: NationId,
    val success: Boolean,
    val detected: Boolean,
    val attributed: Boolean,
    val blowbackSeverity: BlowbackSeverity? = null,
    val message: String = ""
)

/**
 * Observed value tuple rendered under Fog of War.
 */
data class ObservedValue(
    val low: Double,
    val high: Double,
    val level: KnowledgeLevel,
    val confidence: Confidence,
    val exactValue: Double? = null,
    val qualitativeText: String? = null,
    val deceptionDetected: Boolean = false
)
