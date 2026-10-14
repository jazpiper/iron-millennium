package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.SamplingParams
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.narrative.GenerationRequest
import com.ironmillennium.core.ai.narrative.Narration
import com.ironmillennium.core.ai.narrative.NarrativeEntry
import com.ironmillennium.core.ai.narrative.NarrativeGenerator
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativeSource
import com.ironmillennium.core.ai.narrative.NarrativeStore
import com.ironmillennium.core.ai.narrative.narrativeSeed
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.pregen.Briefing
import com.ironmillennium.core.ai.pregen.Candidate
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.prompt.PromptEra
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AiContentKind
import com.ironmillennium.core.database.model.AiContentReport
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.AiContentReportRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.UnitRegistry
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.Visibility
import com.ironmillennium.core.engine.world.WorldPhaseResult
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.ui.model.BriefingReportState
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.SessionState
import com.ironmillennium.core.ui.model.TurnClock
import com.ironmillennium.core.ui.wireframe.BriefingReportPresenter

/**
 * A one-line text written once and kept in the store (N2): stored at ([turn], [kind], [key]), [template] if the model misses.
 * A [templateOnly] item never reaches the model or the budget (low-end cast dialogue, real-leader letters, headlines).
 * Model text must also avoid the [denied] names, and with [noDigits] any digit at all (era chapters, N6).
 */
data class NarrationItem(
    val kind: NarrativeKind,
    val turn: Int,
    val key: String,
    val prompt: PromptParts,
    val template: String,
    val maxTokens: Int,
    val maxChars: Int,
    val templateOnly: Boolean = false,
    val denied: Set<String> = emptySet(),
    val noDigits: Boolean = false
)

/**
 * Glue between the session and the on-device AI Game Master: persona selection, budget-gated speculative next-turn
 * briefings keyed by crisis choice, AI-or-template briefing assembly, and the [NarrativeStore] of displayed AI text
 * (replayed after load, read by reports).
 */
class AiBriefingCoordinator(private val aiGameMaster: AiGameMaster, private val engineMode: String) {

    private data class AiContent(val turn: Int, val kind: AiContentKind, val text: String)

    /** A narration item handed to the generator at [turn]; [rejected] = refused by the turn's budget (a miss when settled). */
    private data class Requested(val turn: Int, val rejected: Boolean)

    private val requested = HashMap<Pair<NarrativeKind, String>, Requested>()

    private var speculationTurn = -1
    private var speculatedCandidates: Map<String, Candidate> = emptyMap()
    private var resolvedChoiceId: String? = null
    /** Turn whose briefing the budget rejected; counted when that turn is shown, so a load that re-speculates can't recount. */
    private var budgetMissTurn = -1
    /** Command feedback is FOREGROUND text outside the store; kept in memory only, as before N1. */
    private var lastCommandFeedback: AiContent? = null

    /** Displayed AI text of this session; in-flight speculative output is never in it. */
    var narrative: NarrativeStore = NarrativeStore.EMPTY
        private set

    fun reset() {
        speculationTurn = -1
        speculatedCandidates = emptyMap()
        resolvedChoiceId = null
        budgetMissTurn = -1
        lastCommandFeedback = null
        narrative = NarrativeStore.EMPTY
        requested.clear()
        aiGameMaster.narrative.invalidate()
    }

    /** Low-end mode (§7 risk): the 0.5B model or a degraded thermal level writes no cast dialogue or letters. */
    val lowEndNarration: Boolean
        get() = aiGameMaster.narrationModel == NarrationModel.QWEN2_5_0_5B || aiGameMaster.thermalLevel.degraded

    /** The stored text of ([kind], [key]) whatever its turn (a returning cast member keeps their background). */
    fun stored(kind: NarrativeKind, key: String): NarrativeEntry? = narrative.entries.lastOrNull { it.kind == kind && it.key == key }

