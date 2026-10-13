package com.ironmillennium.core.ui

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.session.CrisisDirector
import com.ironmillennium.core.ui.session.CrisisResolution
import com.ironmillennium.core.ui.wireframe.CrisisModalPresenter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CrisisDirectorModifiersTest {

    private val hardChoice = EventChoice(
        choiceId = "hard",
        label = "강경 진압",
        expectedImpact = "반발",
        stateModifiers = mapOf("stability_delta" to -2, "opinion_delta" to -3, "opposition_delta" to 9)
    )
    private val event = HistoricalEvent(
        id = "test_opposition",
        title = "시위 확산",
        description = "도심 시위",
        category = "정치",
        trigger = EventTrigger(year = 2000, month = 1),
        choices = listOf(
            hardChoice,
            EventChoice("soft", "대화", "타협", mapOf("stability_delta" to -1, "opinion_delta" to 2, "opposition_delta" to 0))
        )
    )

    @Test
    fun `crisis resolution applies opinion and opposition deltas`() {
        val repo = EventRepository().apply { loadEvents(listOf(event)) }
        val director = CrisisDirector(repo)
        val state = SimulationState(stability = 60.0, publicOpinion = 50.0, opposition = 4.0)
        director.selectEvent(turn = 1, nationId = "KOR", triggerFlags = emptySet(), gameSeed = 42L)

        val result = director.resolve("hard", state)

        assertTrue(result is CrisisResolution.Applied)
        assertEquals(58.0, state.stability, 1e-9)
        assertEquals(47.0, state.publicOpinion, 1e-9)
        assertEquals(13.0, state.opposition, 1e-9)
    }

    @Test
    fun `opposition stock never goes below zero and opinion stays clamped`() {
        val director = CrisisDirector(EventRepository())
        val state = SimulationState(publicOpinion = 98.0, opposition = 3.0)

        director.applyStateModifiers(mapOf("opinion_delta" to 5, "opposition_delta" to -10), state)

        assertEquals(100.0, state.publicOpinion, 1e-9)
        assertEquals(0.0, state.opposition, 1e-9)
    }

    @Test
    fun `crisis modal shows opposition pressure as a cost chip`() {
        val modal = CrisisModalPresenter.present(event, SimulationState())
        val chips = modal.choices.first { it.choiceId == "hard" }.diffChips

        val opposition = chips.first { it.label == "야당 압력" }
        assertEquals("+9", opposition.deltaFormatted)
        assertFalse(opposition.isPositive)
        assertEquals("-3", chips.first { it.label == "지지율" }.deltaFormatted)
        assertTrue(modal.choices.first { it.choiceId == "soft" }.diffChips.none { it.label == "야당 압력" })
    }

    @Test
    fun `difficulty scales only the harmful side of each delta`() {
        val mods = mapOf<String, Any>(
            "stability_delta" to -2, "opinion_delta" to 4, "money_delta" to -1_000_000_000.0,
            "opposition_delta" to 10, "political_power_delta" to -20, "add_flag" to "flag_x"
        )

        val hard = CrisisDirector.scaleHarmful(mods, 1.5)
        assertEquals(-3.0, hard["stability_delta"])
        assertEquals(4, hard["opinion_delta"])
        assertEquals(-1_500_000_000.0, hard["money_delta"])
        assertEquals(15.0, hard["opposition_delta"])
        assertEquals(-20, hard["political_power_delta"])
        assertEquals("flag_x", hard["add_flag"])

        val easy = CrisisDirector.scaleHarmful(mapOf("opinion_delta" to -5, "opposition_delta" to -4, "stability_delta" to 3), 0.6)
        assertEquals(-3.0, easy["opinion_delta"])
        assertEquals(-4, easy["opposition_delta"])
        assertEquals(3, easy["stability_delta"])
    }

    @Test
    fun `normal difficulty leaves the event untouched`() {
        val repo = EventRepository().apply { loadEvents(listOf(event)) }
        val selected = CrisisDirector(repo) { Difficulty.NORMAL }.selectEvent(turn = 1, nationId = "KOR", triggerFlags = emptySet(), gameSeed = 42L)
        assertEquals(event, selected)
    }

    @Test
    fun `hard difficulty applies and displays the scaled deltas`() {
        val repo = EventRepository().apply { loadEvents(listOf(event)) }
        val director = CrisisDirector(repo) { Difficulty.HARD }
        val state = SimulationState(stability = 60.0, publicOpinion = 50.0, opposition = 4.0)
        val selected = requireNotNull(director.selectEvent(turn = 1, nationId = "KOR", triggerFlags = emptySet(), gameSeed = 42L))
        val mul = Difficulty.HARD.eventSeverityMul

        val chips = CrisisModalPresenter.present(selected, state).choices.first { it.choiceId == "hard" }.diffChips
        assertEquals("${Math.round(-3 * mul)}", chips.first { it.label == "지지율" }.deltaFormatted)
        assertEquals(selected, director.eventById(event.id))

        assertTrue(director.resolve("hard", state) is CrisisResolution.Applied)
        assertEquals(60.0 - 2 * mul, state.stability, 1e-9)
        assertEquals(50.0 - 3 * mul, state.publicOpinion, 1e-9)
        assertEquals(4.0 + 9 * mul, state.opposition, 1e-9)
    }

    @Test
    fun `affordability uses the scaled treasury cost`() {
        val costly = event.copy(
            id = "test_cost",
            choices = listOf(EventChoice("pay", "지출", "비용", mapOf("money_delta" to -100.0)), EventChoice("skip", "보류", "없음", emptyMap()))
        )
        val repo = EventRepository().apply { loadEvents(listOf(costly)) }
        val state = SimulationState(money = 120.0)

        val hard = CrisisDirector(repo) { Difficulty.HARD }
        hard.selectEvent(turn = 1, nationId = "KOR", triggerFlags = emptySet(), gameSeed = 42L)
        assertEquals(CrisisResolution.Unaffordable, hard.resolve("pay", state))

        val easy = CrisisDirector(repo) { Difficulty.EASY }
        easy.selectEvent(turn = 1, nationId = "KOR", triggerFlags = emptySet(), gameSeed = 42L)
        assertTrue(easy.resolve("pay", state) is CrisisResolution.Applied)
        assertEquals(120.0 - 100.0 * Difficulty.EASY.eventSeverityMul, state.money, 1e-9)
    }
}
