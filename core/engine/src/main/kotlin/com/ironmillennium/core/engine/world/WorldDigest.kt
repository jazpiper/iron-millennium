package com.ironmillennium.core.engine.world

/**
 * Immutable world digest constructed during Phase 6g for downstream SLM consumption.
 * Strictly respects the information firewall: unintercepted secret actions are never included.
 */
data class WorldDigest(
    val turn: Int,
    val records: List<NpcActionRecord>,
    val dossier: DiplomaticDossier? = null,
    val gravityBand: GravityBand
)

/**
 * Structured record representing a resolved NPC action.
 * Conforms to both PROJECT.md interface contract and WORLD_AI_DIPLOMACY_INTEL.md specification.
 */
data class NpcActionRecord(
    val actor: String,
    val actionType: String,
    val target: String? = null,
    val justification: String = "",
    val isHistorical: Boolean = false,
    val visibility: Visibility = Visibility.PUBLIC,
    val magnitude: Int = 1,
    val rationale: List<RationaleTag> = emptyList(),
    val leader: String = "",
    val quoteSeed: String = ""
) {
    /** Alias for actionType to support both schemas */
    val action: String get() = actionType
}

/**
 * Secret diplomatic intelligence dossier generated when an ally has high betrayal risk (BHI > 75)
 * and the intelligence was successfully intercepted.
 */
data class DiplomaticDossier(
    val actor: String,
    val counterpart: String,
    val formalRelation: Int,
    val bhi: Double,
    val confidence: String
)

/**
 * Visibility tier governing perception and SLM handoff.
 */
enum class Visibility {
    PUBLIC,
    INTERCEPTED,
    SECRET
}

/**
 * Historical gravity band used for narrative tone conditioning.
 */
enum class GravityBand {
    HISTORICAL, // G >= 0.60: strict adherence to historical terminology and timeline
    DRIFTING,   // 0.30 <= G < 0.60: plausible alternative history, subtle drifts
    DIVERGED    // G < 0.30: profound historical divergence, full sandbox behavior
}

/**
 * Confidence grading for intelligence observations.
 */
enum class Confidence {
    A, // High confidence (exact or tight boundary)
    B, // Medium confidence (approximate range)
    C  // Low confidence (deception detected or wide boundary)
}

/**
 * Structured rationale contributor tags.
 */
enum class RationaleTag {
    NONPROLIF,
    COUNTER_TERROR,
    ENERGY,
    TRADE,
    PRESTIGE,
    ALLIANCE_DUTY,
    RETALIATION,
    OPPORTUNISM,
    DOMESTIC,
    REGIONAL_STABILITY,
    HISTORICAL_TREND
}
