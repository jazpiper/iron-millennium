package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.Act
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.engine.world.state.WorldStateCodec
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class LeaderSuccessionTest {

    private val npcs = NationId.MAJOR_NATIONS.filter { it != NationId.KOR }
    private val historicalNames = LeaderProfileCatalog.PROFILES.map { it.name }.toSet()

    /** Name tokens of 2+ characters, split on spaces, parentheses, slashes and hyphens. */
    private fun tokens(name: String): Set<String> =
        name.split(' ', '(', ')', '/', '-', ',').map { it.trim('.') }.filter { it.length >= 2 }.toSet()

    private fun worldAt(turn: Int): WorldState = WorldState.initial(1).copy(
        turn = turn,
        leaders = NationId.MAJOR_NATIONS.associateWith { LeaderProfileCatalog.getProfile(it, LeaderSuccession.CAMPAIGN_TURNS).name }
    )

    /** Leaders after each processed turn from [start] up to [lastTurn]. */
    private fun run(start: WorldState, lastTurn: Int, seed: Long): Pair<WorldState, List<Map<NationId, String>>> {
        var world = start
        val timeline = mutableListOf<Map<NationId, String>>()
        while (world.turn <= lastTurn) {
            world = WorldAiEngine.runWorldPhase(world, gameSeed = seed, playerNation = NationId.KOR).updatedWorldState
            timeline += world.leaders
        }
        return world to timeline
    }

    @Test
    fun successionDataCoversEveryMajorWithFictionalNamesOnly() {
        val rules = LeaderSuccession.RULES
        assertEquals(NationId.MAJOR_NATIONS.toSet(), rules.keys, "data/leaders/succession.json must load for every major")
        val historicalTokens = historicalNames.flatMap(::tokens).toSet()
        val allNames = rules.values.flatMap { it.names }
        assertEquals(allNames.size, allNames.toSet().size, "successor names are unique across nations")
        for (rule in rules.values) {
            assertTrue(rule.names.size >= 12, "${rule.nation}: pool too small for a 40-year reign")
            assertTrue(rule.goals.isNotEmpty(), "${rule.nation}: goals must parse")
            for (name in rule.names) {
                assertFalse(name in historicalNames, "$name is a historical leader")
                val shared = tokens(name) intersect historicalTokens
                assertTrue(shared.isEmpty(), "$name shares $shared with a historical leader name")
            }
        }
    }

    @Test
    fun campaignTurnsKeepTheHistoricalTimelineWithoutTerms() {
        var world = WorldState.initial(1)
        repeat(LeaderSuccession.CAMPAIGN_TURNS) {
            val result = WorldAiEngine.runWorldPhase(world, gameSeed = 5L, playerNation = NationId.KOR)
            assertTrue(result.worldDigest.records.none { it.actionType == "LEADER_CHANGE" })
            world = result.updatedWorldState
        }
        assertTrue(world.leaderTerms.isEmpty())
        assertTrue(world.leaders.values.all { it in historicalNames })
    }

    @Test
    fun turn121HandsEveryGovernmentIncludingThePlayersToAFictionalLeader() {
        val start = worldAt(121)
        val result = WorldAiEngine.runWorldPhase(start, gameSeed = 9L, playerNation = NationId.KOR)
        val world = result.updatedWorldState
        for (nation in NationId.MAJOR_NATIONS) {
            val name = world.leaders.getValue(nation)
            assertTrue(name in LeaderSuccession.RULES.getValue(nation).names, "$nation: $name")
            assertEquals(name, world.leaderTerms.getValue(nation).name)
            assertTrue(world.leaderTerms.getValue(nation).nextElectionTurn > 121)
        }
        // POLITICS_PLAN P2: the player's term keeps the KOR election calendar (2013.02) for P3's elections.
        assertEquals(158, world.leaderTerms.getValue(NationId.KOR).nextElectionTurn)
        assertTrue(result.worldDigest.records.any { it.actor == NationId.KOR.name && it.actionType == "LEADER_CHANGE" })
        // Handover keeps the T120 government's leaning: USA (Obama, aggression 0.40) stays below the hawk band.
        assertEquals(LeaderSuccession.ideologyOf(LeaderProfileCatalog.getProfile(NationId.USA, 120).personality),
            world.leaderTerms.getValue(NationId.USA).ideology, 1e-9)
    }

    @Test
    fun worldPhaseLeavesThePlayersTermToTurnEngine() {
        val (world, timeline) = run(worldAt(121), 200, seed = 42L)
        val kor = timeline.map { it.getValue(NationId.KOR) }.distinct()
        assertEquals(1, kor.size, "the world phase alone never holds the player's 2013.02 election: $kor")
        assertEquals(0, world.leaderTerms.getValue(NationId.KOR).generation)
    }

    @Test
    fun playerLeaderFollowsTheHistoricalScheduleInTheCampaign() {
        assertEquals(listOf(38, 98), (1..120).filter { LeaderSuccession.scheduledChange(NationId.KOR, it) != null })
        val roh = LeaderSuccession.scheduledChange(NationId.KOR, 38)!!
        assertEquals("김대중 (Kim Dae-jung)" to "노무현 (Roh Moo-hyun)", roh.previous to roh.successor)
        assertNull(LeaderSuccession.scheduledChange(NationId.KOR, 121), "no schedule past the campaign")

        // A custom starting name holds until the schedule changes the government.
        var world = WorldState.initial(1).let { it.copy(leaders = it.leaders + (NationId.KOR to "가상 지도자")) }
        val korByTurn = mutableMapOf<Int, String>()
        while (world.turn <= 100) {
            val turn = world.turn
            world = WorldAiEngine.runWorldPhase(world, gameSeed = 5L, playerNation = NationId.KOR).updatedWorldState
            korByTurn[turn] = world.leaders.getValue(NationId.KOR)
        }
        assertEquals("가상 지도자", korByTurn[37])
        assertEquals("노무현 (Roh Moo-hyun)", korByTurn[38])
        assertEquals("이명박 (Lee Myung-bak)", korByTurn[98])
    }

    @Test
    fun scheduledChangeGivesAOneTimeNamedHoneymoon() {
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState("KOR"))
        val policy = PolicyControls(0.22, 0.22, 0.18, 0.24, TacticalDoctrine.MANEUVER, 125.0, 25.0)
        val honeymoon = mutableMapOf<Int, Double>()
        repeat(100) {
            val turn = engine.state.turn
            if (turn == 98) engine.state.opposition = 20.0
            engine.step(policy, gameSeed = 1L)
            honeymoon[turn] = engine.lastStepBreakdown!!.terms.getValue("op_honeymoon")
        }
        assertEquals(setOf(38, 98), honeymoon.filterValues { it != 0.0 }.keys)
        assertTrue(honeymoon.getValue(38) < 0.0 && honeymoon.getValue(38) >= -5.0, "capped at the opposition stock")
        assertEquals(-5.0, honeymoon.getValue(98), 1e-12)
    }

    @Test
    fun electionsFollowEachNationsTermCalendarAndTermLimitsForceSuccession() {
        val (world, timeline) = run(worldAt(121), 360, seed = 42L)
        val rules = LeaderSuccession.RULES
        for (nation in npcs) {
            val changeTurns = timeline.zipWithNext().withIndex()
                .filter { (_, pair) -> pair.first[nation] != pair.second[nation] }
                .map { it.index + 122 } // timeline[i] is the state after turn 121 + i
            val rule = rules.getValue(nation)
            if (rule.termJitterMonths == 0) {
                assertTrue(changeTurns.all { (it - rule.firstElectionTurn) % rule.termMonths == 0 }, "$nation off-calendar changes: $changeTurns")
            }
            if (rule.maxTerms > 0) assertTrue(changeTurns.isNotEmpty(), "$nation: a term limit must force a successor by T360")
            assertTrue(world.leaders.getValue(nation) !in historicalNames)
        }
    }

    @Test
    fun sameSeedGivesSameSuccessorsAndAnotherSeedDiffers() {
        val a = run(worldAt(121), 300, seed = 7L)
        val b = run(worldAt(121), 300, seed = 7L)
        val c = run(worldAt(121), 300, seed = 8L)
        assertEquals(a.second, b.second)
        assertEquals(a.first.leaderTerms, b.first.leaderTerms)
        assertNotEquals(a.second, c.second)
    }

    @Test
    fun codecRoundTripAtTurn200ReplaysTheSameSuccessions() {
        val (atT200, _) = run(worldAt(121), 199, seed = 13L)
        assertEquals(200, atT200.turn)
        val restored = WorldStateCodec.decode(WorldStateCodec.encode(atT200))
        assertEquals(atT200.leaderTerms, restored.leaderTerms)
        assertEquals(run(atT200, 360, seed = 13L).second, run(restored, 360, seed = 13L).second)
    }

    @Test
    fun saveWithoutTermsPastTurn120DerivesThemOnTheTermCalendar() {
        val world = WorldAiEngine.runWorldPhase(worldAt(300), gameSeed = 3L, playerNation = NationId.KOR).updatedWorldState
        val usa: LeaderTerm = world.leaderTerms.getValue(NationId.USA)
        assertTrue(usa.nextElectionTurn > 300)
        assertEquals(0, (usa.nextElectionTurn - 157) % 48)
        assertTrue(npcs.all { world.leaders.getValue(it) !in historicalNames })
    }

    @Test
    fun derivedProfilesStayInBoundsAcrossTheIdeologyRange() {
        val rule = LeaderSuccession.RULES.getValue(NationId.USA)
        val dove = LeaderSuccession.profile(NationId.USA, LeaderTerm("a", 0.0, 0, 1, 200), rule)
        val hawk = LeaderSuccession.profile(NationId.USA, LeaderTerm("b", 1.0, 1, 1, 200), rule)
        assertTrue(hawk.personality.aggression > dove.personality.aggression)
        assertTrue(hawk.personality.multilateralism < dove.personality.multilateralism)
        assertEquals("[SEED:P2_HAWK]", hawk.personaSeed)
        assertTrue(dove.isDemocracy)
        assertNull(LeaderProfileCatalog.historicalProfile(NationId.USA, 121), "no historical leader past 2009")
    }

    @Test
    fun turn121StartsTheExtendedAct() {
        assertEquals(Act.ACT_4_CRUCIBLE_OF_HEGEMONY, IronMillenniumEngine(SimulationState(turn = 120)).getCurrentAct())
        assertEquals(Act.EXTENDED, IronMillenniumEngine(SimulationState(turn = 121)).getCurrentAct())
    }
}
