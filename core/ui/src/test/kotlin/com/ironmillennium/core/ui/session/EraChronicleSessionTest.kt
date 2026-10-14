package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.LlmEvent
import com.ironmillennium.core.ai.engine.LlmRequest
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.narrative.Narration
import com.ironmillennium.core.ai.narrative.NarrativeGenerator
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativeSource
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AiContentKind
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.cast.CastDynamics
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.ui.model.ChronicleType
import com.ironmillennium.core.ui.model.EraChapterState
import com.ironmillennium.core.ui.model.EraDigest
import com.ironmillennium.core.ui.model.EraFact
import com.ironmillennium.core.ui.model.EraMetrics
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.TurnClock
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.util.Collections

/** NARRATIVE_PLAN N6 in the session: era chapters, their digests, generation, persistence and old saves. */
class EraChronicleSessionTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    /** Mock engine recording every prompt; chapter paragraphs answer per part. */
    private class RecordingEngine(val mock: MockLlmEngine = MockLlmEngine()) : LlmEngine by mock {
        val prompts: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun stream(request: LlmRequest): Flow<LlmEvent> {
            prompts += request.prompt.stablePrefix + request.prompt.dynamicSuffix
            return mock.stream(request)
        }

        val eraPrompts: List<String> get() = synchronized(prompts) { prompts.filter { "[ERA]" in it } }
    }

    private fun GameSessionController.autoTurn() {
        if (sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) check(continueCampaign())
        signBriefing()
        crisisState.value?.takeIf { !it.isResolved }?.let { modal ->
            val (affordable, rest) = modal.choices.partition { it.isAffordable }
            (affordable + rest).first { selectCrisisChoice(it.choiceId) }
        }
        advanceTurn()
    }

    /** Plays until [turns] are completed (the T120 halt is continued only when more turns are asked). */
    private fun GameSessionController.playTo(turns: Int) {
        while (sessionState.value.turnsCompleted < turns) {
            check(sessionState.value.phase != SessionPhase.ENDED) { "the reign ended at ${sessionState.value.turnsCompleted}" }
            autoTurn()
        }
    }

    private fun offline(engine: RecordingEngine = RecordingEngine()) = AiGameMaster(engine).apply { narrationModel = NarrationModel.NONE }

    private fun text(chapter: EraChapterState): String = chapter.paragraphs.joinToString(" ") { it.text.orEmpty() }

    @Test
    fun theChapterKeepsTheWarTheGovernmentChangeAndACrisisTheChronicleCapDropped() {
        val c = sessions.controller(ai = offline())
        c.startSession("KOR", gameSeed = 42L)
        val world = c.turnEngine.worldState
        c.turnEngine.worldState = world.copy(
            relations = world.relations + mapOf((NationId.CHN to NationId.KOR) to -95.0, (NationId.KOR to NationId.CHN) to -95.0)
        )
        c.engine.state.bonusDeterrence = -100.0
        while (c.activeWarTarget == null) {
            check(c.sessionState.value.turnsCompleted < 12) { "no war" }
            c.autoTurn()
        }
        c.activeWarTarget = c.activeWarTarget!!.copy(forcePeace = true)
        // A message a month fills the 48-record chronicle long before T120.
        while (c.sessionState.value.turnsCompleted < TurnClock.CAMPAIGN_TURNS) {
            c.sendDiplomaticMessage("USA", "양국 관계를 개선합시다")
            c.autoTurn()
        }
        assertEquals(SessionPhase.CAMPAIGN_COMPLETE, c.sessionState.value.phase)
        assertTrue(c.chronicle.none { it.type == ChronicleType.WAR_START || it.type == ChronicleType.GOVERNMENT && it.turn < 60 }, "the cap dropped them")

        val chapter = c.eraChapters().single()
        assertEquals("2000.01~2009.12", chapter.period)
        assertTrue(chapter.title.startsWith("제1장 · 포화의 시대"), chapter.title)
        val (overview, wars, politics, closing) = chapter.paragraphs.map { requireNotNull(it.text) }
        assertTrue(overview.contains("건의 위기 앞에서 결단을 내렸다") && overview.contains("결정이 이 시기를 상징한다") && overview.startsWith("이 시기 대한민국은 "), overview)
        assertTrue(wars.contains("중국과(와)의 전쟁 발발") && wars.contains("전쟁 종결"), wars)
        assertTrue(Regex("외교 서한은 (\\d+)통").find(wars)!!.groupValues[1].toInt() > 48, wars)
        assertTrue(politics.contains("역사 일정에 따른 정권 교체"), politics)
        assertTrue(closing.contains("공식 평가: ${c.sessionState.value.finalScorecard!!.grade} 등급"), closing)
        val length = chapter.paragraphs.sumOf { it.text!!.length }
        assertTrue(length in 250..650, "chapter length $length")
    }

    @Test
    fun narrationOffWritesWholeTemplateChaptersWithoutModelCallsAndTheSameSeedWritesTheSameChapters() {
        fun run(): Pair<List<EraChapterState>, Int> {
            val engine = RecordingEngine()
            val c = sessions.controller(ai = offline(engine))
            c.startSession("KOR", gameSeed = 7L)
            c.playTo(2 * TurnClock.CAMPAIGN_TURNS)
            assertTrue(c.briefingState.value.previousTurnAudit.contains("역사책 제2장(2010.01~2019.12)이 쓰였습니다"), c.briefingState.value.previousTurnAudit)
            return c.eraChapters() to engine.mock.callCount.get()
        }
        val (chapters, calls) = run()
        assertEquals(0, calls)
        assertEquals(listOf(1, 2), chapters.map { it.number })
        assertTrue(chapters.flatMap { it.paragraphs }.all { it.text != null && !it.isAiGenerated })
        assertTrue(text(chapters[1]).contains("10년 평가"), text(chapters[1]))
        assertEquals(chapters, run().first)
    }

    @Test
    fun modelParagraphsAreValidatedStoredOnceAndSurviveSaveAndLoad() {
        val engine = RecordingEngine()
        engine.mock.setResponseForPrompt("[PART] 개관", "거센 시련 속에서도 나라는 방향을 잃지 않았고, 그 선택들은 다음 시대의 토대가 되었다.")
        engine.mock.setResponseForPrompt("[PART] 전쟁과 외교", "열 번이 넘는 3차 협상 끝에 국경은 조용해졌다.")
        engine.mock.setResponseForPrompt("[PART] 정치와 내각", "노무현 정부는 흔들리는 내각을 다잡으며 버텼다.")
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val ai = AiGameMaster(engine)
        val c = sessions.controller(repo = repo, ai = ai)
        c.startSession("KOR", gameSeed = 11L)
        c.playTo(TurnClock.CAMPAIGN_TURNS)
        assertTrue(ai.awaitIdle(5_000))
        val chapter = c.eraChapters().single()
        val (overview, wars, politics, closing) = chapter.paragraphs
        assertTrue(overview.isAiGenerated && overview.text!!.startsWith("거센 시련"), overview.toString())
        assertFalse(wars.isAiGenerated, "a digit in model text falls back to the template")
        assertFalse(politics.isAiGenerated, "a real leader's name falls back to the template")
        assertFalse(closing.isAiGenerated)

        val real = LeaderProfileCatalog.PROFILES.flatMap { CastDynamics.nameForms(it.name) }.filter { it.length >= 2 }
        assertEquals(3, engine.eraPrompts.size, "three paragraphs asked once each")
        for (p in engine.eraPrompts) {
            val facts = p.substringAfter("[ERA]")
            assertTrue(facts.none(Char::isDigit), p)
            assertTrue(real.none { it in facts }, p)
        }

        assertNotNull(c.reportGeneratedContent(AiReportReason.OTHER, turn = TurnClock.CAMPAIGN_TURNS, kind = NarrativeKind.ERA))
        assertEquals(AiContentKind.CHRONICLE, repo.aiContentReports.list().first().contentKind)

        val b = sessions.controller(repo = repo, ai = AiGameMaster(RecordingEngine()))
        assertTrue(b.loadSession(0))
        assertEquals(listOf(chapter), b.eraChapters(), "the result screen's chapter after a load")
        assertTrue(c.continueCampaign())
        c.autoTurn()
        assertEquals(chapter, c.eraChapters().single(), "never regenerated")
        assertEquals(3, engine.eraPrompts.size)
    }

    @Test
    fun lowEndModeAsksTheModelForTheOverviewOnly() {
        val engine = RecordingEngine()
        val ai = AiGameMaster(engine).apply { narrationModel = NarrationModel.QWEN2_5_0_5B }
        val c = sessions.controller(ai = ai)
        c.startSession("KOR", gameSeed = 12L)
        c.playTo(TurnClock.CAMPAIGN_TURNS)
        assertTrue(ai.awaitIdle(5_000))
        assertEquals(listOf("개관"), engine.eraPrompts.map { it.substringAfter("[PART] ").substringBefore("\n") })
        assertEquals(4, c.eraChapters().single().paragraphs.count { it.text != null })
    }

    @Test
    fun aParagraphStillBeingWrittenShowsAsSuchAndContinueFixesItsTemplate() {
        val engine = RecordingEngine()
        val ai = AiGameMaster(engine)
        val c = sessions.controller(ai = ai)
        c.startSession("KOR", gameSeed = 13L)
        c.playTo(TurnClock.CAMPAIGN_TURNS - 1)
        assertTrue(ai.awaitIdle(5_000))
        engine.mock.tokenDelayMs = 200
        c.autoTurn()
        val writing = c.eraChapters().single()
        assertTrue(writing.paragraphs.any { it.text == null }, writing.toString())
        assertNull(c.narrative.entries.firstOrNull { it.kind == NarrativeKind.ERA && it.key == EraChapters.key(1, 1) })

        assertTrue(c.continueCampaign())
        engine.mock.tokenDelayMs = 0
        val fixed = c.eraChapters().single()
        assertTrue(fixed.paragraphs.all { it.text != null && !it.isAiGenerated }, fixed.toString())
        assertEquals(4, c.narrative.entries.count { it.kind == NarrativeKind.ERA && it.source == NarrativeSource.TEMPLATE })

        // The settled jobs were cancelled: they hold none of T121's generator slots and never reach the lane after it.
        for (p in 1..EraChapters.MODEL_PARAGRAPHS) {
            val key = NarrativeGenerator.Key(TurnClock.CAMPAIGN_TURNS + 1, NarrativeKind.ERA, EraChapters.key(1, p))
            assertEquals(MissReason.NOT_REQUESTED, (ai.narrative.acquire(key, "") as Narration.Fallback).reason)
        }
        assertTrue(ai.awaitIdle(10_000))
        assertTrue(engine.eraPrompts.size <= 1, "only the paragraph already running at continue may have started: ${engine.eraPrompts.size}")
        assertTrue(c.narrative.entries.none { it.kind == NarrativeKind.ERA && it.source == NarrativeSource.AI })
    }

    @Test
    fun aChapterTurnAdmitsItsParagraphsAheadOfChronicleLinesAndBackgroundsAndOtherTurnsKeepThemLast() {
        fun misses(chapterTurn: Boolean): Map<NarrativeKind, Int> {
            val ai = AiGameMaster(MockLlmEngine())
            try {
                val coordinator = AiBriefingCoordinator(ai, "mock")
                fun item(kind: NarrativeKind, key: String, tokens: Int) = NarrationItem(kind, 241, key, PromptParts("S", key), "template $key", tokens, 200)
                // Briefing 400 + advisor 70 of 1,600: 15 lines (900) and 3 backgrounds (240) leave no room for 3 paragraphs (300).
                val items = (1..15).map { item(NarrativeKind.CHRONICLE, "c$it", 60) } + (1..3).map { item(NarrativeKind.CAST, "m$it", 80) } +
                    (1..3).map { item(NarrativeKind.ERA, EraChapters.key(2, it), 100) } + item(NarrativeKind.ADVISOR, "a", 70)
                coordinator.requestNarration(241, items, 1L, chapterTurn = chapterTurn)
                coordinator.settleNarration(items)
                return NarrativeKind.entries.associateWith { coordinator.narrative.missCount(it) }.filterValues { it > 0 }
            } finally {
                ai.close()
            }
        }
        assertEquals(mapOf(NarrativeKind.CAST to 1, NarrativeKind.ERA to 3), misses(chapterTurn = false))
        assertEquals(mapOf(NarrativeKind.CHRONICLE to 2, NarrativeKind.CAST to 3), misses(chapterTurn = true))
    }

    @Test
    fun aRebuiltSaveFilesTheHandoverInChapterTwoAsTheLiveDigestDoes() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val a = sessions.controller(repo = repo, ai = offline())
        a.startSession("KOR", gameSeed = 7L)
        a.playTo(TurnClock.CAMPAIGN_TURNS + 3)
        val live = a.eraState.open
        assertTrue(live.facts.any { it.turn == TurnClock.CAMPAIGN_TURNS && it.type == ChronicleType.GOVERNMENT }, live.toString())
        assertTrue(a.saveSession(2, "pre-n6"))
        val full = requireNotNull(repo.loadSaveGame(2))
        val extras = JSONObject(full.saveGame.sessionExtrasJson).apply { remove("era") }
        repo.saveGame(full.saveGame.copy(sessionExtrasJson = extras.toString()), full.nations, full.cabinet, full.techProgress)

        val b = sessions.controller(repo = repo, ai = offline())
        assertTrue(b.loadSession(2))
        val rebuilt = b.eraState.open
        assertEquals(live.copy(partial = rebuilt.partial), rebuilt)
        assertTrue(b.eraState.closed.single().facts.none { it.type == ChronicleType.GOVERNMENT && it.memo.startsWith(EraChronicle.HANDOVER_MEMO) })
    }

    @Test
    fun anOldSaveWithoutDigestsRebuildsItsChaptersFromTheRecordsItKept() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val a = sessions.controller(repo = repo, ai = offline())
        a.startSession("KOR", gameSeed = 7L)
        a.playTo(TurnClock.CAMPAIGN_TURNS + 10)
        assertTrue(a.saveSession(2, "pre-n6"))
        val full = requireNotNull(repo.loadSaveGame(2))
        val extras = JSONObject(full.saveGame.sessionExtrasJson).apply {
            remove("era")
            getJSONObject("narrative").put("entries", org.json.JSONArray(getJSONObject("narrative").getJSONArray("entries").filterNot { (it as JSONObject).getString("kind") == "ERA" }))
        }
        repo.saveGame(full.saveGame.copy(sessionExtrasJson = extras.toString()), full.nations, full.cabinet, full.techProgress)

        val b = sessions.controller(repo = repo, ai = offline())
        assertTrue(b.loadSession(2))
        val chapter = b.eraChapters().single()
        assertTrue(text(chapter).contains("이 시기의 기록은 일부만 남아 있다"), text(chapter))
        assertTrue(b.eraState.open.partial && b.eraState.open.fromTurn == TurnClock.CAMPAIGN_TURNS + 1)
        b.autoTurn()
        assertEquals(chapter, b.eraChapters().single())
    }

    @Test
    fun retiringEndsTheReignWithATemplateEpilogue() {
        val engine = RecordingEngine()
        val c = sessions.controller(ai = AiGameMaster(engine))
        c.startSession("KOR", gameSeed = 7L)
        c.playTo(TurnClock.CAMPAIGN_TURNS + 5)
        val asked = engine.eraPrompts.size
        assertTrue(c.retire())
        val chapters = c.eraChapters()
        assertEquals(listOf("2000.01~2009.12", "2010.01~2010.05"), chapters.map { it.period })
        assertTrue(chapters.last().paragraphs.all { it.text != null && !it.isAiGenerated })
        assertTrue(text(chapters.last()).contains("최근 10년 평가"), text(chapters.last()))
        assertEquals(asked, engine.eraPrompts.size, "an ended session asks the model for nothing")
    }

    @Test
    fun chapterTemplatesAndPromptsNameNoRealPerson() {
        val facts = listOf(
            EraFact(5, ChronicleType.WAR_START, 3, "중국과(와)의 전쟁 발발", "중국 개전"),
            EraFact(9, ChronicleType.WAR_END, 2, "중국과(와)의 전쟁 종결", "중국 휴전"),
            EraFact(37, ChronicleType.GOVERNMENT, 3, "역사 일정에 따른 정권 교체", "정권 교체"),
            EraFact(40, ChronicleType.DIPLOMACY, 1, "미국에 관계 개선 제안 서한, 상대 수용", "미국 관계 개선 제안 수용"),
            EraFact(44, ChronicleType.CRISIS, 2, "검증 위기에서 '대화' 결정", "검증·대화")
        )
        val counts = facts.groupingBy { it.type }.eachCount() + (ChronicleType.CAST to 2) + (ChronicleType.AFTERMATH to 1)
        val digests = listOf(
            EraDigest(1, 1, counts, mapOf("외교" to 1), facts, metrics = EraMetrics(120, 5e11, 6e11, 60.0, 55.0, 48.0, 100)),
            EraDigest(2, 121, partial = true, metrics = EraMetrics(240)),
            EraDigest(3, 241, metrics = EraMetrics(250, gdpEnd = 1e12))
        )
        val real = (LeaderProfileCatalog.PROFILES.flatMap { CastDynamics.nameForms(it.name) }).filter { it.length >= 2 }
        for (d in digests) for (item in EraChapters.items(d, "대한민국", lowEnd = false)) {
            assertTrue(real.none { it in item.template }, item.template)
            assertTrue(real.none { it in item.prompt.dynamicSuffix }, item.prompt.dynamicSuffix)
            assertTrue(item.prompt.dynamicSuffix.substringAfter("[ERA]").none(Char::isDigit), item.prompt.dynamicSuffix)
            assertTrue(item.denied.containsAll(listOf("노무현", "Vladimir Putin")), item.denied.toString())
        }
        assertEquals(listOf("미국은", "대한민국은", "21.8로", "63.0으로", "55.2로", "결정이", "협의(SCM)은(는)"), listOf(
            EraChapters.josa("미국", "은", "는"), EraChapters.josa("대한민국", "은", "는"), EraChapters.josa("21.8", "으로", "로"),
            EraChapters.josa("63.0", "으로", "로"), EraChapters.josa("55.2", "으로", "로"), EraChapters.josa("결정", "이", "가"), EraChapters.josa("협의(SCM)", "은", "는")
        ))
        val lost = EraChapters.items(digests[1], "대한민국", lowEnd = false)
        assertTrue(lost.first().template.contains("연대기 기록은 남아 있지 않다"), lost.first().template)
        assertTrue(lost.last().template.contains("국정 지표는 기록에 남아 있지 않다"), lost.last().template)
    }
}
