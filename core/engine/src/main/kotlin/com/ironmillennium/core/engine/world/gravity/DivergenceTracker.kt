package com.ironmillennium.core.engine.world.gravity

import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.Region
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import kotlin.math.abs
import kotlin.math.ln

/**
 * Historical baseline reference data for relations and GDP.
 */
object HistoricalBaselines {

    val CORE_BILATERAL_PAIRS: List<Pair<NationId, NationId>> = listOf(
        NationId.USA to NationId.RUS,
        NationId.USA to NationId.CHN,
        NationId.USA to NationId.GBR,
        NationId.USA to NationId.DEU,
        NationId.USA to NationId.FRA,
        NationId.USA to NationId.JPN,
        NationId.USA to NationId.KOR,
        NationId.CHN to NationId.JPN,
        NationId.CHN to NationId.RUS,
        NationId.KOR to NationId.PRK,
        NationId.IND to NationId.PAK
    )

    /** Major-power rivalries with a 2000s border, territorial or bloc dispute; only these can coerce or attack the player. */
    val MAJOR_RIVALRIES: List<Pair<NationId, NationId>> = listOf(
        NationId.USA to NationId.RUS,
        NationId.USA to NationId.CHN,
        NationId.CHN to NationId.JPN,
        NationId.CHN to NationId.KOR,
        NationId.CHN to NationId.IND,
        NationId.RUS to NationId.JPN,
        NationId.RUS to NationId.GBR,
        NationId.RUS to NationId.DEU,
        NationId.RUS to NationId.FRA
    )

    fun plausibleRivals(nation: NationId): Set<NationId> =
        MAJOR_RIVALRIES.mapNotNullTo(mutableSetOf()) { (a, b) -> if (a == nation) b else if (b == nation) a else null }

    /** Baseline historical relations for the 11 core pairs at turn t */
    fun getHistoricalRelation(pair: Pair<NationId, NationId>, turn: Int): Double {
        val (a, b) = pair
        return when {
            (a == NationId.USA && b == NationId.RUS) || (a == NationId.RUS && b == NationId.USA) -> {
                when {
                    turn <= 21 -> 45.0
                    turn <= 72 -> 35.0
                    else -> 15.0
                }
            }
            (a == NationId.USA && b == NationId.CHN) || (a == NationId.CHN && b == NationId.USA) -> {
                when {
                    turn <= 24 -> 30.0
                    turn <= 80 -> 40.0
                    else -> 25.0
                }
            }
            (a == NationId.USA && b == NationId.GBR) || (a == NationId.GBR && b == NationId.USA) -> 85.0
            (a == NationId.USA && b == NationId.DEU) || (a == NationId.DEU && b == NationId.USA) -> {
                if (turn in 37..70) 30.0 else 60.0
            }
            (a == NationId.USA && b == NationId.FRA) || (a == NationId.FRA && b == NationId.USA) -> {
                if (turn in 37..65) 20.0 else 55.0
            }
            (a == NationId.USA && b == NationId.JPN) || (a == NationId.JPN && b == NationId.USA) -> 80.0
            (a == NationId.USA && b == NationId.KOR) || (a == NationId.KOR && b == NationId.USA) -> {
                if (turn in 25..55) 45.0 else 70.0
            }
            (a == NationId.CHN && b == NationId.JPN) || (a == NationId.JPN && b == NationId.CHN) -> {
                if (turn in 60..85) 15.0 else 35.0
            }
            (a == NationId.CHN && b == NationId.RUS) || (a == NationId.RUS && b == NationId.CHN) -> 60.0
            (a == NationId.KOR && b == NationId.PRK) || (a == NationId.PRK && b == NationId.KOR) -> {
                when {
                    turn <= 36 -> -25.0
                    turn <= 80 -> -35.0
                    else -> -60.0
                }
            }
            (a == NationId.IND && b == NationId.PAK) || (a == NationId.PAK && b == NationId.IND) -> {
                if (turn in 24..40) -65.0 else -40.0
            }
            else -> 0.0
        }
    }

