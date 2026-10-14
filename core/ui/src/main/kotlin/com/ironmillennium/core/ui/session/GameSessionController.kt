package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativePolicy
import com.ironmillennium.core.ai.narrative.NarrativeStore
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.AiReportReason
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.model.SaveGameRecord
import com.ironmillennium.core.database.model.StateSerialization
import com.ironmillennium.core.database.model.TurnHistoryRecord
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.cast.Cast
import com.ironmillennium.core.engine.cast.CastDynamics
import com.ironmillennium.core.engine.cast.CastRole
import com.ironmillennium.core.engine.cast.CastTurnInput
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.model.WarTarget
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.policy.DefaultPolicy
import com.ironmillennium.core.engine.project.CanonicalNationalProject
import com.ironmillennium.core.engine.rules.DefconCalculator
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.CandidateAction
import com.ironmillennium.core.engine.world.DecisionSlot
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.PlayerOrders
import com.ironmillennium.core.engine.world.TurnEngine
import com.ironmillennium.core.engine.world.TurnEngineResult
import com.ironmillennium.core.engine.world.WorldAiEngine
import com.ironmillennium.core.engine.world.WorldPhaseResult
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.PlayerSuccession
import com.ironmillennium.core.engine.world.agent.PlayerSuccessionKind
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticActionCatalog
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.ui.audio.AudioEngineService
import com.ironmillennium.core.ui.audio.NoOpAudioEngineService
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.wireframe.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.random.Random

/** Result of a player action that can be refused; [message] is user-facing (Korean). */
data class ActionResult(val success: Boolean, val message: String)

/**
 * Interactive Game Session Controller and Presentation Orchestrator.
 * Drives the monthly turn loop (120-turn campaign, then the optional extended phase) through [TurnEngine] (domestic + world AI) and publishes the screen StateFlows.
 * Persistence, projects, crises, covert ops, research, AI briefings and audio are delegated to [SaveSlotService],
 * [NationalProjectManager], [CrisisDirector], [CovertOpsManager], [ResearchCoordinator], [AiBriefingCoordinator]
 * and [SessionAudioDirector]. Not thread-safe: call from one thread (or one coroutine context).
 */
