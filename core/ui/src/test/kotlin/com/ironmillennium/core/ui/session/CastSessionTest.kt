package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.LlmEvent
import com.ironmillennium.core.ai.engine.LlmRequest
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativeSource
import com.ironmillennium.core.ai.narrative.NarrativeValidator
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.cast.CastDynamics
import com.ironmillennium.core.engine.cast.CastRole
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.PlayerSuccessionKind
import com.ironmillennium.core.ui.model.ChronicleType
import com.ironmillennium.core.ui.model.GovernmentChangeCause
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.wireframe.CommandConsolePresenter
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.util.Collections

/** NARRATIVE_PLAN N2 in the session: cast, cabinet, government changes, chronicle memory, prompts and persistence. */
class CastSessionTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    private fun controller(repo: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL), ai: AiGameMaster = AiGameMaster(UnavailableLlmEngine())) =
        sessions.controller(repo = repo, ai = ai)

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

    private fun GameSessionController.playTo(turn: Int) {
        while (engine.state.turn < turn) autoTurn()
    }

    @Test
    fun sameSeedGivesTheSameCastLoyaltyAndCastEventsOver120TurnsAndSeedsDiffer() {
        fun run(seed: Long): List<Any?> {
            val c = controller()
            c.startSession("KOR", gameSeed = seed)
            val trace = mutableListOf<Any?>()
            repeat(120) {
                c.autoTurn()
                trace.add(c.cast)
            }
            trace.add(c.chronicle)
            return trace
        }
        val a = run(31L)
        assertEquals(a, run(31L))
        assertNotEquals(a, run(32L))
        @Suppress("UNCHECKED_CAST")
        val records = a.last() as List<com.ironmillennium.core.ui.model.ChronicleRecord>
        assertTrue(records.any { it.type == ChronicleType.CRISIS }, "crisis decisions are recorded")
        assertTrue(records.any { it.type == ChronicleType.GOVERNMENT }, "KOR's 2003/2008 historical changes are recorded")
    }

    @Test
    fun theCabinetsFourMinistersAreTheCastsAndAHistoricalChangeReplacesThem() {
        val c = controller()
        c.startSession("KOR", gameSeed = 5L)
        val cast = requireNotNull(c.cast)
        val ministers = c.commandState.value.ministers
        for (m in cast.ministers) {
            val shown = ministers.getValue(requireNotNull(m.role.ministryKey))
            assertEquals(m.displayName, shown.ministerName)
            assertEquals(Math.round(m.loyalty).toInt(), shown.loyalty)
        }
        assertEquals(CommandConsolePresenter.DEFAULT_MINISTERS.getValue("SCIENCE_TECH"), ministers.getValue("SCIENCE_TECH"), "science stays outside the cast")

        c.playTo(38) // KOR's 2003.02 change seats the next president at T38
        val after = requireNotNull(c.cast)
        assertTrue(after.ministers.none { m -> cast.ministers.any { it.id == m.id } }, "a new government appoints a new cabinet")
        assertTrue(c.briefingState.value.previousTurnAudit.contains("내각 교체"), c.briefingState.value.previousTurnAudit)
        assertEquals(cast.member(CastRole.OPPOSITION)?.id, after.member(CastRole.OPPOSITION)?.id)
    }

    @Test
    fun aScriptedDisloyalMinisterResignsWithANoticeAndAFormerMinisterReturns() {
        val c = controller()
        c.startSession("KOR", gameSeed = 12L)
        val start = requireNotNull(c.cast)
        val defense = start.member(CastRole.DEFENSE)!!
        c.replaceCastForTest(start.copy(members = start.members.map {
            if (it.id == defense.id) it.copy(loyalty = 20.0, loyaltyAnchor = 20.0, influence = 50.0, influenceAnchor = 50.0) else it
        }))
        var turns = 0
        while (c.cast!!.member(CastRole.DEFENSE)!!.id == defense.id && turns < 60) {
            c.autoTurn()
            turns++
        }
        val record = c.chronicle.last { it.type == ChronicleType.CAST }
        assertTrue(record.body.contains("${defense.displayName} 사임"), record.body)
        assertTrue(c.briefingState.value.previousTurnAudit.contains("사임"), c.briefingState.value.previousTurnAudit)
        assertTrue(c.briefingState.value.previousTurnAudit.contains("(지지율 -1)"))

        // Push the successor out again and again: the resigned minister comes back to a later vacancy.
        var returned = false
        var guard = 0
        while (!returned && guard < 300) {
            val now = c.cast!!
            val successor = now.member(CastRole.DEFENSE)!!
            if (successor.id != defense.id) {
                c.replaceCastForTest(now.copy(members = now.members.map { if (it.id == successor.id) it.copy(loyalty = 5.0, loyaltyAnchor = 5.0) else it }))
            }
            c.autoTurn()
            returned = c.chronicle.any { it.type == ChronicleType.CAST && it.body.contains("${defense.displayName} 복귀") }
            guard++
        }
        assertTrue(returned, "the resigned minister returns")
        assertEquals(defense.id, c.cast!!.member(CastRole.DEFENSE)!!.id)
    }

    @Test
    fun anOppositionElectionWinInstallsTheCastsOppositionLeaderAndANewCabinet() {
        val c = controller()
        c.startSession("KOR", gameSeed = 21L)
        c.playTo(158)
        val before = requireNotNull(c.cast)
        val leader = before.member(CastRole.OPPOSITION)!!
        c.signBriefing()
        c.crisisState.value?.takeIf { !it.isResolved }?.let { modal -> modal.choices.first { c.selectCrisisChoice(it.choiceId) } }
        c.engine.state.publicOpinion = 0.0 // P(ruling camp holds) ≈ 0.03
        c.advanceTurn()
        val held = requireNotNull(c.lastPlayerSuccession)
        assertEquals(PlayerSuccessionKind.OPPOSITION_WIN, held.kind)
        assertEquals(leader.name, held.next.name)
        assertEquals(leader.name, c.worldState.leaders[NationId.KOR])
        assertEquals(leader.name, c.sessionState.value.playerLeaderName)
        val after = requireNotNull(c.cast)
        assertNotEquals(leader.id, after.member(CastRole.OPPOSITION)!!.id, "a new opposition leader is drawn")
        assertTrue(after.ministers.none { m -> before.ministers.any { it.id == m.id } })
    }

    @Test
    fun aMilitaryTakeoverReplacesTheCabinetAndMartialLawKeepsIt() {
        val c = controller()
        c.startSession("KOR", gameSeed = 3L)
        c.playTo(122)
        val before = requireNotNull(c.cast).ministers.map { it.id }
        c.changeGovernment(Government.DEMOCRACY, GovernmentChangeCause.MARTIAL_LAW)
        assertEquals(before, c.cast!!.ministers.map { it.id })
        c.changeGovernment(Government.MILITARY, GovernmentChangeCause.MILITARY_TAKEOVER)
        assertTrue(c.cast!!.ministers.none { it.id in before })
        assertTrue(c.chronicle.any { it.type == ChronicleType.REGIME && it.body.contains("군부 집권") })
    }

    @Test
    fun productionPromptsCarryCastAndMemoryWithinTheBudget() {
        val prompts = Collections.synchronizedList(mutableListOf<String>())
        val mock = MockLlmEngine()
        val engine = object : com.ironmillennium.core.ai.engine.LlmEngine by mock {
            override fun stream(request: LlmRequest): Flow<LlmEvent> {
                prompts += request.prompt.stablePrefix + request.prompt.dynamicSuffix
                return mock.stream(request)
            }
        }
        val ai = AiGameMaster(engine)
        val c = controller(ai = ai)
        c.startSession("KOR", gameSeed = 8L)
        repeat(30) {
            c.autoTurn()
            assertTrue(ai.awaitIdle(5_000))
        }
        val briefings = prompts.filter { "[STATE]" in it }
        val filled = briefings.filter { "[CAST]" in it && "[MEMORY]" in it }
        assertTrue(filled.isNotEmpty(), "briefing prompts fill [CAST] and [MEMORY]")
        for (p in briefings) assertTrue(TokenCounter.HEURISTIC.count(p) <= SystemPromptBuilder.INPUT_TOKEN_CEILING, p)
        assertTrue(prompts.any { it.contains("[FACT]") } && prompts.any { it.contains("[PERSON]") }, "chronicle and background narration ran")
    }

    @Test
    fun saveAndLoadMidCampaignKeepTheCastLoyaltyAndChronicleLines() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val mock = MockLlmEngine().apply {
            setResponseForPrompt("[FACT]", "그해 정부의 결단은 오래 회자되었다.")
            setResponseForPrompt("[PERSON]", "원칙을 앞세우는 노련한 인물이다.")
        }
        val ai = AiGameMaster(mock)
        val a = controller(repo, ai)
        a.startSession("KOR", gameSeed = 44L)
        repeat(20) {
            assertTrue(ai.awaitIdle(5_000))
            a.autoTurn()
        }
        val lines = a.narrative.entries.filter { it.kind == NarrativeKind.CHRONICLE || it.kind == NarrativeKind.CAST }
        assertTrue(lines.any { it.source == NarrativeSource.AI && it.kind == NarrativeKind.CHRONICLE }, "model chronicle lines are stored")
        assertTrue(lines.any { it.source == NarrativeSource.AI && it.kind == NarrativeKind.CAST }, "model backgrounds are stored")
        assertTrue(a.saveSession(1, "mid"))
        val roster = a.castRoster()

        val b = controller(repo, AiGameMaster(MockLlmEngine()))
        assertTrue(b.loadSession(1))
        assertEquals(a.cast, b.cast)
        assertEquals(a.chronicle, b.chronicle)
        assertEquals(lines, b.narrative.entries.filter { it.kind == NarrativeKind.CHRONICLE || it.kind == NarrativeKind.CAST })
        assertEquals(roster, b.castRoster())
        repeat(5) {
            a.autoTurn()
            b.autoTurn()
        }
        assertEquals(a.cast, b.cast)
        assertEquals(a.chronicle, b.chronicle)
    }

    @Test
    fun aSaveWithoutACastLoadsTheCastItsSeedDraws() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val a = controller(repo)
        a.startSession("USA", gameSeed = 77L)
        repeat(3) { a.autoTurn() }
        assertTrue(a.saveSession(2, "pre-n2"))
        val full = requireNotNull(repo.loadSaveGame(2))
        val extras = JSONObject(full.saveGame.sessionExtrasJson).apply { remove("cast"); remove("chronicle") }
        repo.saveGame(full.saveGame.copy(sessionExtrasJson = extras.toString()), full.nations, full.cabinet, full.techProgress)

        val b = controller(repo)
        assertTrue(b.loadSession(2))
        assertEquals(CastDynamics.draw(NationId.USA, 77L), b.cast)
        assertTrue(b.chronicle.isEmpty())
    }

    @Test
    fun theNamePoolHoldsNoRealPersonAndTheValidatorRejectsAPoolNameOutsideTheCast() {
        val real = AiBriefingCoordinator.deniedLeaderNames(emptySet()) +
            CommandConsolePresenter.DEFAULT_MINISTERS.values.map { it.ministerName }
        fun squash(s: String) = s.filterNot(Char::isWhitespace).lowercase()
        val pool = CastDynamics.poolNameForms()
        for (name in pool) for (r in real) {
            assertTrue(!squash(name).contains(squash(r)) && !squash(r).contains(squash(name)), "$name vs $r")
        }

        val ai = AiGameMaster(UnavailableLlmEngine())
        val c = controller(ai = ai)
        c.startSession("KOR", gameSeed = 9L)
        val cast = requireNotNull(c.cast)
        val inCast = cast.member(CastRole.DEFENSE)!!.displayName
        val outside = pool.first { form -> cast.members.none { form in CastDynamics.nameForms(it.name) } && form.any { it in '가'..'힣' } }
        assertEquals(ai.castNamePool, pool)
        assertEquals(null, NarrativeValidator.check(listOf("$inCast 장관이 보고했다."), emptySet(), ai.castNamePool, ai.castNames))
        assertEquals(
            NarrativeValidator.Rule.OFF_CAST_NAME,
            NarrativeValidator.check(listOf("$outside 장관이 보고했다."), emptySet(), ai.castNamePool, ai.castNames)?.rule
        )
        assertNotNull(ai.validLine("$inCast 장관은 원칙을 지켰다.", 90))
        assertEquals(null, ai.validLine("$outside 장관은 원칙을 지켰다.", 90))
    }
}
