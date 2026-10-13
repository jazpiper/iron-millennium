package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.TurnEngine
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** POLITICS_PLAN.md P4: the engine side of a government change (relations, regime-shift affinity, growth drag, seized leader). */
class GovernmentChangeTest {

    private val policy = PolicyControls(
        defenseShare = 0.25,
        infraShare = 0.25,
        rdShare = 0.10,
        socialShare = SimulationConstants.DEFAULT_SOCIAL_SHARE,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 5_000.0,
        steelImportTarget = 5_000.0
    )

    private fun kor() = TurnEngine(IronMillenniumEngine(NationStateFactory.createSimulationState("KOR")), gameSeed = 42L)

    @Test
    fun `leaving democracy costs every democratic major once and both directions`() {
        val engine = kor()
        val before = engine.worldState
        engine.changeGovernment(Government.AUTHORITARIAN)
        assertEquals(Government.AUTHORITARIAN, engine.playerEngine.state.government)
        val hit = SimulationConstants.DEMOCRACY_EXIT_RELATION_DELTA
        for (other in NationId.MAJOR_NATIONS - NationId.KOR) {
            val expected = if (NationStateFactory.startingGovernment(other.name) == Government.DEMOCRACY) hit else 0.0
            assertEquals(expected, engine.worldState.getRelation(other, NationId.KOR) - before.getRelation(other, NationId.KOR), 1e-9, "$other")
            assertEquals(expected, engine.worldState.getRelation(NationId.KOR, other) - before.getRelation(NationId.KOR, other), 1e-9, "$other")
        }
        // The domestic ally relation follows at once.
        val ally = requireNotNull(engine.worldState.mainAlly(NationId.KOR))
        assertEquals(engine.worldState.getRelation(ally, NationId.KOR), engine.playerEngine.state.bilateralRelations, 1e-9)

        // A second non-democratic change is free; returning to democracy has no one-time effect either.
        val afterExit = engine.worldState
        engine.changeGovernment(Government.MILITARY)
        engine.changeGovernment(Government.DEMOCRACY)
        assertEquals(afterExit.relations, engine.worldState.relations)
    }

    @Test
    fun `regime shift affinity applies only across the democracy line`() {
        val a = Government.AFFINITY_MONTHLY
        val d = Government.DEMOCRACY
        assertEquals(0.0, d.regimeShiftAffinity(d, d))
        assertEquals(-a, Government.ONE_PARTY.regimeShiftAffinity(d, d), "a former democracy loses the baked-in affinity")
        assertEquals(0.0, Government.ONE_PARTY.regimeShiftAffinity(d, Government.ONE_PARTY), "only democratic majors")
        assertEquals(a, d.regimeShiftAffinity(Government.ONE_PARTY, d), "a new democracy gains it")
        assertEquals(0.0, Government.MILITARY.regimeShiftAffinity(Government.AUTHORITARIAN, d), "non-democracy to non-democracy")
    }

    @Test
    fun `a former democracy drifts away from democratic majors every month`() {
        // Built with the government (no one-time hit), so only the monthly terms separate the runs.
        fun afterStep(iso: String, government: Government): TurnEngine = TurnEngine(
            IronMillenniumEngine(NationStateFactory.createSimulationState(iso).apply { this.government = government }),
            gameSeed = 42L,
            playerNation = NationId.fromString(iso)!!
        ).also { it.step(policy) }
        val a = Government.AFFINITY_MONTHLY
        // FRA is neither KOR's/CHN's main ally nor rival; AUTHORITARIAN has no own affinity toward a democracy.
        val stayed = afterStep("KOR", Government.DEMOCRACY).worldState
        val authoritarian = afterStep("KOR", Government.AUTHORITARIAN).worldState
        assertEquals(-a, authoritarian.getRelation(NationId.KOR, NationId.FRA) - stayed.getRelation(NationId.KOR, NationId.FRA), 1e-9)
        // A one-party start that became a democracy gains the affinity instead (ONE_PARTY's own term toward FRA is 0 too).
        val oneParty = afterStep("CHN", Government.ONE_PARTY).worldState
        val democratized = afterStep("CHN", Government.DEMOCRACY).worldState
        assertEquals(a, democratized.getRelation(NationId.CHN, NationId.FRA) - oneParty.getRelation(NationId.CHN, NationId.FRA), 1e-9)
    }

    @Test
    fun `revolution growth drag lowers growth for its months and then expires`() {
        fun engine(drag: Int) = IronMillenniumEngine(SimulationState(turn = 15, regimeGrowthDragTurns = drag))
        val plain = engine(0).also { it.step(policy) }
        val dragged = engine(SimulationConstants.REGIME_GROWTH_DRAG_TURNS).also { it.step(policy) }
        val gap = plain.history.last().gdpGrowthMonthly - dragged.history.last().gdpGrowthMonthly
        assertEquals(SimulationConstants.REGIME_GROWTH_DRAG_ANNUAL / 12.0, gap, 1e-4)
        assertEquals(SimulationConstants.REGIME_GROWTH_DRAG_TURNS - 1, dragged.state.regimeGrowthDragTurns)
        repeat(SimulationConstants.REGIME_GROWTH_DRAG_TURNS) { dragged.step(policy) }
        assertEquals(0, dragged.state.regimeGrowthDragTurns)
    }

    @Test
    fun `a seized leader takes the next fictional pool name with a fresh term`() {
        val rule = requireNotNull(LeaderSuccession.RULES[NationId.KOR])
        val incumbent = LeaderSuccession.seize(NationId.KOR, null, 0.4, 121, 9L)!!
        assertEquals(0, incumbent.generation)
        val seized = requireNotNull(LeaderSuccession.seize(NationId.KOR, incumbent, 2.0, 150, 9L))
        assertEquals(1, seized.generation)
        assertEquals(LeaderSuccession.nameAt(rule, 9L, 1), seized.name)
        assertNotEquals(incumbent.name, seized.name)
        assertEquals(rule.ideologyMax, seized.ideology, "ideology is clamped to the nation's range")
        assertEquals(150 + rule.termMonths, seized.nextElectionTurn)
        assertNull(LeaderSuccession.seize(NationId.KOR, incumbent, 0.5, 150, 9L, rules = emptyMap()))
    }
}
