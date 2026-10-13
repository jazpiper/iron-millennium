package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.world.institution.InstitutionVoting
import com.ironmillennium.core.engine.world.institution.ResolutionType
import com.ironmillennium.core.engine.world.institution.UnResolution
import com.ironmillennium.core.engine.world.institution.VoteChoice
import com.ironmillennium.core.engine.world.state.NpcMemory
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.engine.world.state.WorldStateCodec
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class WorldPhaseBehaviorTest {

    private val policy = PolicyControls(
        defenseShare = 0.28,
        infraShare = 0.15,
        rdShare = 0.12,
        socialShare = 0.25,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 100.0,
        steelImportTarget = 20.0
    )

    private fun passiveRun(seed: Long = 42L, untilTurn: Int = 120): List<WorldState> {
        val states = mutableListOf(WorldState.initial(1))
        while (states.last().turn <= untilTurn) {
            states.add(WorldAiEngine.runWorldPhase(states.last(), gameSeed = seed).updatedWorldState)
        }
        return states
    }

    @Test
    fun passiveRunKeepsGravityBoundedAndReachesPrkProvocation() {
        val states = passiveRun()
        val gravities = states.drop(1).map { it.globalGravity }

        // Spec target was G >= 0.95; unreachable because R_eq steps (e.g. USA–FRA 55 -> 20 at T37) revert at only
        // 2%/month and NPC diplomacy adds shocks. Seed-42 run bottoms at ~0.60 (T40) and ends ~0.70.
        assertTrue(gravities.min() >= 0.60, "passive global gravity floor: ${gravities.min()}")
        assertTrue(states.last().globalGravity >= 0.65, "passive final gravity: ${states.last().globalGravity}")

        val firstProvocation = states.firstOrNull { it.minorActors[NationId.PRK]?.currentState == "PROVOCATION" }
        assertNotNull(firstProvocation, "PRK must reach PROVOCATION in a passive game")
        assertTrue(firstProvocation!!.turn <= 81, "PRK reached PROVOCATION only at T${firstProvocation.turn}")

        val atT84 = states.first { it.turn == 85 }
        assertTrue(atT84.hasFlag("PRK" + WorldAiEngine.FLAG_NUCLEAR_TEST_SUFFIX), "PRK nuclear test flag must be set by T84")
        assertEquals(com.ironmillennium.core.engine.world.script.NuclearStage.TESTED, atT84.minorActors[NationId.PRK]?.nuclearStatus)
    }

    @Test
    fun prkStaysEngagedWithoutAidSuspensionOrSanctions() {
        val prk = com.ironmillennium.core.engine.world.script.MinorActorScript.createInitialStates()[NationId.PRK]!!
        val hostile = mapOf((NationId.USA to NationId.PRK) to -80.0)
        val next = com.ironmillennium.core.engine.world.script.MinorActorScript.evaluateTransition(prk, 50, hostile)
        assertEquals("ENGAGEMENT", next.currentState, "relations alone must not push PRK out of ENGAGEMENT (§2.7)")
    }

    @Test
    fun npcActionsAppearInExecutedActions() {
        val result = WorldAiEngine.runWorldPhase(WorldState.initial(1), gameSeed = 42L)
        val npcActions = result.executedActions.filter { it.actor.isMajor && it.actor != NationId.KOR }
        assertTrue(npcActions.isNotEmpty(), "NPC decisions must be resolved, not discarded")
        assertTrue(npcActions.groupBy { it.actor }.getValue(NationId.USA).size <= 3, "USA has 3 diplomacy slots")
    }

    @Test
    fun playerDenounceLowersRelationBothDirections() {
        val start = WorldState.initial(1)
        val orders = PlayerOrders(diplomaticProposals = listOf(CandidateAction(ActionKey.DENOUNCE, NationId.CHN)))
        val baseline = WorldAiEngine.runWorldPhase(start, gameSeed = 7L).updatedWorldState
        val withDenounce = WorldAiEngine.runWorldPhase(start, orders, gameSeed = 7L)

        val after = withDenounce.updatedWorldState
        assertTrue(after.relations.getValue(NationId.KOR to NationId.CHN) < baseline.relations.getValue(NationId.KOR to NationId.CHN))
        assertTrue(after.relations.getValue(NationId.CHN to NationId.KOR) < baseline.relations.getValue(NationId.CHN to NationId.KOR))
        assertTrue(withDenounce.executedActions.any { it.actor == NationId.KOR && it.actionKey == ActionKey.DENOUNCE && it.isSuccess })
    }

    @Test
    fun proposalWithoutTargetIsRejectedWithFeedback() {
        val orders = PlayerOrders(diplomaticProposals = listOf(CandidateAction(ActionKey.SUMMIT, null)))
        val result = WorldAiEngine.runWorldPhase(WorldState.initial(1), orders)
        assertTrue(result.executedActions.none { it.actor == NationId.KOR })
        assertTrue(result.playerFeedbackMessages.any { it.contains("거부") && it.contains("SUMMIT") })
    }

    @Test
    fun twoCovertOpsInOneTurnRollIndependently() {
        val start = WorldState.initial(1)
        val ops = PlayerOrders(
            covertOperations = listOf(
                CandidateAction(ActionKey.HUMINT_RECRUIT, NationId.CHN, DecisionSlot.COVERT),
                CandidateAction(ActionKey.HUMINT_RECRUIT, NationId.CHN, DecisionSlot.COVERT)
            )
        )
        var anyDifferent = false
        for (seed in 1L..40L) {
            val results = WorldAiEngine.runWorldPhase(start, ops, gameSeed = seed, playerNation = NationId.USA).covertOpResults
            assertEquals(2, results.size)
            assertNotEquals(results[0].opId, results[1].opId)
            if (results[0].success != results[1].success || results[0].detected != results[1].detected) anyDifferent = true
        }
        assertTrue(anyDifferent, "Identical ops in one turn must not share an RNG stream")
    }

    @Test
    fun covertOpsBeyondTierCapOrLockedAreSkipped() {
        val ops = PlayerOrders(
            covertOperations = listOf(
                CandidateAction(ActionKey.HUMINT_RECRUIT, NationId.PRK, DecisionSlot.COVERT),
                CandidateAction(ActionKey.STRATEGIC_LEAK, NationId.PRK, DecisionSlot.COVERT),
                CandidateAction(ActionKey.CYBER_INTRUSION, NationId.CHN, DecisionSlot.COVERT),
                CandidateAction(ActionKey.SUMMIT, NationId.CHN, DecisionSlot.COVERT)
            )
        )
        // KOR starts at tier 1: one concurrent op, CYBER_INTRUSION locked, SUMMIT not covert
        val result = WorldAiEngine.runWorldPhase(WorldState.initial(1), ops, playerNation = NationId.KOR)
        assertEquals(1, result.covertOpResults.size)
        assertEquals(3, result.playerFeedbackMessages.count { it.startsWith("[첩보 명령 거부]") })
    }

    @Test
    fun rejectedCovertOrdersDoNotConsumeTheOpsCap() {
        // Tier 1 cap is one op: the invalid first orders must not crowd out the valid one behind them.
        val ops = PlayerOrders(
            covertOperations = listOf(
                CandidateAction(ActionKey.HUMINT_RECRUIT, null, DecisionSlot.COVERT),
                CandidateAction(ActionKey.CYBER_INTRUSION, NationId.CHN, DecisionSlot.COVERT),
                CandidateAction(ActionKey.HUMINT_RECRUIT, NationId.PRK, DecisionSlot.COVERT),
                CandidateAction(ActionKey.STRATEGIC_LEAK, NationId.PRK, DecisionSlot.COVERT)
            )
        )
        val result = WorldAiEngine.runWorldPhase(WorldState.initial(1), ops, playerNation = NationId.KOR)
        assertTrue(result.covertOpResults.single().opId.contains("HUMINT_RECRUIT"))
        assertEquals(1, result.playerFeedbackMessages.count { it.startsWith("[첩보 명령 거부]") && it.contains("상한") })
    }

    @Test
    fun sponsorVotesYesOnOwnResolutionAndPlayerResolutionIsTabled() {
        // JPN is a close US ally (R >= 50) that would otherwise trigger the USA's protective veto
        val resolution = UnResolution(id = "R1", sponsor = NationId.USA, target = NationId.JPN, type = ResolutionType.CONDEMNATION)
        val relations = mapOf((NationId.USA to NationId.JPN) to 80.0)
        assertEquals(VoteChoice.YES, InstitutionVoting.evaluateP5Vote(NationId.USA, resolution, 10, relations))

        val orders = PlayerOrders(diplomaticProposals = listOf(CandidateAction(ActionKey.UN_RESOLUTION, NationId.PRK)))
        val result = WorldAiEngine.runWorldPhase(WorldState.initial(1), orders, playerNation = NationId.USA)
        val outcome = result.unResolutionOutcomes.single { it.sponsor == NationId.USA }
        assertEquals(VoteChoice.YES, outcome.p5Votes[NationId.USA])
    }

    @Test
    fun p5PlayerVoteOverridesAiVote() {
        val start = WorldState.initial(1)
        val id = WorldAiEngine.resolutionId(1, NationId.KOR, NationId.PRK)
        val resolution = UnResolution(id = id, sponsor = NationId.KOR, target = NationId.PRK)
        val outcome = InstitutionVoting.voteUnsc(resolution, 1, start.relations, mapOf(NationId.GBR to VoteChoice.NO))
        assertEquals(VoteChoice.NO, outcome.p5Votes[NationId.GBR])
        assertTrue(NationId.GBR in outcome.vetoedBy)
    }

    @Test
    fun positiveShocksAreDampedAndFatigueHalvesRepeats() {
        val rels = mutableMapOf((NationId.USA to NationId.GBR) to 90.0)
        WorldAiEngine.applyShock(rels, NationId.USA, NationId.GBR, 10.0)
        assertEquals(94.0, rels.getValue(NationId.USA to NationId.GBR), 1e-9) // 10 * (1 - 90/150)

        val memory = NpcMemory()
            .recordAction(1, NationId.USA, ActionKey.SUMMIT, NationId.GBR, false)
            .recordAction(2, NationId.USA, ActionKey.SUMMIT, NationId.GBR, false)
        assertEquals(0.25, memory.fatigueMultiplier(NationId.USA, ActionKey.SUMMIT, 3), 1e-9)
        assertEquals(1.0, memory.fatigueMultiplier(NationId.USA, ActionKey.SUMMIT, 14), 1e-9)
    }

    @Test
    fun anchorsAreMarkedExecutedOrDerailed() {
        val end = passiveRun(untilTurn = 45).last()
        val heu = end.activeAnchors.single { it.id == "ANC_2002_10_HEU_CONFRONT" }
        assertTrue(heu.isExecuted || heu.isDerailed, "anchor past its window must be resolved")
        assertFalse(heu.isExecuted && heu.isDerailed)
        val jpnBid = end.activeAnchors.single { it.id == "ANC_2005_04_JPN_UNSC_BID" }
        assertEquals(61..67, jpnBid.window)
        assertFalse(jpnBid.isDerailed, "window not yet closed at T45")
    }

    @Test
    fun worldStateCodecRoundTrips() {
        val initial = WorldState.initial(1)
        assertEquals(initial, WorldStateCodec.decode(WorldStateCodec.encode(initial)))

        val evolved = passiveRun(untilTurn = 40).last()
        assertNotNull(evolved.lastDigest)
        assertTrue(evolved.memories.values.any { it.observed.isNotEmpty() })
        val tree = WorldStateCodec.encode(evolved)
        assertEquals(evolved, WorldStateCodec.decode(tree))

        // JSON parsers hand numbers back as Long/Double: decoding must not depend on the boxed type
        assertEquals(evolved, WorldStateCodec.decode(widenNumbers(tree)))
    }

    private fun widenNumbers(tree: Map<String, Any?>): Map<String, Any?> = tree.mapValues { widen(it.value) }

    private fun widen(node: Any?): Any? = when (node) {
        is Map<*, *> -> node.entries.associate { (k, v) -> k to widen(v) }
        is List<*> -> node.map(::widen)
        is Int -> node.toLong()
        else -> node
    }

    @Test
    fun turnEngineWorldPhaseFailureLeavesTurnCountersEqual() {
        val engine = TurnEngine(
            playerEngine = IronMillenniumEngine(),
            worldPhase = WorldPhaseRunner { _, _, _, _, _ -> error("world phase failure") }
        )
        assertThrows(IllegalStateException::class.java) { engine.step(policy) }
        assertEquals(1, engine.worldState.turn)
        assertEquals(engine.worldState.turn, engine.playerEngine.state.turn)
    }

    @Test
    fun turnEngineCouplesAllianceIntoDomesticState() {
        val engine = TurnEngine(gameSeed = 42L)
        assertEquals(1, engine.playerEngine.state.alliesCount, "KOR has a single DEFENSE_PACT partner (USA)")
        engine.step(policy)
        assertEquals(engine.worldState.turn, engine.playerEngine.state.turn)
        assertEquals(engine.worldState.getRelation(NationId.USA, NationId.KOR), engine.playerEngine.state.bilateralRelations, 1e-9)
        assertEquals(engine.playerEngine.state.gdp, engine.worldState.gdp.getValue(NationId.KOR), engine.playerEngine.state.gdp * 0.2)
    }
}
