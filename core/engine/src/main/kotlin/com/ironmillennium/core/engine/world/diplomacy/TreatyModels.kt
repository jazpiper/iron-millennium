package com.ironmillennium.core.engine.world.diplomacy

import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.Region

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
    val terms: Map<String, Double> = emptyMap(),
    /** Already reflected in the historical relation baseline, so it adds no R_eq shift (§5.1). */
    val isHistoricalBaseline: Boolean = false
) {
    fun isExpired(turn: Int): Boolean = expiresTurn != null && turn > expiresTurn
    fun involves(nation: NationId): Boolean = parties.contains(nation)

    /** Permanent equilibrium shift ΔR_eq per §5.2; 0 for one-off or non-relational treaty types. */
    val equilibriumShift: Double
        get() = when (type) {
            TreatyType.NON_AGGRESSION_PACT -> 10.0
            TreatyType.DEFENSE_PACT -> 20.0
            TreatyType.BASING_RIGHTS -> 12.0
            TreatyType.FTA -> 8.0
            TreatyType.CURRENCY_SWAP, TreatyType.ARMISTICE -> 0.0
        }
}

enum class AllianceResponse {
    HONOR_FULL,    // Commit full military forces (rho >= 0.2)
    HONOR_LIMITED, // Supply weapons, logistical intelligence, air base access (no direct clash)
    DECLINE        // Dishonor treaty obligations (breach penalty applies)
}

/** An NPC-vs-NPC war (§2.9). [theater] is the first defender's home region; [armisticePressure] ends it at 100. */
data class WarState(
    val warId: String,
    val aggressors: Set<NationId>,
    val defenders: Set<NationId>,
    val startTurn: Int,
    val theater: Region,
    val intensity: Double = 1.0,
    val armisticePressure: Double = 0.0
)
