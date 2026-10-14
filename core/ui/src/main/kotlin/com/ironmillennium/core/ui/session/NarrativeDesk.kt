package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativePrompts
import com.ironmillennium.core.ai.narrative.NarrativeSource
import com.ironmillennium.core.engine.cast.Cast
import com.ironmillennium.core.engine.cast.CastMember
import com.ironmillennium.core.engine.cast.CastRole
import com.ironmillennium.core.engine.cast.CastRules
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.TurnEngineResult
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticMessage
import com.ironmillennium.core.engine.world.diplomacy.PlayerDiplomacyRules
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.ui.model.AdvisorLineState
import com.ironmillennium.core.ui.model.ChronicleRecord
import com.ironmillennium.core.ui.model.ChronicleType
import com.ironmillennium.core.ui.model.CrisisModalState
import com.ironmillennium.core.ui.model.LetterState
import com.ironmillennium.core.ui.model.LettersState
import com.ironmillennium.core.ui.model.PressArticleState
import com.ironmillennium.core.ui.model.PressState
import com.ironmillennium.core.ui.model.TurnClock
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** The completed turn's crisis decision as the press judges it. */
data class DeskDecision(val title: String, val choice: String, val leaning: Leaning)

/** The month's lead: [subject] goes into template headlines, [news] into the editorial prompt. */
data class PressTopic(val kind: TopicKind, val subject: String, val news: String, val choice: String? = null, val leaning: Leaning? = null)

/**
 * A world-AI action on the player delivered as [sender]'s letter; [action] keys `letters.json` actions. With [accepted] set
 * it is the answer to the player's message instead (N5): [action] names the [DiplomaticMessage].
 */
data class LetterFact(val nation: NationId, val sender: String, val action: String, val accepted: Boolean? = null)

/** What a completed turn leaves for [turn]'s press and letters (persisted as `session_extras_json.desk`). Null [topic]: economy. */
data class DeskFacts(val turn: Int, val topic: PressTopic?, val governmentLeaning: Leaning, val letters: List<LetterFact>)

/** A minister backing one choice of the turn's crisis. */
data class Advice(val member: CastMember, val choiceId: String, val optionKey: String, val choice: String)

/**
 * The press (NARRATIVE_PLAN §3.4), the advisor debate (§3.5) and summit letters (§3.6). Facts are captured at the end of
 * a turn; at the next turn's start [plan] turns them into narration items (templates first, model lines where allowed),
 * and the first display (or the turn's end) settles each item into the store, which every later display reads.
 */
class NarrativeDesk(private val briefings: AiBriefingCoordinator) {

    var facts: DeskFacts? = null
        private set

    /** This turn's advice, read by the cast step (loyalty) when the turn ends. */
    var advice: List<Advice> = emptyList()
        private set

    private data class Article(val outlet: Outlet, val headline: NarrationItem, val editorial: NarrationItem, val exclusive: Boolean)

    private data class Letter(val sender: String, val title: String, val action: String, val body: NarrationItem)

    /** The facts the current [plan] used (persisted, so a finished save shows its last month again). */
    var shown: DeskFacts? = null
        private set

    /** Choice ids this turn's debate may back: affordable when the crisis was first shown (persisted with the turn's crisis). */
    var advisable: Set<String> = emptySet()
        private set

    /** Backed choice ids the player could no longer afford when choosing: their ministers are neither followed nor ignored. */
    var excused: Set<String> = emptySet()
        private set

    /** Why this turn's crisis has no debate although it would hold one (advisors.json missing or unreadable). */
    var advisorsUnavailable: String? = null
        private set

    private var adviceTurn = -1
    private var advisorItems: List<NarrationItem> = emptyList()
    private var planTurn = -1
    private var poll: String? = null
    private var articles: List<Article> = emptyList()
    private var letters: List<Letter> = emptyList()
    /** A finished save's last month: nothing is requested, only stored texts show. */
    private var archived = false

    private val data: NarrativeDeskData get() = NarrativeDeskData.CURRENT

    fun reset() {
        facts = null
        shown = null
        advice = emptyList()
        advisable = emptySet()
        excused = emptySet()
        advisorsUnavailable = null
        adviceTurn = -1
        advisorItems = emptyList()
        planTurn = -1
        poll = null
        articles = emptyList()
        letters = emptyList()
        archived = false
    }

