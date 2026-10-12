package com.ironmillennium.core.engine.world.agent

/**
 * 7-Dimensional personality vector quantifying national leadership tendencies in [0.0, 1.0]^7:
 * - aggression (A): preference for military intimidation and coercive leverage
 * - riskTolerance (R): willingness to absorb instability and variance
 * - multilateralism (M): commitment to international treaties and institutions
 * - econPriority (E): weight on GDP growth and avoiding fiscal disruption
 * - treatyFidelity (F): honouring treaties and alliance guarantees
 * - opportunism (O): tendency to exploit rivals in distress
 * - prestige (P): desire for superpower optics, summits, and UN stature
 */
data class PersonalityVector(
    val aggression: Double,
    val riskTolerance: Double,
    val multilateralism: Double,
    val econPriority: Double,
    val treatyFidelity: Double,
    val opportunism: Double,
    val prestige: Double
) {
    init {
        require(aggression in 0.0..1.0) { "aggression out of bounds: $aggression" }
        require(riskTolerance in 0.0..1.0) { "riskTolerance out of bounds: $riskTolerance" }
        require(multilateralism in 0.0..1.0) { "multilateralism out of bounds: $multilateralism" }
        require(econPriority in 0.0..1.0) { "econPriority out of bounds: $econPriority" }
        require(treatyFidelity in 0.0..1.0) { "treatyFidelity out of bounds: $treatyFidelity" }
        require(opportunism in 0.0..1.0) { "opportunism out of bounds: $opportunism" }
        require(prestige in 0.0..1.0) { "prestige out of bounds: $prestige" }
    }

    /**
     * Maps the 7D personality vector into action scoring utility weights:
     * w_sec   = 0.60 + 0.40 * A
     * w_econ  = 0.40 + 0.80 * E
     * w_pres  = 0.20 + 0.80 * P
     * w_rel   = 0.30 + 0.70 * M
     * w_risk  = 1.20 * (1.0 - R)
     * w_fid   = 2.00 * F
     * w_opp   = 1.00 * O
     * w_dom   = 0.80 if democracy else 0.40
     */
    fun toUtilityWeights(isDemocracy: Boolean): UtilityWeights {
        return UtilityWeights(
            wSec = 0.60 + 0.40 * aggression,
            wEcon = 0.40 + 0.80 * econPriority,
            wPres = 0.20 + 0.80 * prestige,
            wRel = 0.30 + 0.70 * multilateralism,
            wRisk = 1.20 * (1.0 - riskTolerance),
            wFid = 2.00 * treatyFidelity,
            wOpp = 1.00 * opportunism,
            wDom = if (isDemocracy) 0.80 else 0.40
        )
    }
}

/**
 * Derived utility weights for multi-attribute evaluation of candidate actions.
 */
data class UtilityWeights(
    val wSec: Double,
    val wEcon: Double,
    val wPres: Double,
    val wRel: Double,
    val wRisk: Double,
    val wFid: Double,
    val wOpp: Double,
    val wDom: Double
)
