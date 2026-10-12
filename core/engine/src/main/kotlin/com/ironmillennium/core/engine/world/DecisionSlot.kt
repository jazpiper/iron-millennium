package com.ironmillennium.core.engine.world

/**
 * 5 Decision slots filled each turn by MajorNationAgent.
 */
enum class DecisionSlot(val threshold: Double) {
    REACTION(0.20),
    BUDGET(0.00),
    POSTURE(0.00),
    DIPLOMACY(0.30),
    COVERT(0.40)
}

/**
 * Canonical action catalog identifiers covering diplomacy, covert operations, and warfare.
 */
enum class ActionKey(val isCovert: Boolean = false, val isDiplomatic: Boolean = true) {
    // Diplomatic Actions (18 catalog items)
    ENVOY,
    SUMMIT,
    JOINT_STATEMENT,
    HOST_MULTILATERAL_TALKS,
    NON_AGGRESSION_PACT,
    DEFENSE_PACT,
    BASING_RIGHTS,
    FTA,
    ARMS_SALE,
    ECONOMIC_AID,
    SUSPEND_AID,
    SANCTIONS_TARGETED,
    SANCTIONS_COMPREHENSIVE,
    EMBARGO_RESOURCE,
    UN_RESOLUTION,
    UN_VOTE,
    DENOUNCE,
    EXPEL_DIPLOMATS,
    EXPEDITIONARY_CONTRIBUTION,
    CURRENCY_SWAP,
    SECRET_BARGAIN,
    WITHDRAW_TREATY,

    // Covert Operations (10 catalog items)
    HUMINT_RECRUIT(isCovert = true, isDiplomatic = false),
    COUNTER_INTEL_SWEEP(isCovert = true, isDiplomatic = false),
    STRATEGIC_LEAK(isCovert = true, isDiplomatic = false),
    SIGINT_INTERCEPT(isCovert = true, isDiplomatic = false),
    BACKCHANNEL_CONTACT(isCovert = true, isDiplomatic = false),
    DISINFORMATION(isCovert = true, isDiplomatic = false),
    TECH_ACQUISITION(isCovert = true, isDiplomatic = false),
    CYBER_INTRUSION(isCovert = true, isDiplomatic = false),
    INDUSTRIAL_DISRUPTION(isCovert = true, isDiplomatic = false),
    POLITICAL_INFLUENCE(isCovert = true, isDiplomatic = false),
    DECEPTION(isCovert = true, isDiplomatic = false),

    // Military / Meta Actions
    DECLARE_WAR(isCovert = false, isDiplomatic = false),
    SUE_FOR_PEACE(isCovert = false, isDiplomatic = false),
    ACCEPT_ARMISTICE(isCovert = false, isDiplomatic = false),
    POSTURE_PEACE(isCovert = false, isDiplomatic = false),
    POSTURE_ALERT(isCovert = false, isDiplomatic = false),
    POSTURE_MOBILIZED(isCovert = false, isDiplomatic = false),
    POSTURE_WAR(isCovert = false, isDiplomatic = false),
    BUDGET_ALLOCATION(isCovert = false, isDiplomatic = false),

    // Minor Actor Actions
    RESTART_REACTOR(isCovert = false, isDiplomatic = false),
    MISSILE_TEST(isCovert = false, isDiplomatic = false),
    NUCLEAR_TEST(isCovert = false, isDiplomatic = false),
    EXPEL_INSPECTORS(isCovert = false, isDiplomatic = false),
    ARMED_CLASH(isCovert = false, isDiplomatic = false),
    UN_REFORM_BID(isCovert = false, isDiplomatic = true),
    CIVIL_NUCLEAR_TREATY(isCovert = false, isDiplomatic = true)
}

/**
 * Candidate action evaluated for utility and execution in decision slots.
 */
data class CandidateAction(
    val key: ActionKey,
    val target: NationId? = null,
    val slot: DecisionSlot = DecisionSlot.DIPLOMACY,
    val ppCost: Int = 0,
    val moneyCost: Double = 0.0,
    val duration: Int = 1,
    val isSecret: Boolean = false,
    val payloadString: String = ""
)

/**
 * An action scored by utility scoring function U_n(a).
 */
data class ScoredAction(
    val action: CandidateAction,
    val utility: Double,
    val rationale: List<RationaleTag>
) {
    val score: Double get() = utility
}
