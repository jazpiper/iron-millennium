package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.TurnEngine
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** POLITICS_PLAN.md P1: government multipliers on the B1 terms, starting data, affinity and the power-struggle flag. */
class GovernmentEffectsTest {

    private val calmPolicy = PolicyControls(
        defenseShare = 0.25,
        infraShare = 0.25,
        rdShare = 0.10,
        socialShare = SimulationConstants.DEFAULT_SOCIAL_SHARE,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 5_000.0,
        steelImportTarget = 5_000.0
    )

    // Turn 15 carries no scripted shock, so opinion rests at neutral and only the pull and opposition terms move stability.
    private fun calmEngine(government: Government) = IronMillenniumEngine(
        SimulationState(
            turn = 15, publicOpinion = SimulationConstants.OPINION_NEUTRAL, stability = 50.0, inflation = 0.025,
            opposition = 20.0, government = government
        )
    )

    @Test
    fun `each government scales the opinion pull and the opposition decay`() {
        for (government in Government.entries) {
            val engine = calmEngine(government)
            engine.step(calmPolicy)
            val opposition = 20.0 * (1.0 - government.oppositionDecay)
            assertEquals(opposition, engine.state.opposition, 1e-12, "$government opposition")
            val expected = 50.0 + 0.25 * government.opinionPull * (engine.state.publicOpinion - 50.0) -
                SimulationConstants.OPPOSITION_STABILITY_COEF * opposition
            assertEquals(expected, engine.state.stability, 1e-9, "$government stability")
        }
        assertEquals(listOf(1.0, 0.6, 0.5, 0.4), Government.entries.map { it.opinionPull })
        assertEquals(listOf(0.05, 0.08, 0.10, 0.12), Government.entries.map { it.oppositionDecay })
    }

    @Test
    fun `democracy keeps the B1 step bit for bit`() {
        val engine = calmEngine(Government.DEMOCRACY)
        engine.step(calmPolicy)
        val opposition = 20.0 * (1.0 - SimulationConstants.OPPOSITION_DECAY_MONTHLY)
        assertEquals(opposition, engine.state.opposition, 0.0)
        val drag = SimulationConstants.OPPOSITION_STABILITY_COEF * opposition
        assertEquals(50.0 + (0.25 * (engine.state.publicOpinion - 50.0) - drag + 0.0), engine.state.stability, 0.0)
    }

    @Test
    fun `nation data sets the 2000 governments`() {
        val expected = mapOf("CHN" to Government.ONE_PARTY, "RUS" to Government.AUTHORITARIAN)
        for (iso in listOf("KOR", "USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA")) {
            val government = expected[iso] ?: Government.DEMOCRACY
            assertEquals(government, NationStateFactory.createSimulationState(iso).government, iso)
            assertEquals(government, NationStateFactory.startingGovernment(iso), iso)
        }
        assertEquals(listOf("민주주의", "권위주의", "일당제", "군정"), Government.entries.map { it.labelKo })
        assertNull(Government.parse("공산주의"))
        assertEquals(Government.ONE_PARTY, Government.parse("one_party"))
    }

    @Test
    fun `power struggle flag rises only under a non-democracy threshold`() {
        fun risk(government: Government, stability: Double) =
            SimulationState(stability = stability, government = government).powerStruggleRisk
        assertFalse(risk(Government.DEMOCRACY, 1.0))
        assertTrue(risk(Government.AUTHORITARIAN, 29.9))
        assertFalse(risk(Government.AUTHORITARIAN, 30.0))
        assertTrue(risk(Government.ONE_PARTY, 29.9))
        assertFalse(risk(Government.ONE_PARTY, 30.0))
        assertTrue(risk(Government.MILITARY, 34.9))
        assertFalse(risk(Government.MILITARY, 35.0))
    }

    @Test
    fun `affinity follows the government table`() {
        val a = Government.AFFINITY_MONTHLY
        for (other in Government.entries) assertEquals(0.0, Government.DEMOCRACY.affinityWith(other), "democracy vs $other")
        assertEquals(listOf(0.0, a, a, 0.0), Government.entries.map { Government.AUTHORITARIAN.affinityWith(it) })
        assertEquals(listOf(0.0, 0.0, a, 0.0), Government.entries.map { Government.ONE_PARTY.affinityWith(it) })
        assertEquals(List(4) { -a }, Government.entries.map { Government.MILITARY.affinityWith(it) })
    }

    @Test
    fun `affinity moves the player's relations in both directions`() {
        fun relationsAfterStep(government: Government): TurnEngine =
            TurnEngine(IronMillenniumEngine(SimulationState(government = government)), gameSeed = 42L).also { it.step(calmPolicy) }
        val democracy = relationsAfterStep(Government.DEMOCRACY).worldState
        val military = relationsAfterStep(Government.MILITARY).worldState
        // FRA is neither KOR's main ally nor its rival, so only the affinity terms separate the two runs; a military KOR also
        // left its starting democracy (P4 regime-shift term, democratic FRA only).
        val a = Government.AFFINITY_MONTHLY
        assertEquals(-2 * a, military.getRelation(NationId.KOR, NationId.FRA) - democracy.getRelation(NationId.KOR, NationId.FRA), 1e-9)
        assertEquals(-2 * a, military.getRelation(NationId.FRA, NationId.KOR) - democracy.getRelation(NationId.FRA, NationId.KOR), 1e-9)
        assertEquals(-a, military.getRelation(NationId.KOR, NationId.RUS) - democracy.getRelation(NationId.KOR, NationId.RUS), 1e-9)
    }
}
