package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.model.WarTarget
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.MajorNationAgent
import com.ironmillennium.core.engine.world.agent.PlayerSuccession
import com.ironmillennium.core.engine.world.agent.PlayerSuccessionKind
import com.ironmillennium.core.engine.world.diplomacy.MessageEffect
import com.ironmillennium.core.engine.world.diplomacy.PlayerMessageResolver
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.state.WorldState
import kotlin.math.abs

/**
 * Result combining single-nation domestic TurnSnapshot and multilateral WorldPhaseResult.
 */
data class TurnEngineResult(
    val snapshot: TurnSnapshot,
    val worldPhaseResult: WorldPhaseResult,
    /** War the player's rival declared this turn (§2.9 WAR_CRISIS); the caller makes it the active war. */
    val declaredWar: WarTarget? = null,
    /** The player's extended term ended this turn (election or succession, POLITICS_PLAN P3). */
    val playerSuccession: PlayerSuccession? = null
)

/** Phase 6 entry point; swappable so callers (and tests) can observe a failing world phase. */
fun interface WorldPhaseRunner {
    fun run(
        worldState: WorldState,
        playerOrders: PlayerOrders,
        gameSeed: Long,
        playerNation: NationId,
        playerGdp: Double
    ): WorldPhaseResult
}

/**
 * TurnEngine: Integrated 120-turn master simulation engine combining
 * single-nation domestic simulation (Phases 1-5 & 7) and multi-actor World AI (Phase 6).
 */