    /** A loaded session's facts (after [reset]); null in saves before N4, whose next press leads with the economy. */
    fun restore(saved: DeskFacts?, savedShown: DeskFacts?) {
        reset()
        facts = saved
        shown = savedShown
    }

    /**
     * Successors take office before T121 (POLITICS_PLAN §6): a pending letter keeps its action but comes from the nation's
     * current leader, and is dropped when the nation has none.
     */
    fun reseatSenders(leaders: Map<NationId, String>) {
        val f = facts ?: return
        facts = f.copy(letters = f.letters.mapNotNull { l -> leaders[l.nation]?.let { l.copy(sender = it) } })
    }

    // ---- Advisor debate ----

    /**
     * Picks up to 2-3 ministers for [modal]'s crisis: the domain minister first, then contrasting leanings by influence. Each
     * backs a different advisable choice, the closest to their leaning ([CrisisDirector.choiceLeaning]); fewer advisable
     * choices, fewer speakers. [saved] is a loaded turn's advisable set. No debate for the regime crisis.
     */
    fun advise(turn: Int, modal: CrisisModalState?, cast: Cast?, gameSeed: Long, saved: TurnCrisis? = null) {
        adviceTurn = turn
        advice = emptyList()
        advisorItems = emptyList()
        advisorsUnavailable = null
        val kept = saved?.takeIf { it.turn == turn }
        excused = kept?.excused.orEmpty()
        if (modal == null || cast == null || modal.eventId == RegimeTransition.EVENT_ID || modal.choices.size < 2) {
            advisable = emptySet()
            return
        }
        // Any choice is taken when none is affordable (CrisisDirector.resolve), so then all are advisable.
        advisable = kept?.advisable ?: modal.choices.filter { it.isAffordable }.ifEmpty { modal.choices }.map { it.choiceId }.toSet()
        val lines = data.advisors
        if (lines == null) {
            advisorsUnavailable = data.failures["advisors.json"] ?: "참모 데이터 없음"
            return
        }
        val rules = CastRules.CURRENT ?: return
        fun owns(m: CastMember) = rules.role(m.role).categories.any { modal.category.contains(it) }
        val remaining = cast.ministers.sortedWith(compareBy({ !owns(it) }, { -it.influence }, { it.role.ordinal })).toMutableList()
        val open = modal.choices.filter { it.choiceId in advisable }.toMutableList()
        val count = minOf(lines.maxAdvisors, open.size, remaining.size)
        val picked = mutableListOf<CastMember>()
        while (picked.size < count) {
            val next = if (picked.isEmpty()) remaining.first()
            else remaining.minWith(compareBy({ m -> picked.any { it.leaning == m.leaning } }, { -it.influence }, { it.role.ordinal }))
            remaining.remove(next)
            picked += next
        }
        advice = picked.map { m ->
            val choice = open.minWith(compareBy { leaningDistance(m.leaning, CrisisDirector.choiceLeaning(it.rawModifiers)) })
            open.remove(choice)
            Advice(m, choice.choiceId, choice.optionKey, choice.label)
        }
        val rng = rng(gameSeed, STREAM_ADVISOR, turn)
        val lowEnd = briefings.lowEndNarration
        advisorItems = advice.map { a ->
            val m = a.member
            val reasons = lines.reasons.getValue(m.leaning)
            val template = (lines.forms[m.speech] ?: lines.defaultForm)
                .replace("{choice}", a.choice).replace("{reason}", reasons[rng.nextInt(reasons.size)])
            val prompt = NarrativePrompts.advisor(
                "${rules.role(m.role).short} ${m.displayName} ${m.leaning.labelKo}", rules.speechStyles[m.speech] ?: m.speech, modal.title, a.choice
            )
            NarrationItem(
                NarrativeKind.ADVISOR, turn, "t$turn.m${m.id}", prompt, template,
                NarrativePrompts.ADVISOR_MAX_TOKENS, NarrativePrompts.ADVISOR_MAX_CHARS, templateOnly = lowEnd
            )
        }
    }

    /** The player is choosing: backed choices outside [affordable] (ids) could not be followed, so their advice is excused. */
    fun choosing(affordable: Set<String>) {
        excused = advice.map { it.choiceId }.filter { it !in affordable }.toSet()
    }

