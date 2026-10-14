package com.ironmillennium.core.engine.cast

import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.NationId

/** Cast slots (NARRATIVE_PLAN §3.1); the four ministers are the cabinet's DEFENSE/FOREIGN/FINANCE/INTEL ministers. */
enum class CastRole(val ministryKey: String?) {
    DEFENSE("DEFENSE"),
    FOREIGN("FOREIGN"),
    FINANCE("FINANCE"),
    INTEL("INTEL"),
    OPPOSITION(null),
    REPORTER(null),
    RIVAL(null);

    val isMinister: Boolean get() = ministryKey != null

    companion object {
        val MINISTERS: List<CastRole> = entries.filter { it.isMinister }

        fun parse(code: String?): CastRole? = entries.firstOrNull { it.name == code }
    }
}

/** Why a member left or came back. The first four are threshold events with data effects ([CastRules.events]). */
enum class CastEventKind {
    RESIGNATION,
    DISMISSAL,
    BETRAYAL,
    RETURN,
    CABINET_CHANGE,
    TOOK_POWER;

    companion object {
        fun parse(code: String?): CastEventKind? = entries.firstOrNull { it.name == code }
    }
}

/** One cast member; loyalty and influence are 0-100 engine values that revert toward their anchors. */
data class CastMember(
    val id: Int,
    val role: CastRole,
    /** Pool form "한글 (Latin)". */
    val name: String,
    val nation: NationId,
    val leaning: Leaning,
    val speech: String,
    val career: String,
    val loyalty: Double,
    val influence: Double,
    val loyaltyAnchor: Double,
    val influenceAnchor: Double,
    val joinedTurn: Int,
    /** The member's latest crisis advice (N4 advisor debate) and whether the player took it; null before any. */
    val lastAdvice: AdviceRecord? = null
) {
    /** The Korean half of [name], used in Korean text. */
    val displayName: String get() = name.substringBefore(" (").trim()
}

/** Advice given on [turn]'s crisis; [followed] = the player took the choice it pointed at. */
data class AdviceRecord(val turn: Int, val followed: Boolean)

data class FormerMember(val member: CastMember, val leftTurn: Int, val reason: CastEventKind)

/** A cast change: [member] left (or came back for RETURN); [successor] took the slot; [modifiers] apply to the state. */
data class CastEvent(
    val kind: CastEventKind,
    val turn: Int,
    val member: CastMember,
    val successor: CastMember?,
    val modifiers: Map<String, Double> = emptyMap()
)

/**
 * The session's cast. [drawn] is the cursor into the seeded permutation of the player nation's cast pool and [nextId]
 * the next member id, so every later draw is a pure function of (game seed, cast).
 */
data class Cast(
    val nation: NationId,
    val members: List<CastMember>,
    val former: List<FormerMember>,
    val nextId: Int,
    val drawn: Int,
    /** The SCIENCE_TECH minister: a pool name only (no loyalty, no events), redrawn with each new cabinet. */
    val science: String? = null,
    /** Every name that left the cast or the science ministry this session; unlike [former] never trimmed. */
    val pastNames: Set<String> = emptySet()
) {
    fun member(role: CastRole): CastMember? = members.firstOrNull { it.role == role }

    val ministers: List<CastMember> get() = members.filter { it.role.isMinister }

    /** Every pool name this session has put on stage: current members, the science minister and [pastNames]. */
    val everNamed: Set<String> get() = members.map { it.name }.toSet() + listOfNotNull(science) + pastNames
}
