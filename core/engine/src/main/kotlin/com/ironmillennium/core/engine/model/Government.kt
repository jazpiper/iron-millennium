package com.ironmillennium.core.engine.model

import com.ironmillennium.core.engine.rules.SimulationConstants

/**
 * Government type (POLITICS_PLAN.md §3.1). Only multiplies the B1 terms: [opinionPull] scales the monthly opinion →
 * stability pull, [oppositionDecay] is the opposition stock's monthly decay. DEMOCRACY is the calibrated baseline.
 * [powerStruggleBelow] is the stability under which the regime is at power-struggle (MILITARY: counter-coup) risk.
 */
enum class Government(
    val labelKo: String,
    val opinionPull: Double,
    val oppositionDecay: Double,
    val powerStruggleBelow: Double?
) {
    DEMOCRACY("민주주의", 1.0, SimulationConstants.OPPOSITION_DECAY_MONTHLY, null),
    AUTHORITARIAN("권위주의", 0.6, 0.08, 30.0),
    ONE_PARTY("일당제", 0.5, 0.10, 30.0),
    MILITARY("군정", 0.4, 0.12, 35.0);

    /** Monthly ΔR_ideology toward a nation governed by [other]; DEMOCRACY's affinity is already in the 2000 relations. */
    fun affinityWith(other: Government): Double = when (this) {
        DEMOCRACY -> 0.0
        AUTHORITARIAN -> if (other == AUTHORITARIAN || other == ONE_PARTY) AFFINITY_MONTHLY else 0.0
        ONE_PARTY -> if (other == ONE_PARTY) AFFINITY_MONTHLY else 0.0
        MILITARY -> -AFFINITY_MONTHLY
    }

    /**
     * Extra monthly ΔR toward a democratic major once the player's government crossed the democracy line since [start]
     * (POLITICS_PLAN P4): a former democracy loses the affinity its 2000 relations held, a new democracy gains it.
     */
    fun regimeShiftAffinity(start: Government, other: Government): Double = when {
        other != DEMOCRACY || (start == DEMOCRACY) == (this == DEMOCRACY) -> 0.0
        this == DEMOCRACY -> AFFINITY_MONTHLY
        else -> -AFFINITY_MONTHLY
    }

    companion object {
        /** 0.1/month against the 2% drift moves the resting relation by 5. */
        const val AFFINITY_MONTHLY = 0.1

        /** Enum name, case-insensitive; null for anything else. */
        fun parse(code: String?): Government? = entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) }
    }
}

/** Side of a government leaning (0 dovish .. 1 hawkish, POLITICS_PLAN §3.2) or of a crisis choice. */
enum class Leaning(val labelKo: String) {
    DOVISH("온건"),
    CENTRIST("중도"),
    HAWKISH("강경");

    companion object {
        const val DOVISH_MAX = 0.4
        const val HAWKISH_MIN = 0.6

        fun of(ideology: Double): Leaning = when {
            ideology >= HAWKISH_MIN -> HAWKISH
            ideology <= DOVISH_MAX -> DOVISH
            else -> CENTRIST
        }
    }
}