    /**
     * Member id → whether [choiceId] (the choice taken on [turn]) is the one that member backed; empty without a choice.
     * Excused advice counts neither way.
     */
    fun adviceOutcome(turn: Int, choiceId: String?): Map<Int, Boolean> =
        if (choiceId == null || adviceTurn != turn) emptyMap()
        else advice.filter { it.choiceId == choiceId || it.choiceId !in excused }.associate { it.member.id to (it.choiceId == choiceId) }

    /**
     * The debate lines, all or none: [settle] stores the requested lines first (the modal is being opened). Each line opens
     * with the minister's record when they advised before ("지난번 제 조언을…"), read from the cast.
     */
    fun advisorLines(settle: Boolean): List<AdvisorLineState> {
        if (advisorItems.isEmpty()) return emptyList()
        if (settle) briefings.settleNarration(advisorItems)
        val lines = data.advisors ?: return emptyList()
        val rules = CastRules.CURRENT ?: return emptyList()
        return advice.zip(advisorItems).map { (a, item) ->
            val entry = briefings.stored(item.kind, item.key) ?: return emptyList()
            val record = a.member.lastAdvice?.let { "${if (it.followed) lines.followedLine else lines.ignoredLine} " }.orEmpty()
            AdvisorLineState("${rules.role(a.member.role).title} ${a.member.displayName}", a.optionKey, record + entry.text, entry.source == NarrativeSource.AI)
        }
    }

    // ---- Facts of a completed turn ----

    /** Records what [completedTurn] did for the next turn's press lead and letters. */
    fun capture(
        completedTurn: Int,
        records: List<ChronicleRecord>,
        decision: DeskDecision?,
        governmentLeaning: Leaning,
        result: TurnEngineResult,
        worldBefore: WorldState,
        worldAfter: WorldState,
        player: NationId,
        warEnded: NationId?,
        reply: LetterFact? = null
    ) {
        val turnRecords = records.filter { it.turn == completedTurn }
        fun record(vararg types: ChronicleType) = turnRecords.filter { it.type in types }.maxByOrNull { it.importance }
        val declared = result.declaredWar?.targetNationId?.let(NationId::fromString)
        val topic = when {
            declared != null -> PressTopic(TopicKind.WAR_START, declared.displayName, "${declared.displayName}과(와)의 전쟁 발발")
            warEnded != null -> PressTopic(TopicKind.WAR_END, warEnded.displayName, "${warEnded.displayName}과(와)의 전쟁 종결")
            else -> record(ChronicleType.GOVERNMENT, ChronicleType.ELECTION, ChronicleType.REGIME)?.let { PressTopic(TopicKind.GOVERNMENT, it.memo, it.body) }
                ?: decision?.let { PressTopic(TopicKind.DECISION, CastCoordinator.clip(it.title, 20), "${it.title}에서 '${it.choice}' 결정", it.choice, it.leaning) }
                ?: record(ChronicleType.CAST, ChronicleType.CABINET)?.let { PressTopic(TopicKind.CAST, it.memo, it.body) }
        }
        // The answer to the player's message arrives outside the world-AI letter cap, signed by whoever rules after the step
        // (a handover or election may have seated a successor); dropped when the nation has no leader.
        val answer = reply?.takeIf { data.letters != null }?.let { r -> worldAfter.leaders[r.nation]?.let { r.copy(sender = it) } }
        val letters = letterFacts(result, worldBefore, worldAfter, player, warEnded) + listOfNotNull(answer)
        facts = DeskFacts(completedTurn + 1, topic, governmentLeaning, letters)
    }

