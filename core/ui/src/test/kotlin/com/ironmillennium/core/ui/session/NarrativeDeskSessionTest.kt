package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.LlmEvent
import com.ironmillennium.core.ai.engine.LlmRequest
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativeSource
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AiContentKind
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.cast.AdviceRecord
import com.ironmillennium.core.engine.cast.CastDynamics
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.ui.model.AdvisorLineState
import com.ironmillennium.core.ui.model.PressState
import com.ironmillennium.core.ui.model.SessionPhase
import kotlinx.coroutines.flow.Flow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.io.File
import java.util.Collections

/** NARRATIVE_PLAN N4 in the session: press, advisor debate and summit letters, their templates, budget and persistence. */
class NarrativeDeskSessionTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    /** Mock engine answering every N4 prompt with a valid line and recording the prompts it saw. */
    private class DeskEngine(val mock: MockLlmEngine = MockLlmEngine()) : LlmEngine by mock {
        val prompts: MutableList<String> = Collections.synchronizedList(mutableListOf())

        init {
            mock.setResponseForPrompt("[ADVISOR]", "지금은 물러설 때가 아니라고 봅니다.")
            mock.setResponseForPrompt("[OUTLET]", "정부의 다음 수를 차분히 지켜볼 때다.")
            mock.setResponseForPrompt("[LETTER]", "양국의 오랜 관계를 생각해 신중히 판단해 주기 바랍니다.")
        }

        override fun stream(request: LlmRequest): Flow<LlmEvent> {
            prompts += request.prompt.stablePrefix + request.prompt.dynamicSuffix
            return mock.stream(request)
        }
    }

    private data class Shown(val turn: Int, val advisors: List<Any>, val press: Any, val letters: Any)

    /** One turn as a reader plays it: briefing, crisis (with the debate), press and letters, then the first affordable choice. */
    private fun GameSessionController.readTurn(ai: AiGameMaster): Shown {
        if (sessionState.value.phase == SessionPhase.CAMPAIGN_COMPLETE) check(continueCampaign())
        assertTrue(ai.awaitIdle(5_000))
        signBriefing()
        val shown = Shown(engine.state.turn, crisisState.value?.advisors.orEmpty(), press(), letters())
        crisisState.value?.takeIf { !it.isResolved }?.let { modal ->
            val (affordable, rest) = modal.choices.partition { it.isAffordable }
            (affordable + rest).first { selectCrisisChoice(it.choiceId) }
        }
        advanceTurn()
        return shown
    }

    private fun play(seed: Long, turns: Int): List<Shown> {
        val ai = AiGameMaster(DeskEngine())
        val c = sessions.controller(ai = ai)
        c.startSession("KOR", gameSeed = seed)
        return (1..turns).map { c.readTurn(ai) }
    }

    @Test
    fun sameSeedShowsTheSamePressDebateAndLettersAndTheModelLinesAreStored() {
        val a = play(17L, 20)
        assertEquals(a, play(17L, 20))
        assertTrue(a.any { it.advisors.isNotEmpty() }, "crisis turns hold a debate")
        val articles = a.flatMap { (it.press as PressState).articles }
        assertTrue(articles.all { it.headline.isNotBlank() && it.editorial.isNotBlank() })
        assertTrue(a.all { (it.press as PressState).articles.size in 2..3 })
        assertTrue(articles.any { it.isAiGenerated }, "model editorials are shown")
        assertTrue(articles.map { it.outlet }.toSet().size >= 3, "outlets rotate")
    }

    @Test
    fun aSaveAfterReadingReplaysTheSameTextsAndTheTextsAreReportable() {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val ai = AiGameMaster(DeskEngine())
        val a = sessions.controller(repo = repo, ai = ai)
        a.startSession("KOR", gameSeed = 23L)
        repeat(8) { a.readTurn(ai) }
        // Mid-turn: read everything, then save.
        assertTrue(ai.awaitIdle(5_000))
        a.signBriefing()
        while (a.crisisState.value?.advisors.isNullOrEmpty()) {
            a.readTurn(ai)
            assertTrue(ai.awaitIdle(5_000))
            a.signBriefing()
        }
        val press = a.press()
        val letters = a.letters()
        val advisors = a.crisisState.value!!.advisors
        assertTrue(a.saveSession(1, "desk"))

        val bAi = AiGameMaster(DeskEngine())
        val b = sessions.controller(repo = repo, ai = bAi)
        assertTrue(b.loadSession(1))
        assertEquals(advisors, b.crisisState.value!!.advisors, "the stored debate shows at once")
        assertEquals(press, b.press())
        assertEquals(letters, b.letters())
        repeat(4) { assertEquals(a.readTurn(ai), b.readTurn(bAi)) }

        val turn = a.engine.state.turn - 1
        val pressTurn = a.narrative.entries.last { it.kind == NarrativeKind.PRESS && it.source == NarrativeSource.AI }.turn
        assertNotNull(a.reportGeneratedContent(AiReportReason.OTHER, turn = pressTurn, kind = NarrativeKind.PRESS))
        assertEquals(AiContentKind.PRESS, repo.aiContentReports.list().first().contentKind)
        val advisorTurn = a.narrative.entries.last { it.kind == NarrativeKind.ADVISOR && it.source == NarrativeSource.AI }.turn
        assertNotNull(a.reportGeneratedContent(AiReportReason.OTHER, turn = advisorTurn, kind = NarrativeKind.ADVISOR))
        assertTrue(repo.aiContentReports.list().any { it.contentKind == AiContentKind.ADVISOR }, "turn $turn")
    }

    @Test
    fun narrationOffCallsNoModelAndEveryFeatureStillShowsTemplates() {
        val engine = DeskEngine()
        val ai = AiGameMaster(engine).apply { narrationModel = NarrationModel.NONE }
        val c = sessions.controller(ai = ai)
        c.startSession("KOR", gameSeed = 5L)
        val shown = (1..12).map { c.readTurn(ai) }
        assertEquals(0, engine.mock.callCount.get())
        assertTrue(shown.any { it.advisors.isNotEmpty() })
        for (s in shown) {
            val press = s.press as PressState
            assertTrue(press.articles.size in 2..3 && press.articles.none { it.isAiGenerated || it.editorial.isBlank() })
        }
        assertTrue(c.narrative.entries.filter { it.kind in DESK_KINDS }.all { it.source == NarrativeSource.TEMPLATE })
        assertEquals(0, c.narrative.missCount(NarrativeKind.PRESS), "narration off is not a budget miss")
    }

    @Test
    fun lowEndModeKeepsCastDialogueAndLettersOnTemplatesAndWritesOnlyEditorials() {
        val engine = DeskEngine()
        val ai = AiGameMaster(engine).apply { narrationModel = NarrationModel.QWEN2_5_0_5B }
        val c = sessions.controller(ai = ai)
        c.startSession("KOR", gameSeed = 6L)
        val shown = (1..12).map { c.readTurn(ai) }
        assertTrue(engine.prompts.none { "[ADVISOR]" in it || "[SCOOP]" in it || "[LETTER]" in it })
        assertTrue(engine.prompts.any { "[OUTLET]" in it }, "short editorials still run")
        val lines = shown.flatMap { it.advisors.filterIsInstance<AdvisorLineState>() }
        assertTrue(lines.isNotEmpty() && lines.none { it.isAiGenerated })
        val names = c.cast!!.ministers.map { it.displayName } + CastDynamics.poolNameForms()
        assertTrue(lines.all { l -> names.any { l.speaker.contains(it) } }, "template lines carry the minister's name")
    }

    @Test
    fun followedAndIgnoredAdviceMoveLoyaltyAndTheNextLineRecallsIt() {
        val c = sessions.controller(ai = AiGameMaster(com.ironmillennium.core.ai.engine.UnavailableLlmEngine()))
        c.startSession("KOR", gameSeed = 41L)
        fun autoTurn() {
            c.signBriefing()
            c.crisisState.value?.takeIf { !it.isResolved }?.let { m -> (m.choices.filter { it.isAffordable } + m.choices).first { c.selectCrisisChoice(it.choiceId) } }
            c.advanceTurn()
        }
        autoTurn()
        while (c.advice.size < 2 || c.engine.state.turn in 36..38) autoTurn()
        // Centrist ministers: the choice's leaning moves nobody, so only the advice deltas remain.
        val cast = c.cast!!
        c.replaceCastForTest(cast.copy(members = cast.members.map { if (it.role.isMinister) it.copy(leaning = Leaning.CENTRIST, loyalty = 60.0, loyaltyAnchor = 60.0) else it }))
        c.signBriefing()
        val followed = c.advice.first { c.selectCrisisChoice(it.choiceId) }
        val ignored = c.advice.filter { it.choiceId != followed.choiceId }.map { it.member.id }
        val turn = c.engine.state.turn
        c.advanceTurn()
        val rules = requireNotNull(com.ironmillennium.core.engine.cast.CastRules.CURRENT).loyalty
        fun after(delta: Double) = (60.0 + delta).let { it + rules.reversion * (60.0 - it) }
        val now = c.cast!!.members.associateBy { it.id }
        assertEquals(after(rules.adviceFollowed), now.getValue(followed.member.id).loyalty, 0.006)
        assertEquals(AdviceRecord(turn, true), now.getValue(followed.member.id).lastAdvice)
        for (id in ignored) {
            assertEquals(after(rules.adviceIgnored), now.getValue(id).loyalty, 0.006)
            assertEquals(AdviceRecord(turn, false), now.getValue(id).lastAdvice)
        }

        val lines = requireNotNull(NarrativeDeskData.CURRENT.advisors)
        var guard = 0
        while (guard++ < 60) {
            c.signBriefing()
            val line = c.crisisState.value?.advisors.orEmpty().zip(c.advice).firstOrNull { (_, a) -> a.member.id in ignored + followed.member.id }
            if (line != null) {
                val (shown, a) = line
                val expected = if (a.member.id == followed.member.id) lines.followedLine else lines.ignoredLine
                assertTrue(shown.text.startsWith(expected), shown.text)
                return
            }
            autoTurn()
        }
        error("no later debate by the same ministers")
    }

    @Test
    fun aWarWarningBecomesTheRivalLeadersTemplateLetterInTheCampaignAndAModelLetterInTheExtendedEra() {
        val engine = DeskEngine()
        val ai = AiGameMaster(engine)
        val c = sessions.controller(ai = ai)
        c.startSession("KOR", gameSeed = 9L)
        repeat(3) { c.readTurn(ai) }
        fun scriptWarning(): NationId {
            val kor = NationId.KOR
            val world = c.worldState
            val rival = requireNotNull(world.rivalOf(kor))
            c.turnEngine.worldState = world.copy(
                playerWarCrisisTurns = 0,
                relations = world.relations + mapOf((rival to kor) to -95.0, (kor to rival) to -95.0)
            )
            return rival
        }
        val rival = scriptWarning()
        c.readTurn(ai)
        assertTrue(c.briefingState.value.previousTurnAudit.contains("정상 서한 도착"), c.briefingState.value.previousTurnAudit)
        val letter = c.letters().letters.first { it.action == "전쟁 경고" }
        assertTrue(letter.sender.startsWith("${rival.displayName} 지도자"))
        assertFalse(letter.isAiGenerated, "a real campaign leader's letter is a template")
        assertTrue(engine.prompts.none { "[LETTER]" in it })

        while (c.engine.state.turn <= 122) c.readTurn(ai)
        check(c.activeWarTarget == null)
        val extendedRival = scriptWarning()
        val sender = requireNotNull(c.worldState.leaders[extendedRival])
        assertTrue(LeaderProfileCatalog.PROFILES.none { it.name == sender }, "the extended rival leader is fictional")
        c.readTurn(ai)
        assertTrue(ai.awaitIdle(5_000))
        val modelLetter = c.letters().letters.first { it.action == "전쟁 경고" }
        assertTrue(modelLetter.isAiGenerated, modelLetter.toString())
        assertNotNull(c.reportGeneratedContent(AiReportReason.OTHER, turn = c.engine.state.turn, kind = NarrativeKind.LETTER))
        assertEquals(AiContentKind.LETTER, c.gameStateRepository.aiContentReports.list().first().contentKind)
    }

    @Test
    fun deskTemplatesNameNoRealPersonAndNoRealOutlet() {
        fun squash(s: String) = s.filterNot(Char::isWhitespace).lowercase()
        val dir = listOf("data/narrative", "../data/narrative", "../../data/narrative").map(::File).first { it.isDirectory }
        val texts = listOf("press.json", "advisors.json", "letters.json").map { squash(File(dir, it).readText()) }
        val real = LeaderProfileCatalog.PROFILES.flatMap { CastDynamics.nameForms(it.name) } +
            LeaderSuccession.RULES.values.flatMap { it.names + it.castNames }.flatMap(CastDynamics::nameForms)
        for (name in real.filter { it.length >= 2 }) assertTrue(texts.none { squash(name) in it }, name)
        for (outlet in REAL_OUTLETS) assertTrue(texts.none { squash(outlet) in it }, outlet)
        val data = NarrativeDeskData.CURRENT
        assertTrue(data.failures.isEmpty(), data.failures.toString())
        assertEquals(Leaning.entries.toSet(), data.press!!.outlets.map { it.leaning }.toSet())
    }

    @Test
    fun missingDeskDataTurnsTheFeaturesOffWithoutBreakingTheTurn(@org.junit.jupiter.api.io.TempDir dir: File) {
        val data = NarrativeDeskData.load(dir.resolve("none"))
        // The search falls back to the repository's data, so a broken file in the override directory is what turns a feature off.
        File(dir, "press.json").writeText("{ \"outlets\": [", Charsets.UTF_8)
        val broken = NarrativeDeskData.load(dir)
        assertTrue(broken.press == null && "press.json" in broken.failures, broken.failures.toString())
        assertNotNull(broken.advisors)
        assertNotNull(data.press)
    }

    companion object {
        private val DESK_KINDS = setOf(NarrativeKind.ADVISOR, NarrativeKind.PRESS, NarrativeKind.LETTER)

        /** Major real outlets (Korean and foreign) that must never be a fictional outlet's name. */
        private val REAL_OUTLETS = listOf(
            "조선일보", "중앙일보", "동아일보", "한겨레", "경향신문", "한국일보", "매일경제", "한국경제", "서울신문", "국민일보", "문화일보",
            "세계일보", "연합뉴스", "뉴시스", "뉴스1", "오마이뉴스", "프레시안", "KBS", "MBC", "SBS", "JTBC", "YTN", "MBN", "채널A", "TV조선",
            "New York Times", "Washington Post", "Wall Street Journal", "CNN", "BBC", "Fox News", "Guardian", "Reuters", "Bloomberg",
            "Financial Times", "Le Monde", "Figaro", "Spiegel", "Al Jazeera", "인민일보", "환구시보", "신화통신", "Xinhua", "아사히", "요미우리",
            "닛케이", "NHK", "Asahi", "Yomiuri", "Nikkei", "타스", "TASS", "Pravda", "프라우다"
        )
    }
}
