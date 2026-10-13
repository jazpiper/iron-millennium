package com.ironmillennium.core.engine.rules

import com.ironmillennium.core.engine.world.math.DeterministicRng
import kotlin.math.max

/**
 * One month of post-2010 macro shocks before the engine's multipliers: [globalDrag] and [tradeLossFraction] scale by
 * trade exposure × difficulty, [nationalDrag] by difficulty only (EXTENDED_RULE_PLAN.md §3.2).
 */
data class MacroShock(
    val globalDrag: Double = 0.0,
    val nationalDrag: Double = 0.0,
    val oilShockFactor: Double = 0.0,
    val tradeLossFraction: Double = 0.0
)

/**
 * Seeded shock calendar for the extended phase, replacing the scheduled act shocks. Each calendar year from 2010 rolls a
 * global recession, a national recession and a commodity (oil) shock from (seed, kind, nation, year), so it needs no saved state.
 */
object ExtendedMacroShocks {

    enum class Kind(val key: Long) { GLOBAL_RECESSION(1L), NATIONAL_RECESSION(2L), COMMODITY(3L) }

    /** A rolled shock: active on turns [startTurn, startTurn + months), with a monthly drag or oil factor of [size]. */
    data class Episode(val kind: Kind, val startTurn: Int, val months: Int, val size: Double) {
        fun isActive(turn: Int): Boolean = turn >= startTurn && turn < startTurn + months
    }

    private const val STREAM_KEY = 0x4D41435EL
    private const val FIRST_YEAR = 2010

    fun at(seed: Long, nationIso: String, turn: Int): MacroShock {
        val year = 2000 + (turn - 1) / 12
        // Episodes last at most 12 months, so only this year's and last year's rolls can reach this turn.
        val active = (max(FIRST_YEAR, year - 1)..year).flatMap { episodes(seed, nationIso, it) }.filter { it.isActive(turn) }
        var shock = MacroShock()
        for (e in active) {
            shock = when (e.kind) {
                Kind.GLOBAL_RECESSION -> shock.copy(
                    globalDrag = shock.globalDrag + e.size,
                    tradeLossFraction = shock.tradeLossFraction + e.size * SimulationConstants.EXT_RECESSION_TRADE_LOSS_PER_DRAG
                )
                Kind.NATIONAL_RECESSION -> shock.copy(nationalDrag = shock.nationalDrag + e.size)
                Kind.COMMODITY -> shock.copy(
                    oilShockFactor = max(shock.oilShockFactor, e.size),
                    tradeLossFraction = shock.tradeLossFraction + SimulationConstants.SHOCK_COMMODITY_GDP_FRACTION
                )
            }
        }
        return shock
    }

    /** The episodes rolled for calendar [year] (empty before 2010); the global roll ignores the nation so a game shares it. */
    fun episodes(seed: Long, nationIso: String, year: Int): List<Episode> {
        if (year < FIRST_YEAR) return emptyList()
        val nationKey = nationIso.uppercase().hashCode().toLong()
        return Kind.entries.mapNotNull { kind ->
            val spec = SimulationConstants.EXT_SHOCKS.getValue(kind)
            // Year last, like the business cycle: (seed xor year) first would let small seeds share rolls.
            val rng = DeterministicRng.fromSeed(seed, STREAM_KEY, kind.key, if (kind == Kind.GLOBAL_RECESSION) 0L else nationKey, year.toLong())
            if (rng.nextDouble() >= spec.probabilityPerYear) return@mapNotNull null
            val startTurn = (year - 2000) * 12 + 1 + rng.nextInt(12)
            val months = spec.months.first + rng.nextInt(spec.months.last - spec.months.first + 1)
            val size = spec.size.start + rng.nextDouble() * (spec.size.endInclusive - spec.size.start)
            Episode(kind, startTurn, months, size)
        }
    }
}

/** Per-kind roll: yearly probability, duration range (months, at most 12) and size range (monthly drag or oil factor). */
data class ShockSpec(val probabilityPerYear: Double, val months: IntRange, val size: ClosedFloatingPointRange<Double>)