    /** 2000 Baseline GDP in USD */
    val BASE_GDP_2000: Map<NationId, Double> = mapOf(
        NationId.USA to 10_250_000_000_000.0,
        NationId.JPN to 4_880_000_000_000.0,
        NationId.DEU to 1_950_000_000_000.0,
        NationId.GBR to 1_660_000_000_000.0,
        NationId.FRA to 1_370_000_000_000.0,
        NationId.CHN to 1_210_000_000_000.0,
        NationId.BRA to 655_000_000_000.0,
        NationId.KOR to 570_000_000_000.0,
        NationId.IND to 470_000_000_000.0,
        NationId.RUS to 260_000_000_000.0
    )

    /** Historical annual growth approximation for GDP trajectory */
    val ANNUAL_GROWTH: Map<NationId, Double> = mapOf(
        NationId.USA to 0.025,
        NationId.JPN to 0.010,
        NationId.DEU to 0.015,
        NationId.GBR to 0.022,
        NationId.FRA to 0.018,
        NationId.CHN to 0.095,
        NationId.BRA to 0.035,
        NationId.KOR to 0.045,
        NationId.IND to 0.070,
        NationId.RUS to 0.065
    )

    fun getHistoricalGdp(nation: NationId, turn: Int): Double {
        val base = BASE_GDP_2000[nation] ?: 500_000_000_000.0
        val growth = ANNUAL_GROWTH[nation] ?: 0.03
        val years = (turn - 1) / 12.0
        return base * Math.pow(1.0 + growth, years)
    }

    /** One-month step of the same trajectory: getHistoricalGdp(n, t) * factor == getHistoricalGdp(n, t + 1). */
    fun monthlyGrowthFactor(nation: NationId): Double =
        Math.pow(1.0 + (ANNUAL_GROWTH[nation] ?: 0.03), 1.0 / 12.0)
}

/**
 * Computes global and regional divergence indices (D_t and D_r).
 * Formulated in docs/WORLD_AI_DIPLOMACY_INTEL.md §3.2.
 */
object DivergenceTracker {

    private val LN_2 = ln(2.0)

    /**
     * Calculates the Global Divergence Index D_t in [0.0, 1.0].
     * D_t = clamp(0.35 D_rel + 0.25 D_pow + 0.25 D_evt + 0.15 D_lead, 0, 1)
     */
    fun calculateGlobalDivergence(
        turn: Int,
        currentRelations: Map<Pair<NationId, NationId>, Double>,
        currentGdp: Map<NationId, Double>,
        anchors: List<HistoricalAnchor>,
        activeLeaders: Map<NationId, String>,
        playerNation: NationId? = null
    ): Double {
        val dRel = calculateRelationsDivergence(turn, currentRelations)
        val dPow = calculatePowerDivergence(turn, currentGdp)
        val dEvt = calculateEventDivergence(turn, anchors)
        val dLead = calculateLeadershipDivergence(turn, activeLeaders, playerNation)

        val total = 0.35 * dRel + 0.25 * dPow + 0.25 * dEvt + 0.15 * dLead
        return total.coerceIn(0.0, 1.0)
    }

    /**
     * Relations divergence across 11 core bilateral geopolitical axes.
     */
    fun calculateRelationsDivergence(
        turn: Int,
        currentRelations: Map<Pair<NationId, NationId>, Double>
    ): Double {
        val pairs = HistoricalBaselines.CORE_BILATERAL_PAIRS
        if (pairs.isEmpty()) return 0.0

        var sumDeviation = 0.0
        for (pair in pairs) {
            val hist = HistoricalBaselines.getHistoricalRelation(pair, turn)
            val current = currentRelations[pair]
                ?: currentRelations[pair.second to pair.first]
                ?: hist
            val dev = abs(current - hist) / 50.0
            sumDeviation += dev
        }
        return (sumDeviation / pairs.size).coerceIn(0.0, 1.0)
    }

