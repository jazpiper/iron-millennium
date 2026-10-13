package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.prompt.PromptEra
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.SessionPhase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** EXTENDED_RULE_PLAN §3.5 (A7): the session switches the AI to the extended prefix and leader deny-list at T121. */
class ExtendedEraBriefingTest {

    private val opened = mutableListOf<AutoCloseable>()

    @AfterEach
    fun tearDown() {
        opened.reversed().forEach { runCatching { it.close() } }
    }

    private fun report(worldNews: String) =
        """{"world_news":"$worldNews","previous_turn_evaluation":"평가","active_crises":[],"suggested_actions":[]}"""

    /** One 2010-01 crisis, so the only speculation of the run is the T121 → T122 briefing. */
    private fun extendedCrisisRepo() = EventRepository().apply {
        loadEvents(
            listOf(
                HistoricalEvent(
                    id = "event_extended_t121",
                    title = "연장 구간 위기",
                    description = "T121 선행 생성 검증용 위기.",
                    category = "사회",
                    trigger = EventTrigger(year = 2010, month = 1),
                    choices = listOf(
                        EventChoice("choice_cheap", "저비용 대응", "안정도 +1", mapOf("stability_delta" to 1, "money_delta" to -1_000_000.0)),
                        EventChoice("choice_costly", "고비용 대응", "안정도 +2", mapOf("stability_delta" to 2, "money_delta" to -50_000_000_000.0))
                    )
                )
            )
        )
    }

