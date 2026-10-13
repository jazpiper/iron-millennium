package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import com.ironmillennium.core.engine.world.agent.MajorNationAgent
import com.ironmillennium.core.engine.world.diplomacy.AllianceResponse
import com.ironmillennium.core.engine.world.diplomacy.DiplomacyResolver
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.diplomacy.WarState
import com.ironmillennium.core.engine.world.digest.WorldDigestAssembler
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchor
import com.ironmillennium.core.engine.world.state.WorldState

/**
 * NPC-vs-NPC wars in Phase 6c: armistice by APS, the §2.9 war gate (crisis, anchor, aggression vs minor) and the §5.7
 * call to arms. The player is never a party here; its war stays on the domestic side (TurnEngine.resolveWarCrisis).
 */
internal object NpcWarResolver {

    /** §9.7 anti-dogpile: at most this many NPCs fight one target at once. */
    private const val MAX_AGGRESSORS = 2

    data class Outcome(
        val wars: List<WarState>,
        val crisisTurns: Map<Pair<NationId, NationId>, Int>,
        val actions: List<ResolvedWorldAction>,
        val digest: List<WorldDigestAssembler.CandidateDigestRecord>
    )

    fun resolve(
        world: WorldState,
        relations: Map<Pair<NationId, NationId>, Double>,
        playerNation: NationId,
        leaders: Map<NationId, String>,
        liveAnchors: List<HistoricalAnchor>
    ): Outcome {
        val turn = world.turn
        fun rel(a: NationId, b: NationId): Double = relations[a to b] ?: relations[b to a] ?: 0.0
        val actions = mutableListOf<ResolvedWorldAction>()
        val digest = mutableListOf<WorldDigestAssembler.CandidateDigestRecord>()
        fun record(actor: NationId, type: String, target: NationId, text: String, magnitude: Int, tag: RationaleTag) {
            val profile = WorldAiEngine.profileFor(actor, leaders, turn)
            digest += WorldDigestAssembler.CandidateDigestRecord(
                actor = actor, actionType = type, target = target, justification = text, isHistorical = tag == RationaleTag.HISTORICAL_TREND,
                visibility = Visibility.PUBLIC, magnitude = magnitude, rationale = listOf(tag), leaderName = profile.name, quoteSeed = profile.personaSeed
            )
        }

        // 1. Armistice: the domestic APS formula without casualties, the first defender's stability, P5 veto halving.
        val wars = mutableListOf<WarState>()
        for (war in world.activeWars) {
            val defender = war.defenders.first()
            val (aps, _) = SimulationFormulas.updateArmisticePressure(
                currentAps = war.armisticePressure,
                casualtiesTurn = 0,
                warDurationMonths = turn - war.startTurn + 1,
                stability = world.stability[defender] ?: DEFAULT_STABILITY,
                isAtWar = true,
                vetoMultiplier = if (war.defenders.any { it.isP5 }) SimulationConstants.P5_VETO_APS_MULTIPLIER else 1.0
            )
            if (aps >= 100.0) {
                val lead = war.aggressors.first()
                record(lead, "ARMISTICE", defender, "${lead.displayName}–${defender.displayName} 전쟁 휴전 (${turn - war.startTurn}개월)", 2, RationaleTag.REGIONAL_STABILITY)
            } else {
                wars += war.copy(armisticePressure = aps)
            }
        }

        // 2. WAR_CRISIS counters for every pair without the player; armistice-regime pairs (KOR–PRK) are exempt.
        val crisis = mutableMapOf<Pair<NationId, NationId>, Int>()
        for (a in NationId.entries) for (b in NationId.entries) {
            if (a.ordinal >= b.ordinal || a == playerNation || b == playerNation || (a.isMinor && b.isMinor)) continue
            if (rel(a, b) > SimulationConstants.WAR_CRISIS_RELATION || isArmisticePair(world, a, b)) continue
            crisis[a to b] = (world.npcWarCrisisTurns[a to b] ?: 0) + 1
        }

        // 3. War gate: one declaration per NPC per turn; a target already under attack can take one more aggressor.
        for (nation in NationId.MAJOR_NATIONS) {
            if (nation == playerNation || wars.any { nation in it.aggressors || nation in it.defenders }) continue
            val agent = MajorNationAgent(nation)
            val profile = WorldAiEngine.profileFor(nation, leaders, turn)
            val msSelf = world.militaryStrengths[nation] ?: 0.0
            val target = NationId.entries.firstOrNull { target ->
                if (target == nation || target == playerNation) return@firstOrNull false
                val existing = wars.firstOrNull { target in it.aggressors || target in it.defenders }
                if (existing != null && (target !in existing.defenders || existing.aggressors.size >= MAX_AGGRESSORS)) return@firstOrNull false
                val msTarget = world.militaryStrengths[target] ?: 0.0
                val r = rel(nation, target)
                val anchor = liveAnchors.firstOrNull {
                    it.action == ActionKey.DECLARE_WAR && it.target == target && nation in it.actors && turn in it.window
                }
                val pairKey = if (nation.ordinal < target.ordinal) nation to target else target to nation
                agent.evaluateWarGate(
                    target = target,
                    turn = turn,
                    profile = profile,
                    relation = r,
                    consecutiveCrisisTurns = crisis[pairKey] ?: 0,
                    activeWarAnchor = anchor != null,
                    aggression = agent.calculateAggression(
                        target, profile.personality.aggression, msSelf, msTarget, r, world.memories[nation]?.getGrievance(target) ?: 0.0
                    ) / 100.0,
                    predictedCombatGain = ((msSelf / msTarget.coerceAtLeast(1.0) - 1.0) / 2.0).coerceIn(-1.0, 1.0),
                    defensePactCountOfDefender = world.defensePactPartners(target).size,
                    regionalGravity = anchor?.let { world.regionalGravity[it.region] } ?: world.globalGravity
                )
            } ?: continue

            val anchored = liveAnchors.any { it.action == ActionKey.DECLARE_WAR && it.target == target && nation in it.actors }
            val tag = if (anchored) RationaleTag.HISTORICAL_TREND else RationaleTag.OPPORTUNISM
            actions += ResolvedWorldAction(turn, nation, ActionKey.DECLARE_WAR, target, true, Visibility.PUBLIC, "${nation.name} → ${target.name}: 선전포고")
            val index = wars.indexOfFirst { target in it.defenders }
            if (index >= 0) {
                wars[index] = wars[index].copy(aggressors = wars[index].aggressors + nation)
                record(nation, ActionKey.DECLARE_WAR.name, target, "${nation.displayName}, ${target.displayName} 전쟁에 공격 측으로 참전", 3, tag)
                continue
            }
            // §5.7 call to arms, one level deep (within the two-level entanglement damper); a player ally is not asked.
            val joiners = world.defensePactPartners(target).filter { ally ->
                ally != playerNation && ally != nation && ally.isMajor && wars.none { ally in it.aggressors || ally in it.defenders } &&
                    DiplomacyResolver.resolveCallToArms(
                        ally, target, rel(ally, target), WorldAiEngine.profileFor(ally, leaders, turn).personality.treatyFidelity
                    ) == AllianceResponse.HONOR_FULL
            }.sortedBy { it.ordinal }
            wars += WarState("WAR_T${turn}_${nation.name}_${target.name}", setOf(nation), linkedSetOf(target) + joiners, turn, target.region)
            val allies = if (joiners.isEmpty()) "" else " — 참전: ${joiners.joinToString(", ") { it.displayName }}"
            record(nation, ActionKey.DECLARE_WAR.name, target, "${nation.displayName}, ${target.displayName}에 선전포고$allies", 3, tag)
        }
        return Outcome(wars, crisis, actions, digest)
    }

    private const val DEFAULT_STABILITY = 75.0

    private fun isArmisticePair(world: WorldState, a: NationId, b: NationId): Boolean =
        world.activeTreaties.any { it.type == TreatyType.ARMISTICE && it.involves(a) && it.involves(b) && !it.isExpired(world.turn) }
}