    /**
     * Economic power divergence based on logarithmic GDP differences across 10 major nations.
     */
    fun calculatePowerDivergence(
        turn: Int,
        currentGdp: Map<NationId, Double>
    ): Double {
        val majors = NationId.MAJOR_NATIONS
        var sumLogDiff = 0.0
        for (nation in majors) {
            val histGdp = HistoricalBaselines.getHistoricalGdp(nation, turn)
            val simGdp = currentGdp[nation] ?: histGdp
            val ratio = if (simGdp > 0.0 && histGdp > 0.0) simGdp / histGdp else 1.0
            sumLogDiff += abs(ln(ratio)) / LN_2
        }
        return (sumLogDiff / majors.size).coerceIn(0.0, 1.0)
    }

    /**
     * Historical anchor divergence tracking derailed/alternative anchors whose windows have expired.
     */
    fun calculateEventDivergence(
        turn: Int,
        anchors: List<HistoricalAnchor>
    ): Double {
        val matureAnchors = anchors.filter { it.window.last < turn }
        if (matureAnchors.isEmpty()) return 0.0

        val totalMatureStrength = matureAnchors.sumOf { it.strength }
        if (totalMatureStrength <= 0.0) return 0.0

        var derailedStrength = 0.0
        for (a in matureAnchors) {
            if (a.isDerailed) {
                derailedStrength += a.strength
            } else if (a.isAlternative) {
                derailedStrength += 0.30 * a.strength
            }
        }
        return (derailedStrength / totalMatureStrength).coerceIn(0.0, 1.0)
    }

    /**
     * Leadership divergence measuring the fraction of major NPC nations whose ruling leader differs from history.
     * The player's own nation is excluded when given (§3.2 D_lead counts NPCs only). Past the 2009 timeline no leader is
     * historical, so fictional successors do not count as divergence.
     */
    fun calculateLeadershipDivergence(
        turn: Int,
        activeLeaders: Map<NationId, String>,
        playerNation: NationId? = null
    ): Double {
        val npcMajors = NationId.MAJOR_NATIONS.filter { it != playerNation }
        if (npcMajors.isEmpty()) return 0.0

        var nonHistoricalCount = 0
        for (nation in npcMajors) {
            val histLeader = LeaderProfileCatalog.historicalProfile(nation, turn)?.name ?: continue
            val actual = activeLeaders[nation] ?: histLeader
            if (actual != histLeader) {
                nonHistoricalCount++
            }
        }
        return (nonHistoricalCount.toDouble() / npcMajors.size).coerceIn(0.0, 1.0)
    }

    /**
     * Regional divergence clustered by theater:
     * D_tilde_{r,t} = 0.60 * D_{r,t} + 0.40 * D_t
     */
    fun calculateRegionalDivergence(
        region: Region,
        globalDivergence: Double,
        turn: Int,
        currentRelations: Map<Pair<NationId, NationId>, Double>,
        anchors: List<HistoricalAnchor>
    ): Double {
        val regionalPairs = HistoricalBaselines.CORE_BILATERAL_PAIRS.filter { (a, b) ->
            a.region == region || b.region == region
        }
        val dRel = if (regionalPairs.isNotEmpty()) {
            val sum = regionalPairs.sumOf { pair ->
                val hist = HistoricalBaselines.getHistoricalRelation(pair, turn)
                val curr = currentRelations[pair] ?: currentRelations[pair.second to pair.first] ?: hist
                abs(curr - hist) / 50.0
            }
            (sum / regionalPairs.size).coerceIn(0.0, 1.0)
        } else globalDivergence

        val matureRegionalAnchors = anchors.filter { it.region == region && it.window.last < turn }
        val dEvt = if (matureRegionalAnchors.isNotEmpty()) {
            val matureStrength = matureRegionalAnchors.sumOf { it.strength }
            val derailedStrength = matureRegionalAnchors.sumOf {
                if (it.isDerailed) it.strength else if (it.isAlternative) 0.3 * it.strength else 0.0
            }
            (derailedStrength / matureStrength).coerceIn(0.0, 1.0)
        } else globalDivergence

        val regionalD = (0.5 * dRel + 0.5 * dEvt).coerceIn(0.0, 1.0)
        return (0.60 * regionalD + 0.40 * globalDivergence).coerceIn(0.0, 1.0)
    }
}