    private fun letterFacts(result: TurnEngineResult, before: WorldState, after: WorldState, player: NationId, warEnded: NationId?): List<LetterFact> {
        val letterData = data.letters ?: return emptyList()
        val coercion = result.snapshot.coercionEvent
        val found = buildList {
            result.declaredWar?.targetNationId?.let(NationId::fromString)?.let { add(it to "DECLARE_WAR") }
            warEnded?.let { add(it to "CEASEFIRE") }
            // The standoff's first month at the WAR_CRISIS line (§2.9): the rival's warning.
            if (after.playerWarCrisisTurns == 1) after.rivalOf(player)?.let { add(it to "WAR_CRISIS") }
            if (coercion.isNotEmpty()) {
                (if (coercion == "ALLIANCE_ABANDONMENT") before.mainAlly(player) else before.rivalOf(player))?.let { add(it to coercion) }
            }
            result.worldPhaseResult.executedActions
                .filter { it.target == player && it.actor != player && it.isSuccess && it.actor in NationId.MAJOR_NATIONS }
                .forEach { add(it.actor to it.actionKey.name) }
        }
        return found.mapNotNull { (nation, action) -> letterData.actions[action]?.let { Triple(nation, action, it.kind) } }
            .sortedBy { it.third.ordinal }
            .distinctBy { it.first }
            .mapNotNull { (nation, action, _) -> after.leaders[nation]?.let { LetterFact(nation, it, action) } }
            .take(letterData.maxLetters)
    }

    /** Briefing line announcing [turn]'s letters (the bodies are in the `letters` view). */
    fun notice(turn: Int): String? {
        val letterData = data.letters ?: return null
        val shown = facts?.takeIf { it.turn == turn }?.letters.orEmpty().mapNotNull { f ->
            if (f.accepted != null) "${senderLabel(f)}(${letterData.replies.title})"
            else letterData.actions[f.action]?.let { "${senderLabel(f)}(${letterData.kinds.getValue(it.kind).title})" }
        }
        return if (shown.isEmpty()) null else "- 정상 서한 도착: ${shown.joinToString(", ")}. 서한함에서 열람하십시오."
    }

    // ---- Turn plan: press and letters ----

    /**
     * Builds [turn]'s press and letters from the facts, the engine history ([history]: the last completed turns) and the
     * cast, and returns every narration item of the turn (advisor lines included) for one shared budget request.
     */
    fun plan(turn: Int, gameSeed: Long, cast: Cast?, history: List<TurnSnapshot>, playerName: String, governmentLeaning: Leaning, extended: Boolean): List<NarrationItem> {
        archived = false
        shown = facts?.takeIf { it.turn == turn }
        return build(turn, gameSeed, cast, history, playerName, governmentLeaning, extended)
    }

    /** A finished save: rebuilds its last played [turn] from the facts it showed, for display of the stored texts only. */
    fun archive(turn: Int, gameSeed: Long, cast: Cast?, history: List<TurnSnapshot>, playerName: String, governmentLeaning: Leaning, extended: Boolean) {
        build(turn, gameSeed, cast, history, playerName, governmentLeaning, extended)
        archived = true
    }

    private fun build(turn: Int, gameSeed: Long, cast: Cast?, history: List<TurnSnapshot>, playerName: String, governmentLeaning: Leaning, extended: Boolean): List<NarrationItem> {
        planTurn = turn
        val current = shown?.takeIf { it.turn == turn }
        poll = pollLine(history)
        articles = data.press?.let { pressPlan(it, turn, gameSeed, cast, history, current, current?.governmentLeaning ?: governmentLeaning) }.orEmpty()
        letters = data.letters?.let { letterPlan(it, turn, gameSeed, current?.letters.orEmpty(), playerName, extended) }.orEmpty()
        return items()
    }

    /** Settles every item of the turn (its end, or a save), so a later load shows the same text. */
    fun settleAll() {
        briefings.settleNarration(items())
    }

    /** The month's press, settled into the store on first display; an archived month without stored press shows "기록 없음". */
    fun press(): PressState {
        val date = TurnClock.dotted(planTurn.coerceAtLeast(1))
        if (data.press == null) return PressState(date, poll, emptyList(), unavailable = data.failures["press.json"] ?: "언론 데이터 없음")
        briefings.settleNarration(articles.flatMap { listOf(it.headline, it.editorial) })
        val articles = if (archived) articles.filter { briefings.stored(it.headline.kind, it.headline.key) != null } else articles
        if (articles.isEmpty()) return PressState(date, poll, emptyList(), unavailable = "기록 없음")
        return PressState(date, poll, articles.map { a ->
            val editorial = briefings.stored(a.editorial.kind, a.editorial.key)
            PressArticleState(
                outlet = a.outlet.name,
                leaning = a.outlet.leaning.labelKo,
                headline = text(a.headline),
                editorial = editorial?.text ?: a.editorial.template,
                isExclusive = a.exclusive,
                isAiGenerated = editorial?.source == NarrativeSource.AI
            )
        })
    }