    /**
     * Queues the unstored, not yet requested [items] for the window of [turn], after the briefing in the turn's budget
     * ([GenerationBudget][com.ironmillennium.core.ai.narrative.GenerationBudget] admits in kind priority order). Without
     * [briefing] (a halted session's result screen) the window has no briefing to make room for. A [chapterTurn] admits and
     * runs era paragraphs ahead of chronicle lines and cast backgrounds ([NarrativeKind.CHAPTER_TURN_ORDER]).
     */
    fun requestNarration(turn: Int, items: List<NarrationItem>, gameSeed: Long, briefing: Boolean = true, chapterTurn: Boolean = false) {
        val order = if (chapterTurn) NarrativeKind.CHAPTER_TURN_ORDER else NarrativeKind.entries
        val (fixed, open) = items.filter { stored(it.kind, it.key) == null && (it.kind to it.key) !in requested }
            .sortedBy { order.indexOf(it.kind) }
            .partition { it.templateOnly }
        fixed.forEach { requested[it.kind to it.key] = Requested(turn, rejected = false) }
        if (open.isEmpty()) return
        val briefingRequests = if (briefing) listOf(aiGameMaster.briefingRequest) else emptyList()
        val admission = aiGameMaster.admit(briefingRequests + open.map { GenerationRequest(it.kind, it.maxTokens) }, order)
        val left = admission.admitted.groupingBy { it }.eachCount().toMutableMap()
        if (briefing) left[NarrativeKind.BRIEFING] = (left[NarrativeKind.BRIEFING] ?: 0) - 1
        for (item in open) {
            val admitted = (left[item.kind] ?: 0) > 0
            if (admitted) {
                left[item.kind] = left.getValue(item.kind) - 1
                val sampling = SamplingParams(maxTokens = item.maxTokens, seed = narrativeSeed(gameSeed, item.turn, item.kind, item.key))
                aiGameMaster.narrative.request(NarrativeGenerator.Key(turn, item.kind, item.key), item.prompt, sampling, item.kind.schedulerPriority(order))
            }
            // NONE never calls the model and, as for the briefing, is not counted as a miss.
            requested[item.kind to item.key] = Requested(turn, rejected = !admitted && aiGameMaster.narrationModel != NarrationModel.NONE)
        }
    }

    /**
     * Stores every requested, still unstored item once: the validated model line if it arrived, else the template. From
     * then on the stored text is final (never regenerated, also after a load); a job still running is cancelled, so it
     * holds no generator slot or lane time in the next window (the T120 chapter at "continue").
     */
    fun settleNarration(items: List<NarrationItem>) {
        val added = mutableListOf<NarrativeEntry>()
        for (item in items) {
            val request = requested.remove(item.kind to item.key) ?: continue
            val key = NarrativeGenerator.Key(request.turn, item.kind, item.key)
            val generated = if (request.rejected) null else aiGameMaster.narrative.acquire(key, item.template) as? Narration.Generated
            aiGameMaster.narrative.release(key)
            if (stored(item.kind, item.key) != null) continue
            if (request.rejected) narrative = narrative.recordMiss(item.kind)
            val line = generated?.let { aiGameMaster.validLine(it.text, item.maxChars, item.denied) }?.takeIf { !item.noDigits || it.none(Char::isDigit) }
            added += NarrativeEntry(item.turn, item.kind, item.key, line ?: item.template, if (line != null) NarrativeSource.AI else NarrativeSource.TEMPLATE)
        }
        if (added.isNotEmpty()) narrative = narrative.put(added)
    }

    /** [settleNarration] for the items whose job has ended; one the model is still [writing] stays open. */
    fun settleReady(items: List<NarrationItem>) {
        settleNarration(items.filterNot(::writing))
    }

    /** Requested, unstored and still generating (shown as being written, not as its template). */
    fun writing(item: NarrationItem): Boolean {
        val request = requested[item.kind to item.key]?.takeIf { !it.rejected } ?: return false
        val narration = aiGameMaster.narrative.acquire(NarrativeGenerator.Key(request.turn, item.kind, item.key), item.template)
        return (narration as? Narration.Fallback)?.reason == MissReason.IN_FLIGHT
    }

    /** Drops stored backgrounds of members no longer kept ([keys] = current and kept former members). */
    fun retainCast(keys: Set<String>) {
        narrative = narrative.retain(NarrativeKind.CAST, keys)
    }

    /** The validator's fictional pool and the names model text may use from it. */
    fun syncCastNames(pool: Set<String>, allowed: Set<String>) {
        aiGameMaster.castNamePool = pool
        aiGameMaster.castNames = allowed
    }

    /** Installs a loaded session's store (after [reset]). */
    fun restore(store: NarrativeStore) {
        narrative = store
    }

