package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.agent.PlayerSuccessionKind
import com.ironmillennium.core.engine.world.agent.SuccessionRule
import com.ironmillennium.core.engine.world.state.WorldState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** POLITICS_PLAN P3: the player's extended elections and successions. */
class PlayerElectionTest {

    private val kor = LeaderSuccession.RULES.getValue(NationId.KOR)
    private val usa = LeaderSuccession.RULES.getValue(NationId.USA)
    private val chn = LeaderSuccession.RULES.getValue(NationId.CHN)
    private val term = LeaderTerm(name = "가상 현직", ideology = 0.1, generation = 0, termsServed = 1, nextElectionTurn = 158)
    private val policy = PolicyControls(0.22, 0.22, 0.18, 0.24, TacticalDoctrine.MANEUVER, 125.0, 25.0)

    private fun elect(seed: Long, opinion: Double, rule: SuccessionRule = kor, t: LeaderTerm = term) =
        LeaderSuccession.holdPlayerTerm(rule, t, 158, seed, democracy = true, opinion = opinion, powerStruggle = false, meanRelation = 0.0)

    @Test
    fun keepProbabilityFollowsTheDocumentedSigmoid() {
        assertEquals(0.5, LeaderSuccession.keepProbability(45.0), 1e-12)
        assertEquals(1.0 / (1.0 + Math.exp(-2.0)), LeaderSuccession.keepProbability(70.0), 1e-12)
        assertTrue(LeaderSuccession.keepProbability(20.0) < 0.15)
    }

    @Test
    fun sameSeedAndOpinionGiveTheSameElection() {
        assertEquals(elect(7L, 52.0), elect(7L, 52.0))
        val outcomes = (1L..40L).map { elect(it, 52.0).kind }.toSet()
        assertTrue(outcomes.size > 1, "seeds must matter: $outcomes")
    }

    @Test
    fun opinionDrivesTheOutcomeAndTheVoteShareAgreesWithIt() {
        // P(keep) is 0.988 at opinion 100 and 0.027 at 0.
        val high = (1L..200L).map { elect(it, 100.0) }
        val low = (1L..200L).map { elect(it, 0.0) }
        assertTrue(high.count { it.kind != PlayerSuccessionKind.OPPOSITION_WIN } >= 185)
        assertTrue(low.count { it.kind == PlayerSuccessionKind.OPPOSITION_WIN } >= 185)
        for (s in high + low) {
            val share = s.rulingVoteShare!!
            assertEquals(s.kind != PlayerSuccessionKind.OPPOSITION_WIN, share > 50.0, "share $share vs ${s.kind}")
            assertTrue(share in 35.0..65.0)
        }
    }

    @Test
    fun keepingTheGovernmentRespectsTermLimits() {
        // KOR's single term: a ruling win seats a same-party successor near the same leaning.
        val korWin = (1L..50L).map { elect(it, 95.0) }.first { it.kind != PlayerSuccessionKind.OPPOSITION_WIN }
        assertEquals(PlayerSuccessionKind.RULING_SUCCESSOR, korWin.kind)
        assertNotEquals(term.name, korWin.next.name)
        assertEquals(158 + kor.termMonths, korWin.next.nextElectionTurn)
        assertTrue(Math.abs(korWin.next.ideology - term.ideology) <= kor.ideologyDrift * 0.3 + 1e-12)
        assertTrue(korWin.honeymoon)
        // USA allows two terms: the incumbent is re-elected without a honeymoon.
        val usaWin = (1L..50L).map { elect(it, 95.0, usa, term.copy(ideology = 0.6)) }.first { it.kind != PlayerSuccessionKind.OPPOSITION_WIN }
        assertEquals(PlayerSuccessionKind.RE_ELECTED, usaWin.kind)
        assertEquals(term.name, usaWin.next.name)
        assertEquals(2, usaWin.next.termsServed)
        assertFalse(usaWin.honeymoon)
    }