class TurnEngine(
    val playerEngine: IronMillenniumEngine = IronMillenniumEngine(),
    var worldState: WorldState = WorldState.initial(playerEngine.state.turn),
    val gameSeed: Long = 42L,
    val playerNation: NationId = NationId.KOR,
    private val worldPhase: WorldPhaseRunner = WorldPhaseRunner(WorldAiEngine::runWorldPhase)
) {
    val turn: Int get() = playerEngine.state.turn

    /** The cast's opposition leader (NARRATIVE_PLAN §3.1): an opposition election win seats this person; null → pool name. */
    var playerOppositionLeader: String? = null

    // Values written by the last world → domestic coupling; the domestic step's drift from them flows back to the world.
    private var coupledAlly: NationId? = null
    private var coupledRelation: Double = 0.0
    private var coupledAlliesCount: Int = 0

    init {
        require(worldState.turn == playerEngine.state.turn) {
            "World turn ${worldState.turn} != domestic turn ${playerEngine.state.turn}"
        }
        coupleWorldIntoDomestic()
    }

    /**
     * Executes one complete monthly turn across domestic and multilateral world pipelines.
     * The world phase is computed first (pure), so a failure there leaves both turn counters untouched.
     */
    fun step(
        policy: PolicyControls,
        playerOrders: PlayerOrders = PlayerOrders(),
        activeWarTarget: WarTarget? = null
    ): TurnEngineResult {
        check(worldState.turn == playerEngine.state.turn) {
            "World turn ${worldState.turn} != domestic turn ${playerEngine.state.turn}"
        }

        // The player's term ends on the opinion after this month's decisions; the world phase sees the new government.
        val succession = playerSuccession()
        val worldIn = succession?.let {
            worldState.copy(leaders = worldState.leaders + (playerNation to it.next.name), leaderTerms = worldState.leaderTerms + (playerNation to it.next))
        } ?: worldState
        val struggling = playerEngine.state.powerStruggleTurns > 0

        // Multilateral World AI Simulation Tick (Phase 6), computed on the current state without committing
        val worldResult = worldPhase.run(worldIn, playerOrders, gameSeed, playerNation, playerEngine.state.gdp)

        // Domestic Simulation Tick (Phases 1-5 & 7)
        val snapshot = playerEngine.step(policy, activeWarTarget, gameSeed, newGovernment = succession?.honeymoon == true)
        if (struggling) playerEngine.state.powerStruggleTurns -= 1
        if (succession?.kind == PlayerSuccessionKind.POWER_STRUGGLE) {
            playerEngine.state.powerStruggleTurns = SimulationConstants.POWER_STRUGGLE_TURNS
        }

        val worldOut = if (struggling) halvePlayerRelationShocks(worldIn, worldResult.updatedWorldState) else worldResult.updatedWorldState
        val (world, declaredWar) = resolveWarCrisis(
            applyRivalFeedback(applyDomesticFeedback(applyGovernmentAffinity(worldOut)), snapshot, activeWarTarget),
            snapshot,
            activeWarTarget
        )
        worldState = world
        coupleWorldIntoDomestic()

        return TurnEngineResult(
            snapshot = snapshot,
            worldPhaseResult = worldResult,
            declaredWar = declaredWar,
            playerSuccession = succession
        )
    }

    /** POLITICS_PLAN P3: the player's term due this extended turn, held on its opinion (DEMOCRACY) or stability flag. */
    private fun playerSuccession(): PlayerSuccession? {
        val turn = worldState.turn
        if (turn <= LeaderSuccession.CAMPAIGN_TURNS) return null
        val term = worldState.leaderTerms[playerNation]?.takeIf { turn >= it.nextElectionTurn } ?: return null
        val rule = LeaderSuccession.RULES[playerNation] ?: return null
        val state = playerEngine.state
        return LeaderSuccession.holdPlayerTerm(
            rule = rule,
            term = term,
            turn = turn,
            gameSeed = gameSeed,
            democracy = state.government == Government.DEMOCRACY,
            opinion = state.publicOpinion,
            powerStruggle = state.powerStruggleRisk,
            meanRelation = NationId.MAJOR_NATIONS.filter { it != playerNation }.map { worldState.getRelation(playerNation, it) }.average(),
            oppositionLeader = playerOppositionLeader
        )
    }

    /** WORLD_AI §3.5 POWER_STRUGGLE: this month's world-phase change of every relation with the player counts half. */
    private fun halvePlayerRelationShocks(before: WorldState, after: WorldState): WorldState {
        val relations = after.relations.mapValues { (pair, value) ->
            if (pair.first != playerNation && pair.second != playerNation) value
            else before.relations[pair]?.let { it + SimulationConstants.POWER_STRUGGLE_RELATION_MUL * (value - it) } ?: value
        }
        return after.copy(relations = relations)
    }

    /**
     * ΔR_ideology of the relation drift (WORLD_AI_DIPLOMACY_INTEL §5.1), both directions: the player's government type
     * against each major's starting one (0 for DEMOCRACY), plus the leaning term of the two ruling governments (P3) and the
     * drift of a regime that left or joined democracy (P4, [Government.regimeShiftAffinity]).
     */
    private fun applyGovernmentAffinity(world: WorldState): WorldState {
        val own = playerEngine.state.government
        val start = NationStateFactory.startingGovernment(playerNation.name)
        val ownLeaning = WorldAiEngine.rulingIdeology(world, playerNation)
        var relations = world.relations
        for (other in NationId.MAJOR_NATIONS) {
            if (other == playerNation) continue
            val otherGovernment = NationStateFactory.startingGovernment(other.name)
            val leaning = SimulationConstants.LEANING_AFFINITY_MONTHLY *
                (1.0 - 2.0 * abs(ownLeaning - WorldAiEngine.rulingIdeology(world, other)))
            val delta = own.affinityWith(otherGovernment) + own.regimeShiftAffinity(start, otherGovernment) + leaning
            if (delta == 0.0) continue
            relations = relations + mapOf(
                (other to playerNation) to (world.getRelation(other, playerNation) + delta).coerceIn(-100.0, 100.0),
                (playerNation to other) to (world.getRelation(playerNation, other) + delta).coerceIn(-100.0, 100.0)
            )
        }
        return if (relations === world.relations) world else world.copy(relations = relations)
    }

    /**
     * Installs the player's [newGovernment] between steps (POLITICS_PLAN P4). Leaving DEMOCRACY costs every democratic major
     * [SimulationConstants.DEMOCRACY_EXIT_RELATION_DELTA] once; the ongoing term is [Government.regimeShiftAffinity].
     */
    fun changeGovernment(newGovernment: Government) {
        val previous = playerEngine.state.government
        playerEngine.state.government = newGovernment
        if (previous == Government.DEMOCRACY && newGovernment != Government.DEMOCRACY) {
            shiftPlayerRelations(SimulationConstants.DEMOCRACY_EXIT_RELATION_DELTA) {
                NationStateFactory.startingGovernment(it.name) == Government.DEMOCRACY
            }
        }
    }

    /** One-time shift of the player's relation with every major matching [filter], both directions; the domestic ally relation follows. */
    fun shiftPlayerRelations(delta: Double, filter: (NationId) -> Boolean = { true }) {
        var relations = worldState.relations
        for (other in NationId.MAJOR_NATIONS) {
            if (other == playerNation || !filter(other)) continue
            relations = relations + mapOf(
                (other to playerNation) to (worldState.getRelation(other, playerNation) + delta).coerceIn(-100.0, 100.0),
                (playerNation to other) to (worldState.getRelation(playerNation, other) + delta).coerceIn(-100.0, 100.0)
            )
        }
        worldState = worldState.copy(relations = relations)
        coupleWorldIntoDomestic()
    }

    /**
     * A player's message outcome (NARRATIVE_PLAN §3.7) between steps: the relation with [target] (gains damped as world-AI
     * shocks are), credibility and [target]'s grievance, and the one-off export earnings. Returns the relation change applied.
     */
    fun applyPlayerMessage(target: NationId, effect: MessageEffect): Double {
        val relation = PlayerMessageResolver.dampedRelation(worldState, playerNation, target, effect.relation)
        worldState = PlayerMessageResolver.applyStanding(worldState, playerNation, target, effect)
        if (relation != 0.0) shiftPlayerRelations(relation) { it == target }
        playerEngine.state.money += effect.tradeGdpShare * playerEngine.state.gdp
        return relation
    }

    /** Each coercion event sours the rival relation; an armistice lifts the former enemy's relation out of WAR_CRISIS. */
    private fun applyRivalFeedback(world: WorldState, snapshot: TurnSnapshot, activeWarTarget: WarTarget?): WorldState {
        var relations = world.relations
        fun set(other: NationId, value: Double) {
            relations = relations + mapOf((other to playerNation) to value, (playerNation to other) to value)
        }
        // Reads the map as updated so far, so a coercion hit in the armistice turn feeds the truce lift.
        fun current(other: NationId): Double = relations[other to playerNation] ?: relations[playerNation to other] ?: 0.0
        val rival = world.rivalOf(playerNation)
        if (snapshot.coercionEvent.isNotEmpty() && rival != null) {
            set(rival, (current(rival) + SimulationConstants.COERCION_RIVAL_RELATION_DELTA).coerceIn(-100.0, 100.0))
        }
        val formerEnemy = activeWarTarget?.targetNationId?.let(NationId::fromString)
        if (formerEnemy != null && !snapshot.isAtWar) {
            set(formerEnemy, maxOf(current(formerEnemy), SimulationConstants.TRUCE_RIVAL_RELATION))
        }
        return if (relations === world.relations) world else world.copy(relations = relations)
    }

    /**
     * §2.9 WAR_CRISIS with the player as a party: after WAR_CRISIS_TURNS turns at <= -70 only the rival's U_war is judged;
     * >= PLAYER_WAR_UTILITY_THRESHOLD declares war, otherwise the standoff holds and is judged again next turn. One war at a time.
     */
    private fun resolveWarCrisis(world: WorldState, snapshot: TurnSnapshot, activeWarTarget: WarTarget?): Pair<WorldState, WarTarget?> {
        fun withCounter(turns: Int) = if (turns == world.playerWarCrisisTurns) world else world.copy(playerWarCrisisTurns = turns)
        if (activeWarTarget != null) return withCounter(0) to null

        val rival = world.rivalOf(playerNation) ?: return withCounter(0) to null
        val crisisTurns = if (world.getRelation(rival, playerNation) <= SimulationConstants.WAR_CRISIS_RELATION) {
            world.playerWarCrisisTurns + 1
        } else 0
        if (crisisTurns < SimulationConstants.WAR_CRISIS_TURNS) return withCounter(crisisTurns) to null
        // A regime near the forced-armistice line stays in the standoff; the gap above that line avoids an on/off edge.
        if (playerEngine.state.stability < SimulationConstants.WAR_DECLARATION_MIN_STABILITY) return withCounter(crisisTurns) to null

        // Predicted gain from the rival's view: its strength over the player's deterrent, clamp((Ratio − 1) / 2, −1, 1).
        val ratio = 1.0 / snapshot.deterrenceRatio.coerceAtLeast(0.01)
        val uWar = MajorNationAgent(rival).warUtility(
            target = playerNation,
            turn = snapshot.turn,
            profile = WorldAiEngine.profileFor(rival, world.leaders, snapshot.turn),
            predictedCombatGain = ((ratio - 1.0) / 2.0).coerceIn(-1.0, 1.0),
            defensePactCountOfDefender = world.defensePactPartners(playerNation).size
        )
        if (uWar < SimulationConstants.PLAYER_WAR_UTILITY_THRESHOLD) return withCounter(crisisTurns) to null
        return withCounter(0) to WarTarget(enemyCp = snapshot.rivalThreat, targetNationId = rival.name)
    }

    /**
     * Domestic → world: relation drift since the last coupling moves the main-ally relation (both directions), and
     * each ally lost to ALLIANCE_ABANDONMENT removes one defense partner, weakest first.
     */
    private fun applyDomesticFeedback(world: WorldState): WorldState {
        val domestic = playerEngine.state
        var relations = world.relations
        val ally = coupledAlly
        val relationDelta = domestic.bilateralRelations - coupledRelation
        if (ally != null && relationDelta != 0.0) {
            relations = relations + mapOf(
                (ally to playerNation) to (world.getRelation(ally, playerNation) + relationDelta).coerceIn(-100.0, 100.0),
                (playerNation to ally) to (world.getRelation(playerNation, ally) + relationDelta).coerceIn(-100.0, 100.0)
            )
        }

        var treaties = world.activeTreaties
        repeat(coupledAlliesCount - domestic.alliesCount) {
            treaties = dropWeakestPartner(treaties, relations, world.turn)
        }

        return if (relations === world.relations && treaties === world.activeTreaties) world
        else world.copy(relations = relations, activeTreaties = treaties)
    }

    /**
     * Removes exactly one defense partner (lowest relation, then name): every active pact linking it to the player goes.
     * From a multilateral pact the player leaves, keeping bilateral pacts with its other parties.
     */
    private fun dropWeakestPartner(treaties: List<Treaty>, relations: Map<Pair<NationId, NationId>, Double>, turn: Int): List<Treaty> {
        fun isPlayerPact(t: Treaty) = t.type == TreatyType.DEFENSE_PACT && t.involves(playerNation) && !t.isExpired(turn)
        val dropped = treaties.filter(::isPlayerPact).flatMap { it.parties - playerNation }.distinct()
            .minWithOrNull(compareBy<NationId>({ relations[it to playerNation] ?: relations[playerNation to it] ?: 0.0 }, { it.name }))
            ?: return treaties
        return treaties.flatMap { treaty ->
            when {
                !isPlayerPact(treaty) || dropped !in treaty.parties -> listOf(treaty)
                treaty.parties.size == 2 -> emptyList()
                else -> listOf(treaty.copy(parties = treaty.parties - playerNation)) +
                    (treaty.parties - playerNation - dropped).map { partner ->
                        treaty.copy(id = "${treaty.id}_${playerNation.name}_${partner.name}", parties = setOf(playerNation, partner))
                    }
            }
        }
    }

    /** Feeds alliance structure into the domestic deterrence model: main-ally relation and defense-pact count. */
    private fun coupleWorldIntoDomestic() {
        val domestic = playerEngine.state
        val mainAlly = worldState.mainAlly(playerNation)
        if (mainAlly != null) {
            domestic.bilateralRelations = worldState.getRelation(mainAlly, playerNation)
        }
        domestic.alliesCount = worldState.defensePactPartners(playerNation).size
        // No rival (allied with every major) reads as a neutral relation for the threat band.
        val rival = worldState.rivalOf(playerNation)
        domestic.rivalRelation = rival?.let { worldState.getRelation(it, playerNation) } ?: 0.0
        domestic.rivalNationIso = rival?.name
        domestic.regionalWar = worldState.hasRegionalWorldWar(playerNation.region)
        coupledAlly = mainAlly
        coupledRelation = domestic.bilateralRelations
        coupledAlliesCount = domestic.alliesCount
    }
}