    /**
     * Picks the stable prompt prefix for the session phase (the AI side only re-primes on an actual change) and,
     * in the extended reign, denies catalog leader names no longer in office so a fictional successor is never
     * narrated as the real person.
     */
    fun syncEra(session: SessionState, world: WorldState) {
        val extended = session.phase == SessionPhase.EXTENDED
        aiGameMaster.promptEra = if (extended) PromptEra.EXTENDED else PromptEra.CAMPAIGN
        aiGameMaster.deniedNames = if (extended) deniedLeaderNames(world.leaders.values.toSet()) else emptySet()
    }

    fun adaptPersona(
        engine: IronMillenniumEngine,
        defcon: Int,
        event: HistoricalEvent?,
        techFocusActive: Boolean,
        governmentIdeology: Double = 0.5
    ): AiPersona {
        val state = engine.state
        return aiGameMaster.adaptPersona(
            PersonaMetrics(
                tensionIndex = tensionIndex(engine),
                debtToGdpRatio = if (state.gdp > 0) state.debt / state.gdp else 0.0,
                isAtWar = state.isAtWar,
                defcon = defcon,
                stability = state.stability,
                publicOpinion = state.publicOpinion,
                hasDisaster = event?.isBlackSwan == true,
                techFocusActive = techFocusActive,
                governmentIdeology = governmentIdeology
            )
        )
    }

    /**
     * The briefing for [turn]: the stored AI briefing if this turn already showed one, else the validated pre-generated
     * report of the resolved choice (stored the moment it is shown), else the template. [handoverNews] (session-written,
     * never model text) is added to the world news on either path. A budget miss recorded for [turn] is counted here, once.
     */
    fun briefing(
        turn: Int,
        engine: IronMillenniumEngine,
        persona: AiPersona,
        templateHeadline: () -> String,
        lastWorldPhase: WorldPhaseResult?,
        lastActionSummary: String?,
        sealLabel: String,
        handoverNews: String? = null
    ): BriefingReportState {
        if (budgetMissTurn == turn) {
            narrative = narrative.recordMiss(NarrativeKind.BRIEFING)
            budgetMissTurn = -1
        }
        val generated = acquireGenerated(turn)
        if (generated != null && storedBriefing(turn) == null) record(turn, generated.report)
        // The first display reads the store too, so it is byte-identical to every replay.
        val report = storedBriefing(turn)
        if (report != null) {
            return BriefingReportPresenter.present(
                state = engine.state,
                report = if (handoverNews == null) report else report.copy(worldNews = "${report.worldNews}\n$handoverNews".trim()),
                persona = persona,
                lastActionSummary = lastActionSummary,
                isAiGenerated = true,
                sealLabel = sealLabel
            )
        }
        val news = listOfNotNull(templateHeadline(), handoverNews, worldNewsDigest(lastWorldPhase)).joinToString("\n")
        return BriefingReportPresenter.present(
            state = engine.state,
            report = null,
            persona = persona,
            scheduledEventNews = news,
            lastActionSummary = lastActionSummary,
            isAiGenerated = false,
            sealLabel = sealLabel
        )
    }

    /** The resolved choice's speculative briefing is served next turn and generated first if still queued. */
    fun choiceResolved(choiceId: String) {
        resolvedChoiceId = choiceId
        aiGameMaster.preGenQueue.prioritize(choiceId)
    }

    /**
     * Queues the next-turn briefing for [choice] of [event] only (ONDEVICE_RUNTIME_SPEC §4.1: one most likely
     * branch); nothing after the campaign's final turn, which may end at the scorecard. Another resolved choice
     * falls back to the template briefing. A briefing the turn's [GenerationBudget][com.ironmillennium.core.ai.narrative.GenerationBudget]
     * rejects is never queued and counts as a local miss when the next turn is shown (not with narration off).
     */
    fun speculate(
        turn: Int,
        event: HistoricalEvent?,
        choice: EventChoice?,
        engine: IronMillenniumEngine,
        session: SessionState,
        world: WorldState,
        lastWorldPhase: WorldPhaseResult?,
        gameSeed: Long,
        cast: List<String> = emptyList(),
        memory: List<String> = emptyList()
    ) {
        val campaignFinalTurn = session.phase == SessionPhase.CAMPAIGN && turn >= TurnClock.CAMPAIGN_TURNS
        if (event == null || choice == null || campaignFinalTurn) return
        if (NarrativeKind.BRIEFING !in aiGameMaster.admit(listOf(aiGameMaster.briefingRequest)).admitted) {
            if (aiGameMaster.narrationModel != NarrationModel.NONE) budgetMissTurn = turn + 1
            return
        }
        val nextTurn = turn + 1
        val snapshot = promptSnapshot(nextTurn, choice.label, event.isBlackSwan, engine, session, world)
        val candidate = Candidate(
            choice.choiceId,
            aiGameMaster.buildTurnPrompt(snapshot, lastWorldPhase?.worldDigest, cast, memory).parts,
            seed = narrativeSeed(gameSeed, nextTurn, NarrativeKind.BRIEFING)
        )
        aiGameMaster.speculate(nextTurn, listOf(candidate))
        speculationTurn = nextTurn
        speculatedCandidates = mapOf(candidate.choiceId to candidate)
    }

