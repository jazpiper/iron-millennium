package com.ironmillennium.core.engine.world.diplomacy

import com.ironmillennium.core.engine.world.NationId

enum class TreatyType {
    NON_AGGRESSION_PACT,
    DEFENSE_PACT,
    BASING_RIGHTS,
    FTA,
    CURRENCY_SWAP,
    ARMISTICE
}

data class Treaty(
    val id: String,
    val type: TreatyType,
    val parties: Set<NationId>,
    val signedTurn: Int,
    val expiresTurn: Int? = null,
    val terms: Map<String, Double> = emptyMap()
) {
    fun isExpired(turn: Int): Boolean = expiresTurn != null && turn > expiresTurn
    fun involves(nation: NationId): Boolean = parties.contains(nation)
}

enum class AllianceResponse {
    HONOR_FULL,    // Commit full military forces (rho >= 0.2)
    HONOR_LIMITED, // Supply weapons, logistical intelligence, air base access (no direct clash)
    DECLINE        // Dishonor treaty obligations (breach penalty applies)
}

data class WarState(
    val warId: String,
    val aggressors: Set<NationId>,
    val defenders: Set<NationId>,
    val startTurn: Int,
    val intensity: Double = 1.0
)
