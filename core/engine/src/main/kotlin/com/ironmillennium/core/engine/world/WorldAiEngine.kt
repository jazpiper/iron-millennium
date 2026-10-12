package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.MajorNationAgent
import com.ironmillennium.core.engine.world.digest.WorldDigestAssembler
import com.ironmillennium.core.engine.world.diplomacy.DiplomacyResolver
import com.ironmillennium.core.engine.world.diplomacy.ProposalOutcome
import com.ironmillennium.core.engine.world.gravity.DivergenceTracker
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity
import com.ironmillennium.core.engine.world.institution.InstitutionVoting
import com.ironmillennium.core.engine.world.institution.VoteChoice
import com.ironmillennium.core.engine.world.institution.VoteOutcome
import com.ironmillennium.core.engine.world.intel.CovertOpResult
import com.ironmillennium.core.engine.world.intel.CovertOpsEngine
import com.ironmillennium.core.engine.world.intel.FogOfWarEngine
import com.ironmillennium.core.engine.world.intel.IntelligenceOperation
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.script.MinorActorScript
import com.ironmillennium.core.engine.world.state.ObservedAction
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.engine.world.state.WorldView
import kotlin.math.max
import kotlin.math.min

/**
 * Player-submitted diplomatic and intelligence orders during decision phase.
 */
data class PlayerOrders(
    val diplomaticProposals: List<CandidateAction> = emptyList(),
    val covertOperations: List<CandidateAction> = emptyList(),
    val unscVotes: Map<String, VoteChoice> = emptyMap()
)

data class ResolvedWorldAction(
    val turn: Int,
    val actor: NationId,
    val actionKey: ActionKey,
    val target: NationId?,
    val isSuccess: Boolean,
    val visibility: Visibility,
    val description: String
)

data class WorldPhaseResult(
    val updatedWorldState: WorldState,
    val executedActions: List<ResolvedWorldAction>,
    val covertOpResults: List<CovertOpResult>,
    val unResolutionOutcomes: List<VoteOutcome>,
    val worldDigest: WorldDigest,
    val playerFeedbackMessages: List<String>
)

/**
 * WorldAiEngine: Orchestrates Phase 6 sub-phases (6a through 6g).
 * Pure deterministic execution based on (worldState, playerOrders, gameSeed).
 */
object WorldAiEngine {

