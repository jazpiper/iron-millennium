package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.command.DirectiveUse
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import org.json.JSONObject
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Free-text directive limits (AI_PROMPT_ENGINEERING §9.5) through the session: caps, budget, PP cost, window persistence. */
class DirectiveLimitSessionTest {

    private val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
    private val opened = mutableListOf<AutoCloseable>(repo)

    private val mock = MockLlmEngine().apply { setResponseForPrompt("[CMD]", MAX_EFFECT) }

    private fun controller(ai: AiGameMaster = AiGameMaster(mock)): GameSessionController =
        GameSessionController(eventRepository = EventRepository(), gameStateRepository = repo, aiGameMaster = ai)
            .also { opened.add(0, it) }

    @AfterEach
    fun tearDown() = opened.forEach { runCatching { it.close() } }

    @Test
    fun `a max-effect model answer is capped and costs PP`() {
        val c = controller().apply { startSession("KOR") }
        val s = c.engine.state
        val (stability, money, offset) = Triple(s.stability, s.money, s.politicalPowerOffset)

        val fb = c.submitPlayerCommand(DIRECTIVE)

        assertTrue(fb.isSuccess)
        assertEquals(stability + 1, s.stability, 1e-9)
        assertEquals(money + 0.002 * s.gdp, s.money, 1.0)
        assertEquals(offset + 10 - 5, s.politicalPowerOffset, 1e-9)
        assertEquals(listOf("+1", "+5"), fb.appliedModifiers.filter { it.label != "국고" }.map { it.deltaFormatted }, "chips show what was applied")
    }

    @Test
    fun `a second model directive in the same turn is refused without calling the model`() {
        val ai = AiGameMaster(mock)
        val c = controller(ai).apply { startSession("KOR") }
        c.submitPlayerCommand(DIRECTIVE)
        // Speculative narration (briefing, advisors) runs in the background and would bump the count.
        assertTrue(ai.awaitIdle(5_000))
        val calls = mock.callCount.get()
        val stability = c.engine.state.stability

        val refused = c.submitPlayerCommand(DIRECTIVE)

        assertFalse(refused.isSuccess)
        assertEquals("[이번 달 지시 한도 소진]", refused.dispositionBadge)
        assertTrue(refused.officialReport.contains("다음 달"))
        assertEquals(calls, mock.callCount.get())
        assertEquals(stability, c.engine.state.stability, 1e-9)
        assertEquals("ADAPTED_PROJECT", c.submitPlayerCommand("차세대 스텔스 전투기 개발 사업 착수").disposition, "filter-decided orders are not budgeted")

        c.advanceTurn()
        assertTrue(c.submitPlayerCommand(DIRECTIVE).isSuccess, "the budget refills next turn")
    }

    @Test
    fun `deferred directives do not use the budget`() {
        val c = controller(AiGameMaster(UnavailableLlmEngine())).apply { startSession("KOR") }
        repeat(2) { assertEquals("DEFERRED", c.submitPlayerCommand(DIRECTIVE).disposition) }
    }

    @Test
    fun `with an unmapped minister title the selected tab is the category`() {
        val c = controller().apply { startSession("KOR") }
        fun stabilityGain(ministry: String): Double {
            c.selectMinistry(ministry)
            val before = c.engine.state.stability
            c.submitPlayerCommand(DIRECTIVE)
            return c.engine.state.stability - before
        }
        // Stability cap 1: 1 → 1 (0.5 rounded) → 0.
        assertEquals(1.0, stabilityGain("FINANCE"), 1e-9)
        c.advanceTurn()
        assertEquals(1.0, stabilityGain("FINANCE"), 1e-9)
        c.advanceTurn()
        assertEquals(0.0, stabilityGain("FINANCE"), 1e-9)
        c.advanceTurn()
        assertEquals(1.0, stabilityGain("DEFENSE"), 1e-9)
    }

    @Test
    fun `the interpreted ministry, not the tab, decides the halving`() {
        // A fresh mock: prompt keys are matched in hash order, so they must not overlap with "[CMD]".
        val byMinistry = MockLlmEngine().apply {
            setResponseForPrompt("재정", MAX_EFFECT.replace("국무조정실장", "재정경제부 장관"))
            setResponseForPrompt("국방", MAX_EFFECT.replace("국무조정실장", "국방부 장관"))
        }
        val c = controller(AiGameMaster(byMinistry)).apply { startSession("KOR") }
        fun stabilityGain(tab: String, text: String): Double {
            c.selectMinistry(tab)
            val before = c.engine.state.stability
            c.submitPlayerCommand(text)
            return c.engine.state.stability - before
        }
        assertEquals(1.0, stabilityGain("FINANCE", "재정 건전화 대책을 즉시 시행하라"), 1e-9)
        c.advanceTurn()
        assertEquals(1.0, stabilityGain("DEFENSE", "재정 건전화 대책을 다시 시행하라"), 1e-9)
        c.advanceTurn()
        assertEquals(0.0, stabilityGain("SCIENCE_TECH", "재정 건전화 대책을 또 시행하라"), 1e-9, "switching tabs does not reset the halving")
        c.advanceTurn()
        assertEquals(1.0, stabilityGain("FINANCE", "국방 태세 점검을 지시하라"), 1e-9, "a different interpreted ministry starts fresh")
    }

    @Test
    fun `minister titles map to the five ministries, unknown titles fall back`() {
        assertEquals("FINANCE", CommandDirector.ministryOf("재정경제부 장관"))
        assertEquals("SCIENCE_TECH", CommandDirector.ministryOf("정보통신부 장관"))
        assertEquals("INTEL", CommandDirector.ministryOf("국가정보원장"))
        assertEquals("FOREIGN", CommandDirector.ministryOf("외교통상부 장관"))
        assertEquals("DEFENSE", CommandDirector.ministryOf("국방부 장관"))
        assertEquals(null, CommandDirector.ministryOf("국무조정실장"))
        assertEquals(null, CommandDirector.ministryOf(""))
    }

    @Test
    fun `the usage window survives save and load, legacy extras decode empty`() {
        val c = controller().apply { startSession("KOR") }
        c.selectMinistry("INTEL")
        c.submitPlayerCommand(DIRECTIVE)
        assertTrue(c.saveSession(2, "limits"))
        val json = requireNotNull(repo.loadSaveGame(2)).saveGame.sessionExtrasJson
        assertEquals(listOf(DirectiveUse(1, "INTEL")), SaveSlotService.decodeExtras(json)?.directiveUses)
        val legacy = JSONObject(json).apply { remove("directiveUses") }.toString()
        assertEquals(emptyList<DirectiveUse>(), SaveSlotService.decodeExtras(legacy)?.directiveUses)

        val reloaded = controller().apply { assertTrue(loadSession(2)) }
        assertEquals("[이번 달 지시 한도 소진]", reloaded.submitPlayerCommand(DIRECTIVE).dispositionBadge, "reloading does not refill the turn")
    }

    private companion object {
        const val DIRECTIVE = "민생 안정과 국민 통합을 위한 대국민 담화 및 긴급 지원 대책을 즉시 시행하라"
        const val MAX_EFFECT =
            """{"disposition":"APPROVED_DIRECT","minister_title":"국무조정실장","official_report":"각하, 민생 대책을 즉시 시행했습니다.","project_conversion":null,"immediate_modifiers":{"stability_delta":30,"money_delta":15000000000,"political_power_delta":80}}"""
    }
}