class GameSessionController(
    engine: IronMillenniumEngine = IronMillenniumEngine(),
    val eventRepository: EventRepository = EventRepository(),
    val gameStateRepository: GameStateRepository = GameStateRepository(GameStateRepository.IN_MEMORY_URL),
    val aiGameMaster: AiGameMaster = AiGameMaster(MockLlmEngine()),
    val audioService: AudioEngineService = NoOpAudioEngineService()
) : SaveLoadControllerApi, AutoCloseable {

    companion object {
        const val MAX_CONCURRENT_PROJECTS = NationalProjectManager.MAX_CONCURRENT_PROJECTS
        /** Official score freeze point; the session phase decides whether turns continue past it. */
        const val CAMPAIGN_TURNS = TurnClock.CAMPAIGN_TURNS
        const val ENGINE_MODE = "SLM_FAST"

        /** Turns before a term end that count as an election year for the [CAST] block. */
        private const val ELECTION_YEAR_TURNS = 12

        /** Every fictional cast pool name form (N2), for the validator's off-cast rule. */
        private val CAST_NAME_POOL: Set<String> by lazy { CastDynamics.poolNameForms() }

        /** Turn reached after a commit → read-only act checkpoint slot. */
        val ACT_CHECKPOINTS: Map<Int, Int> = mapOf(37 to 11, 73 to 12, 105 to 13)
    }

    var engine: IronMillenniumEngine = engine
        private set

    var turnEngine: TurnEngine = newTurnEngine(engine, WorldState.initial(engine.state.turn), Random.nextLong())
        private set

    val gameSeed: Long get() = turnEngine.gameSeed
    val worldState: WorldState get() = turnEngine.worldState

    /** World phase of the most recently completed turn (null before the first turn of a session). */
    var lastWorldPhase: WorldPhaseResult? = null
        private set

    /** Diplomatic/covert orders queued for the next [advanceTurn]; reset after each step. */
    var pendingOrders: PlayerOrders = PlayerOrders()
        private set

    var activePolicy: PolicyControls = DefaultPolicy.BASE
        private set

    /** True until the player sets an import target: each step then re-plans imports from current demand. */
    var importsFollowDemand: Boolean = true
        private set

    /** True until the player sets a budget share: extended-reign steps then steer the treasury ([DefaultPolicy.withFiscalTarget]). */
    var budgetFollowsTarget: Boolean = true
        private set

    /** Active war target (if wartime combat is ongoing). */
    var activeWarTarget: WarTarget? = null

    /** War declared or ended in the last turn (Korean, user-facing); shown in the next briefing, then cleared. */
    var warNotice: String? = null
        private set

    /** The player's extended election or succession in the last turn (Korean, user-facing); shown in the next briefing. */
    var leaderNotice: String? = null
        private set

    /** The player's term end held in the last turn, null otherwise; not saved (the notice is). */
    var lastPlayerSuccession: PlayerSuccession? = null
        private set

    /** The player nation's government type, held by the engine state so saves carry it. */
    val government: Government get() = engine.state.government

    /** Ruling government's leaning (0 dovish .. 1 hawkish): the extended term's value, else the leader's catalog profile. */
    val governmentIdeology: Double get() = WorldAiEngine.rulingIdeology(worldState, turnEngine.playerNation)

    /** Outcome of this session's latest autosave commit; null until a turn has been committed. */
    var lastCommitSucceeded: Boolean? = null
        private set

    /** Peak GDP and peace streaks since T1, updated after every engine step; also the government-change history. */
    var reignRecords: ReignRecords = ReignRecords()
        private set

    /** An extended collapse raised the regime-transition crisis and no choice is taken yet; [advanceTurn] refuses until one is. */
    var regimeCrisisPending: Boolean = false
        private set

    internal val projects = NationalProjectManager()
    internal val crisis = CrisisDirector(eventRepository, { this.engine.state.gdp }, { governmentIdeology }) { this.engine.difficulty }
    private val covert = CovertOpsManager()
    private val research = ResearchCoordinator()
    private val briefings = AiBriefingCoordinator(aiGameMaster, ENGINE_MODE)
    private val directives = CommandDirector(aiGameMaster, projects)
    private val audio = SessionAudioDirector(audioService)
    private val saves = SaveSlotService(gameStateRepository)
    private val era = EraChronicle()
    private val castCoordinator = CastCoordinator(era::fold)
    private val desk = NarrativeDesk(briefings)
    private val aftermath = AftermathDirector()
    private val diplomacy = DiplomacyDirector(aiGameMaster)

    val activeProjects: List<NationalProjectState> get() = projects.activeProjects
    val completedProjectIds: Set<String> get() = projects.completedProjectIds
    val activeEventFlags: Set<String> get() = crisis.eventFlags
    val resolvedEventIds: Set<String> get() = crisis.resolvedEventIds
    val activeCovertOps: List<ActiveCovertOpItem> get() = covert.activeOps
    val crashProgramActive: Boolean get() = research.crashProgramActive

    private var identity = NationIdentity.DEFAULT

    /** True from startSession until the new campaign's first commit wipes slot-0 histories of the old one. */
    private var newCampaignPending = false

    /** Slot the running session was last loaded from or saved to (0 = autosave); used for content reports. */
    private var activeSlotId = SaveGameRecord.AUTOSAVE_SLOT

    /** Turn whose crisis [crisisState] shows; persisted with it so only a same-turn load restores it. */
    private var crisisTurn = -1

    /** Why the last [loadSession] was refused, or what it had to rebuild (Korean, user-facing); null if clean. */
    var lastLoadNotice: String? = null
        private set

    private val _sessionState = MutableStateFlow(SessionState())
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    private val _dashboardState = MutableStateFlow(DashboardPresenter.present(engine.state))
    val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    private val _briefingState = MutableStateFlow(BriefingReportPresenter.present(engine.state, null, aiGameMaster.activePersona))
    val briefingState: StateFlow<BriefingReportState> = _briefingState.asStateFlow()

    private val _crisisState = MutableStateFlow<CrisisModalState?>(null)
    val crisisState: StateFlow<CrisisModalState?> = _crisisState.asStateFlow()

    private val _commandState = MutableStateFlow(CommandConsolePresenter.present(engine.state, activePolicy))
    val commandState: StateFlow<CommandConsoleState> = _commandState.asStateFlow()

    init {
        // Automatically load events from data/events only if repository is currently empty
        if (eventRepository.getEventCount() == 0) {
            val eventsDir = listOf(File("data/events"), File("../data/events"), File("../../data/events"))
                .firstOrNull { it.exists() && it.isDirectory }
            if (eventsDir != null && eventRepository.loadFromDirectory(eventsDir) > 0) {
                gameStateRepository.seedHistoricalEvents(eventRepository.getAllEvents())
            }
        }
    }

    // ---- Session lifecycle ----

    /**
     * Initializes or restarts a campaign session. Nothing is persisted until the first [advanceTurn], so an
     * existing autosave stays loadable until the new campaign actually commits.
     */
    fun startSession(
        nationId: String = "KOR",
        nationName: String? = null,
        leaderName: String? = null,
        gameSeed: Long = Random.nextLong(),
        difficulty: Difficulty = Difficulty.NORMAL
    ) {
        val iso = nationId.trim().uppercase()
        val newEngine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso), difficulty = difficulty)
        val nationDef = NationIdentity.loadDefinition(iso)
        val nationSummary = NationStateFactory.listPlayableNations().firstOrNull { it.id.equals(iso, ignoreCase = true) }

        val resolvedNationName = nationName.takeIf { !it.isNullOrBlank() }
            ?: nationDef?.name?.takeIf { it.isNotBlank() }
            ?: nationSummary?.name
            ?: NationId.fromString(iso)?.displayName
            ?: "대한민국"

        engine = newEngine
        // The player's leader lives in WorldState.leaders (POLITICS_PLAN §4); a custom name replaces the T1 incumbent only.
        val initialWorld = WorldState.initial(newEngine.state.turn).let { world ->
            val custom = leaderName?.trim()?.takeIf { it.isNotEmpty() }
            val nation = NationId.fromString(iso)
            if (custom == null || nation == null) world else world.copy(leaders = world.leaders + (nation to custom))
        }
        turnEngine = newTurnEngine(newEngine, initialWorld, gameSeed)
        val resolvedLeaderName = seatPlayerLeader()
            ?: nationDef?.leader?.takeIf { it.isNotBlank() }
            ?: nationSummary?.leader
            ?: "김대중"
        identity = NationIdentity.of(iso, resolvedNationName, nationDef)
        era.reset()
        castCoordinator.start(turnEngine.playerNation, gameSeed)
        desk.reset()

        activePolicy = DefaultPolicy.forEngine(newEngine)
        importsFollowDemand = true
        budgetFollowsTarget = true
        activeWarTarget = null
        reignRecords = ReignRecords()
        regimeCrisisPending = false
        research.restore(crashProgram = false)
        projects.clear()
        crisis.restore(emptySet(), emptySet())
        aftermath.restore(AftermathState())
        covert.clear()
        directives.limiter.restore(emptyList())
        diplomacy.restore(emptyList(), null)
        resetTransientTurnState()
        newCampaignPending = true
        lastCommitSucceeded = null
        activeSlotId = SaveGameRecord.AUTOSAVE_SLOT
        audio.resetDefcon(calculateDefcon())

        _crisisState.value = null
        _commandState.value = CommandConsolePresenter.present(newEngine.state, activePolicy, ministers = ministers())
        _sessionState.value = SessionState(
            activeView = WarRoomScreenView.BRIEFING,
            currentTurn = newEngine.state.turn,
            playerNationId = iso,
            playerNationName = resolvedNationName,
            playerLeaderName = resolvedLeaderName,
            phase = SessionPhase.CAMPAIGN,
            finalScorecard = null,
            eventFlags = crisis.eventFlags
        )

        audio.startAmbient()
        prepareTurn()
    }

    /** Shuts down the AI worker and releases the audio service. Idempotent. */
    override fun close() {
        aiGameMaster.close()
        audio.close()
    }

    /**
     * Scorecard → extended reign (T121+, "continue"): the official score stays frozen and the next turn is
     * prepared. Only valid in CAMPAIGN_COMPLETE; the phase change is written to the autosave.
     */
    fun continueCampaign(): Boolean {
        if (_sessionState.value.phase != SessionPhase.CAMPAIGN_COMPLETE) return false
        // Leaving the result screen fixes the T120 chapter: a paragraph still being written keeps its template.
        briefings.settleNarration(eraItems())
        // Successors (the player's included) take office before the T121 briefing, so no 2009 leader passes the deny-list.
        val leaderBefore = worldState.leaders[turnEngine.playerNation].orEmpty()
        turnEngine.worldState = WorldAiEngine.installSuccessors(worldState, turnEngine.playerNation, gameSeed)
        desk.reseatSenders(worldState.leaders)
        aftermath.reseatLeader(leaderBefore, worldState.leaders[turnEngine.playerNation].orEmpty())
        // The handover is a government change: its record and new cabinet belong to the completed campaign (shown at T121).
        worldState.leaderTerms[turnEngine.playerNation]?.let { term ->
            val leader = term.name.substringBefore(" (")
            castCoordinator.record(CAMPAIGN_TURNS, ChronicleType.GOVERNMENT, "정부 인계: $leader 집권", "${EraChronicle.HANDOVER_MEMO} $leader")
            castCoordinator.replaceCabinet(CAMPAIGN_TURNS, gameSeed, Leaning.of(governmentIdeology), worldState.leaders.values.toSet())
        }
        _sessionState.value = _sessionState.value.copy(
            phase = SessionPhase.EXTENDED,
            activeView = WarRoomScreenView.BRIEFING,
            playerLeaderName = seatPlayerLeader() ?: _sessionState.value.playerLeaderName
        )
        audio.startAmbient()
        // T121's narration is planned only here (the T120 halt plans none), after the new cabinet and senders.
        prepareTurn()
        _commandState.value = _commandState.value.copy(lastFeedback = null)
        saveAutosave()
        return true
    }

    /** "retire" from the scorecard or the extended reign: ends the session on the frozen official scorecard. */
    fun retire(): Boolean {
        val session = _sessionState.value
        if (session.phase != SessionPhase.CAMPAIGN_COMPLETE && session.phase != SessionPhase.EXTENDED) return false
        _sessionState.value = session.copy(phase = SessionPhase.ENDED, activeView = WarRoomScreenView.SCORECARD)
        closeEra(session.turnsCompleted, SessionPhase.ENDED)
        audio.stopAll()
        saveAutosave()
        return true
    }

    /** The scorecard's "최근 10년 통치 평가" section; null until a turn past T120 has been played. */
    fun extendedReign(): ExtendedReign? =
        if (_sessionState.value.turnsCompleted > CAMPAIGN_TURNS) ExtendedReign(engine.getEndingScorecard(), reignRecords) else null

    // ---- Era chronicle (NARRATIVE_PLAN §3.8) ----

    /**
     * Every written chapter, oldest first. Paragraphs whose generation has ended are stored now (and a halted session's
     * autosave rewritten, since no later turn will); one still being written shows as such, never as a template first.
     */
    fun eraChapters(): List<EraChapterState> {
        val chapters = era.closed.map { it to chapterItems(it) }
        val before = briefings.narrative
        briefings.settleReady(chapters.flatMap { it.second })
        if (briefings.narrative !== before && !_sessionState.value.phase.acceptsTurns && lastCommitSucceeded != false) saveAutosave()
        return chapters.map { (digest, items) -> EraChapters.state(digest, items, { briefings.stored(it.kind, it.key) }, briefings::writing) }
    }

    /** The open and closed era digests, read by tests. */
    internal val eraState: EraState get() = era.state

    /** Items of the chapters not fully stored yet (each turn's narration request and settle include them). */
    private fun eraItems(templateOnly: Boolean = false): List<NarrationItem> =
        era.closed.map { chapterItems(it, templateOnly) }.filter { items -> items.any { briefings.stored(it.kind, it.key) == null } }.flatten()

    private fun chapterItems(digest: EraDigest, templateOnly: Boolean = false): List<NarrationItem> =
        EraChapters.items(digest, _sessionState.value.playerNationName, briefings.lowEndNarration, templateOnly)

    /**
     * Closes the period [completedTurn] ends: every 120 turns, or early when the session ends (an epilogue, if the open
     * period has a played turn). A session that ended has no screen left to write on, so its chapters are templates now.
     */
    private fun closeEra(completedTurn: Int, phase: SessionPhase) {
        val ended = phase == SessionPhase.ENDED
        if (completedTurn >= era.open.fromTurn && (ended || completedTurn % EraChronicle.PERIOD_TURNS == 0)) {
            era.close(eraMetrics(era.open.chapter, era.open.fromTurn, completedTurn, windowGrade = true))
        }
        if (ended) {
            val items = eraItems(templateOnly = true)
            briefings.requestNarration(engine.state.turn, items, gameSeed, briefing = false)
            briefings.settleNarration(items)
        }
    }

    /** A halted result screen (T120) writes its chapter in its own window: there is no briefing to make room for. */
    private fun requestChapters() {
        briefings.requestNarration(engine.state.turn, eraItems(), gameSeed, briefing = false)
    }

    /** Engine values of [from]..[to] from the history; the grade is the official one for chapter 1, else the 10-year window's. */
    private fun eraMetrics(chapter: Int, from: Int, to: Int, windowGrade: Boolean): EraMetrics {
        val period = engine.history.filter { it.turn in from..to }
        val first = period.firstOrNull()?.takeIf { it.turn == from }
        val last = period.lastOrNull()?.takeIf { it.turn == to }
        val grade = if (chapter == 1) _sessionState.value.finalScorecard else if (windowGrade) engine.getEndingScorecard() else null
        return EraMetrics(
            turn = to,
            gdpStart = first?.gdp,
            gdpEnd = last?.gdp,
            stabilityStart = first?.stability,
            stabilityEnd = last?.stability,
            approval = last?.publicOpinion,
            peaceMonths = if (first != null && last != null) period.count { !it.isAtWar } else null,
            grade = grade?.grade,
            gradeTitle = grade?.title,
            gradeScore = grade?.totalScore
        )
    }

    /** Briefing line of the turn after a chapter closed in the extended reign (chapter 1 is on the T120 result screen). */
    private fun eraNotice(turn: Int): String? =
        era.closed.lastOrNull()?.takeIf { it.chapter > 1 && it.metrics?.turn == turn - 1 }
            ?.let { "- 역사책 제${it.chapter}장(${EraChapters.period(it)})이 쓰였습니다. 'history'로 열람하십시오." }

    // ---- Turn flow ----

    /**
     * Prepares turn content (crisis selection, AI persona and briefing, screen states), then queues the
     * speculative AI briefing of the crisis' most likely choice. A [saved] crisis of this same turn (mid-turn
     * save) is restored instead of selecting again.
     */
    private fun prepareTurn(saved: TurnCrisis? = null) {
        val state = engine.state
        val turn = state.turn
        val nationId = _sessionState.value.playerNationId

        audio.briefingArrived()

        val defcon = calculateDefcon()
        val kept = saved?.takeIf { it.turn == turn }
        val event: HistoricalEvent?
        val resolvedChoiceId: String?
        if (regimeCrisisPending) {
            // The regime-transition crisis replaces this turn's draw; the extended draw is keyed by turn, so later ones don't shift.
            event = RegimeTransition.event(government, RegimeTransition.available(martialLawUsed()))
            resolvedChoiceId = null
            crisis.restoreCurrent(null)
            aftermath.next(turn, aftermathContext(), gameSeed, slotFree = false)
        } else if (kept != null) {
            event = kept.eventId?.let { id -> aftermath.firing(turn, id)?.let { crisis.followup(id, it.lead) } ?: eventById(id) }
            resolvedChoiceId = kept.resolvedChoiceId?.takeIf { event != null }
            crisis.restoreCurrent(if (resolvedChoiceId == null) event else null)
        } else {
            val triggerFlags = crisis.eventFlags + crisis.deriveDynamicStateFlags(state, defcon) + worldState.flags
            val extended = _sessionState.value.phase == SessionPhase.EXTENDED
            val drawn = crisis.selectEvent(turn, nationId, triggerFlags, gameSeed, extended)
            // A follow-up yields to dated campaign events and the extended grace months; it then waits for the next free month.
            val slotFree = drawn?.trigger?.year == null && !(extended && turn <= CAMPAIGN_TURNS + CrisisDirector.EXTENDED_GRACE_TURNS)
            val firing = aftermath.next(turn, aftermathContext(), gameSeed, slotFree)
            val followup = firing?.let { crisis.followup(it.record.rule.followupId, it.lead) }
            event = followup ?: drawn
            if (firing != null && followup != null) {
                crisis.restoreCurrent(followup)
                castCoordinator.record(turn, ChronicleType.AFTERMATH, firing.chronicleBody(followup.title), firing.memo, category = followup.category)
            }
            resolvedChoiceId = null
        }
        crisisTurn = turn
        castCoordinator.alignOpposition(challengerLeaning())
        briefings.syncEra(_sessionState.value, worldState)
        briefings.syncCastNames(CAST_NAME_POOL, castCoordinator.castNameForms() + worldState.leaders.values.flatMap(CastDynamics::nameForms))
        val persona = briefings.adaptPersona(engine, defcon, event, crashProgramActive, governmentIdeology)

        audio.turnPrepared(event, defcon)

        _briefingState.value = briefings.briefing(
            turn = turn,
            engine = engine,
            persona = persona,
            templateHeadline = {
                (event ?: crisis.scheduledEvent(turn))?.let { "${it.title}: ${it.description}" }
                    ?: BriefingReportPresenter.defaultWorldNewsForTurn(turn)
            },
            lastWorldPhase = lastWorldPhase,
            lastActionSummary = lastActionSummary(turn),
            sealLabel = identity.sealLabel,
            handoverNews = handoverNews(turn)
        )
        val modal = event?.let { CrisisModalPresenter.present(it, state, selectedChoiceId = resolvedChoiceId) }
        desk.advise(turn, modal, castCoordinator.cast, gameSeed, kept)
        _crisisState.value = modal?.copy(advisors = desk.advisorLines(settle = false), advisorsUnavailable = desk.advisorsUnavailable)
        _sessionState.value = _sessionState.value.copy(currentTurn = turn, eventFlags = crisis.eventFlags)
        publishAll()
        // Before the speculation: the debate (shown this turn) outranks next turn's briefing on the lane.
        requestNarration()

        val choice = event?.let { ev ->
            ev.choices.firstOrNull { it.choiceId == resolvedChoiceId } ?: CrisisDirector.likelyChoice(ev, state)
        }
        val electionSoon = _sessionState.value.phase == SessionPhase.EXTENDED && government == Government.DEMOCRACY &&
            worldState.leaderTerms[turnEngine.playerNation]?.let { it.nextElectionTurn - turn in 0..ELECTION_YEAR_TURNS } == true
        val castLines = castCoordinator.promptCast(event?.category, electionSoon, state.isAtWar)
        val memory = castCoordinator.promptMemory(turn, event?.category, castCoordinator.promptRoles(event?.category, electionSoon, state.isAtWar))
        briefings.speculate(turn, event, choice, engine, _sessionState.value, worldState, lastWorldPhase, gameSeed, castLines, memory)
        resolvedChoiceId?.let(briefings::choiceResolved)
    }

    /**
     * Queues this turn's unwritten chronicle lines, cast backgrounds, press, letters, debate and a just-closed era chapter in
     * one budget (settled by the turn's end; the chapter goes after the letters, ahead of chronicle lines and backgrounds).
     * Called once per prepared turn, so a turn is never admitted twice.
     */
    private fun requestNarration() {
        val turn = engine.state.turn
        val name = _sessionState.value.playerNationName
        val deskItems = desk.plan(
            turn, gameSeed, castCoordinator.cast, engine.history.takeLast(2), name, Leaning.of(governmentIdeology),
            extended = _sessionState.value.phase == SessionPhase.EXTENDED
        )
        val chapter = eraItems()
        briefings.requestNarration(turn, castCoordinator.narrationItems(name) + deskItems + chapter, gameSeed, chapterTurn = chapter.isNotEmpty())
    }

    /** The month's press (NARRATIVE_PLAN §3.4); the first call stores its text. */
    fun press(): PressState = desk.press()

    /** The month's summit letters (§3.6); the first call stores their text. */
    fun letters(): LettersState = desk.letters()

    /** This turn's advisor debate: who backs which choice (tests and the harness). */
    val advice: List<Advice> get() = desk.advice

    /** Settles the advisor debate as the crisis modal opens (N4) and republishes the modal with it. */
    private fun showAdvisors() {
        val modal = _crisisState.value ?: return
        if (modal.advisors.isEmpty()) _crisisState.value = modal.copy(advisors = desk.advisorLines(settle = true))
    }

    /** The cabinet with the cast's ministers in it. */
    private fun ministers(): Map<String, MinisterProfileState> = castCoordinator.ministers(identity.ministers)

    /** The leaning an opposition election win would govern with (P3); null when no player election lies ahead. */
    private fun challengerLeaning(): Leaning? {
        if (government != Government.DEMOCRACY) return null
        val nation = turnEngine.playerNation
        val term = worldState.leaderTerms[nation] ?: return null
        val rule = LeaderSuccession.RULES[nation] ?: return null
        return Leaning.of(LeaderSuccession.challengerIdeology(rule, term, gameSeed))
    }

    /** The cast and recent chronicle lines for the CLI `cast` view (stored text, else templates). */
    fun castRoster(): CastRosterState =
        castCoordinator.roster(_sessionState.value.playerNationName) { kind, key -> briefings.stored(kind, key)?.text }

    /** The session's cast, read by tests and the harness. */
    val cast: Cast? get() = castCoordinator.cast

    /** Structured chronicle records (newest last). */
    val chronicle: List<ChronicleRecord> get() = castCoordinator.records

    /** Test hook: replaces the live cast (scripted loyalty scenarios). */
    internal fun replaceCastForTest(cast: Cast) = castCoordinator.restore(cast, castCoordinator.records, cast.nation, gameSeed)

    /**
     * End-of-turn cast and chronicle step (NARRATIVE_PLAN N2): settles the narration requested last window, records the
     * turn's facts, replaces the cabinet on a government change, rolls the cast rules and applies their small effects.
     */
    private fun advanceCast(completedTurn: Int, resolved: CrisisModalState?, warBefore: WarTarget?, succession: PlayerSuccession?, opinionBefore: Double) {
        val nationName = _sessionState.value.playerNationName
        briefings.settleNarration(castCoordinator.narrationItems(nationName))
        val reserved = worldState.leaders.values.toSet()
        val choice = resolved?.choices?.firstOrNull { it.choiceId == resolved.selectedChoiceId }
        if (resolved != null && choice != null) {
            castCoordinator.record(
                completedTurn, ChronicleType.CRISIS, "${resolved.title} 위기에서 '${choice.label}' 결정",
                "${CastCoordinator.clip(resolved.title, 8)}·${CastCoordinator.clip(choice.label, 4)}", category = resolved.category,
                importance = if (resolved.isBlackSwan) ChronicleType.CRISIS.importance + 1 else ChronicleType.CRISIS.importance
            )
        }
        val war = activeWarTarget
        if (warBefore == null && war != null) castCoordinator.record(completedTurn, ChronicleType.WAR_START, "${enemyName(war)}과(와)의 전쟁 발발", "${enemyName(war)} 개전")
        if (warBefore != null && war == null) castCoordinator.record(completedTurn, ChronicleType.WAR_END, "${enemyName(warBefore)}과(와)의 전쟁 종결", "${enemyName(warBefore)} 휴전")
        succession?.let { s ->
            castCoordinator.record(completedTurn, ChronicleType.ELECTION, PlayerSuccessionNotice.chronicle(s), PlayerSuccessionNotice.memo(s), roles = setOf(CastRole.OPPOSITION))
            if (s.next.name != s.previous.name) {
                val leaning = Leaning.of(s.next.ideology)
                if (s.kind == PlayerSuccessionKind.OPPOSITION_WIN && s.next.name == castCoordinator.oppositionLeaderName) {
                    castCoordinator.oppositionTookPower(completedTurn, gameSeed, leaning, reserved)
                }
                castCoordinator.replaceCabinet(completedTurn, gameSeed, leaning, reserved)
            }
        }
        // The campaign's historical successor was seated for the next turn; record no real names.
        if (LeaderSuccession.scheduledChange(turnEngine.playerNation, engine.state.turn) != null) {
            castCoordinator.record(completedTurn, ChronicleType.GOVERNMENT, "역사 일정에 따른 정권 교체", "정권 교체")
            castCoordinator.replaceCabinet(completedTurn, gameSeed, Leaning.of(governmentIdeology), reserved)
        }
        val rival = castCoordinator.cast?.member(CastRole.RIVAL)?.nation
        val events = castCoordinator.applyTurn(
            CastTurnInput(
                turn = completedTurn,
                choice = choice?.let { CrisisDirector.choiceLeaning(it.rawModifiers) },
                crisisCategory = resolved?.category,
                crisisTitle = resolved?.title,
                warStarted = warBefore == null && war != null,
                warEnded = warBefore != null && war == null,
                opinionDelta = engine.state.publicOpinion - opinionBefore,
                opposition = engine.state.opposition,
                rivalRelation = rival?.let { worldState.getRelation(turnEngine.playerNation, it) } ?: 0.0,
                governmentLeaning = Leaning.of(governmentIdeology),
                reserved = reserved,
                advice = desk.adviceOutcome(completedTurn, choice?.choiceId)
            ),
            gameSeed
        )
        events.forEach { crisis.applyStateModifiers(it.modifiers, engine.state) }
        briefings.retainCast(castCoordinator.backgroundKeys())
    }

    /** The completed turn's press lead and the world-AI actions on the player that become next turn's letters (N4). */
    private fun captureDesk(completedTurn: Int, resolved: CrisisModalState?, result: TurnEngineResult, worldBefore: WorldState, warBefore: WarTarget?) {
        val decision = resolved?.let { r ->
            r.choices.firstOrNull { it.choiceId == r.selectedChoiceId }?.let { DeskDecision(r.title, it.label, CrisisDirector.choiceLeaning(it.rawModifiers)) }
        }
        desk.capture(
            completedTurn = completedTurn,
            records = castCoordinator.records,
            decision = decision,
            governmentLeaning = Leaning.of(governmentIdeology),
            result = result,
            worldBefore = worldBefore,
            worldAfter = worldState,
            player = turnEngine.playerNation,
            warEnded = warBefore?.takeIf { activeWarTarget == null }?.targetNationId?.let(NationId::fromString),
            reply = diplomacy.takeReply()
        )
    }

    /** Scheduled decision follow-ups not fired yet (N3), read by tests and the harness. */
    val pendingAftermath: List<PendingAftermath> get() = aftermath.state.pending

    private fun aftermathContext(): AftermathContext {
        val player = turnEngine.playerNation
        return AftermathContext(
            worldState.leaders[player].orEmpty(), government, engine.state.isAtWar, engine.state.stability,
            relation = { code -> NationId.fromString(code)?.takeIf { it != player }?.let { worldState.getRelation(player, it) } },
            recent = { id -> crisis.recentlyResolved(id, engine.state.turn) }
        )
    }

    /** A crisis id of a saved turn: repository events, or the code-built regime crisis (only ever restored resolved). */
    private fun eventById(id: String): HistoricalEvent? =
        if (id != RegimeTransition.EVENT_ID) crisis.eventById(id)
        else RegimeTransition.event(reignRecords.governmentChanges.lastOrNull()?.from ?: government, RegimeTransition.Choice.entries)

    private fun martialLawUsed(): Boolean = reignRecords.governmentChanges.any { it.cause == GovernmentChangeCause.MARTIAL_LAW }

    private fun lastActionSummary(turn: Int): String? {
        val scheduledNotice = LeaderSuccession.scheduledChange(turnEngine.playerNation, turn)?.let {
            "- 정권 교체: ${it.previous} → ${it.successor}. 새 정부 허니문으로 야당 압력이 " +
                "${SimulationConstants.OPPOSITION_HONEYMOON.toInt()} 줄어듭니다."
        } ?: reignRecords.governmentChanges.lastOrNull()?.takeIf { it.turn == turn - 1 }?.let {
            if (it.cause == GovernmentChangeCause.AMENDMENT) "- 개헌 발효: ${it.from.labelKo} → ${it.to.labelKo}, 지도자 ${it.leader} 유임."
            else "- 체제 전환(${it.cause.labelKo}): ${it.from.labelKo} → ${it.to.labelKo}, 지도자 ${it.leader}."
        }
        // Started last turn = billed once; derived from the project so a load of this turn shows it again.
        val amendmentStart = projects.activeAmendment?.takeIf { it.remainingMonths == it.durationMonths - 1 }?.let {
            "- 개헌 착수: ${it.projectName.removePrefix("개헌: ")}, ${TurnClock.dotted(turn + it.remainingMonths - 1)} 말 발효 예정. " +
                "진행 중 야당 압력이 매달 ${ConstitutionalAmendment.OPPOSITION_MONTHLY.toInt()} 오릅니다."
        }
        // A pending regime crisis comes first: its new leader replaces the term, so no election is announced under it.
        val termEnd = worldState.leaderTerms[turnEngine.playerNation]
            ?.takeIf { _sessionState.value.phase == SessionPhase.EXTENDED && turn >= it.nextElectionTurn && !regimeCrisisPending }
            ?.let { PlayerSuccessionNotice.upcoming(it, government, engine.state.publicOpinion, turnEngine.playerNation) }
        val lastCmd = _commandState.value.lastFeedback?.let {
            "- 직전 통치 명령: \"${it.rawCommand}\" (${it.dispositionBadge}) 행정 반영 완료."
        }
        val lastChoice = _crisisState.value?.takeIf { it.isResolved }?.let { modal ->
            val label = modal.choices.firstOrNull { it.choiceId == modal.selectedChoiceId }?.label ?: modal.selectedChoiceId
            "- 직전 위기 결단: $label 조치 채택 및 현장 집행 착수."
        }
        val castNotices = castCoordinator.notices(turn).joinToString("\n").ifBlank { null }
        return listOfNotNull(scheduledNotice, amendmentStart, leaderNotice, termEnd, warNotice, desk.notice(turn), castNotices, eraNotice(turn), lastCmd, lastChoice)
            .joinToString("\n").ifBlank { null }
    }

    /** T121 world-news lines for the "continue" handover of every major (the player's first), as the old T122 digest showed. */
    private fun handoverNews(turn: Int): String? {
        if (_sessionState.value.phase != SessionPhase.EXTENDED || turn != CAMPAIGN_TURNS + 1) return null
        val player = turnEngine.playerNation
        val lines = (listOf(player) + NationId.MAJOR_NATIONS.filter { it != player }).mapNotNull { nation ->
            worldState.leaderTerms[nation]?.takeIf { it.generation == 0 }
                ?.let { "• ${nation.name} 지도자 교체: ${it.name} (${LeaderSuccession.HANDOVER_CAUSE})" }
        }
        return if (lines.isEmpty()) null else "[정부 인계]\n" + lines.joinToString("\n")
    }

    /**
     * Seats the player's scheduled campaign successor for the turn about to be played (its briefing announces them) and
     * returns the ruling leader's name from the world state.
     */
    private fun seatPlayerLeader(): String? {
        val nation = turnEngine.playerNation
        LeaderSuccession.scheduledChange(nation, worldState.turn)?.let {
            turnEngine.worldState = worldState.copy(leaders = worldState.leaders + (nation to it.successor))
        }
        return worldState.leaders[nation]
    }

    /** Signs and acknowledges the monthly confidential briefing dossier. */
    fun signBriefing() {
        audio.stamp()
        _briefingState.value = _briefingState.value.copy(isSigned = true)
        val pending = _crisisState.value
        val next = if (pending != null && !pending.isResolved) WarRoomScreenView.CRISIS_MODAL else WarRoomScreenView.DASHBOARD
        if (next == WarRoomScreenView.CRISIS_MODAL) showAdvisors()
        _sessionState.value = _sessionState.value.copy(activeView = next)
    }

    /**
     * Resolves the pending crisis with [choiceId]. Refused (false, no state change) when there is no crisis,
     * it is already resolved, the choice is unknown, or the choice is unaffordable.
     */
    fun selectCrisisChoice(choiceId: String): Boolean {
        if (_crisisState.value?.isResolved == false) showAdvisors()
        val modal = _crisisState.value
        if (modal == null || modal.isResolved) return false
        if (modal.eventId == RegimeTransition.EVENT_ID) return resolveRegimeCrisis(modal, choiceId)
        crisis.currentEvent?.let { ev ->
            // Spending since the debate may have priced a backed choice out; as in CrisisDirector.resolve, none affordable frees all.
            val affordable = ev.choices.filter { CrisisModalPresenter.isAffordable(it.stateModifiers, engine.state) }.ifEmpty { ev.choices }
            desk.choosing(affordable.map { it.choiceId }.toSet())
        }
        val resolution = crisis.resolve(choiceId, engine.state)
        if (resolution !is CrisisResolution.Applied) return false
        aftermath.schedule(resolution.event, resolution.choice, engine.state.turn, aftermathContext(), gameSeed)

        audio.stamp()
        briefings.choiceResolved(resolution.choice.choiceId)
        _crisisState.value = modal.copy(selectedChoiceId = resolution.choice.choiceId, isResolved = true)
        _sessionState.value = _sessionState.value.copy(
            totalCrisesResolved = _sessionState.value.totalCrisesResolved + 1,
            totalBlackSwansEncountered = _sessionState.value.totalBlackSwansEncountered + if (resolution.event.isBlackSwan) 1 else 0,
            eventFlags = crisis.eventFlags
        )
        publishAll()
        return true
    }

    /** Applies a regime-transition choice offered by [modal]: its costs and stability reset, then the government change. */
    private fun resolveRegimeCrisis(modal: CrisisModalState, choiceId: String): Boolean {
        val choice = RegimeTransition.Choice.byId(choiceId)?.takeIf { c -> modal.choices.any { it.choiceId == c.id } } ?: return false
        RegimeTransition.applyCosts(choice, turnEngine)
        val target = choice.target(government)
        if (target != government) projects.voidAmendment()
        changeGovernment(target, choice.cause)
        regimeCrisisPending = false
        reignRecords = reignRecords.copy(lowStabilityStreak = 0)

        audio.stamp()
        briefings.choiceResolved(choice.id)
        _crisisState.value = modal.copy(selectedChoiceId = choice.id, isResolved = true)
        _sessionState.value = _sessionState.value.copy(totalCrisesResolved = _sessionState.value.totalCrisesResolved + 1)
        publishAll()
        return true
    }

    /**
     * The single path that changes the player's government (POLITICS_PLAN P4; P5's constitutional amendment reuses it):
     * installs it with the democracy-exit relation effects ([TurnEngine.changeGovernment]), seats a fictional leader when
     * [cause] brings one, and appends the change to [reignRecords]. The caller applies its own costs.
     */
    fun changeGovernment(newGovernment: Government, cause: GovernmentChangeCause): GovernmentChange {
        val previous = government
        val nation = turnEngine.playerNation
        if (cause.newLeader) {
            LeaderSuccession.seize(nation, worldState.leaderTerms[nation], cause.successorIdeology(governmentIdeology), worldState.turn, gameSeed)
                ?.let { term ->
                    turnEngine.worldState = worldState.copy(
                        leaders = worldState.leaders + (nation to term.name),
                        leaderTerms = worldState.leaderTerms + (nation to term)
                    )
                }
        }
        turnEngine.changeGovernment(newGovernment)
        val leader = worldState.leaders[nation] ?: _sessionState.value.playerLeaderName
        val change = GovernmentChange(engine.state.turn, previous, newGovernment, cause, leader)
        reignRecords = reignRecords.copy(governmentChanges = reignRecords.governmentChanges + change)
        // Martial law and amendments keep the cabinet; a seized government appoints its own.
        val leaderName = leader.substringBefore(" (")
        val body = when (cause) {
            GovernmentChangeCause.AMENDMENT -> "개헌 발효: ${previous.labelKo} → ${newGovernment.labelKo}"
            GovernmentChangeCause.MARTIAL_LAW -> "계엄 선포로 ${previous.labelKo} 체제 유지"
            else -> "체제 전환(${cause.labelKo}): ${previous.labelKo} → ${newGovernment.labelKo}, 지도자 $leaderName"
        }
        castCoordinator.record(engine.state.turn, ChronicleType.REGIME, body, cause.labelKo)
        if (cause.newLeader) castCoordinator.replaceCabinet(engine.state.turn, gameSeed, Leaning.of(governmentIdeology), worldState.leaders.values.toSet())
        _sessionState.value = _sessionState.value.copy(playerLeaderName = leader)
        publishAll()
        return change
    }

    /**
     * Interprets a free-text directive (deterministic filter, then the on-device model) and applies it.
     * Blocks up to [AiGameMaster.COMMAND_TTFT_DEADLINE_MS] plus generation time via runBlocking: on Android
     * call it from a background coroutine (e.g. Dispatchers.Default), never from the main thread.
     */
    fun submitPlayerCommand(commandText: String): CommandFeedbackState {
        audio.stamp()
        val outcome = directives.execute(commandText, engine.state, _sessionState.value.playerNationId, _commandState.value.selectedMinistry)
        val feedback = outcome.feedback
        if (outcome.modelWritten) briefings.commandFeedbackShown(engine.state.turn, "${feedback.ministerTitle}: ${feedback.officialReport}")

        _sessionState.value = _sessionState.value.copy(
            totalDirectivesIssued = _sessionState.value.totalDirectivesIssued + 1
        )
        publishAll(lastFeedback = feedback)
        return feedback
    }

    /**
     * Sends [text] to the leader of major nation [target] (NARRATIVE_PLAN §3.7): one closed action, judged and applied by the
     * engine now, answered by letter next month and recorded in the chronicle. Blocks like [submitPlayerCommand].
     */
    fun sendDiplomaticMessage(target: String, text: String): DiplomacyFeedbackState {
        if (!_sessionState.value.phase.acceptsTurns) return DiplomacyFeedbackState(false, "진행 중인 국정이 없어 서한을 보낼 수 없습니다.")
        val outcome = diplomacy.send(target, text, turnEngine, gameSeed, activeWarTarget?.targetNationId?.let(NationId::fromString))
        outcome.exchange?.let { x ->
            val result = if (x.verdict.accepted) "수용" else "거부"
            val rival = castCoordinator.cast?.member(CastRole.RIVAL)?.nation == x.target
            castCoordinator.record(
                engine.state.turn, ChronicleType.DIPLOMACY, "${x.target.displayName}에 ${x.label} 서한, 상대 $result", "${x.target.displayName} ${x.label} $result",
                category = "외교", roles = if (rival) setOf(CastRole.FOREIGN, CastRole.RIVAL) else setOf(CastRole.FOREIGN)
            )
            audio.stamp()
            publishAll()
        }
        return outcome.feedback
    }

    /** Diplomacy messages inside the window (target nation = category), read by tests. */
    internal val diplomacyUses get() = diplomacy.limiter.uses

    /** Selects active ministry tab in the Command Console (View 4). */
    fun selectMinistry(ministryKey: String) {
        val validKey = when (ministryKey.uppercase()) {
            "1", "DEFENSE", "DEF" -> "DEFENSE"
            "2", "FINANCE", "FIN" -> "FINANCE"
            "3", "FOREIGN", "FOR" -> "FOREIGN"
            "4", "INTEL" -> "INTEL"
            "5", "SCIENCE_TECH", "SCI", "TECH" -> "SCIENCE_TECH"
            else -> ministryKey.uppercase()
        }
        if (identity.ministers.containsKey(validKey)) {
            _commandState.value = _commandState.value.copy(selectedMinistry = validKey)
        }
    }

    /** Updates policy controls (budget allocation shares, import targets, doctrine). */
    fun updatePolicy(
        defenseShare: Double = activePolicy.defenseShare,
        infraShare: Double = activePolicy.infraShare,
        rdShare: Double = activePolicy.rdShare,
        socialShare: Double = activePolicy.socialShare,
        oilImport: Double = activePolicy.oilImportTarget,
        steelImport: Double = activePolicy.steelImportTarget,
        doctrine: TacticalDoctrine = activePolicy.targetDoctrine
    ) {
        if (oilImport != activePolicy.oilImportTarget || steelImport != activePolicy.steelImportTarget) importsFollowDemand = false
        val p = activePolicy
        if (defenseShare != p.defenseShare || infraShare != p.infraShare || rdShare != p.rdShare || socialShare != p.socialShare) {
            budgetFollowsTarget = false
        }
        activePolicy = activePolicy.copy(
            defenseShare = defenseShare,
            infraShare = infraShare,
            rdShare = rdShare,
            socialShare = socialShare,
            targetDoctrine = doctrine,
            oilImportTarget = oilImport,
            steelImportTarget = steelImport
        )
        publishAll()
    }

    /**
     * Advances one month: projects and covert ops are billed, the domestic + world turn is stepped
     * (research costs are deducted inside the engine step), the result is committed to the autosave slot
     * with its history row in one transaction, and the next turn is prepared. If billing or the step throws,
     * the simulation is rolled back to the turn's start (no double billing on retry) and the error rethrown.
     */
    fun advanceTurn(): TurnSnapshot {
        check(!regimeCrisisPending) { "체제 전환 위기를 결단하기 전에는 턴을 진행할 수 없습니다." }
        val completedTurn = engine.state.turn
        val wasRegimeCollapsed = engine.state.stability <= 0.0
        val resolvedCrisis = _crisisState.value?.takeIf { it.isResolved && it.eventId != RegimeTransition.EVENT_ID }
        val opinionBefore = engine.state.publicOpinion
        val warBefore = activeWarTarget
        val worldBefore = worldState

        val rollback = saves.capture(snapshot())
        val castBefore = castCoordinator.checkpoint()
        val eraBefore = era.state
        val successionBefore = lastPlayerSuccession
        var snapshot: TurnSnapshot
        val collapsed: Boolean
        val session: SessionState
        // The cast step stays inside the rollback too: a retry must not record a step's chronicle facts twice.
        try {
            val result = stepSimulation()
            snapshot = result.snapshot
            updateWarTarget(result)
            lastPlayerSuccession = result.playerSuccession
            leaderNotice = result.playerSuccession?.let { PlayerSuccessionNotice.result(it, turnEngine.playerNation) }
            if (wasRegimeCollapsed) {
                engine.state.stability = 0.0
                snapshot = snapshot.copy(stability = 0.0)
            }
            val extended = _sessionState.value.phase == SessionPhase.EXTENDED
            // The under-20 streak starts after the extended grace, so the campaign's T120 trough is not judged; <= 0 still is.
            val streakJudged = extended && completedTurn > CAMPAIGN_TURNS + CrisisDirector.EXTENDED_GRACE_TURNS
            val lowStreak = if (streakJudged && snapshot.stability < RegimeTransition.LOW_STABILITY) reignRecords.lowStabilityStreak + 1 else 0
            reignRecords = reignRecords.after(snapshot).copy(lowStabilityStreak = lowStreak)

            // 3. Phase change (campaign complete at T120, regime collapse in any phase), decided before the commit
            collapsed = wasRegimeCollapsed || engine.state.stability <= 0.0 || snapshot.stability <= 0.0 ||
                lowStreak >= RegimeTransition.LOW_STABILITY_TURNS
            // POLITICS_PLAN §3.3: the first two extended collapses raise the regime-transition crisis; the third ends the reign.
            if (collapsed && extended && reignRecords.regimeCrises < RegimeTransition.MAX_CRISES) regimeCrisisPending = true
            // Seating the scheduled successor first: the cast step reads the new government's leaning and reserved names.
            session = _sessionState.value.let { it.copy(playerLeaderName = seatPlayerLeader() ?: it.playerLeaderName) }
            // Settled before the cast step: the debate's record line must still show the previous advice.
            desk.settleAll()
            briefings.settleNarration(eraItems())
            advanceCast(completedTurn, resolvedCrisis, warBefore, result.playerSuccession, opinionBefore)
            captureDesk(completedTurn, resolvedCrisis, result, worldBefore, warBefore)
        } catch (e: Throwable) {
            lastPlayerSuccession = successionBefore
            rollback?.let { capture -> runCatching { rollBackTo(capture, castBefore, eraBefore) }.exceptionOrNull()?.let(e::addSuppressed) }
            throw e
        }
        val turnsCompleted = completedTurn
        val phase = when {
            collapsed && !regimeCrisisPending -> SessionPhase.ENDED
            session.phase == SessionPhase.CAMPAIGN && completedTurn >= CAMPAIGN_TURNS -> SessionPhase.CAMPAIGN_COMPLETE
            else -> session.phase
        }
        val halted = !phase.acceptsTurns
        _sessionState.value = if (halted) {
            session.copy(
                activeView = WarRoomScreenView.SCORECARD,
                phase = phase,
                // The official score is computed once; an extended reign that ends keeps the T120 one.
                finalScorecard = session.finalScorecard ?: engine.getEndingScorecard(),
                turnsCompleted = turnsCompleted
            )
        } else {
            session.copy(turnsCompleted = turnsCompleted)
        }
        closeEra(completedTurn, phase)

        // 4. Commit autosave + history (single transaction); a halted session queues no turn narration (continue plans T121)
        commitCompletedTurn(completedTurn)
        if (halted) {
            audio.stopAll()
            // The T120 result screen writes its chapter (an ended session's chapters are already templates).
            if (phase == SessionPhase.CAMPAIGN_COMPLETE) requestChapters()
            return snapshot
        }

        // 5. Next turn (prepareTurn queues its narration, settled by the next turn's end)
        _sessionState.value = _sessionState.value.copy(activeView = WarRoomScreenView.BRIEFING)
        val narrativeBefore = briefings.narrative.entries
        prepareTurn()
        if (briefings.narrative.entries !== narrativeBefore) persistShownNarrative()
        // The last command was already summarised into the new briefing.
        _commandState.value = _commandState.value.copy(lastFeedback = null)
        return snapshot
    }

    /** Steps 1-2 of [advanceTurn]: project / covert-op billing, then the domestic + world step. */
    private fun stepSimulation(): TurnEngineResult {
        val state = engine.state
        val month = projects.advanceMonth(state)
        if (crisis.addFlags(month.flags)) publishSessionFlags()
        // A completed amendment takes effect before this month's step, so the step already runs under the new government.
        month.amendedTo?.let { changeGovernment(it, GovernmentChangeCause.AMENDMENT) }
        val completedOps = covert.advanceMonth(state, playerNation())
        if (completedOps.isNotEmpty()) {
            pendingOrders = pendingOrders.copy(covertOperations = pendingOrders.covertOperations + completedOps)
        }
        afterBillingHook?.invoke()

        research.sync(engine)
        if (importsFollowDemand) activePolicy = DefaultPolicy.withDemandImports(activePolicy, state)
        if (budgetFollowsTarget && _sessionState.value.phase == SessionPhase.EXTENDED) {
            activePolicy = DefaultPolicy.withFiscalTarget(activePolicy, state)
        }
        turnEngine.playerOppositionLeader = castCoordinator.oppositionLeaderName
        val result = turnEngine.step(activePolicy, pendingOrders, activeWarTarget)
        pendingOrders = PlayerOrders()
        lastWorldPhase = result.worldPhaseResult
        research.afterStep(engine)
        return result
    }

    /** The engine ends a war by armistice (APS 100) or forced peace; the rival's WAR_CRISIS can open one (§2.9). */
    private fun updateWarTarget(result: TurnEngineResult) {
        warNotice = null
        val ended = activeWarTarget
        if (ended != null && !result.snapshot.isAtWar) {
            activeWarTarget = null
            warNotice = "- 휴전 협정 발효: ${enemyName(ended)}과(와)의 전쟁이 ${TurnClock.dotted(result.snapshot.turn)}에 종결되었습니다."
        }
        val declared = result.declaredWar
        if (declared != null && activeWarTarget == null) {
            activeWarTarget = declared
            // The engine only sets isAtWar at its next step; set it now so this turn's DEFCON, audio and flags see the war.
            engine.state.isAtWar = true
            warNotice = "- 긴급: ${enemyName(declared)}이(가) 우리나라에 선전포고했습니다. 전시 체제(DEFCON 1)로 전환합니다."
        }
    }

    private fun enemyName(target: WarTarget): String =
        target.targetNationId?.let { NationId.fromString(it)?.displayName ?: it } ?: "적국"

    private fun commitCompletedTurn(completedTurn: Int) {
        val modal = _crisisState.value
        val selectedLabel = modal?.choices?.firstOrNull { it.choiceId == modal.selectedChoiceId }?.label
        val history = TurnHistoryRecord(
            slotId = SaveGameRecord.AUTOSAVE_SLOT,
            turnNumber = completedTurn,
            year = TurnClock.year(completedTurn),
            month = TurnClock.month(completedTurn),
            worldNews = _briefingState.value.worldNews,
            previousTurnEval = _briefingState.value.previousTurnAudit,
            activeCrisisId = modal?.eventId,
            activeCrisisTitle = modal?.title,
            selectedChoiceId = modal?.selectedChoiceId,
            selectedChoiceLabel = selectedLabel,
            eventFlags = crisis.eventFlags.sorted(),
            customPlayerCommand = _commandState.value.lastFeedback?.rawCommand
        )
        val committed = saves.commitTurn(autosaveName(), snapshot(), history).isSuccess
        lastCommitSucceeded = committed
        if (!committed) return
        newCampaignPending = false
        activeSlotId = SaveGameRecord.AUTOSAVE_SLOT

        writeActCheckpoint()
    }

    /** Act checkpoint of the reached turn: the only writer of slots 11..13; a failure here never interrupts the turn. */
    private fun writeActCheckpoint() {
        val reachedTurn = engine.state.turn
        ACT_CHECKPOINTS[reachedTurn]?.let { slot ->
            val actNumber = slot - 9
            saves.saveWithHistories(slot, "Act $actNumber 개시 (${TurnClock.dotted(reachedTurn)})", snapshot(), SaveGameRecord.AUTOSAVE_SLOT)
        }
    }

    /**
     * The new turn showed an AI briefing after the commit: re-save the autosave (and the act checkpoint written by that
     * commit) so a load replays it. Skipped when the commit failed, so the autosave never runs ahead of its histories.
     */
    private fun persistShownNarrative() {
        if (lastCommitSucceeded == true && saveAutosave()) writeActCheckpoint()
    }

    /** Navigates between the Situation Room views. */
    fun navigateTo(view: WarRoomScreenView) {
        if (view == WarRoomScreenView.CRISIS_MODAL) showAdvisors()
        _sessionState.value = _sessionState.value.copy(activeView = view)
    }

    fun deriveDynamicStateFlags(state: com.ironmillennium.core.engine.model.SimulationState, defcon: Int): Set<String> =
        crisis.deriveDynamicStateFlags(state, defcon)

    fun calculateDefcon(): Int = DefconCalculator.of(engine.state)

    /** Test hook: runs between billing and the engine step (fault injection for the rollback path). */
    internal var afterBillingHook: (() -> Unit)? = null

    /** Test/debug hook: raises campaign event flags and republishes them. */
    internal fun addEventFlags(flags: Collection<String>) {
        crisis.addFlags(flags)
        publishSessionFlags()
    }

    // ---- National projects ----

    fun getAvailableProjects(): List<CanonicalNationalProject> = projects.available(engine.state)

    fun startProject(projectId: String): Boolean {
        val started = projects.start(projectId, engine.state) == ProjectStartResult.STARTED
        if (started) publishAll()
        return started
    }

    /** Cancels the active project with exactly [projectId], applying the partial refund. */
    fun cancelProject(projectId: String): Boolean {
        val cancelled = projects.cancel(projectId, engine.state)
        if (cancelled) publishAll()
        return cancelled
    }

    /** The running constitutional amendment (a project in [activeProjects]), if any. */
    val activeAmendment: NationalProjectState? get() = projects.activeAmendment

    /** Governments a constitutional amendment could target now; empty outside the extended reign, under a regime crisis or while one runs. */
    fun amendmentTargets(): List<Government> =
        if (amendmentBlocker() != null || projects.activeAmendment != null) emptyList() else ConstitutionalAmendment.targets(government)

    /** Starts the constitutional amendment toward [target] (POLITICS_PLAN P5); it takes effect through [changeGovernment] when done. */
    fun startAmendment(target: Government): ProjectStartResult {
        val result = amendmentBlocker() ?: projects.startAmendment(government, target, engine.state)
        if (result == ProjectStartResult.STARTED) publishAll()
        return result
    }

    private fun amendmentBlocker(): ProjectStartResult? = when {
        _sessionState.value.phase != SessionPhase.EXTENDED -> ProjectStartResult.NOT_EXTENDED
        regimeCrisisPending -> ProjectStartResult.REGIME_CRISIS_PENDING
        else -> null
    }

    // ---- Research (engine-owned ResearchManager; costs are billed inside the engine step) ----

    /** Starts research on [techId] (exact id, or id without the `tech_` prefix, case-insensitive). */
    fun startResearch(techId: String): ActionResult = research.startResearch(engine, techId)

    /** Toggles the crash program; it applies to current research and to research started later. */
    fun setCrashProgram(active: Boolean) = research.setCrashProgram(engine, active)

    fun techTreeState(): TechTreeUiState = research.techTreeState(engine)

    // ---- Covert operations & diplomacy (World AI player orders) ----

    /** Concurrent covert operation cap (current tech tier, 1..5). */
    val maxConcurrentCovertOps: Int get() = CovertOpsManager.maxConcurrent(engine.state)

    /**
     * Launches a multi-month covert operation of [tier] (1..5) against [target]: upfront cost now, monthly
     * cost while running; on completion the matching world-AI action is resolved by the world phase.
     */
    fun launchCovertOp(target: String, tier: Int): ActionResult {
        val result = covert.launch(engine.state, _sessionState.value.playerNationId, target, tier)
        if (result.success) publishAll()
        return result
    }

    /** Queues a covert [op] against [target] for the next world phase. */
    fun queueCovertOp(target: NationId, op: ActionKey): Boolean {
        val action = CovertOpsManager.order(target, op, playerNation()) ?: return false
        pendingOrders = pendingOrders.copy(covertOperations = pendingOrders.covertOperations + action)
        return true
    }

    /** Queues a catalog diplomatic [action] toward [target] for the next world phase. */
    fun queueDiplomaticAction(target: NationId, action: ActionKey): Boolean {
        val meta = DiplomaticActionCatalog.CATALOG[action] ?: return false
        if (target == playerNation()) return false
        // A power struggle leaves one diplomatic slot per month (WORLD_AI §3.5).
        if (engine.state.powerStruggleTurns > 0 && pendingOrders.diplomaticProposals.isNotEmpty()) return false
        val proposal = CandidateAction(
            key = action,
            target = target,
            slot = DecisionSlot.DIPLOMACY,
            ppCost = meta.ppCost,
            moneyCost = meta.moneyCost,
            duration = meta.duration
        )
        pendingOrders = pendingOrders.copy(diplomaticProposals = pendingOrders.diplomaticProposals + proposal)
        return true
    }

    fun covertOpsState(): CovertOpsUiState = WorldScreensPresenter.presentCovertOps(
        world = worldState,
        player = playerNation(),
        activeOps = activeCovertOps,
        maxConcurrentOps = maxConcurrentCovertOps,
        isSweepActive = "state_intel_exposed" in crisis.eventFlags ||
            crisis.deriveDynamicStateFlags(engine.state, calculateDefcon()).contains("state_intel_exposed")
    )

    fun diplomacyState(): DiplomacyMatrixUiState = WorldScreensPresenter.presentDiplomacy(
        world = worldState,
        player = playerNation(),
        playerNationName = _sessionState.value.playerNationName,
        turn = engine.state.turn,
        lastUnOutcomes = lastWorldPhase?.unResolutionOutcomes.orEmpty()
    )

    // ---- AI content reports ----

    /**
     * Reports the most recent AI-generated text, or the stored [kind] text of [turn] when given; null when there is
     * nothing to report.
     */
    fun reportGeneratedContent(
        reason: AiReportReason,
        note: String? = null,
        turn: Int? = null,
        kind: NarrativeKind = NarrativeKind.BRIEFING
    ): Long? = briefings.report(gameStateRepository.aiContentReports, activeSlotId, reason, note, turn, kind)

    /** Reports the AI paragraphs of era chapter [number] (1-based, as [eraChapters] lists them); null without such. */
    fun reportEraChapter(reason: AiReportReason, note: String?, number: Int): Long? {
        val digest = era.closed.getOrNull(number - 1) ?: return null
        return reportGeneratedContent(reason, note, requireNotNull(digest.metrics).turn, NarrativeKind.ERA)
    }

    /** Displayed AI text and budget misses of this session (persisted with every save). */
    internal val narrative: NarrativeStore get() = briefings.narrative

    /** Writes every stored report as JSONL to [path]; returns the number of reports written. */
    fun exportContentReports(path: Path): Int {
        path.toAbsolutePath().parent?.let { Files.createDirectories(it) }
        return Files.newBufferedWriter(path).use { gameStateRepository.aiContentReports.exportJsonl(it) }
    }

    // ---- Persistence & Multi-Slot Save/Load API (0 autosave, 1..10 manual, 11..13 read-only act checkpoints) ----

    override fun listSaveSlots(): List<SaveSlotMetadata> = saves.listSlots()

    /**
     * Saves into manual slot 1..10 with the autosave's turn histories, in one transaction. Before a new
     * campaign's first commit slot 0 still holds the previous campaign's histories, so none are copied.
     */
    override fun saveSession(slotId: Int, saveName: String): Boolean {
        if (slotId !in SaveGameRecord.MANUAL_SLOTS) return false
        val resolvedName = saveName.trim().ifBlank {
            "${_sessionState.value.playerNationName}-Turn${engine.state.turn}-Slot$slotId"
        }
        val historiesFrom = if (newCampaignPending) null else SaveGameRecord.AUTOSAVE_SLOT
        if (!saves.saveWithHistories(slotId, resolvedName, snapshot(), historiesFrom)) return false
        activeSlotId = slotId
        return true
    }

    /**
     * Restores [slotId] into a freshly built engine (correct scorecard baselines), mirrors it into the autosave
     * (histories included) and prepares the restored turn — or opens the scorecard of a finished campaign.
     * A world state that is unreadable or off-turn is refused (see [lastLoadNotice]); a pre-v2 save without one
     * loads with a rebuilt initial world and a notice.
     */
    override fun loadSession(slotId: Int): Boolean {
        lastLoadNotice = null
        if (slotId !in SaveGameRecord.ALL_SLOTS) return false
        val loaded = saves.load(slotId) ?: return false
        val meta = loaded.save
        val iso = meta.playerNationId.uppercase()
        val restored = saves.restoreEngine(loaded) ?: return refuseLoad("슬롯 $slotId 의 국가 상태를 복원할 수 없습니다.")
        val savedWorld = loaded.worldState
        val world = when {
            savedWorld != null && savedWorld.turn == restored.state.turn -> savedWorld
            savedWorld != null || !meta.worldStateJson.isNullOrBlank() -> return refuseLoad(
                "슬롯 $slotId 의 세계 정세 데이터가 손상되었거나 턴이 맞지 않아(국가 턴 ${restored.state.turn}) 불러오지 않았습니다."
            )
            else -> {
                lastLoadNotice = "슬롯 $slotId 에 세계 정세 데이터가 없어 초기 정세로 다시 구성했습니다."
                WorldState.initial(restored.state.turn)
            }
        }

        val extras = loaded.extras
        extras?.damagedFields?.takeIf { it.isNotEmpty() }?.let { fields ->
            val notice = "슬롯 $slotId 의 세션 데이터 일부(${fields.joinToString(", ")})를 읽지 못해 기본값으로 불러왔습니다."
            lastLoadNotice = listOfNotNull(lastLoadNotice, notice).joinToString(" ")
        }
        resetTransientTurnState()
        briefings.restore(extras?.narrative ?: NarrativeStore.EMPTY)
        desk.restore(extras?.desk, extras?.deskShown)
        warNotice = extras?.warNotice
        leaderNotice = extras?.leaderNotice
        restoreSimulation(loaded, restored, world, current = null)
        castCoordinator.restore(extras?.cast, extras?.chronicle.orEmpty(), turnEngine.playerNation, gameSeed, worldState.leaders.values.toSet())
        identity = NationIdentity.of(iso, meta.playerNationName, NationIdentity.loadDefinition(iso))
        newCampaignPending = false
        lastCommitSucceeded = null
        crisisTurn = -1
        audio.resetDefcon(calculateDefcon())

        val phase = extras?.phase ?: SessionPhase.CAMPAIGN
        val gameOver = !phase.acceptsTurns
        val stats = extras?.stats ?: SessionStats(turnsCompleted = meta.currentTurn - 1)
        _crisisState.value = null
        _commandState.value = CommandConsolePresenter.present(
            engine.state, activePolicy, selectedMinistry = _commandState.value.selectedMinistry, ministers = ministers()
        )
        _sessionState.value = SessionState(
            activeView = if (gameOver) WarRoomScreenView.SCORECARD else WarRoomScreenView.BRIEFING,
            currentTurn = meta.currentTurn,
            playerNationId = iso,
            playerNationName = meta.playerNationName,
            playerLeaderName = seatPlayerLeader() ?: meta.playerLeader,
            phase = phase,
            // Pre-v4 finished saves have no frozen scorecard; their engine history ends at the final turn.
            finalScorecard = if (phase == SessionPhase.CAMPAIGN) null else extras?.officialScorecard ?: engine.getEndingScorecard(),
            turnsCompleted = stats.turnsCompleted,
            totalDirectivesIssued = stats.directivesIssued,
            totalCrisesResolved = stats.crisesResolved,
            totalBlackSwansEncountered = stats.blackSwansEncountered,
            eventFlags = crisis.eventFlags
        )
        activeSlotId = slotId

        restoreEra(extras, stats.turnsCompleted)
        if (gameOver) {
            audio.stopAll()
            // The press and letters of the last month played, as the scorecard showed them before the save.
            val last = stats.turnsCompleted
            desk.archive(
                last, gameSeed, castCoordinator.cast, engine.history.filter { it.turn < last }.takeLast(2), meta.playerNationName,
                Leaning.of(governmentIdeology), extended = last > CAMPAIGN_TURNS
            )
            if (phase == SessionPhase.ENDED) closeEra(last, phase) else requestChapters()
        } else {
            audio.startAmbient()
            prepareTurn(extras?.turnCrisis)
            _sessionState.value = _sessionState.value.copy(activeView = WarRoomScreenView.BRIEFING)
        }
        if (slotId != SaveGameRecord.AUTOSAVE_SLOT) {
            // Autosave mirrors the loaded slot (after prepareTurn, so it records this turn's crisis) and its history.
            saves.saveWithHistories(SaveGameRecord.AUTOSAVE_SLOT, autosaveName(), snapshot(), slotId)
        }
        return true
    }

    /**
     * The saved digests, or for an older save digests rebuilt from the records it still keeps: they may lack some of a
     * period ("기록 부족") unless the chronicle never reached its cap; only the latest closed period gets a window grade.
     */
    private fun restoreEra(extras: SessionExtras?, completed: Int) {
        val saved = extras?.era
        if (saved != null) {
            era.restore(saved)
            return
        }
        val records = extras?.chronicle.orEmpty()
        val partial = extras?.cast == null || records.size >= NarrativePolicy.CHRONICLE_MAX_ENTRIES
        era.rebuild(records, completed, partial) { d, end -> eraMetrics(d.chapter, d.fromTurn, end, windowGrade = end == completed) }
    }

    /** Deletes slot 0..10; act checkpoints 11..13 are read-only and only the act-checkpoint writer touches them. */
    override fun deleteSession(slotId: Int): Boolean {
        if (slotId !in SaveGameRecord.ALL_SLOTS || slotId in SaveGameRecord.ACT_CHECKPOINT_SLOTS) return false
        saves.delete(slotId)
        return true
    }

    private fun refuseLoad(reason: String): Boolean {
        lastLoadNotice = reason
        return false
    }

    /** Installs [loaded]'s engine, world, managers and queued orders; screens and session stats are left alone. */
    private fun restoreSimulation(loaded: LoadedSession, restored: IronMillenniumEngine, world: WorldState, current: HistoricalEvent?) {
        val extras = loaded.extras
        engine = restored
        turnEngine = newTurnEngine(restored, world, extras?.gameSeed ?: Random.nextLong())
        projects.restore(loaded.activeProjects, loaded.completedProjectIds, extras?.commandProjectSequence ?: 0)
        crisis.restore(loaded.save.eventFlags, loaded.resolvedEventIds, current, extras?.eventLastResolved.orEmpty())
        aftermath.restore(extras?.aftermath ?: AftermathState())
        activePolicy = extras?.policy ?: DefaultPolicy.BASE
        importsFollowDemand = extras?.importsFollowDemand ?: true
        budgetFollowsTarget = extras?.budgetFollowsTarget ?: true
        activeWarTarget = extras?.warTarget
        reignRecords = extras?.reignRecords ?: ReignRecords.fromHistory(restored.history)
        regimeCrisisPending = extras?.regimeCrisisPending ?: false
        research.restore(extras?.crashProgramActive ?: false)
        covert.restore(extras?.covertOps.orEmpty())
        directives.limiter.restore(extras?.directiveUses.orEmpty())
        diplomacy.restore(extras?.diplomacy?.uses.orEmpty(), extras?.diplomacy?.pendingReply)
        pendingOrders = extras?.pendingOrders ?: PlayerOrders()
        lastWorldPhase = loaded.lastWorldPhase
    }

    /** Undoes a failed [advanceTurn] from the turn-start capture and cast checkpoint, keeping the still-open crisis. */
    private fun rollBackTo(capture: LoadedSession, cast: CastCoordinator.Checkpoint, eraState: EraState) {
        val restored = saves.restoreEngine(capture) ?: return
        restoreSimulation(capture, restored, capture.worldState ?: worldState, crisis.currentEvent)
        castCoordinator.rollBack(cast)
        era.restore(eraState)
        warNotice = capture.extras?.warNotice
        leaderNotice = capture.extras?.leaderNotice
        publishSessionFlags()
        publishAll()
    }

    /** Writes the current state to the autosave slot without a history entry. */
    fun saveAutosave(saveName: String? = null): Boolean =
        saves.save(SaveGameRecord.AUTOSAVE_SLOT, saveName?.takeIf { it.isNotBlank() } ?: autosaveName(), snapshot())

    fun hasAutosave(): Boolean = saves.hasSave(SaveGameRecord.AUTOSAVE_SLOT)

    fun getSaveSlot(slotId: Int): SaveSlotMetadata? =
        if (slotId in SaveGameRecord.ALL_SLOTS) saves.slot(slotId) else null

    private fun autosaveName(): String =
        "${_sessionState.value.playerNationName}-${TurnClock.year(engine.state.turn)}-Autosave"

    private fun snapshot(): SessionSnapshot {
        val session = _sessionState.value
        val modal = _crisisState.value
        return SessionSnapshot(
            state = engine.state,
            research = engine.research,
            nationId = session.playerNationId,
            nationName = session.playerNationName,
            leaderName = session.playerLeaderName,
            ideology = government.labelKo,
            eventFlags = crisis.eventFlags,
            resolvedEventIds = crisis.resolvedEventIds,
            activeProjects = projects.activeProjects,
            completedProjectIds = projects.completedProjectIds,
            worldState = worldState,
            extras = SessionExtras(
                gameSeed = gameSeed,
                policy = activePolicy,
                importsFollowDemand = importsFollowDemand,
                budgetFollowsTarget = budgetFollowsTarget,
                warTarget = activeWarTarget,
                stats = SessionStats(
                    directivesIssued = session.totalDirectivesIssued,
                    crisesResolved = session.totalCrisesResolved,
                    blackSwansEncountered = session.totalBlackSwansEncountered,
                    turnsCompleted = session.turnsCompleted
                ),
                covertOps = covert.activeOps,
                crashProgramActive = crashProgramActive,
                commandProjectSequence = projects.commandSequence,
                researchJson = StateSerialization.serializeResearch(engine.research),
                phase = session.phase,
                officialScorecard = session.finalScorecard,
                engineHistory = engine.history.toList(),
                turnCrisis = TurnCrisis(crisisTurn, modal?.eventId, modal?.selectedChoiceId, desk.advisable.takeIf { it.isNotEmpty() }, desk.excused),
                pendingOrders = pendingOrders,
                worldFeedback = lastWorldPhase?.playerFeedbackMessages,
                unOutcomes = lastWorldPhase?.unResolutionOutcomes.orEmpty(),
                warNotice = warNotice,
                leaderNotice = leaderNotice,
                difficulty = engine.difficulty,
                eventLastResolved = crisis.lastResolvedTurns,
                reignRecords = reignRecords,
                directiveUses = directives.limiter.uses,
                regimeCrisisPending = regimeCrisisPending,
                narrative = briefings.narrative,
                cast = castCoordinator.cast,
                chronicle = castCoordinator.records,
                desk = desk.facts,
                deskShown = desk.shown,
                aftermath = aftermath.state,
                diplomacy = DiplomacyLog(diplomacy.limiter.uses, diplomacy.pendingReply),
                era = era.state
            ),
            cabinet = if (identity.persistCabinet) ministers().values else null
        )
    }

    // ---- Internals ----

    private fun playerNation(): NationId = NationId.fromString(_sessionState.value.playerNationId) ?: NationId.KOR

    private fun newTurnEngine(engine: IronMillenniumEngine, world: WorldState, seed: Long): TurnEngine =
        TurnEngine(
            playerEngine = engine,
            worldState = world,
            gameSeed = seed,
            playerNation = NationId.fromString(engine.state.nationIso) ?: NationId.KOR
        )

    private fun resetTransientTurnState() {
        pendingOrders = PlayerOrders()
        lastWorldPhase = null
        warNotice = null
        leaderNotice = null
        lastPlayerSuccession = null
        briefings.reset()
        _commandState.value = _commandState.value.copy(lastFeedback = null)
    }

    private fun publishSessionFlags() {
        _sessionState.value = _sessionState.value.copy(eventFlags = crisis.eventFlags)
    }

    /** Republishes dashboard and command console from the live state, keeping a still-pending crisis visible. */
    private fun publishAll(lastFeedback: CommandFeedbackState? = _commandState.value.lastFeedback) {
        val session = _sessionState.value
        val pending = _crisisState.value?.takeIf { !it.isResolved }
        _dashboardState.value = DashboardPresenter.present(
            state = engine.state,
            activeCrisis = pending?.let(DashboardPresenter::crisisDisplay),
            nationId = session.playerNationId,
            nationName = session.playerNationName,
            leaderName = session.playerLeaderName,
            leaderLeaning = Leaning.of(governmentIdeology),
            theaterLabel = identity.theaterLabel,
            difficulty = engine.difficulty
        )
        _commandState.value = CommandConsolePresenter.present(
            state = engine.state,
            policyControls = activePolicy,
            selectedMinistry = _commandState.value.selectedMinistry,
            lastFeedback = lastFeedback,
            activeProjects = projects.activeProjects,
            ministers = ministers()
        )
    }
}