    /** The month's letters, settled into the store on first display (an archived month shows its stored ones). */
    fun letters(): LettersState {
        val date = TurnClock.dotted(planTurn.coerceAtLeast(1))
        if (data.letters == null) return LettersState(date, emptyList(), unavailable = data.failures["letters.json"] ?: "서한 데이터 없음")
        briefings.settleNarration(letters.map { it.body })
        val letters = if (archived) letters.filter { briefings.stored(it.body.kind, it.body.key) != null } else letters
        return LettersState(date, letters.map { l ->
            val body = briefings.stored(l.body.kind, l.body.key)
            LetterState(l.sender, l.title, l.action, body?.text ?: l.body.template, body?.source == NarrativeSource.AI)
        })
    }

    private fun items(): List<NarrationItem> =
        advisorItems + articles.flatMap { listOf(it.headline, it.editorial) } + letters.map { it.body }

    private fun text(item: NarrationItem): String = briefings.stored(item.kind, item.key)?.text ?: item.template

    private fun pressPlan(
        press: PressData,
        turn: Int,
        gameSeed: Long,
        cast: Cast?,
        history: List<TurnSnapshot>,
        current: DeskFacts?,
        government: Leaning
    ): List<Article> {
        val rng = rng(gameSeed, STREAM_PRESS, turn)
        fun pick(leaning: Leaning) = press.outlets.filter { it.leaning == leaning }.let { it[rng.nextInt(it.size)] }
        val hawk = pick(Leaning.HAWKISH)
        val center = pick(Leaning.CENTRIST)
        val dove = pick(Leaning.DOVISH)
        var outlets = if (rng.nextDouble() < press.thirdOutletChance) listOf(hawk, center, dove) else listOf(hawk, dove)
        val scoopRoll = rng.nextDouble()
        val topic = current?.topic ?: economyTopic(history)
        val side = when (topic.kind) {
            TopicKind.DECISION -> topic.leaning
            TopicKind.WAR_START -> Leaning.HAWKISH
            TopicKind.WAR_END -> Leaning.DOVISH
            else -> government
        }
        val scoop = cast?.member(CastRole.REPORTER)?.takeIf { scoopRoll < press.exclusiveChance }?.let { exclusive(press, it, cast, rng) }
        if (scoop != null) outlets = outlets.map { if (it.leaning == scoop.home.leaning) scoop.home else it }.let { if (scoop.home in it) it else it + scoop.home }
        val lowEnd = briefings.lowEndNarration
        return outlets.map { outlet ->
            val stance = stance(outlet.leaning, side)
            val own = scoop?.takeIf { it.home == outlet }
            val headline = own?.headline ?: press.headlines.getValue(topic.kind).getValue(stance).let { it[rng.nextInt(it.size)] }
                .replace("{subject}", topic.subject).replace("{choice}", topic.choice.orEmpty())
            val editorial = own?.body?.replace("{outlet}", outlet.name) ?: press.editorials.getValue(outlet.leaning).getValue(stance).let { it[rng.nextInt(it.size)] }
            val news = own?.let { "${it.reporter.displayName} 기자 단독: ${it.headline.removePrefix("[단독] ")}" } ?: topic.news
            Article(
                outlet,
                NarrationItem(NarrativeKind.PRESS, turn, "t$turn.h.${outlet.id}", NO_PROMPT, headline, 0, 0, templateOnly = true),
                NarrationItem(
                    NarrativeKind.PRESS, turn, "t$turn.e.${outlet.id}", NarrativePrompts.press(outlet.name, outlet.tone, news, stance.labelKo, own != null),
                    editorial, NarrativePrompts.PRESS_MAX_TOKENS, NarrativePrompts.PRESS_MAX_CHARS, templateOnly = own != null && lowEnd
                ),
                exclusive = own != null
            )
        }
    }

    /** The reporter's exclusive for their [home] outlet: [headline] and [body] (template, `{outlet}` still open). */
    private data class Scoop(val reporter: CastMember, val home: Outlet, val headline: String, val body: String)

