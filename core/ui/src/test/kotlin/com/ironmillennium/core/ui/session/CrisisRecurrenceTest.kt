package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventRecurrence
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.SimulationState
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/** Extended-reign recurrence and procedural crisis templates (EXTENDED_RULE_PLAN §3.2, A4). */
class CrisisRecurrenceTest {

    private fun event(id: String, flags: List<String>, recurrence: EventRecurrence? = null, year: Int? = null, month: Int? = null) =
        HistoricalEvent(
            id = id, title = id, description = id, category = "경제",
            trigger = EventTrigger(year = year, month = month, requiredFlags = flags),
            choices = listOf(EventChoice("a", "a", "a", mapOf("stability_delta" to -1, "money_gdp_share" to -0.002, "opinion_delta" to 1))),
            recurrence = recurrence
        )

    private val generic = event("generic", listOf("flag_x"))
    private val template = event("template", listOf(CrisisDirector.PHASE_EXTENDED_FLAG), EventRecurrence(cooldownTurns = 36, extendedOnly = true))

    private fun director(vararg events: HistoricalEvent, gdp: Double = 1e12, difficulty: Difficulty = Difficulty.NORMAL) =
        CrisisDirector(EventRepository().apply { loadEvents(events.toList()) }, { gdp }) { difficulty }

    /** First seed whose extended pacing roll lets a crisis through on [turn]. */
    private fun firingSeed(d: CrisisDirector, turn: Int, flags: Set<String> = setOf("flag_x")): Long =
        (1L..200L).first { seed -> d.selectEvent(turn, "KOR", flags, seed, extended = true) != null }

    @Test
    fun `the campaign never shows extended-only templates`() {
        val d = director(template)
        assertNull(d.selectEvent(5, "KOR", setOf(CrisisDirector.PHASE_EXTENDED_FLAG), 42L))
        val seed = firingSeed(d, 127)
        assertEquals("template", d.selectEvent(127, "KOR", emptySet(), seed, extended = true)?.id)
    }

    @Test
    fun `procedural templates wait out the T121-126 honeymoon while recurring generics may fire`() {
        val d = director(template, generic)
        val last = 120 + CrisisDirector.EXTENDED_GRACE_TURNS
        for (turn in 121..last) {
            assertTrue((1L..200L).none { d.selectEvent(turn, "KOR", setOf("flag_x"), it, extended = true)?.id == "template" }, "T$turn")
        }
        assertEquals("generic", d.selectEvent(last, "KOR", setOf("flag_x"), firingSeed(d, last), extended = true)?.id)
        assertTrue((1L..200L).any { d.selectEvent(last + 1, "KOR", setOf("flag_x"), it, extended = true)?.id == "template" })
    }

    @Test
    fun `a resolved generic event recurs in the extended reign only after its cooldown`() {
        val d = director(generic)
        val state = SimulationState(turn = 100)
        assertEquals("generic", d.selectEvent(100, "KOR", setOf("flag_x"), 1L)?.id)
        assertTrue(d.resolve("a", state) is CrisisResolution.Applied)
        assertEquals(mapOf("generic" to 100), d.lastResolvedTurns)

        assertNull(d.selectEvent(110, "KOR", setOf("flag_x"), 1L), "campaign: one-time")
        assertTrue((1L..200L).none { d.selectEvent(123, "KOR", setOf("flag_x"), it, extended = true) != null }, "within 24 turns")
        val seed = firingSeed(d, 124)
        assertEquals("generic", d.selectEvent(124, "KOR", setOf("flag_x"), seed, extended = true)?.id)
        state.turn = 124
        assertTrue(d.resolve("a", state) is CrisisResolution.Applied, "the re-armed event resolves again")
        assertEquals(124, d.lastResolvedTurns["generic"])
    }

    @Test
    fun `scheduled events never recur and old saves without records treat resolved generics as due`() {
        val scheduled = event("scheduled", emptyList(), year = 2000, month = 1)
        val d = director(scheduled, generic)
        d.restore(emptySet(), setOf("scheduled", "generic"))
        val picks = (1L..50L).mapNotNull { d.selectEvent(121, "KOR", setOf("flag_x"), it, extended = true)?.id }.toSet()
        assertEquals(setOf("generic"), picks)
    }