    /** Records model-written command feedback shown on [turn] as reportable AI content. */
    fun commandFeedbackShown(turn: Int, text: String) {
        lastCommandFeedback = AiContent(turn, AiContentKind.COMMAND_FEEDBACK, text)
    }

    /**
     * Reports stored AI text: the (turn, kind) group when [turn] is given, else the most recent AI text shown (command
     * feedback of the same or a later turn wins over the stored group). Null when there is nothing to report.
     */
    fun report(
        repository: AiContentReportRepository,
        slotId: Int,
        reason: AiReportReason,
        note: String?,
        turn: Int? = null,
        kind: NarrativeKind = NarrativeKind.BRIEFING
    ): Long? {
        val content = (if (turn != null) storedContent(narrative.group(turn, kind)) else latestContent()) ?: return null
        return repository.submit(
            AiContentReport(
                slotId = slotId,
                turnNumber = content.turn,
                contentKind = content.kind,
                contentExcerpt = content.text,
                reason = reason,
                userNote = note?.takeIf { it.isNotBlank() },
                engineMode = engineMode
            )
        )
    }

    private fun latestContent(): AiContent? {
        val stored = storedContent(narrative.lastAiGroup())
        val command = lastCommandFeedback
        return if (command != null && (stored == null || command.turn >= stored.turn)) command else stored
    }

    private fun storedContent(group: List<NarrativeEntry>): AiContent? {
        val ai = group.filter { it.source == NarrativeSource.AI }
        val first = ai.firstOrNull() ?: return null
        return AiContent(first.turn, contentKind(first.kind), ai.joinToString("\n") { it.text })
    }

    /** Stores the shown parts of [report]; a report with no text at all is not AI content and stays a template turn. */
    private fun record(turn: Int, report: TurnNarrativeReport) {
        val parts = listOf(NEWS_KEY to report.worldNews, EVALUATION_KEY to report.previousTurnEvaluation, ALERT_KEY to report.betrayalAlert.orEmpty())
            .filter { (_, text) -> text.isNotBlank() }
        if (parts.isNotEmpty()) narrative = narrative.put(parts.map { (key, text) -> NarrativeEntry(turn, NarrativeKind.BRIEFING, key, text, NarrativeSource.AI) })
    }

    private fun storedBriefing(turn: Int): TurnNarrativeReport? {
        val parts = narrative.group(turn, NarrativeKind.BRIEFING).filter { it.source == NarrativeSource.AI }.associate { it.key to it.text }
        if (parts.isEmpty()) return null
        return TurnNarrativeReport(
            worldNews = parts[NEWS_KEY].orEmpty(),
            previousTurnEvaluation = parts[EVALUATION_KEY].orEmpty(),
            betrayalAlert = parts[ALERT_KEY]
        )
    }

    private fun acquireGenerated(turn: Int): Briefing.Generated? {
        val candidate = resolvedChoiceId?.let { speculatedCandidates[it] }
        val briefing = if (speculationTurn == turn && candidate != null) aiGameMaster.briefing(turn, candidate) else null
        speculatedCandidates = emptyMap()
        speculationTurn = -1
        resolvedChoiceId = null
        return briefing as? Briefing.Generated
    }

    /** Public world-digest records and the player's order feedback of the last world phase. */
    private fun worldNewsDigest(phase: WorldPhaseResult?): String? {
        if (phase == null) return null
        val records = phase.worldDigest.records
            .filter { it.visibility != Visibility.SECRET }
            .take(3)
            .map { r ->
                if (r.actionType == "LEADER_CHANGE") "• ${r.actor} 지도자 교체: ${r.leader} (${r.justification})"
                else "• ${r.actor} ${r.actionType}${r.target?.let { " → $it" } ?: ""}"
            }
        val feedback = phase.playerFeedbackMessages.take(3).map { "• $it" }
        val lines = records + feedback
        return if (lines.isEmpty()) null else "[국제 동향]\n" + lines.joinToString("\n")
    }

