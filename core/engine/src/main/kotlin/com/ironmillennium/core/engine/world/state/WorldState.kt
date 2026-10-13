package com.ironmillennium.core.engine.world.state

import com.ironmillennium.core.engine.world.*
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.diplomacy.WarState
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchor
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchorRegistry
import com.ironmillennium.core.engine.world.gravity.HistoricalBaselines
import com.ironmillennium.core.engine.world.intel.CovertOpsEngine
import com.ironmillennium.core.engine.world.script.MinorActorScript
import com.ironmillennium.core.engine.world.script.MinorActorState

/**
 * Complete immutable geopolitical state of the 16-nation world simulation.
 */
data class WorldState(
    val turn: Int = 1,
    val relations: Map<Pair<NationId, NationId>, Double>,
    val equilibriumRelations: Map<Pair<NationId, NationId>, Double>,
    val militaryStrengths: Map<NationId, Double>,
    val gdp: Map<NationId, Double>,
    val treasury: Map<NationId, Double>,
    val politicalPower: Map<NationId, Int>,
    val stability: Map<NationId, Double>,
    val activeTreaties: List<Treaty>,
    val minorActors: Map<NationId, MinorActorState>,
    val intelTiers: Map<NationId, Int>,
    val intelNetworks: Map<Pair<NationId, NationId>, Int>,
    val ciAdaptation: Map<NationId, Double>,
    val infamy: Map<NationId, Double>,
    val credibility: Map<NationId, Double>,
    val memories: Map<NationId, NpcMemory>,
    val activeAnchors: List<HistoricalAnchor>,
    val activeWars: List<WarState> = emptyList(),
    val flags: Set<String> = emptySet(),
    val globalGravity: Double = 1.0,
    val regionalGravity: Map<Region, Double> = Region.entries.associateWith { 1.0 },
    val lastDigest: WorldDigest? = null,
    /** Ruling leader name per major nation; compared against the catalog for D_lead (§3.2). */
    val leaders: Map<NationId, String> = emptyMap(),
    /** Extended-reign (T121+) NPC terms; empty in the campaign, derived from [leaders] when an old save lacks them. */
    val leaderTerms: Map<NationId, LeaderTerm> = emptyMap(),
    /** Consecutive turns the player's rival relation has been in WAR_CRISIS (<= -70), §2.9. */
    val playerWarCrisisTurns: Int = 0,
    /** Consecutive WAR_CRISIS turns per NPC pair (lower ordinal first), §2.9 gate 1; pairs at 0 are absent. */
    val npcWarCrisisTurns: Map<Pair<NationId, NationId>, Int> = emptyMap()
) {
    /**
     * The player's rival: among its historical rivals ([HistoricalBaselines.plausibleRivals]) that are not allies, the one
     * with the lowest relation to [player], then the strongest, then by name. Null when no such rival exists (e.g. BRA).
     */
    fun rivalOf(player: NationId): NationId? {
        val allies = defensePactPartners(player)
        return HistoricalBaselines.plausibleRivals(player).filter { it !in allies }
            .minWithOrNull(compareBy<NationId>({ getRelation(it, player) }, { -(militaryStrengths[it] ?: 0.0) }, { it.name }))
    }

    /** A war with 3+ belligerents fought in [region]; distant expeditions (e.g. Iraq) do not raise the home region's band. */
    fun hasRegionalWorldWar(region: Region): Boolean =
        activeWars.any { war -> war.theater == region && (war.aggressors + war.defenders).size >= 3 }

    fun getRelation(a: NationId, b: NationId): Double {
        if (a == b) return 100.0
        return relations[a to b] ?: relations[b to a] ?: 0.0
    }

    /** Nations bound to [nation] by an unexpired DEFENSE_PACT. */
    fun defensePactPartners(nation: NationId): Set<NationId> =
        activeTreaties
            .filter { it.type == TreatyType.DEFENSE_PACT && it.involves(nation) && !it.isExpired(turn) }
            .flatMapTo(mutableSetOf()) { it.parties }
            .apply { remove(nation) }

    /** USA when it is a defense partner, otherwise the militarily strongest partner; null without allies. */
    fun mainAlly(nation: NationId): NationId? {
        val partners = defensePactPartners(nation)
        if (NationId.USA in partners) return NationId.USA
        return partners.maxByOrNull { militaryStrengths[it] ?: 0.0 }
    }

    fun getNetwork(instigator: NationId, target: NationId): Int {
        return intelNetworks[instigator to target] ?: 0
    }

    fun hasFlag(flag: String): Boolean = flags.contains(flag)

    companion object {
        fun initial(startTurn: Int = 1): WorldState {
            val initialRelations = mutableMapOf<Pair<NationId, NationId>, Double>()
            val initialEqRelations = mutableMapOf<Pair<NationId, NationId>, Double>()

            // Populate from historical baseline
            for (pair in HistoricalBaselines.CORE_BILATERAL_PAIRS) {
                val rel = HistoricalBaselines.getHistoricalRelation(pair, startTurn)
                initialRelations[pair] = rel
                initialRelations[pair.second to pair.first] = rel
                initialEqRelations[pair] = rel
                initialEqRelations[pair.second to pair.first] = rel
            }

            // Cross-populate all remaining pairs (core pairs above already cover USA's allies and RUS–CHN)
            for (a in NationId.entries) {
                for (b in NationId.entries) {
                    if (a != b && !initialRelations.containsKey(a to b)) {
                        val defaultRel = when {
                            (a == NationId.CHN && b == NationId.PRK) -> 50.0
                            (a == NationId.USA && b == NationId.PRK) -> -60.0
                            (a == NationId.USA && b == NationId.IRQ) -> -70.0
                            (a == NationId.USA && b == NationId.IRN) -> -65.0
                            else -> 10.0
                        }
                        initialRelations[a to b] = defaultRel
                        initialRelations[b to a] = defaultRel
                        initialEqRelations[a to b] = defaultRel
                        initialEqRelations[b to a] = defaultRel
                    }
                }
            }

            // Military strengths (roughly matching military divisions and archetypes)
            val ms = mapOf(
                NationId.USA to 5500.0,
                NationId.RUS to 3200.0,
                NationId.CHN to 3000.0,
                NationId.KOR to 1800.0,
                NationId.JPN to 1600.0,
                NationId.GBR to 1400.0,
                NationId.FRA to 1400.0,
                NationId.DEU to 1200.0,
                NationId.IND to 2200.0,
                NationId.BRA to 800.0,
                NationId.PRK to 850.0,
                NationId.TWN to 600.0,
                NationId.PAK to 950.0,
                NationId.IRQ to 700.0,
                NationId.IRN to 750.0,
                NationId.GEO to 150.0
            )

            // Starting Treaties
            val treaties = listOf(
                Treaty("TRT_US_KOR_MUTUAL_DEFENSE", TreatyType.DEFENSE_PACT, setOf(NationId.USA, NationId.KOR), 1, isHistoricalBaseline = true),
                Treaty("TRT_US_JPN_SECURITY", TreatyType.DEFENSE_PACT, setOf(NationId.USA, NationId.JPN), 1, isHistoricalBaseline = true),
                Treaty("TRT_NATO_ALLIANCE", TreatyType.DEFENSE_PACT, setOf(NationId.USA, NationId.GBR, NationId.FRA, NationId.DEU), 1, isHistoricalBaseline = true),
                Treaty("TRT_KOR_PRK_ARMISTICE", TreatyType.ARMISTICE, setOf(NationId.KOR, NationId.PRK), 1, isHistoricalBaseline = true)
            )

            // Starting Networks
            val networks = mutableMapOf<Pair<NationId, NationId>, Int>()
            networks[NationId.USA to NationId.PRK] = 25
            networks[NationId.USA to NationId.CHN] = 40
            networks[NationId.USA to NationId.RUS] = 45
            networks[NationId.KOR to NationId.PRK] = 35
            networks[NationId.KOR to NationId.CHN] = 20
            networks[NationId.KOR to NationId.USA] = 10
            networks[NationId.CHN to NationId.TWN] = 40
            networks[NationId.RUS to NationId.GEO] = 30

            // Starting Anchors
            val anchors = HistoricalAnchorRegistry.createAnchors()

            // Starting Minor actors
            val minors = MinorActorScript.createInitialStates()

            return WorldState(
                turn = startTurn,
                relations = initialRelations,
                equilibriumRelations = initialEqRelations,
                militaryStrengths = ms,
                gdp = NationId.MAJOR_NATIONS.associateWith { HistoricalBaselines.getHistoricalGdp(it, startTurn) },
                treasury = NationId.MAJOR_NATIONS.associateWith { 50.0 },
                politicalPower = NationId.MAJOR_NATIONS.associateWith { 100 },
                stability = NationId.MAJOR_NATIONS.associateWith { 75.0 },
                activeTreaties = treaties,
                minorActors = minors,
                intelTiers = CovertOpsEngine.INITIAL_TIERS,
                intelNetworks = networks,
                ciAdaptation = NationId.entries.associateWith { 0.0 },
                infamy = NationId.entries.associateWith { 0.0 },
                credibility = NationId.entries.associateWith { 70.0 },
                memories = NationId.MAJOR_NATIONS.associateWith { NpcMemory() },
                activeAnchors = anchors,
                activeWars = emptyList(),
                flags = emptySet(),
                globalGravity = 1.0,
                regionalGravity = Region.entries.associateWith { 1.0 },
                lastDigest = null,
                leaders = NationId.MAJOR_NATIONS.associateWith { LeaderProfileCatalog.getProfile(it, startTurn).name }
            )
        }
    }
}