    /** The least loyal minister under the threshold is the story, else the opposition leader; the outlet follows the reporter's leaning. */
    private fun exclusive(press: PressData, reporter: CastMember, cast: Cast, rng: DeterministicRng): Scoop? {
        val rules = CastRules.CURRENT ?: return null
        val minister = cast.ministers.filter { it.loyalty < press.exclusiveLoyalty }.minByOrNull { it.loyalty }
        val target = minister ?: cast.member(CastRole.OPPOSITION) ?: return null
        val pool = if (minister != null) press.ministerExclusives else press.oppositionExclusives
        val headline = pool[rng.nextInt(pool.size)].replace("{title}", rules.role(target.role).title).replace("{name}", target.displayName)
        val body = press.exclusiveBodies[rng.nextInt(press.exclusiveBodies.size)].replace("{reporter}", reporter.displayName)
        val home = press.outlets.filter { it.leaning == reporter.leaning }.ifEmpty { press.outlets }.let { it[reporter.id % it.size] }
        return Scoop(reporter, home, headline, body)
    }

    private fun letterPlan(letterData: LetterData, turn: Int, gameSeed: Long, facts: List<LetterFact>, playerName: String, extended: Boolean): List<Letter> {
        val lowEnd = briefings.lowEndNarration
        return facts.mapNotNull { f ->
            if (f.accepted != null) return@mapNotNull replyLetter(letterData.replies, f, f.accepted, turn, gameSeed, playerName, extended, lowEnd)
            val action = letterData.actions[f.action] ?: return@mapNotNull null
            val kind = letterData.kinds.getValue(action.kind)
            val rng = rng(gameSeed, STREAM_LETTER, turn, f.nation.ordinal.toLong())
            val template = kind.bodies[rng.nextInt(kind.bodies.size)]
                .replace("{nation}", f.nation.displayName).replace("{player}", playerName).replace("{action}", action.label)
            // A real (catalog) leader is never voiced by the model; campaign leaders are all real.
            val real = !extended || LeaderProfileCatalog.PROFILES.any { it.name == f.sender }
            val prompt = if (real) NO_PROMPT else NarrativePrompts.letter("${f.nation.displayName} 지도자 ${display(f.sender)}", "$playerName 정부", action.label, kind.tone)
            Letter(
                senderLabel(f), kind.title, action.label,
                NarrationItem(
                    NarrativeKind.LETTER, turn, "t$turn.l.${f.nation.name}", prompt, template,
                    NarrativePrompts.LETTER_MAX_TOKENS, NarrativePrompts.LETTER_MAX_CHARS, templateOnly = real || lowEnd
                )
            )
        }
    }

    /** The answer to the player's message: the engine's outcome in the template and in the model prompt (fictional senders only). */
    private fun replyLetter(
        replies: ReplyData,
        f: LetterFact,
        accepted: Boolean,
        turn: Int,
        gameSeed: Long,
        playerName: String,
        extended: Boolean,
        lowEnd: Boolean
    ): Letter? {
        val message = DiplomaticMessage.parse(f.action) ?: return null
        val bodies = replies.bodies.getValue(message).getValue(accepted)
        val rng = rng(gameSeed, STREAM_REPLY, turn, f.nation.ordinal.toLong())
        val label = "${PlayerDiplomacyRules.CURRENT?.rule(message)?.label ?: message.name} ${replies.outcomes.getValue(accepted)}"
        val template = bodies[rng.nextInt(bodies.size)].replace("{nation}", f.nation.displayName).replace("{player}", playerName).replace("{action}", label)
        val real = !extended || LeaderProfileCatalog.PROFILES.any { it.name == f.sender }
        val prompt = if (real) NO_PROMPT
        else NarrativePrompts.letter("${f.nation.displayName} 지도자 ${display(f.sender)}", "$playerName 정부", label, replies.tones.getValue(accepted))
        return Letter(
            senderLabel(f), replies.title, label,
            NarrationItem(
                NarrativeKind.LETTER, turn, "t$turn.r.${f.nation.name}", prompt, template,
                NarrativePrompts.LETTER_MAX_TOKENS, NarrativePrompts.LETTER_MAX_CHARS, templateOnly = real || lowEnd
            )
        )
    }