    private fun promptSnapshot(
        turn: Int,
        lastOrder: String,
        blackSwan: Boolean,
        engine: IronMillenniumEngine,
        session: SessionState,
        world: WorldState
    ): PromptStateSnapshot {
        val s = engine.state
        val last = engine.history.lastOrNull()
        val player = NationId.fromString(session.playerNationId) ?: NationId.KOR
        fun count(category: String) = s.forces.entries.sumOf { (code, n) ->
            if (UnitRegistry.REGISTRY[code]?.category == category) n else 0
        }
        return PromptStateSnapshot(
            year = TurnClock.year(turn),
            month = TurnClock.month(turn),
            turnNumber = turn,
            nationId = session.playerNationId,
            leaderName = session.playerLeaderName,
            moneyBillions = s.money / 1e9,
            monthlyIncomeBillions = (last?.taxRevenue ?: 0.0) / 1e9,
            politicalPower = s.politicalPower.toInt(),
            oilStockpile = (s.stockpiles["oil"] ?: 0.0).toInt(),
            steelStockpile = (s.stockpiles["steel"] ?: 0.0).toInt(),
            elecStockpile = (s.stockpiles["electronics"] ?: 0.0).toInt(),
            gdpGrowthPercent = (last?.annualizedGrowth ?: s.baseGrowth) * 100.0,
            inflationPercent = s.inflation * 100.0,
            unemploymentPercent = s.unemployment,
            tradeBalanceBillions = (s.baseTradeBalanceMonthly + s.bonusTradeMonthly) / 1e9,
            armyDivisions = count("Land"),
            navyFleets = count("Sea"),
            airWings = count("Air"),
            specialBrigades = count("Asymmetric"),
            supplyPercent = s.supplyLevel.toInt(),
            stabilityPercent = s.stability.toInt(),
            approvalPercent = s.publicOpinion.toInt(),
            oppositionPercent = (100 - s.publicOpinion.toInt()).coerceIn(0, 100),
            policyFocus = "",
            diplomaticRelations = (NationId.MAJOR_NATIONS.take(5) + NationId.PRK).filter { it != player }
                .associate { it.name to world.getRelation(player, it).toInt() },
            lastPlayerOrder = lastOrder,
            isBlackSwanTriggered = blackSwan,
            debtToGdpRatio = if (s.gdp > 0) s.debt / s.gdp else 0.0,
            forexBillions = s.money / 1e9
        )
    }

    /** 0..100 tension: 100 at war, otherwise last month's coercion probability. */
    private fun tensionIndex(engine: IronMillenniumEngine): Double {
        if (engine.state.isAtWar) return 100.0
        val coercion = engine.history.lastOrNull()?.coercionProbability ?: 0.3
        return (coercion * 100.0).coerceIn(0.0, 100.0)
    }

    companion object {
        private const val NEWS_KEY = "news"
        private const val EVALUATION_KEY = "evaluation"
        private const val ALERT_KEY = "alert"

        /** Report surface of a stored narrative kind; the briefing keeps its pre-N1 WORLD_NEWS kind. */
        fun contentKind(kind: NarrativeKind): AiContentKind = when (kind) {
            NarrativeKind.BRIEFING -> AiContentKind.WORLD_NEWS
            NarrativeKind.ADVISOR -> AiContentKind.ADVISOR
            NarrativeKind.PRESS -> AiContentKind.PRESS
            NarrativeKind.LETTER -> AiContentKind.LETTER
            NarrativeKind.CHRONICLE, NarrativeKind.ERA -> AiContentKind.CHRONICLE
            NarrativeKind.CAST -> AiContentKind.CAST
        }

        /**
         * Both halves of every "한글 (Latin)" catalog leader name except leaders still in office ([inOffice] holds world-state
         * leader names). The player's nation is not exempt: its leader is fictional from "continue" on (POLITICS_PLAN P2).
         */
        fun deniedLeaderNames(inOffice: Set<String>): Set<String> =
            LeaderProfileCatalog.PROFILES.asSequence()
                .filter { it.name !in inOffice }
                .flatMap { nameForms(it.name) }
                .toSet()

        private fun nameForms(name: String): List<String> {
            val open = name.indexOf('(')
            if (open < 0) return listOf(name.trim()).filter { it.isNotEmpty() }
            return listOf(name.substring(0, open), name.substring(open + 1).substringBefore(')'))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }
    }
}
