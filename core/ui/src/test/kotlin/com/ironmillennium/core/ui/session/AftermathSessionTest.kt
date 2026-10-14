package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AftermathCondition
import com.ironmillennium.core.database.model.AftermathConditionType
import com.ironmillennium.core.database.model.AftermathRule
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.ChronicleType
import com.ironmillennium.core.ui.model.SessionPhase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** NARRATIVE_PLAN N3 in the session: scheduling, due-turn rolls, crisis priority, narration and persistence of aftermath. */
class AftermathSessionTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    private fun controller(events: EventRepository = EventRepository(), repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL)) =
        sessions.controller(events = events, repo = repo, ai = AiGameMaster(UnavailableLlmEngine()))

    private val neutral = mapOf("stability_delta" to 0, "opinion_delta" to 0, "opposition_delta" to 0)

    private fun choice(id: String, vararg rules: AftermathRule) = EventChoice(id, "결정 $id", "영향 $id", neutral, aftermath = rules.toList())

    private fun rule(delay: Int = 3, probability: Double = 1.0, condition: AftermathCondition? = null, max: Int = delay, target: String = FOLLOWUP) =
        AftermathRule(target, delay, max, probability, condition)

    private fun followup(id: String) = HistoricalEvent(
        id = id, title = "후속 사태", description = "후속 사태가 벌어졌습니다.", category = "외교",
        trigger = EventTrigger(), choices = listOf(choice("x"), choice("y"), choice("z")), isFollowup = true
    )

    /** A source crisis at [year]-[month] (T1 by default) whose choices carry [choices]' rules, the follow-up and [extra] events. */
    private fun repo(vararg choices: EventChoice, year: Int = 2000, month: Int = 1, extra: List<HistoricalEvent> = emptyList()) = EventRepository().apply {
        val source = HistoricalEvent(
            id = SOURCE, title = "원래 위기", description = "원래 위기입니다.", category = "외교",
            trigger = EventTrigger(year = year, month = month), choices = choices.toList()
        )
        loadEvents(listOf(source, followup(FOLLOWUP), followup(FOLLOWUP_2)) + extra)
    }

    private fun dated(id: String, year: Int, month: Int) = HistoricalEvent(
        id = id, title = id, description = id, category = "경제", trigger = EventTrigger(year = year, month = month),
        choices = listOf(choice("p"), choice("q"), choice("r"))
    )

    /** The headless auto player's turn: sign, first affordable crisis choice, advance (continuing past T120). */
    private fun GameSessionController.autoTurn() {
        if (sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) check(continueCampaign())
        signBriefing()
        crisisState.value?.takeIf { !it.isResolved }?.let { modal ->
            val (affordable, rest) = modal.choices.partition { it.isAffordable }
            (affordable + rest).first { selectCrisisChoice(it.choiceId) }
        }
        advanceTurn()
    }

    private fun GameSessionController.advanceTo(turn: Int) {
        while (engine.state.turn < turn) advanceTurn()
    }

    private val GameSessionController.crisisId: String? get() = crisisState.value?.eventId

    @Test
    fun aChoiceFiresItsFollowUpAtTheDueTurnCitingTheDecision() {
        val c = controller(repo(choice("a", rule(delay = 3))))
        c.startSession("KOR", gameSeed = 11L)
        assertEquals(SOURCE, c.crisisId)
        assertTrue(c.selectCrisisChoice("a"))
        val scheduled = c.pendingAftermath.single()
        assertEquals(1 to 4, scheduled.decisionTurn to scheduled.dueTurn)

        c.advanceTo(3)
        assertNull(c.crisisId, "nothing before the due turn")
        c.advanceTurn()
        val modal = requireNotNull(c.crisisState.value)
        assertEquals(FOLLOWUP, modal.eventId)
        assertTrue(modal.description.startsWith("3개월 전 '원래 위기' 사안에서 내린 '결정 a' 결정의 여파입니다.\n"), modal.description)
        assertTrue(c.pendingAftermath.isEmpty())
        val record = c.chronicle.last { it.type == ChronicleType.AFTERMATH }
        assertEquals(4, record.turn)
        assertEquals("3개월 전 '결정 a' 결정의 후폭풍: 후속 사태", record.body)
        assertEquals("결정 a 후폭풍", record.memo)
        assertTrue(c.selectCrisisChoice("y"), "the follow-up resolves like any crisis")
    }

    @Test
    fun aFollowUpCrisisHoldsTheAdvisorDebate() {
        val c = controller(repo(choice("a", rule(delay = 3))))
        c.startSession("KOR", gameSeed = 11L)
        assertTrue(c.selectCrisisChoice("a"))
        c.advanceTo(4)
        assertEquals(FOLLOWUP, c.crisisId)
        assertTrue(c.advice.isNotEmpty(), "N4 advisors back the follow-up's choices")
        assertTrue(c.advice.all { it.choiceId in setOf("x", "y", "z") })
        c.signBriefing()
        assertEquals(c.advice.size, requireNotNull(c.crisisState.value).advisors.size)
        assertTrue(c.selectCrisisChoice(c.advice.first().choiceId))
        c.advanceTurn()
    }

    @Test
    fun probabilityZeroAndAFailingConditionNeverFireWhileProbabilityOneDoes() {
        fun firesAt4(rule: AftermathRule): Boolean {
            val c = controller(repo(choice("a", rule)))
            c.startSession("KOR", gameSeed = 3L)
            assertTrue(c.selectCrisisChoice("a"))
            c.advanceTo(4)
            assertTrue(c.pendingAftermath.isEmpty(), "rolled at the due turn either way")
            return c.crisisId == FOLLOWUP
        }
        assertTrue(firesAt4(rule(probability = 1.0)))
        assertTrue(!firesAt4(rule(probability = 0.0)))
        assertTrue(!firesAt4(rule(condition = AftermathCondition(AftermathConditionType.STABILITY_BELOW, 0.0))))
        assertTrue(firesAt4(rule(condition = AftermathCondition(AftermathConditionType.STABILITY_ABOVE, 0.0))))
        assertTrue(firesAt4(rule(condition = AftermathCondition(AftermathConditionType.NOT_AT_WAR))))
        assertTrue(!firesAt4(rule(condition = AftermathCondition(AftermathConditionType.RELATION_BELOW, 100.0, "KOR"))), "never the player's own nation")
    }

    @Test
    fun theSameGovernmentConditionFailsAfterTheHistoricalChangeOfGovernment() {
        // KOR's 2003 change of government seats a new leader at T38.
        val c = controller(repo(choice("a", rule(delay = 40, condition = AftermathCondition(AftermathConditionType.SAME_GOVERNMENT)))))
        c.startSession("KOR", gameSeed = 3L)
        assertTrue(c.selectCrisisChoice("a"))
        c.advanceTo(41)
        assertTrue(c.pendingAftermath.isEmpty())
        assertTrue(c.crisisId != FOLLOWUP)
    }

    @Test
    fun theT121HandoverKeepsASameGovernmentRecordEligible() {
        // Decided at T120 (2009-12), due at T129; continuing seats a fictional successor for the same government.
        val c = controller(repo(choice("a", rule(delay = 9, condition = AftermathCondition(AftermathConditionType.SAME_GOVERNMENT))), year = 2009, month = 12))
        c.startSession("KOR", gameSeed = 7L)
        c.advanceTo(120)
        assertTrue(c.selectCrisisChoice("a"))
        val decidedUnder = c.pendingAftermath.single().leader
        c.advanceTurn()
        assertTrue(c.continueCampaign())
        val successor = requireNotNull(c.worldState.leaders[NationId.KOR])
        assertTrue(successor != decidedUnder)
        assertEquals(successor, c.pendingAftermath.single().leader)
        c.advanceTo(129)
        assertEquals(FOLLOWUP, c.crisisId)
        assertTrue(requireNotNull(c.crisisState.value).description.startsWith("9개월 전 "))
    }

    @Test
    fun aDueFollowUpWaitsBehindADatedCampaignEvent() {
        val c = controller(repo(choice("a", rule(delay = 3)), extra = listOf(dated("dated", 2000, 4))))
        c.startSession("KOR", gameSeed = 5L)
        assertTrue(c.selectCrisisChoice("a"))
        c.advanceTo(4)
        assertEquals("dated", c.crisisId)
        assertTrue(c.pendingAftermath.single().ready, "rolled and queued")
        c.advanceTurn()
        assertEquals(FOLLOWUP, c.crisisId)
        assertTrue(requireNotNull(c.crisisState.value).description.startsWith("4개월 전 "))
    }

    @Test
    fun aDueFollowUpQueuesBehindTheRegimeCrisis() {
        // Decided at T120 (2009-12), due at T129, the turn an extended collapse raises the regime crisis.
        val c = controller(repo(choice("a", rule(delay = 9)), year = 2009, month = 12))
        c.startSession("KOR", gameSeed = 7L)
        c.advanceTo(120)
        assertEquals(SOURCE, c.crisisId)
        assertTrue(c.selectCrisisChoice("a"))
        c.advanceTurn()
        assertTrue(c.continueCampaign())
        c.advanceTo(128)
        c.engine.state.stability = 0.0
        c.advanceTurn()
        assertTrue(c.regimeCrisisPending)
        assertEquals(RegimeTransition.EVENT_ID, c.crisisId)
        assertTrue(c.pendingAftermath.single().ready)

        assertTrue(c.selectCrisisChoice(RegimeTransition.Choice.MARTIAL_LAW.id))
        c.advanceTurn()
        assertEquals(130, c.engine.state.turn)
        assertEquals(FOLLOWUP, c.crisisId)
        assertTrue(requireNotNull(c.crisisState.value).description.startsWith("10개월 전 "))
    }

    @Test
    fun aMidTurnSaveKeepsTheFollowUpItsLeadAndThePendingRecords() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val events = repo(choice("a", rule(delay = 2), rule(delay = 5, target = FOLLOWUP_2)))
        val c = controller(events, repo)
        c.startSession("KOR", gameSeed = 9L)
        assertTrue(c.selectCrisisChoice("a"))
        c.advanceTo(3)
        val modal = requireNotNull(c.crisisState.value)
        assertEquals(FOLLOWUP, modal.eventId)
        assertTrue(c.saveSession(1, "aftermath"))

        val loaded = controller(events, repo)
        assertTrue(loaded.loadSession(1))
        assertEquals(modal.description, requireNotNull(loaded.crisisState.value).description)
        assertEquals(c.pendingAftermath, loaded.pendingAftermath)
        assertEquals(c.chronicle, loaded.chronicle)
        assertTrue(loaded.selectCrisisChoice("x"))
        loaded.advanceTo(6)
        assertEquals(FOLLOWUP_2, loaded.crisisId)
        assertTrue(requireNotNull(loaded.crisisState.value).description.startsWith("5개월 전 "))
    }

    @Test
    fun aFollowUpResolvedWithinItsCooldownIsNotShownAgain() {
        val c = controller(repo(choice("a", rule(delay = 2), rule(delay = 4))))
        c.startSession("KOR", gameSeed = 8L)
        assertTrue(c.selectCrisisChoice("a"))
        c.advanceTo(3)
        assertEquals(FOLLOWUP, c.crisisId)
        assertTrue(c.selectCrisisChoice("x"))
        c.advanceTo(5)
        assertNull(c.crisisId)
        assertTrue(c.pendingAftermath.isEmpty(), "the second record is dropped")
    }

    @Test
    fun aFailedStepAfterTheChoiceKeepsOneScheduledRecord() {
        val c = controller(repo(choice("a", rule(delay = 3))))
        c.startSession("KOR", gameSeed = 4L)
        assertTrue(c.selectCrisisChoice("a"))
        val before = c.pendingAftermath
        var fail = true
        c.afterBillingHook = { if (fail) error("engine step failed") }
        assertThrows(IllegalStateException::class.java) { c.advanceTurn() }
        assertEquals(before, c.pendingAftermath)
        fail = false
        c.advanceTurn()
        c.afterBillingHook = null
        assertEquals(before, c.pendingAftermath)
        c.advanceTo(4)
        assertEquals(FOLLOWUP, c.crisisId)
    }

    @Test
    fun sameSeedGivesTheSameAftermathAcrossRunsAndAcrossSaveAndLoad() {
        val turns = 150
        val split = 60
        fun trace(c: GameSessionController, until: Int, into: MutableList<Any?>) {
            while (c.engine.state.turn <= until && !c.sessionState.value.isGameOver) {
                into.add(Triple(c.engine.state.turn, c.crisisId, c.pendingAftermath))
                c.autoTurn()
            }
        }
        fun run(seed: Long): List<Any?> = mutableListOf<Any?>().also { out ->
            val c = controller()
            c.startSession("KOR", gameSeed = seed)
            trace(c, turns, out)
        }
        val a = run(21L)
        assertEquals(a, run(21L))
        val fired = a.count { (it as Triple<*, *, *>).second.toString().startsWith("event_after_") }
        assertTrue(fired > 0, "the run fires follow-ups")

        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val first = controller(repo = repo)
        first.startSession("KOR", gameSeed = 21L)
        val resumed = mutableListOf<Any?>()
        trace(first, split - 1, resumed)
        assertTrue(first.saveSession(2, "split"))
        val second = controller(repo = repo)
        assertTrue(second.loadSession(2))
        trace(second, turns, resumed)
        assertEquals(a, resumed)
    }

    private companion object {
        const val SOURCE = "event_src"
        const val FOLLOWUP = "event_after_test"
        const val FOLLOWUP_2 = "event_after_test_2"
    }
}