    /** Plays the campaign, continues into T121 and resolves its crisis; returns the T122 briefing's world news and AI flag. */
    private fun playIntoTurn122(engine: MockLlmEngine): Pair<String, Boolean> {
        val ai = AiGameMaster(engine)
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = GameSessionController(eventRepository = extendedCrisisRepo(), gameStateRepository = repo, aiGameMaster = ai)
        opened += controller
        opened += repo
        // Seed 1: CrisisDirector's T121 extended-crisis roll fires (seed 7 rolls a quiet month, A4).
        controller.startSession("KOR", gameSeed = 1L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        assertEquals(PromptEra.CAMPAIGN, ai.promptEra)
        assertEquals(0, engine.callCount.get(), "no crisis before 2010, so nothing was speculated")
        assertTrue(ai.deniedNames.isEmpty(), "the campaign has no deny-list")

        assertTrue(controller.continueCampaign())
        assertEquals(SessionPhase.EXTENDED, controller.sessionState.value.phase)
        assertEquals(PromptEra.EXTENDED, ai.promptEra)
        assertTrue(ai.deniedNames.isNotEmpty())

        val deadline = System.currentTimeMillis() + 5_000
        while (engine.callCount.get() < 1 && System.currentTimeMillis() < deadline) Thread.sleep(10)
        Thread.sleep(300) // let the mock finish and the queue cache the result
        assertEquals(1, engine.callCount.get(), "T121 speculates the T122 briefing")

        controller.signBriefing()
        assertTrue(controller.selectCrisisChoice("choice_cheap"))
        controller.advanceTurn()
        assertEquals(122, controller.engine.state.turn)
        val briefing = controller.briefingState.value
        return briefing.worldNews to briefing.isAiGenerated
    }

    @Test
    fun preGenerationRunsAtTurn121OnTheExtendedPrefix() {
        val engine = MockLlmEngine()
        engine.setResponseForPrompt("(2000-2010)", report("캠페인 프리픽스"))
        engine.setResponseForPrompt("(2010+, alternate history)", report("연장 구간 브리핑"))

        val (news, aiGenerated) = playIntoTurn122(engine)
        assertTrue(aiGenerated, "the pre-generated T122 briefing must be served")
        assertTrue(news.contains("연장 구간 브리핑"), news)
    }

    @Test
    fun extendedBriefingNamingAFormerRealLeaderFallsBackToTheTemplate() {
        val engine = MockLlmEngine()
        engine.setResponseForPrompt("(2010+, alternate history)", report("조지 W. 부시 전 대통령이 방한했습니다"))

        val (news, aiGenerated) = playIntoTurn122(engine)
        assertFalse(aiGenerated, "a denied name must never reach the screen")
        assertFalse(news.contains("부시"), news)
    }

    @Test
    fun deniedLeaderNamesSkipLeadersInOfficeAndThePlayer() {
        val inOffice = setOf("버락 오바마 (Barack Obama)", "후진타오 (Hu Jintao)")
        val denied = AiBriefingCoordinator.deniedLeaderNames(inOffice, playerLeaderName = "김대중")

        assertTrue("조지 W. 부시" in denied && "George W. Bush" in denied, "both halves of a former leader")
        assertFalse("버락 오바마" in denied || "Barack Obama" in denied, "still in office")
        assertFalse("후진타오" in denied)
        assertFalse("김대중" in denied || "Kim Dae-jung" in denied, "the player's own leader")
        assertTrue("노무현" in denied)

        // A fictional successor (A3) leaves the office holder's real name off the allow-list.
        val afterSuccession = AiBriefingCoordinator.deniedLeaderNames(setOf("가상 후임자"), playerLeaderName = "김대중")
        assertTrue("버락 오바마" in afterSuccession && "Barack Obama" in afterSuccession)
    }

    @Test
    fun turn121BriefingAlreadyHasFictionalSuccessorsAndDeniesEvery2009NpcLeader() {
        val ai = AiGameMaster(MockLlmEngine())
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = GameSessionController(eventRepository = EventRepository(), gameStateRepository = repo, aiGameMaster = ai)
        opened += controller
        opened += repo
        controller.startSession("KOR", gameSeed = 7L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        val npcAt120 = controller.worldState.leaders.filterKeys { it != NationId.KOR }
        assertTrue(controller.continueCampaign())
        assertEquals(121, controller.engine.state.turn)

        val terms = controller.worldState.leaderTerms
        assertEquals(npcAt120.keys, terms.keys, "every NPC major is handed over before the T121 briefing")
        val briefing = controller.briefingState.value.toString()
        for ((nation, historical) in npcAt120) {
            assertNotEquals(historical, controller.worldState.leaders.getValue(nation), "$nation")
            val forms = listOf(historical.substringBefore('(').trim(), historical.substringAfter('(').substringBefore(')').trim())
            assertTrue(forms.all { it in ai.deniedNames }, "both forms of $historical denied at T121: ${ai.deniedNames}")
            assertFalse(forms.any { briefing.contains(it) }, "$historical appears in the T121 briefing")
        }
    }

    @Test
    fun historicalLeaderReplacedByA3SuccessionIsDeniedAtTurn130() {
        val ai = AiGameMaster(MockLlmEngine())
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val controller = GameSessionController(eventRepository = EventRepository(), gameStateRepository = repo, aiGameMaster = ai)
        opened += controller
        opened += repo
        controller.startSession("KOR", gameSeed = 7L)
        repeat(GameSessionController.CAMPAIGN_TURNS) { controller.advanceTurn() }
        val usaAt120 = controller.worldState.leaders.getValue(NationId.USA)
        assertTrue(controller.continueCampaign())
        while (controller.engine.state.turn < 130) controller.advanceTurn()

        val usaAt130 = controller.worldState.leaders.getValue(NationId.USA)
        assertNotEquals(usaAt120, usaAt130, "A3 hands every NPC major to a fictional successor at T121")
        val korean = usaAt120.substringBefore('(').trim()
        val latin = usaAt120.substringAfter('(').substringBefore(')').trim()
        assertTrue(korean in ai.deniedNames && latin in ai.deniedNames, "both forms of $usaAt120 must be denied: ${ai.deniedNames}")
        assertFalse(ai.deniedNames.any { usaAt130.contains(it) }, "the fictional successor $usaAt130 stays allowed")
    }
}