    @Test
    fun `GDP share becomes a rounded money delta before difficulty scaling`() {
        val normal = director(template, gdp = 912_345_678_901.0)
        val seed = firingSeed(normal, 130)
        val mods = requireNotNull(normal.selectEvent(130, "KOR", emptySet(), seed, extended = true)).choices.single().stateModifiers
        assertEquals(-1_825_000_000.0, (mods["money_delta"] as Number).toDouble(), 1e-6)
        assertTrue("money_gdp_share" !in mods)
        assertEquals(listOf("stability_delta", "money_delta", "opinion_delta"), mods.keys.toList())

        val hard = director(template, gdp = 912_345_678_901.0, difficulty = Difficulty.HARD)
        val hardMoney = (hard.selectEvent(130, "KOR", emptySet(), seed, extended = true)!!.choices.single().stateModifiers["money_delta"] as Number).toDouble()
        assertEquals(-1_825_000_000.0 * Difficulty.HARD.eventSeverityMul, hardMoney, 1e-3)
    }

    @Test
    fun `extended draws are seeded and weighted toward situational events`() {
        val d = director(generic, template)
        val picks = (1L..400L).mapNotNull { d.selectEvent(150, "KOR", setOf("flag_x"), it, extended = true)?.id }
        assertEquals(picks, (1L..400L).mapNotNull { d.selectEvent(150, "KOR", setOf("flag_x"), it, extended = true)?.id })
        val share = picks.count { it == "generic" }.toDouble() / picks.size
        assertTrue(share in 0.65..0.85, "situational weight 3 vs baseline 1 → ~0.75, got $share")
        val quiet = 1.0 - picks.size / 400.0
        assertTrue(quiet in 0.25..0.45, "quiet-month share $quiet")
    }

    @Test
    fun `every procedural template trigger can be raised by the director`() {
        val repo = EventRepository().apply { loadFromDirectory(File("../../data/events")) }
        // A one-party state under its threshold also raises state_power_struggle.
        val stressed = SimulationState(
            stability = 25.0, publicOpinion = 30.0, inflation = 0.08, debt = 1e12, gdp = 1e12, money = 1e9,
            unemployment = 9.0, naturalUnemployment = 4.0, techTier = 2, bilateralRelations = 20.0,
            borderProvocations = 1, coercionEvents = 1, opposition = 20.0, government = Government.ONE_PARTY
        )
        val raisable = CrisisDirector(repo).deriveDynamicStateFlags(stressed, defcon = 3) + CrisisDirector.PHASE_EXTENDED_FLAG
        val procedural = repo.getAllEvents().filter { it.recurrence?.extendedOnly == true }
        assertEquals(33, procedural.size)
        for (ev in procedural) assertTrue(raisable.containsAll(ev.trigger.requiredFlags), "${ev.id} needs ${ev.trigger.requiredFlags}")
        assertTrue(procedural.count { it.trigger.requiredFlags == listOf(CrisisDirector.PHASE_EXTENDED_FLAG) } >= 10)
    }

    @Test
    fun `last-resolved turns survive a save and legacy extras decode empty`() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val scheduled = event("probe", emptyList(), year = 2000, month = 1)
        GameSessionController(eventRepository = EventRepository().apply { loadEvents(listOf(scheduled)) }, gameStateRepository = repo).use { c ->
            c.startSession("KOR")
            assertTrue(c.selectCrisisChoice("a"))
            assertTrue(c.saveSession(3, "recurrence"))
            val json = requireNotNull(repo.loadSaveGame(3)).saveGame.sessionExtrasJson
            assertEquals(mapOf("probe" to 1), SaveSlotService.decodeExtras(json)?.eventLastResolved)
            val legacy = JSONObject(json).apply { remove("eventLastResolved") }.toString()
            assertEquals(emptyMap<String, Int>(), SaveSlotService.decodeExtras(legacy)?.eventLastResolved)

            assertTrue(c.loadSession(3))
            assertEquals(mapOf("probe" to 1), c.crisis.lastResolvedTurns)
        }
        repo.close()
    }
}