    companion object {
        private const val DESK_STREAM_KEY = 0x4445534BL
        private const val STREAM_ADVISOR = 1L
        private const val STREAM_PRESS = 2L
        private const val STREAM_LETTER = 3L
        private const val STREAM_REPLY = 4L
        private val NO_PROMPT = PromptParts("", "")

        private fun rng(gameSeed: Long, stream: Long, turn: Int, vararg extra: Long): DeterministicRng =
            DeterministicRng.fromSeed(gameSeed, DESK_STREAM_KEY, stream, turn.toLong(), *extra)

        private fun display(name: String): String = name.substringBefore(" (").trim()

        private fun senderLabel(f: LetterFact): String = "${f.nation.displayName} 지도자 ${display(f.sender)}"

        /** 0 same side, 1 one side centrist, 2 opposite sides. */
        private fun leaningDistance(a: Leaning, b: Leaning): Int = when {
            a == b -> 0
            a == Leaning.CENTRIST || b == Leaning.CENTRIST -> 1
            else -> 2
        }

        fun stance(outlet: Leaning, side: Leaning?): Stance = when {
            side == null -> Stance.NEUTRAL
            outlet == side -> Stance.SUPPORT
            outlet == Leaning.CENTRIST || side == Leaning.CENTRIST -> Stance.NEUTRAL
            else -> Stance.CRITICAL
        }

        /** Engine values only, never model text: approval with its monthly change, stability and annual growth. */
        fun pollLine(history: List<TurnSnapshot>): String? {
            val last = history.lastOrNull() ?: return null
            val prev = history.getOrNull(history.size - 2)
            val delta = prev?.let { " (전월 대비 ${String.format(Locale.US, "%+.1f", last.publicOpinion - it.publicOpinion)})" }.orEmpty()
            return String.format(Locale.US, "여론조사 지지율 %.1f%%", last.publicOpinion) + delta +
                String.format(Locale.US, " · 안정도 %.1f · 성장률 %.1f%%", last.stability, last.annualizedGrowth * 100.0)
        }

        /** The lead when the month had no event: the economy and the approval trend, or the outlook before any turn. */
        fun economyTopic(history: List<TurnSnapshot>): PressTopic {
            val last = history.lastOrNull() ?: return PressTopic(TopicKind.OUTLOOK, "국정 전망", "새 정부의 국정 운영 첫 달")
            val change = history.getOrNull(history.size - 2)?.let { last.publicOpinion - it.publicOpinion } ?: 0.0
            val subject = when {
                last.annualizedGrowth < 0.0 -> "경기 침체"
                change <= -1.0 -> "지지율 하락세"
                change >= 1.0 -> "지지율 상승세"
                last.stability < 35.0 -> "흔들리는 민심"
                else -> "민심 관망세"
            }
            return PressTopic(TopicKind.ECONOMY, subject, "이달 정국: $subject")
        }

        fun encode(f: DeskFacts): JSONObject = JSONObject()
            .put("turn", f.turn)
            .put("government", f.governmentLeaning.name)
            .apply {
                f.topic?.let { t ->
                    put("topic", JSONObject().put("kind", t.kind.name).put("subject", t.subject).put("news", t.news)
                        .apply { t.choice?.let { put("choice", it) } }.apply { t.leaning?.let { put("leaning", it.name) } })
                }
            }
            .put("letters", JSONArray(f.letters.map { l ->
                JSONObject().put("nation", l.nation.name).put("sender", l.sender).put("action", l.action).apply { l.accepted?.let { put("accepted", it) } }
            }))

        /** Throws on a malformed object (the caller's per-field fallback names it); unreadable letters are skipped. */
        fun decode(o: JSONObject): DeskFacts {
            val topic = o.optJSONObject("topic")?.let { t ->
                PressTopic(
                    TopicKind.valueOf(t.getString("kind")), t.getString("subject"), t.getString("news"),
                    t.optString("choice").takeIf { t.has("choice") }, t.optString("leaning").takeIf { t.has("leaning") }?.let(Leaning::valueOf)
                )
            }
            val letters = o.optJSONArray("letters")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val l = a.optJSONObject(i) ?: return@mapNotNull null
                    val nation = NationId.fromString(l.optString("nation")) ?: return@mapNotNull null
                    LetterFact(
                        nation, l.optString("sender").takeIf(String::isNotBlank) ?: return@mapNotNull null, l.optString("action"),
                        if (l.has("accepted")) l.getBoolean("accepted") else null
                    )
                }
            }.orEmpty()
            return DeskFacts(o.getInt("turn"), topic, Leaning.valueOf(o.getString("government")), letters)
        }
    }
}