    @Test
    fun anOppositionWinMovesTheLeaningToTheOtherSideWithinTheNationsRange() {
        for (start in listOf(0.02, 0.1, 0.3, 0.44)) {
            val losses = (1L..300L).map { elect(it, 5.0, kor, term.copy(ideology = start)) }.filter { it.kind == PlayerSuccessionKind.OPPOSITION_WIN }
            assertTrue(losses.isNotEmpty())
            val towardUp = start < (kor.ideologyMin + kor.ideologyMax) / 2.0
            for (s in losses) {
                val shift = s.next.ideology - start
                assertTrue(s.next.ideology in kor.ideologyMin..kor.ideologyMax, "bounded: ${s.next.ideology}")
                assertTrue(if (towardUp) shift > 0.0 else shift < 0.0, "toward the other side from $start: $shift")
                assertTrue(Math.abs(shift) <= kor.ideologyDrift + 1e-12)
                assertTrue(s.honeymoon)
            }
        }
    }

    @Test
    fun nonDemocraciesFollowSuccessionAndStruggleUnderTheFlag() {
        fun hold(t: LeaderTerm, struggle: Boolean) =
            LeaderSuccession.holdPlayerTerm(chn, t, 155, 3L, democracy = false, opinion = 60.0, powerStruggle = struggle, meanRelation = 0.0)
        val chnTerm = term.copy(ideology = 0.4)
        val struggle = hold(chnTerm, struggle = true)
        assertEquals(PlayerSuccessionKind.POWER_STRUGGLE, struggle.kind)
        assertFalse(struggle.honeymoon)
        assertNull(struggle.rulingVoteShare)
        assertEquals(PlayerSuccessionKind.RECONFIRMED, hold(chnTerm, struggle = false).kind)
        val designated = hold(chnTerm.copy(termsServed = 2), struggle = false)
        assertEquals(PlayerSuccessionKind.DESIGNATED_SUCCESSOR, designated.kind)
        assertTrue(designated.honeymoon)
    }

    /** A KOR TurnEngine at [turn] with the T121 handover terms installed (KOR's election falls on T158). */
    private fun extendedEngine(iso: String, turn: Int, seed: Long): TurnEngine {
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso)).apply { state.turn = turn }
        val nation = NationId.fromString(iso)!!
        val world = WorldAiEngine.installSuccessors(WorldState.initial(turn), nation, seed)
        return TurnEngine(engine, world, gameSeed = seed, playerNation = nation)
    }

    @Test
    fun turnEngineHoldsTheElectionAtTermEndWithAHoneymoon() {
        val engine = extendedEngine("KOR", 157, 11L)
        assertEquals(158, engine.worldState.leaderTerms.getValue(NationId.KOR).nextElectionTurn)
        assertNull(engine.step(policy).playerSuccession)
        engine.playerEngine.state.opposition = 20.0
        val result = engine.step(policy)
        val s = requireNotNull(result.playerSuccession)
        // KOR's single term: every outcome seats a new government, so the honeymoon applies.
        assertTrue(s.honeymoon)
        assertTrue(engine.playerEngine.lastStepBreakdown!!.terms.getValue("op_honeymoon") < 0.0)
        val seated = engine.worldState.leaderTerms.getValue(NationId.KOR)
        assertEquals(s.next, seated)
        assertEquals(seated.name, engine.worldState.leaders[NationId.KOR])
        assertEquals(218, seated.nextElectionTurn)
        assertNull(engine.step(policy).playerSuccession, "one election per term")
    }

    @Test
    fun campaignTurnsHoldNoPlayerElection() {
        val engine = TurnEngine(gameSeed = 1L)
        repeat(3) { assertNull(engine.step(policy).playerSuccession) }
    }

    @Test
    fun aPowerStruggleRunsThreeMonths() {
        val engine = extendedEngine("CHN", 154, 5L)
        assertEquals(155, engine.worldState.leaderTerms.getValue(NationId.CHN).nextElectionTurn)
        engine.step(policy)
        engine.playerEngine.state.government = Government.ONE_PARTY
        engine.playerEngine.state.stability = 20.0
        val result = engine.step(policy)
        assertEquals(PlayerSuccessionKind.POWER_STRUGGLE, result.playerSuccession?.kind)
        assertEquals(SimulationConstants.POWER_STRUGGLE_TURNS, engine.playerEngine.state.powerStruggleTurns)
        repeat(3) { engine.step(policy) }
        assertEquals(0, engine.playerEngine.state.powerStruggleTurns)
    }
}