    fun runWorldPhase(
        worldState: WorldState,
        playerOrders: PlayerOrders = PlayerOrders(),
        gameSeed: Long = 42L,
        playerNation: NationId = NationId.KOR
    ): WorldPhaseResult {
        val turn = worldState.turn
        val rng = DeterministicRng.fromSeed(gameSeed, turn.toLong())

        val executedActions = mutableListOf<ResolvedWorldAction>()
        val covertResults = mutableListOf<CovertOpResult>()
        val unOutcomes = mutableListOf<VoteOutcome>()
        val feedbackMessages = mutableListOf<String>()
        val digestCandidates = mutableListOf<WorldDigestAssembler.CandidateDigestRecord>()

        var currentRelations = worldState.relations.toMutableMap()
        var currentEqRelations = worldState.equilibriumRelations.toMutableMap()
        var currentNetworks = worldState.intelNetworks.toMutableMap()
        var currentInfamy = worldState.infamy.toMutableMap()
        var currentCredibility = worldState.credibility.toMutableMap()
        val currentMinorActors = worldState.minorActors.toMutableMap()
        val currentMemories = worldState.memories.toMutableMap()

        // ----------------------------------------------------------------------
        // Phase 6a: Perception Snapshot Generation (Fog of War)
        // ----------------------------------------------------------------------
        // Evaluated on demand per nation

        // ----------------------------------------------------------------------
        // Phase 6b: Utility Scoring & Action Selection
        // ----------------------------------------------------------------------
        val npcDecisions = mutableListOf<Pair<NationId, CandidateAction>>()

        // Minor Actors Script Execution
        for ((minorId, minorState) in worldState.minorActors) {
            val regGravity = worldState.regionalGravity[minorId.region] ?: worldState.globalGravity
            val transitionState = MinorActorScript.evaluateTransition(
                actorState = minorState,
                turn = turn,
                bilateralRelations = currentRelations,
                hasAidSuspended = false,
                sanctionsActive = false
            )
            val actionCandidates = MinorActorScript.getCandidateActions(transitionState, turn)
            val selected = MinorActorScript.selectAction(actionCandidates, regGravity, rng.fork(minorId.ordinal.toLong()))

            currentMinorActors[minorId] = transitionState
            if (selected != null) {
                val actionKey = when (selected.actionId) {
                    "PRK_REACTOR_RESTART" -> ActionKey.RESTART_REACTOR
                    "PRK_MISSILE_TEST", "PRK_MISSILE_SALVO" -> ActionKey.MISSILE_TEST
                    "PRK_NUCLEAR_PREP" -> ActionKey.NUCLEAR_TEST
                    "PRK_EXPEL_IAEA" -> ActionKey.EXPEL_INSPECTORS
                    "PRK_ARMED_CLASH" -> ActionKey.ARMED_CLASH
                    "PRK_ECON_COOP" -> ActionKey.ECONOMIC_AID
                    else -> ActionKey.JOINT_STATEMENT
                }
                executedActions.add(
                    ResolvedWorldAction(
                        turn = turn,
                        actor = minorId,
                        actionKey = actionKey,
                        target = selected.target,
                        isSuccess = true,
                        visibility = Visibility.PUBLIC,
                        description = selected.description
                    )
                )
                digestCandidates.add(
                    WorldDigestAssembler.CandidateDigestRecord(
                        actor = minorId,
                        actionType = actionKey.name,
                        target = selected.target,
                        justification = selected.description,
                        isHistorical = selected.isHistoricalAnchorEvent,
                        visibility = Visibility.PUBLIC,
                        magnitude = if (actionKey == ActionKey.NUCLEAR_TEST || actionKey == ActionKey.RESTART_REACTOR) 3 else 2,
                        rationale = listOf(RationaleTag.HISTORICAL_TREND),
                        leaderName = minorState.stateName,
                        quoteSeed = "[SEED:P2_HAWK]"
                    )
                )
            }
        }

        // Major NPC Nations Decision Selection
        for (nation in NationId.MAJOR_NATIONS) {
            if (nation == playerNation) continue // Skip player

            val agent = MajorNationAgent(nation)
            val profile = LeaderProfileCatalog.getProfile(nation, turn)
            val regGravity = worldState.regionalGravity[nation.region] ?: worldState.globalGravity

            // Candidate actions evaluation for Slot 4 (Diplomacy)
            val candidatePool = listOf(
                CandidateAction(ActionKey.SUMMIT, playerNation, DecisionSlot.DIPLOMACY, ppCost = 25, moneyCost = 0.05),
                CandidateAction(ActionKey.JOINT_STATEMENT, playerNation, DecisionSlot.DIPLOMACY, ppCost = 15),
                CandidateAction(ActionKey.ENVOY, playerNation, DecisionSlot.DIPLOMACY, ppCost = 10),
                CandidateAction(ActionKey.DENOUNCE, NationId.PRK, DecisionSlot.DIPLOMACY, ppCost = 5),
                CandidateAction(ActionKey.SUSPEND_AID, NationId.PRK, DecisionSlot.DIPLOMACY, ppCost = 10),
                CandidateAction(ActionKey.HOST_MULTILATERAL_TALKS, null, DecisionSlot.DIPLOMACY, ppCost = 50, moneyCost = 0.10)
            )

            var bestScored: ScoredAction? = null
            for (cand in candidatePool) {
                val target = cand.target ?: playerNation
                val r = worldState.getRelation(nation, target)
                val threat = agent.calculateThreat(target, 2000.0, 1500.0, r)
                val scored = agent.scoreAction(
                    action = cand,
                    turn = turn,
                    profile = profile,
                    relationWithTarget = r,
                    threatFromTarget = threat,
                    regionalGravity = regGravity,
                    activeAnchors = worldState.activeAnchors,
                    rng = rng.fork(nation.ordinal.toLong(), cand.key.ordinal.toLong())
                )
                if (scored.utility >= cand.slot.threshold) {
                    if (bestScored == null || scored.utility > bestScored.utility) {
                        bestScored = scored
                    }
                }
            }

            if (bestScored != null) {
                npcDecisions.add(nation to bestScored.action)
                digestCandidates.add(
                    WorldDigestAssembler.CandidateDigestRecord(
                        actor = nation,
                        actionType = bestScored.action.key.name,
                        target = bestScored.action.target,
                        justification = "국가 안보 및 전략적 이익에 기반한 외교 행동",
                        isHistorical = bestScored.rationale.contains(RationaleTag.HISTORICAL_TREND),
                        visibility = Visibility.PUBLIC,
                        magnitude = 2,
                        rationale = bestScored.rationale,
                        leaderName = profile.name,
                        quoteSeed = profile.personaSeed
                    )
                )
            }
        }

        // ----------------------------------------------------------------------
        // Phase 6c: Resolution (Player & NPC Proposals, Covert Ops, UN Votes)
        // ----------------------------------------------------------------------
        // 1. Resolve Player Diplomatic Proposals
        for (prop in playerOrders.diplomaticProposals) {
            val target = prop.target ?: NationId.USA
            val currentR = worldState.getRelation(playerNation, target)
            val score = DiplomacyResolver.calculateAcceptanceScore(
                responder = target,
                proposer = playerNation,
                deal = prop,
                bilateralRelation = currentR,
                netValueV = 0.50,
                trust = worldState.credibility[playerNation] ?: 70.0,
                turn = turn
            )
            val outcome = DiplomacyResolver.evaluateProposal(score, 15.0)
            val accepted = (outcome == ProposalOutcome.ACCEPT)
            val desc = "${playerNation.name}의 ${prop.key.name} 제안에 대해 ${target.name}이(가) $outcome 처분"

            executedActions.add(
                ResolvedWorldAction(
                    turn = turn,
                    actor = playerNation,
                    actionKey = prop.key,
                    target = target,
                    isSuccess = accepted,
                    visibility = Visibility.PUBLIC,
                    description = desc
                )
            )
            feedbackMessages.add(desc)

            if (accepted) {
                val impact = prop.key.ordinal * 0.5 + 4.0
                val newR = (currentR + impact).coerceIn(-100.0, 100.0)
                currentRelations[playerNation to target] = newR
                currentRelations[target to playerNation] = newR
            } else if (outcome == ProposalOutcome.INSULTING_REJECT) {
                val newR = (currentR - 3.0).coerceIn(-100.0, 100.0)
                currentRelations[playerNation to target] = newR
                currentRelations[target to playerNation] = newR
            }
        }

        // 2. Resolve Player Covert Operations
        for (opAction in playerOrders.covertOperations) {
            val target = opAction.target ?: NationId.PRK
            val playerTier = worldState.intelTiers[playerNation] ?: 1
            val targetTier = worldState.intelTiers[target] ?: 1
            val targetCi = CovertOpsEngine.calculateTargetCi(
                targetTier = targetTier,
                isAuthoritarian = !target.isP5 && target != NationId.JPN,
                isClosedState = (target == NationId.PRK),
                isSweepActive = false,
                adaptScore = worldState.ciAdaptation[target] ?: 0.0
            )
            val network = worldState.getNetwork(playerNation, target)
            val op = IntelligenceOperation(
                id = "OP_${turn}_${playerNation}_${opAction.key}",
                type = opAction.key,
                instigator = playerNation,
                target = target,
                startTurn = turn,
                duration = 1
            )
            val result = CovertOpsEngine.resolveOperation(op, playerTier, targetCi, network, rng.fork(turn.toLong(), target.ordinal.toLong()))
            covertResults.add(result)
            feedbackMessages.add(result.message)

            if (result.success) {
                if (opAction.key == ActionKey.HUMINT_RECRUIT) {
                    val cap = CovertOpsEngine.getNetworkCap(playerTier)
                    val newNet = min(cap, network + 12)
                    currentNetworks[playerNation to target] = newNet
                }
            }
            if (result.detected) {
                // Network loss
                val currentNet = currentNetworks[playerNation to target] ?: network
                currentNetworks[playerNation to target] = max(0, currentNet - 20)

                if (result.attributed && result.blowbackSeverity != null) {
                    val sev = result.blowbackSeverity
                    val r = worldState.getRelation(target, playerNation)
                    val newR = (r + sev.relationDelta).coerceIn(-100.0, 100.0)
                    currentRelations[target to playerNation] = newR
                    currentRelations[playerNation to target] = newR
                    currentInfamy[playerNation] = min(100.0, (currentInfamy[playerNation] ?: 0.0) + sev.infamyDelta)
                    currentCredibility[playerNation] = max(0.0, (currentCredibility[playerNation] ?: 70.0) + sev.credibilityDelta)
                }
            }
        }

        // ----------------------------------------------------------------------
        // Phase 6d: Relational Drift (Delta R & Equilibrium Mean Reversion)
        // ----------------------------------------------------------------------
        for ((pair, rVal) in currentRelations.entries.toList()) {
            val eqVal = currentEqRelations[pair] ?: rVal
            // Mean reversion: 2% per month towards R_eq
            val drifted = rVal - 0.02 * (rVal - eqVal)
            currentRelations[pair] = drifted.coerceIn(-100.0, 100.0)
        }

        // ----------------------------------------------------------------------
        // Phase 6f: Divergence & Historical Gravity Recalculation
        // ----------------------------------------------------------------------
        val currentLeaders = NationId.MAJOR_NATIONS.associateWith {
            LeaderProfileCatalog.getProfile(it, turn).name
        }
        val globalDiv = DivergenceTracker.calculateGlobalDivergence(
            turn = turn,
            currentRelations = currentRelations,
            currentGdp = worldState.gdp,
            anchors = worldState.activeAnchors,
            activeLeaders = currentLeaders
        )
        val rawGlobalGravity = HistoricalGravity.computeRawGravity(globalDiv)
        val updatedGlobalGravity = HistoricalGravity.applyMonotonicDamping(rawGlobalGravity, worldState.globalGravity)

        val updatedRegionalGravity = mutableMapOf<Region, Double>()
        for (region in Region.entries) {
            val regDiv = DivergenceTracker.calculateRegionalDivergence(
                region = region,
                globalDivergence = globalDiv,
                turn = turn,
                currentRelations = currentRelations,
                anchors = worldState.activeAnchors
            )
            val rawRegGravity = HistoricalGravity.computeRawGravity(regDiv)
            val prevReg = worldState.regionalGravity[region] ?: worldState.globalGravity
            updatedRegionalGravity[region] = HistoricalGravity.applyMonotonicDamping(rawRegGravity, prevReg)
        }

        // ----------------------------------------------------------------------
        // Phase 6g: WorldDigest Assembler (SLM Handoff)
        // ----------------------------------------------------------------------
        val digest = WorldDigestAssembler.assemble(
            turn = turn,
            observerNation = playerNation,
            candidateRecords = digestCandidates,
            alliedBhi = 30.0,
            bhiCounterpart = NationId.CHN,
            isBhiIntercepted = false,
            globalGravity = updatedGlobalGravity,
            playerAllies = setOf(NationId.USA)
        )

        val updatedState = worldState.copy(
            turn = turn + 1,
            relations = currentRelations,
            equilibriumRelations = currentEqRelations,
            intelNetworks = currentNetworks,
            infamy = currentInfamy,
            credibility = currentCredibility,
            minorActors = currentMinorActors,
            globalGravity = updatedGlobalGravity,
            regionalGravity = updatedRegionalGravity,
            lastDigest = digest
        )

        return WorldPhaseResult(
            updatedWorldState = updatedState,
            executedActions = executedActions,
            covertOpResults = covertResults,
            unResolutionOutcomes = unOutcomes,
            worldDigest = digest,
            playerFeedbackMessages = feedbackMessages
        )
    }
}
