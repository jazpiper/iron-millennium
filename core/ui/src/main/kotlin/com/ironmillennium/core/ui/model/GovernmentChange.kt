package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.Government

/**
 * Why the player's government changed (POLITICS_PLAN §3.3). [regimeCrisis] causes are regime-transition crisis choices and
 * count toward its cap; [newLeader] causes seat a fictional leader of [successorIdeology].
 */
enum class GovernmentChangeCause(val labelKo: String, val regimeCrisis: Boolean, val newLeader: Boolean) {
    MILITARY_TAKEOVER("군부 집권", regimeCrisis = true, newLeader = true),
    REVOLUTION("혁명 정부 수립", regimeCrisis = true, newLeader = true),
    MARTIAL_LAW("계엄 선포", regimeCrisis = true, newLeader = false),
    AMENDMENT("개헌", regimeCrisis = false, newLeader = false);

    /** Leaning (0 dovish .. 1 hawkish) of the leader this cause seats: a junta leans hawkish, a revolution flips the incumbent's. */
    fun successorIdeology(incumbent: Double): Double = when (this) {
        MILITARY_TAKEOVER -> maxOf(incumbent, MILITARY_LEADER_MIN_IDEOLOGY)
        REVOLUTION -> 1.0 - incumbent
        MARTIAL_LAW, AMENDMENT -> incumbent
    }

    companion object {
        const val MILITARY_LEADER_MIN_IDEOLOGY = 0.75

        fun parse(code: String?): GovernmentChangeCause? = entries.firstOrNull { it.name == code }
    }
}

/** One change of the player's government, kept in [ReignRecords] (session extras) and shown on the extended scorecard. */
data class GovernmentChange(
    val turn: Int,
    val from: Government,
    val to: Government,
    val cause: GovernmentChangeCause,
    val leader: String
)
