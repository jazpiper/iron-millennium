package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.agent.LeaderProfile
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.agent.MajorNationAgent
import com.ironmillennium.core.engine.world.digest.WorldDigestAssembler
import com.ironmillennium.core.engine.world.diplomacy.DiplomacyResolver
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticActionCatalog
import com.ironmillennium.core.engine.world.diplomacy.ProposalOutcome
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.gravity.DivergenceTracker
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchor
import com.ironmillennium.core.engine.world.gravity.HistoricalBaselines
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity
import com.ironmillennium.core.engine.world.institution.InstitutionVoting
import com.ironmillennium.core.engine.world.institution.UnResolution
import com.ironmillennium.core.engine.world.institution.VoteChoice
import com.ironmillennium.core.engine.world.institution.VoteOutcome
import com.ironmillennium.core.engine.world.intel.CovertOpResult
import com.ironmillennium.core.engine.world.intel.CovertOpsEngine
import com.ironmillennium.core.engine.world.intel.IntelligenceOperation
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.script.MinorActorScript
import com.ironmillennium.core.engine.world.script.NuclearStage
import com.ironmillennium.core.engine.world.state.NpcMemory
import com.ironmillennium.core.engine.world.state.WorldState
import kotlin.math.max
import kotlin.math.min

/**
 * Player-submitted diplomatic and intelligence orders during decision phase.
 * [unscVotes] maps a resolution id (see [WorldAiEngine.resolutionId]) tabled this turn to the player's vote.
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

    /** RNG domain salts: first fork key of every stream so minor/major/covert draws never collide. */
    const val SALT_MINOR: Long = 1L
    const val SALT_MAJOR: Long = 2L
    const val SALT_COVERT: Long = 3L

    const val FLAG_NUCLEAR_TEST_SUFFIX: String = "_NUCLEAR_TEST"

    // Treaty-forming keys need counterpart acceptance + treaty creation, and SECRET_BARGAIN needs BHI > 75 (§5.2);
    // neither is modeled for NPC-initiated diplomacy yet, so they stay out of the unilateral NPC pool.
    private val NPC_EXCLUDED_KEYS: Set<ActionKey> = setOf(
        ActionKey.NON_AGGRESSION_PACT, ActionKey.DEFENSE_PACT, ActionKey.BASING_RIGHTS,
        ActionKey.FTA, ActionKey.CURRENCY_SWAP, ActionKey.SECRET_BARGAIN
    )
    // Open-ended: catalog duration is the action's lead time, not a treaty term (FTA = 6).
    private val TREATY_FORMING_KEYS: Map<ActionKey, TreatyType> = mapOf(
        ActionKey.NON_AGGRESSION_PACT to TreatyType.NON_AGGRESSION_PACT,
        ActionKey.DEFENSE_PACT to TreatyType.DEFENSE_PACT,
        ActionKey.BASING_RIGHTS to TreatyType.BASING_RIGHTS,
        ActionKey.FTA to TreatyType.FTA,
        ActionKey.CURRENCY_SWAP to TreatyType.CURRENCY_SWAP
    )
    private val RESOURCE_EXPORTERS: Set<NationId> = setOf(NationId.CHN, NationId.RUS)
    private val SANCTION_KEYS: Set<ActionKey> = setOf(ActionKey.SANCTIONS_TARGETED, ActionKey.SANCTIONS_COMPREHENSIVE)
    private val HOSTILE_NON_CATALOG_KEYS: Set<ActionKey> = setOf(
        ActionKey.ARMED_CLASH, ActionKey.DECLARE_WAR, ActionKey.MISSILE_TEST, ActionKey.NUCLEAR_TEST,
        ActionKey.RESTART_REACTOR, ActionKey.EXPEL_INSPECTORS, ActionKey.UN_RESOLUTION
    )
    private const val UN_PASSED_TARGET_DELTA = -10.0
    private const val UN_VETO_SPONSOR_DELTA = -8.0
    private const val UN_VOTE_STANCE_DELTA = 6.0
    private const val ARMED_CLASH_DELTA = -10.0
    private const val INSULTING_REJECT_DELTA = -3.0

    fun resolutionId(turn: Int, sponsor: NationId, target: NationId): String = "UNSC_T${turn}_${sponsor.name}_${target.name}"

    fun runWorldPhase(
        worldState: WorldState,
        playerOrders: PlayerOrders = PlayerOrders(),
        gameSeed: Long = 42L,
        playerNation: NationId = NationId.KOR,
        playerGdp: Double? = null
    ): WorldPhaseResult {
        val turn = worldState.turn
        val rng = DeterministicRng.fromSeed(gameSeed, turn.toLong())

        val executedActions = mutableListOf<ResolvedWorldAction>()
        val covertResults = mutableListOf<CovertOpResult>()
        val unOutcomes = mutableListOf<VoteOutcome>()
        val feedbackMessages = mutableListOf<String>()
        val digestCandidates = mutableListOf<WorldDigestAssembler.CandidateDigestRecord>()
        val exposedOps = mutableListOf<ResolvedWorldAction>()

        val relations = worldState.relations.toMutableMap()
        val networks = worldState.intelNetworks.toMutableMap()
        val infamy = worldState.infamy.toMutableMap()
        val credibility = worldState.credibility.toMutableMap()
        val ciAdaptation = worldState.ciAdaptation.toMutableMap()
        val minorActors = worldState.minorActors.toMutableMap()
        val flags = worldState.flags.toMutableSet()
        // Expired treaties are dropped here so the list stays bounded over long (extended) games.
        val treaties = worldState.activeTreaties.filterNot { it.isExpired(turn) }.toMutableList()

        fun rel(a: NationId, b: NationId): Double = relations[a to b] ?: relations[b to a] ?: 0.0

        val succession = advanceLeaders(worldState, turn, playerNation, gameSeed)
        val leaders = succession.leaders
        fun profileOf(nation: NationId): LeaderProfile = profileFor(nation, leaders, turn, succession.terms)
        // Campaign votes and acceptance keep the historical schedule; extended turns use the ruling (fictional) leader.
        val rulingProfiles: Map<NationId, LeaderProfile> =
            if (turn > LeaderSuccession.CAMPAIGN_TURNS) NationId.MAJOR_NATIONS.associateWith(::profileOf) else emptyMap()
        for (change in succession.changes) {
            digestCandidates.add(
                WorldDigestAssembler.CandidateDigestRecord(
                    actor = change.nation,
                    actionType = "LEADER_CHANGE",
                    justification = change.cause,
                    magnitude = if (change.cause == LeaderSuccession.HANDOVER_CAUSE) 2 else 3,
                    leaderName = change.successor,
                    quoteSeed = profileOf(change.nation).personaSeed
                )
            )
        }
        val liveAnchors = worldState.activeAnchors.filter { !it.isExecuted && !it.isDerailed }

        // ----------------------------------------------------------------------
        // Phase 6a: Perception snapshot (Fog of War). WorldView is not consumed by MajorNationAgent yet,
        // so NPCs score on true state; wiring FogOfWarEngine here is deferred.
        // ----------------------------------------------------------------------

        // ----------------------------------------------------------------------
        // Phase 6b: Utility Scoring & Action Selection (major NPCs, start-of-turn state)
        // ----------------------------------------------------------------------
        val npcDecisions = mutableListOf<Pair<NationId, ScoredAction>>()
        for (nation in NationId.MAJOR_NATIONS) {
            if (nation == playerNation) continue

            val agent = MajorNationAgent(nation)
            val profile = profileOf(nation)
            val regGravity = worldState.regionalGravity[nation.region] ?: worldState.globalGravity
            val memory = worldState.memories[nation]
            val pactPartners = worldState.defensePactPartners(nation)
            val msSelf = worldState.militaryStrengths[nation] ?: 0.0

            val passing = mutableListOf<ScoredAction>()
            for (cand in buildCandidatePool(nation, worldState, profile, liveAnchors, relations, rulingProfiles)) {
                val target = cand.target
                val r = if (target != null) rel(nation, target) else 0.0
                val threat = if (target != null) {
                    agent.calculateThreat(
                        target = target,
                        msSelf = msSelf,
                        msTarget = worldState.militaryStrengths[target] ?: 0.0,
                        relation = r,
                        infamyTarget = infamy[target] ?: 0.0,
                        sameRegion = nation.region == target.region,
                        hasDefensePact = target in pactPartners
                    )
                } else 0.0
                val scored = agent.scoreAction(
                    action = cand,
                    turn = turn,
                    profile = profile,
                    relationWithTarget = r,
                    threatFromTarget = threat,
                    regionalGravity = regGravity,
                    activeAnchors = liveAnchors,
                    grievance = if (target != null) memory?.getGrievance(target) ?: 0.0 else 0.0,
                    goodwill = if (target != null) memory?.getGoodwill(target) ?: 0.0 else 0.0,
                    availablePp = worldState.politicalPower[nation] ?: 100,
                    treasuryBillions = worldState.treasury[nation] ?: 50.0,
                    rng = rng.fork(SALT_MAJOR, nation.ordinal.toLong(), cand.key.ordinal.toLong(), (target?.ordinal ?: -1).toLong())
                )
                if (scored.utility >= cand.slot.threshold) passing.add(scored)
            }

            // §2.5: best actions up to the nation's diplomacy slot count, one per (target, hostile/friendly family)
            val chosenFamilies = mutableSetOf<Pair<NationId?, Boolean>>()
            for (scored in passing.sortedByDescending { it.utility }) {
                if (chosenFamilies.size >= diplomacySlots(nation, worldState)) break
                if (!chosenFamilies.add(scored.action.target to isHostile(scored.action.key))) continue
                npcDecisions.add(nation to scored)
                digestCandidates.add(
                    WorldDigestAssembler.CandidateDigestRecord(
                        actor = nation,
                        actionType = scored.action.key.name,
                        target = scored.action.target,
                        justification = "국가 안보 및 전략적 이익에 기반한 외교 행동",
                        isHistorical = scored.rationale.contains(RationaleTag.HISTORICAL_TREND),
                        visibility = Visibility.PUBLIC,
                        magnitude = 2,
                        rationale = scored.rationale,
                        leaderName = profile.name,
                        quoteSeed = profile.personaSeed
                    )
                )
            }
        }

        // ----------------------------------------------------------------------
        // Phase 6c: Resolution (NPC actions, player proposals, covert ops, UN votes, minor scripts)
        // ----------------------------------------------------------------------
        fun tableResolution(sponsor: NationId, target: NationId) {
            val id = resolutionId(turn, sponsor, target)
            val playerVote = playerOrders.unscVotes[id]
            val overrides = if (playerNation.isP5 && playerVote != null && sponsor != playerNation) {
                mapOf(playerNation to playerVote)
            } else emptyMap()
            val outcome = InstitutionVoting.voteUnsc(
                resolution = UnResolution(id = id, sponsor = sponsor, target = target, turnIntroduced = turn),
                turn = turn,
                relations = relations,
                p5Overrides = overrides,
                leaders = rulingProfiles
            )
            unOutcomes.add(outcome)
            if (outcome.passed) applyMutualShock(relations, sponsor, target, UN_PASSED_TARGET_DELTA)
            for (vetoer in outcome.vetoedBy) applyMutualShock(relations, sponsor, vetoer, UN_VETO_SPONSOR_DELTA)
            feedbackMessages.add("[${sponsor.name} 발의 → ${target.name}] ${outcome.message}")
        }

        // 1. NPC decisions
        val npcResolved = resolveNpcDecisions(turn, npcDecisions.map { (n, s) -> n to s.action }, relations, worldState.memories)
        executedActions.addAll(npcResolved)
        for (action in npcResolved) {
            val target = action.target
            if (action.actionKey == ActionKey.UN_RESOLUTION && target != null) tableResolution(action.actor, target)
        }

        // 2. Player diplomatic proposals
        for (prop in playerOrders.diplomaticProposals) {
            val target = prop.target
            val meta = DiplomaticActionCatalog.CATALOG[prop.key]
            if (target == null || target == playerNation) {
                feedbackMessages.add("[외교 명령 거부] ${prop.key.name}: 대상국이 지정되지 않음")
                continue
            }
            if (meta == null) {
                feedbackMessages.add("[외교 명령 거부] ${prop.key.name}: 외교 카탈로그에 없는 행동")
                continue
            }
            if (prop.key == ActionKey.UN_RESOLUTION) {
                executedActions.add(
                    ResolvedWorldAction(turn, playerNation, prop.key, target, true, Visibility.PUBLIC,
                        "${playerNation.name}의 ${target.name} 대상 UN 안보리 결의안 발의")
                )
                tableResolution(playerNation, target)
                continue
            }

            val fatigue = fatigueMultiplier(worldState.memories, playerNation, target, prop.key, turn)
            if (meta.baseRelationImpact < 0.0) {
                // Coercive keys are unilateral: no acceptance roll.
                applyMutualShock(relations, playerNation, target, meta.baseRelationImpact * fatigue)
                val desc = "${playerNation.name}의 ${target.name} 대상 ${meta.name} 일방 시행"
                executedActions.add(ResolvedWorldAction(turn, playerNation, prop.key, target, true, Visibility.PUBLIC, desc))
                feedbackMessages.add(desc)
                continue
            }

            val score = DiplomacyResolver.calculateAcceptanceScore(
                responder = target,
                proposer = playerNation,
                deal = prop,
                bilateralRelation = rel(target, playerNation),
                netValueV = 0.50,
                trust = credibility[playerNation] ?: 70.0,
                turn = turn,
                leader = rulingProfiles[target] ?: LeaderProfileCatalog.getProfile(target, turn)
            )
            val outcome = DiplomacyResolver.evaluateProposal(score, meta.defaultThreshold)
            val accepted = outcome == ProposalOutcome.ACCEPT
            val desc = "${playerNation.name}의 ${meta.name} 제안에 대해 ${target.name}이(가) $outcome 처분"
            executedActions.add(ResolvedWorldAction(turn, playerNation, prop.key, target, accepted, Visibility.PUBLIC, desc))
            feedbackMessages.add(desc)

            if (accepted) {
                applyMutualShock(relations, playerNation, target, meta.baseRelationImpact * fatigue)
                val treatyType = TREATY_FORMING_KEYS[prop.key]
                val parties = setOf(playerNation, target)
                if (treatyType != null && treaties.none { it.type == treatyType && it.parties == parties && !it.isExpired(turn) }) {
                    treaties.add(Treaty("TRT_T${turn}_${treatyType.name}_${playerNation.name}_${target.name}", treatyType, parties, turn))
                }
            } else if (outcome == ProposalOutcome.INSULTING_REJECT) {
                applyMutualShock(relations, playerNation, target, INSULTING_REJECT_DELTA)
            }
        }

        // 3. Player covert operations
        val playerTier = worldState.intelTiers[playerNation] ?: 1
        val opsCap = CovertOpsEngine.getConcurrentOpsCap(playerTier)
        var acceptedOps = 0 // rejected orders do not use up the cap
        for ((index, opAction) in playerOrders.covertOperations.withIndex()) {
            val key = opAction.key
            val target = opAction.target
            val rejection = when {
                target == null || target == playerNation -> "대상국이 지정되지 않음"
                !key.isCovert -> "첩보 작전이 아님"
                !CovertOpsEngine.isOpUnlocked(key, playerTier) -> "첩보 티어 $playerTier 에서 미해금"
                acceptedOps >= opsCap -> "동시 작전 상한 $opsCap 초과"
                else -> null
            }
            if (rejection != null || target == null) {
                feedbackMessages.add("[첩보 명령 거부] ${key.name}: $rejection")
                continue
            }
            acceptedOps++

            val pair = playerNation to target
            val targetCi = CovertOpsEngine.calculateTargetCi(
                targetTier = worldState.intelTiers[target] ?: 1,
                isAuthoritarian = target.isAuthoritarian,
                isClosedState = target == NationId.PRK,
                isSweepActive = false,
                adaptScore = ciAdaptation[target] ?: 0.0
            )
            val network = networks[pair] ?: 0
            val op = IntelligenceOperation(
                id = "OP_${turn}_${playerNation}_${key}_$index",
                type = key,
                instigator = playerNation,
                target = target,
                startTurn = turn,
                duration = 1
            )
            val opRng = rng.fork(SALT_COVERT, index.toLong(), target.ordinal.toLong(), key.ordinal.toLong())
            val result = CovertOpsEngine.resolveOperation(op, playerTier, targetCi, network, opRng)
            covertResults.add(result)
            feedbackMessages.add(result.message)

            if (result.success && key == ActionKey.HUMINT_RECRUIT) {
                networks[pair] = min(CovertOpsEngine.getNetworkCap(playerTier), network + 12)
            }
            if (result.detected) {
                networks[pair] = max(0, (networks[pair] ?: network) - 20)
                ciAdaptation[target] = min(1.5, (ciAdaptation[target] ?: 0.0) + 0.25)

                val sev = result.blowbackSeverity
                if (result.attributed && sev != null) {
                    applyMutualShock(relations, target, playerNation, sev.relationDelta)
                    infamy[playerNation] = min(100.0, (infamy[playerNation] ?: 0.0) + sev.infamyDelta)
                    credibility[playerNation] = max(0.0, (credibility[playerNation] ?: 70.0) + sev.credibilityDelta)
                    exposedOps.add(ResolvedWorldAction(turn, playerNation, key, target, true, Visibility.PUBLIC, result.message))
                }
            }
        }

        // 4. Player UN vote stances on resolutions tabled this turn (§5.2 UN_VOTE: sponsor ±6, target ∓6)
        for ((id, choice) in playerOrders.unscVotes) {
            val outcome = unOutcomes.firstOrNull { it.resolutionId == id }
            if (outcome == null) {
                feedbackMessages.add("[UN 표결 무시] $id: 이번 턴에 상정된 결의안이 아님")
                continue
            }
            if (outcome.sponsor == playerNation || choice == VoteChoice.ABSTAIN) continue
            val sign = if (choice == VoteChoice.YES) 1.0 else -1.0
            applyMutualShock(relations, playerNation, outcome.sponsor, sign * UN_VOTE_STANCE_DELTA)
            outcome.target?.let { applyMutualShock(relations, playerNation, it, -sign * UN_VOTE_STANCE_DELTA) }
        }

        // 5. Scripted minor actors react to this turn's resolved actions
        for ((minorId, minorState) in worldState.minorActors) {
            val regGravity = worldState.regionalGravity[minorId.region] ?: worldState.globalGravity
            val targetedNow = executedActions.filter { it.target == minorId && it.isSuccess }
            val hasAidSuspended = targetedNow.any { it.actionKey == ActionKey.SUSPEND_AID }
            val sanctionsActive = targetedNow.any { it.actionKey in SANCTION_KEYS } ||
                unOutcomes.any { it.passed && it.target == minorId }

            var nextState = MinorActorScript.evaluateTransition(
                actorState = minorState,
                turn = turn,
                bilateralRelations = relations,
                hasAidSuspended = hasAidSuspended,
                sanctionsActive = sanctionsActive
            )
            val selected = MinorActorScript.selectAction(
                MinorActorScript.getCandidateActions(nextState, turn),
                regGravity,
                rng.fork(SALT_MINOR, minorId.ordinal.toLong())
            )
            if (selected != null) {
                val actionKey = selected.actionKey
                when (actionKey) {
                    ActionKey.NUCLEAR_TEST -> {
                        nextState = nextState.copy(nuclearStatus = maxOf(nextState.nuclearStatus, NuclearStage.TESTED))
                        flags.add(minorId.name + FLAG_NUCLEAR_TEST_SUFFIX)
                    }
                    ActionKey.ARMED_CLASH -> selected.target?.let {
                        val fatigue = fatigueMultiplier(worldState.memories, minorId, it, actionKey, turn)
                        applyMutualShock(relations, minorId, it, ARMED_CLASH_DELTA * fatigue)
                    }
                    else -> Unit
                }
                executedActions.add(
                    ResolvedWorldAction(turn, minorId, actionKey, selected.target, true, Visibility.PUBLIC, selected.description)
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
                        quoteSeed = minorState.quoteSeed
                    )
                )
            }
            minorActors[minorId] = nextState
        }

        // 5b. NPC-vs-NPC wars: armistice, §2.9 war gate, §5.7 call to arms; declarations execute their anchors below
        val warOutcome = NpcWarResolver.resolve(worldState, relations, playerNation, ::profileOf, liveAnchors)
        executedActions.addAll(warOutcome.actions)
        digestCandidates.addAll(warOutcome.digest)

        // 6. Anchor bookkeeping: executed on an exact match inside the window, derailed once the window closes
        val updatedAnchors = worldState.activeAnchors.map { anchor ->
            when {
                anchor.isExecuted || anchor.isDerailed -> anchor
                executedActions.any { it.isSuccess && anchor.match(CandidateAction(it.actionKey, it.target), it.actor, turn) == 1.0 } ->
                    anchor.copy(isExecuted = true)
                turn > anchor.window.last -> anchor.copy(isDerailed = true)
                else -> anchor
            }
        }

        // ----------------------------------------------------------------------
        // Phase 6d: Relational drift, memory, intel decay
        // ----------------------------------------------------------------------
        val eqRelations = updateEquilibrium(worldState, turn)
        relations.replaceAll { pair, r ->
            val eq = eqRelations[pair] ?: r
            (r - 0.02 * (r - eq)).coerceIn(-100.0, 100.0)
        }

        val memories = worldState.memories.mapValuesTo(LinkedHashMap()) { (_, m) -> m.decayAndPrune(turn) }
        for (action in executedActions.filter { it.isSuccess } + exposedOps) {
            val target = action.target ?: continue
            if (target == action.actor) continue
            val memory: NpcMemory = memories[target] ?: continue
            memories[target] = memory.recordAction(turn, action.actor, action.actionKey, target, isHostile(action.actionKey))
        }

        ciAdaptation.replaceAll { _, v -> max(0.0, v - 0.05) }
        networks.replaceAll { _, v -> max(0, v - 1) }

        // ----------------------------------------------------------------------
        // Phase 6f: Divergence & Historical Gravity Recalculation
        // ----------------------------------------------------------------------
        val gdpThisTurn = if (playerGdp != null) worldState.gdp + (playerNation to playerGdp) else worldState.gdp
        val globalDiv = DivergenceTracker.calculateGlobalDivergence(
            turn = turn,
            currentRelations = relations,
            currentGdp = gdpThisTurn,
            anchors = updatedAnchors,
            activeLeaders = leaders,
            playerNation = playerNation
        )
        val rawGlobalGravity = HistoricalGravity.computeRawGravity(globalDiv)
        val updatedGlobalGravity = HistoricalGravity.applyMonotonicDamping(rawGlobalGravity, worldState.globalGravity)

        val updatedRegionalGravity = mutableMapOf<Region, Double>()
        for (region in Region.entries) {
            val regDiv = DivergenceTracker.calculateRegionalDivergence(
                region = region,
                globalDivergence = globalDiv,
                turn = turn,
                currentRelations = relations,
                anchors = updatedAnchors
            )
            val rawRegGravity = HistoricalGravity.computeRawGravity(regDiv)
            val prevReg = worldState.regionalGravity[region] ?: worldState.globalGravity
            updatedRegionalGravity[region] = HistoricalGravity.applyMonotonicDamping(rawRegGravity, prevReg)
        }

        // NPC economies follow the historical trajectory; the player's GDP comes from the domestic engine.
        val nextGdp = gdpThisTurn.mapValues { (nation, value) ->
            if (nation == playerNation && playerGdp != null) value else value * HistoricalBaselines.monthlyGrowthFactor(nation)
        }

        // ----------------------------------------------------------------------
        // Phase 6g: WorldDigest Assembler (SLM Handoff)
        // ----------------------------------------------------------------------
        val playerAllies = worldState.defensePactPartners(playerNation)
        val mainAlly = worldState.mainAlly(playerNation)
        val alliedBhi = if (mainAlly != null) {
            DiplomacyResolver.calculateBhi(
                alliedMilitaryCommitment = alliedMilitaryCommitment(worldState, mainAlly, playerNation),
                rivalTradeVolumePercent = 0.0, // bilateral trade volumes are not modeled in WorldState
                playerWeaknessFactor = 100.0 - (worldState.stability[playerNation] ?: 75.0) // stability-only proxy (§5.7)
            )
        } else 0.0
        val bhiCounterpart = mainAlly?.let { ally ->
            NationId.MAJOR_NATIONS.filter { it != playerNation && it != ally }.minByOrNull { rel(playerNation, it) }
        }
        val isBhiIntercepted = mainAlly != null && covertResults.any {
            it.type == ActionKey.SIGINT_INTERCEPT && it.success && it.target == mainAlly
        }
        val digest = WorldDigestAssembler.assemble(
            turn = turn,
            observerNation = playerNation,
            candidateRecords = digestCandidates,
            alliedBhi = alliedBhi,
            bhiCounterpart = bhiCounterpart,
            isBhiIntercepted = isBhiIntercepted,
            globalGravity = updatedGlobalGravity,
            playerAllies = playerAllies
        )

        val updatedState = worldState.copy(
            turn = turn + 1,
            relations = relations,
            equilibriumRelations = eqRelations,
            gdp = nextGdp,
            intelNetworks = networks,
            ciAdaptation = ciAdaptation,
            infamy = infamy,
            credibility = credibility,
            memories = memories,
            minorActors = minorActors,
            activeAnchors = updatedAnchors,
            activeTreaties = treaties,
            activeWars = warOutcome.wars,
            npcWarCrisisTurns = warOutcome.crisisTurns,
            flags = flags,
            globalGravity = updatedGlobalGravity,
            regionalGravity = updatedRegionalGravity,
            lastDigest = digest,
            leaders = leaders,
            leaderTerms = succession.terms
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

    /**
     * Applies each NPC's chosen action: catalog relation impact in both directed relations
     * (positive shocks damped by §9.3, repeats damped by §5.1 fatigue) and a public [ResolvedWorldAction] per decision.
     */
    fun resolveNpcDecisions(
        turn: Int,
        decisions: List<Pair<NationId, CandidateAction>>,
        relations: MutableMap<Pair<NationId, NationId>, Double>,
        memories: Map<NationId, NpcMemory> = emptyMap()
    ): List<ResolvedWorldAction> = decisions.map { (nation, action) ->
        val target = action.target
        val meta = DiplomaticActionCatalog.CATALOG[action.key]
        val impact = meta?.baseRelationImpact ?: 0.0
        if (target != null && impact != 0.0) {
            applyMutualShock(relations, nation, target, impact * fatigueMultiplier(memories, nation, target, action.key, turn))
        }
        ResolvedWorldAction(
            turn = turn,
            actor = nation,
            actionKey = action.key,
            target = target,
            isSuccess = true,
            visibility = Visibility.PUBLIC,
            description = "${nation.name} → ${target?.name ?: "국제사회"}: ${meta?.name ?: action.key.name}"
        )
    }

    /** Directed relation shock; positive shocks are damped by (1 - max(0, R)/150) (§9.3). */
    fun applyShock(relations: MutableMap<Pair<NationId, NationId>, Double>, from: NationId, to: NationId, delta: Double) {
        val base = relations[from to to] ?: relations[to to from] ?: 0.0
        val effective = if (delta > 0.0) delta * (1.0 - max(0.0, base) / 150.0) else delta
        relations[from to to] = (base + effective).coerceIn(-100.0, 100.0)
    }

    /** Fatigue is read from the recipient's memory; recipients without memory (minor actors) take full shocks. */
    private fun fatigueMultiplier(
        memories: Map<NationId, NpcMemory>,
        actor: NationId,
        target: NationId,
        key: ActionKey,
        turn: Int
    ): Double = memories[target]?.fatigueMultiplier(actor, key, turn) ?: 1.0

    /** §2.5 diplomacy slots: USA 3, other P5/G7 2, the rest 1; PP < 30 limits to 1. */
    private fun diplomacySlots(nation: NationId, worldState: WorldState): Int {
        if ((worldState.politicalPower[nation] ?: 100) < 30) return 1
        return when (nation) {
            NationId.USA -> 3
            NationId.CHN, NationId.RUS, NationId.JPN, NationId.DEU, NationId.GBR, NationId.FRA -> 2
            else -> 1
        }
    }

    private fun applyMutualShock(relations: MutableMap<Pair<NationId, NationId>, Double>, a: NationId, b: NationId, delta: Double) {
        applyShock(relations, a, b, delta)
        applyShock(relations, b, a, delta)
    }

    /**
     * Candidate pool for one NPC: catalog keys × all other nations filtered by the §5.2 preconditions
     * expressible with WorldState, plus live anchor actions naming this nation as an actor.
     */
    private fun buildCandidatePool(
        nation: NationId,
        worldState: WorldState,
        profile: LeaderProfile,
        liveAnchors: List<HistoricalAnchor>,
        relations: Map<Pair<NationId, NationId>, Double>,
        rulingProfiles: Map<NationId, LeaderProfile>
    ): List<CandidateAction> {
        val turn = worldState.turn
        val pool = mutableListOf<CandidateAction>()
        for ((key, meta) in DiplomaticActionCatalog.CATALOG) {
            if (key in NPC_EXCLUDED_KEYS) continue
            if (key == ActionKey.EMBARGO_RESOURCE && nation !in RESOURCE_EXPORTERS) continue // net exporters only
            val base = CandidateAction(key, null, DecisionSlot.DIPLOMACY, meta.ppCost, meta.moneyCost, meta.duration)
            if (key == ActionKey.HOST_MULTILATERAL_TALKS) {
                pool.add(base) // multilateral: no single target; participant acceptance is not modeled
                continue
            }
            for (target in NationId.entries) {
                if (target == nation) continue
                val r = relations[nation to target] ?: relations[target to nation] ?: 0.0
                val allowed = when (key) {
                    ActionKey.ENVOY -> r >= -90.0
                    ActionKey.SUMMIT -> r >= -40.0
                    ActionKey.WITHDRAW_TREATY -> worldState.activeTreaties.any {
                        it.involves(nation) && it.involves(target) && !it.isExpired(turn)
                    }
                    // §5.6: resolutions facing an expected veto are tabled only by prestige-driven leaders (P >= 0.8)
                    ActionKey.UN_RESOLUTION -> profile.personality.prestige >= 0.8 || !isVetoExpected(nation, target, turn, relations, rulingProfiles)
                    // SUSPEND_AID needs an active aid flow, which WorldState does not track: left unconstrained.
                    else -> true
                }
                if (allowed) pool.add(base.copy(target = target))
            }
        }
        for (anchor in liveAnchors) {
            if (nation !in anchor.actors || anchor.target == nation || anchor.ramp(turn) <= 0.0) continue
            // §2.9: wars on a state go through the war gate (NpcWarResolver); the targetless Afghan campaign stays a slot action.
            if (anchor.action == ActionKey.DECLARE_WAR && anchor.target != null) continue
            val meta = DiplomaticActionCatalog.CATALOG[anchor.action]
            val cand = CandidateAction(
                key = anchor.action,
                target = anchor.target,
                slot = DecisionSlot.DIPLOMACY,
                ppCost = meta?.ppCost ?: 0,
                moneyCost = meta?.moneyCost ?: 0.0,
                duration = meta?.duration ?: 1
            )
            if (cand !in pool) pool.add(cand)
        }
        return pool
    }

    private fun isVetoExpected(
        sponsor: NationId,
        target: NationId,
        turn: Int,
        relations: Map<Pair<NationId, NationId>, Double>,
        rulingProfiles: Map<NationId, LeaderProfile>
    ): Boolean {
        val probe = UnResolution(id = resolutionId(turn, sponsor, target), sponsor = sponsor, target = target, turnIntroduced = turn)
        return NationId.P5_NATIONS.any { p5 ->
            val leader = rulingProfiles[p5] ?: LeaderProfileCatalog.getProfile(p5, turn)
            InstitutionVoting.evaluateP5Vote(p5, probe, turn, relations, leader) == VoteChoice.NO
        }
    }

    /** R_eq for core pairs = historical baseline + in-game treaty shifts (cap +80, §5.1); copies only on change. */
    private fun updateEquilibrium(worldState: WorldState, turn: Int): Map<Pair<NationId, NationId>, Double> {
        var updated: MutableMap<Pair<NationId, NationId>, Double>? = null
        for (pair in HistoricalBaselines.CORE_BILATERAL_PAIRS) {
            val shift = worldState.activeTreaties
                .filter { !it.isHistoricalBaseline && !it.isExpired(turn) && it.involves(pair.first) && it.involves(pair.second) }
                .sumOf { it.equilibriumShift }
            val base = HistoricalBaselines.getHistoricalRelation(pair, turn)
            val eq = if (shift > 0.0) max(base, min(80.0, base + shift)) else base
            for (directed in listOf(pair, pair.second to pair.first)) {
                if (worldState.equilibriumRelations[directed] != eq) {
                    val target = updated ?: worldState.equilibriumRelations.toMutableMap().also { updated = it }
                    target[directed] = eq
                }
            }
        }
        return updated ?: worldState.equilibriumRelations
    }

    /**
     * The T121 handover applied ahead of the world phase ("continue"), so the first extended briefing already has the
     * fictional successors (the player's included). Same terms the world phase would install; [worldState] is returned
     * as is outside the extended reign or when terms already exist.
     */
    fun installSuccessors(worldState: WorldState, playerNation: NationId, gameSeed: Long): WorldState {
        if (worldState.turn <= LeaderSuccession.CAMPAIGN_TURNS || worldState.leaderTerms.isNotEmpty()) return worldState
        val outcome = advanceLeaders(worldState, worldState.turn, playerNation, gameSeed)
        // The saved T120 digest must not keep the replaced real leaders' names (POLITICS_PLAN §6).
        val inOffice = outcome.leaders.values.toSet()
        val digest = worldState.lastDigest?.let { d ->
            d.copy(records = d.records.map { if (it.leader.isEmpty() || it.leader in inOffice) it else it.copy(leader = "") })
        }
        return worldState.copy(leaders = outcome.leaders, leaderTerms = outcome.terms, lastDigest = digest)
    }

    /**
     * Carries ruling leaders forward. In the campaign, scheduled successions apply for authoritarian regimes and for
     * democracies while G_r >= 0.5 (§3.5); below that the incumbent stays. The player's nation follows the schedule
     * unconditionally. From T121 [LeaderSuccession] rolls seeded elections with fictional successors.
     */
    private fun advanceLeaders(worldState: WorldState, turn: Int, playerNation: NationId, gameSeed: Long): LeaderSuccession.Outcome {
        if (turn > LeaderSuccession.CAMPAIGN_TURNS) {
            return LeaderSuccession.advance(
                leaders = worldState.leaders,
                terms = worldState.leaderTerms,
                turn = turn,
                playerNation = playerNation,
                gameSeed = gameSeed,
                stability = { worldState.stability[it] },
                meanRelation = { n -> NationId.MAJOR_NATIONS.filter { it != n }.map { worldState.getRelation(n, it) }.average() }
            )
        }
        val leaders = NationId.MAJOR_NATIONS.associateWith { nation ->
            val historical = LeaderProfileCatalog.getProfile(nation, turn)
            val incumbent = worldState.leaders[nation] ?: return@associateWith historical.name
            // The player's leader only changes on the schedule (no election), so a custom starting name holds until then.
            if (nation == playerNation) return@associateWith LeaderSuccession.scheduledChange(nation, turn)?.successor ?: incumbent
            if (incumbent == historical.name) return@associateWith historical.name
            val regGravity = worldState.regionalGravity[nation.region] ?: worldState.globalGravity
            if (!historical.isDemocracy || regGravity >= 0.5) historical.name else incumbent
        }
        return LeaderSuccession.Outcome(leaders, worldState.leaderTerms, emptyList())
    }

    /** Ruling government's leaning (0 dovish .. 1 hawkish): the extended term's value, else the leader's catalog profile. */
    fun rulingIdeology(world: WorldState, nation: NationId): Double {
        world.leaderTerms[nation]?.let { return it.ideology }
        val name = world.leaders[nation]
        val profile = LeaderProfileCatalog.PROFILES.firstOrNull { it.nation == nation && it.name == name }
            ?: LeaderProfileCatalog.getProfile(nation, world.turn)
        return LeaderSuccession.ideologyOf(profile.personality)
    }

    internal fun profileFor(
        nation: NationId,
        leaders: Map<NationId, String>,
        turn: Int,
        terms: Map<NationId, LeaderTerm> = emptyMap()
    ): LeaderProfile {
        val name = leaders[nation]
        terms[nation]?.takeIf { it.name == name }?.let { term ->
            LeaderSuccession.RULES[nation]?.let { return LeaderSuccession.profile(nation, term, it) }
        }
        return LeaderProfileCatalog.PROFILES.firstOrNull { it.nation == nation && it.name == name }
            ?: LeaderProfileCatalog.getProfile(nation, turn)
    }

    /** §5.7 AlliedMilitaryCommitment from standing treaties: defense pact 40 + basing rights 15. */
    private fun alliedMilitaryCommitment(worldState: WorldState, ally: NationId, player: NationId): Double {
        val bilateral = worldState.activeTreaties.filter { it.involves(ally) && it.involves(player) && !it.isExpired(worldState.turn) }
        val pact = if (bilateral.any { it.type == TreatyType.DEFENSE_PACT }) 40.0 else 0.0
        val basing = if (bilateral.any { it.type == TreatyType.BASING_RIGHTS }) 15.0 else 0.0
        return min(100.0, pact + basing)
    }

    private fun isHostile(key: ActionKey): Boolean =
        key.isCovert || key in HOSTILE_NON_CATALOG_KEYS ||
            (DiplomaticActionCatalog.CATALOG[key]?.baseRelationImpact ?: 0.0) < 0.0
}
