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
import com.ironmillennium.core.engine.GameData
import com.ironmillennium.core.engine.cast.CastDynamics
import com.ironmillennium.core.engine.cast.CastRole
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.agent.PlayerSuccession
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
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.api.io.TempDir
import java.io.File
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
        val science = requireNotNull(cast.science).substringBefore(" (")
        assertEquals(science, ministers.getValue("SCIENCE_TECH").ministerName, "the fifth minister is a fictional pool name too")
        assertEquals(CommandConsolePresenter.DEFAULT_MINISTERS.getValue("SCIENCE_TECH").quote, ministers.getValue("SCIENCE_TECH").quote)

        c.playTo(38) // KOR's 2003.02 change seats the next president at T38
        val after = requireNotNull(c.cast)
        assertTrue(after.ministers.none { m -> cast.ministers.any { it.id == m.id } }, "a new government appoints a new cabinet")
        assertNotEquals(cast.science, after.science, "and a new science minister")
        assertEquals(after.science!!.substringBefore(" ("), c.commandState.value.ministers.getValue("SCIENCE_TECH").ministerName)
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
        val term = c.worldState.leaderTerms.getValue(NationId.KOR)
        val rule = LeaderSuccession.RULES.getValue(NationId.KOR)
        assertEquals(Leaning.of(LeaderSuccession.challengerIdeology(rule, term, 21L)), leader.leaning, "tagged with the leaning they would govern with")
        c.signBriefing()
        c.crisisState.value?.takeIf { !it.isResolved }?.let { modal -> modal.choices.first { c.selectCrisisChoice(it.choiceId) } }
        c.engine.state.publicOpinion = 0.0 // P(ruling camp holds) ≈ 0.03
        c.advanceTurn()
        val held = requireNotNull(c.lastPlayerSuccession)
        assertEquals(PlayerSuccessionKind.OPPOSITION_WIN, held.kind)
        assertEquals(leader.name, held.next.name)
        assertEquals(leader.name, c.worldState.leaders[NationId.KOR])
        assertEquals(leader.name, c.sessionState.value.playerLeaderName)
        assertEquals(leader.leaning, Leaning.of(c.governmentIdeology), "the government's leaning is the tag they carried")
        val election = c.chronicle.last { it.type == ChronicleType.ELECTION }
        assertEquals("선거: 야당 ${leader.displayName} 집권", election.memo, "the memo keeps the whole name and the outcome")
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
        val real = AiBriefingCoordinator.deniedLeaderNames(emptySet()) + FORMER_DEFAULT_CABINET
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
        val outside = pool.first { form -> cast.everNamed.none { form in CastDynamics.nameForms(it) } && form.any { it in '가'..'힣' } }
        assertEquals(ai.castNamePool, pool)
        assertEquals(null, NarrativeValidator.check(listOf("$inCast 장관이 보고했다."), emptySet(), ai.castNamePool, ai.castNames))
        assertEquals(
            NarrativeValidator.Rule.OFF_CAST_NAME,
            NarrativeValidator.check(listOf("$outside 장관이 보고했다."), emptySet(), ai.castNamePool, ai.castNames)?.rule
        )
        assertNotNull(ai.validLine("$inCast 장관은 원칙을 지켰다.", 90))
        assertEquals(null, ai.validLine("$outside 장관은 원칙을 지켰다.", 90))
    }

    @Test
    fun aDepartedMinisterStaysNameableWhileANeverDrawnPoolNameIsRejected() {
        val ai = AiGameMaster(UnavailableLlmEngine())
        val c = controller(ai = ai)
        c.startSession("KOR", gameSeed = 12L)
        val start = requireNotNull(c.cast)
        val defense = start.member(CastRole.DEFENSE)!!
        c.replaceCastForTest(start.copy(members = start.members.map {
            if (it.id == defense.id) it.copy(loyalty = 20.0, loyaltyAnchor = 20.0, influence = 50.0, influenceAnchor = 50.0) else it
        }))
        while (c.cast!!.member(CastRole.DEFENSE)!!.id == defense.id) c.autoTurn()
        assertTrue(c.chronicle.last { it.type == ChronicleType.CAST }.body.contains("${defense.displayName} 사임"))

        val cast = requireNotNull(c.cast)
        val neverDrawn = CastDynamics.poolNameForms().first { form -> cast.everNamed.none { form in CastDynamics.nameForms(it) } && form.any { it in '가'..'힣' } }
        assertNotNull(ai.validLine("사임한 ${defense.displayName} 전 장관이 정부를 비판했다.", 90), "departed members stay in the allowed names")
        assertEquals(null, ai.validLine("$neverDrawn 장관이 정부를 비판했다.", 90))
        assertTrue(CastDynamics.nameForms(cast.science!!).all { it in ai.castNames }, "the science minister is allowed too")
    }

    @Test
    fun aFailedStepAfterAnAmendmentRollsTheChronicleBackSoARetryRecordsItOnce() {
        val c = controller()
        c.startSession("KOR", gameSeed = 6L)
        repeat(2) { c.autoTurn() }
        val before = c.cast to c.chronicle
        var fail = true
        c.afterBillingHook = {
            // Stands in for an amendment completing in the step (the same changeGovernment path).
            c.changeGovernment(Government.AUTHORITARIAN, GovernmentChangeCause.AMENDMENT)
            if (fail) error("engine step failed")
        }
        c.signBriefing()
        assertThrows(IllegalStateException::class.java) { c.advanceTurn() }
        assertEquals(before, c.cast to c.chronicle, "cast and chronicle are rolled back with the simulation")
        assertEquals(Government.DEMOCRACY, c.government)

        fail = false
        c.advanceTurn()
        c.afterBillingHook = null
        assertEquals(1, c.chronicle.count { it.body.startsWith("개헌 발효") }, c.chronicle.toString())
    }

    @Test
    fun aBrokenCastFileTurnsTheCastOffAndTheCabinetShowsPlaceholdersNotRealPeople(@TempDir dir: File) {
        File(dir, "cast").mkdirs()
        File(dir, "cast/cast.json").writeText("{ broken", Charsets.UTF_8)
        try {
            GameData.root = dir
            val c = controller()
            c.startSession("KOR", gameSeed = 1L)
            assertEquals(null, c.cast)
            val names = c.commandState.value.ministers.values.map { it.ministerName }
            assertEquals(List(5) { CommandConsolePresenter.ACTING_MINISTER }, names)
            c.autoTurn()
            assertEquals(2, c.engine.state.turn)
        } finally {
            GameData.root = null
        }
    }

    @Test
    fun anUnreadableExtrasFieldFallsBackAloneAndIsReportedOnLoad() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val a = controller(repo)
        a.startSession("USA", gameSeed = 77L)
        repeat(3) { a.autoTurn() }
        assertTrue(a.saveSession(2, "damaged"))
        val full = requireNotNull(repo.loadSaveGame(2))
        val extras = JSONObject(full.saveGame.sessionExtrasJson).put("policy", "not a policy")
        repo.saveGame(full.saveGame.copy(sessionExtrasJson = extras.toString()), full.nations, full.cabinet, full.techProgress)

        val decoded = requireNotNull(SaveSlotService.decodeExtras(extras.toString()))
        assertEquals(listOf("policy"), decoded.damagedFields)
        assertEquals(77L, decoded.gameSeed)
        assertEquals(a.cast, decoded.cast)
        assertEquals(a.chronicle, decoded.chronicle)

        val b = controller(repo)
        assertTrue(b.loadSession(2))
        assertEquals(77L, b.gameSeed)
        assertEquals(a.cast, b.cast)
        assertTrue(b.lastLoadNotice.orEmpty().contains("policy"), b.lastLoadNotice)
    }

    @Test
    fun campaignCrisisMemosStayOutOfExtendedMemoryAndMemosEndOnWholeWords() {
        val coordinator = CastCoordinator()
        coordinator.record(110, ChronicleType.CRISIS, "버락 오바마 미국 대통령 당선 위기에서 '관망' 결정", "버락 오바마 미국·관망")
        coordinator.record(125, ChronicleType.CRISIS, "가상 위기에서 '개입' 결정", "가상 위기·개입")
        assertTrue(coordinator.promptMemory(115, null, emptySet()).any { it.contains("오바마") })
        val extended = coordinator.promptMemory(130, null, emptySet())
        assertTrue(extended.none { it.contains("오바마") }, extended.toString())
        assertTrue(extended.any { it.contains("가상 위기") })

        assertEquals("조지 W. 부시", CastCoordinator.clip("조지 W. 부시 미국 대통령", 8))
        assertEquals("푸틴의 뮌헨", CastCoordinator.clip("푸틴의 뮌헨 안보회의 연설", 8))
        assertEquals("강경", CastCoordinator.clip("강경 대응", 4))
        assertEquals("초강경대", CastCoordinator.clip("초강경대응론", 4))
    }

    @Test
    fun electionMemosKeepTheOutcomeAndWholeNames() {
        val old = LeaderTerm("남궁현석 (Namgung Hyeon-seok)", 0.3, 1, 1, 150)
        val new = LeaderTerm("제갈다은비 (Jegal Da-eun-bi)", 0.7, 2, 1, 200)
        fun memo(kind: PlayerSuccessionKind) = PlayerSuccessionNotice.memo(PlayerSuccession(kind, old, new, 40.0))
        assertEquals("선거: 남궁현석 재선", memo(PlayerSuccessionKind.RE_ELECTED))
        assertEquals("선거: 여당 제갈다은비 당선", memo(PlayerSuccessionKind.RULING_SUCCESSOR))
        assertEquals("선거: 야당 제갈다은비 집권", memo(PlayerSuccessionKind.OPPOSITION_WIN))
        assertEquals("권력 투쟁: 제갈다은비 집권", memo(PlayerSuccessionKind.POWER_STRUGGLE))
    }

    private companion object {
        /** The real 1999 ministers the default cabinet showed before N2 fixes; must never reach the pool. */
        val FORMER_DEFAULT_CABINET = listOf("조성태", "이헌재", "이정빈", "임동원", "서정욱")
    }
}
