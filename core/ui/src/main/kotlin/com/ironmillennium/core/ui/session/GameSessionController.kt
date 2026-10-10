package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.model.*
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.project.CanonicalNationalProject
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.AudioEngineService
import com.ironmillennium.core.ui.audio.createDefaultAudioService
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.wireframe.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Interactive Game Session Controller and Presentation Orchestrator.
 * Fully integrates :core:ui, :core:engine, :core:ai, and :core:database across the 120-turn lifecycle.
 * Strictly adheres to docs/ARCHITECTURE.md §2 and docs/UI_UX_SPEC.md §5 & §6.
 */
class GameSessionController(
    var engine: IronMillenniumEngine = IronMillenniumEngine(),
    val eventRepository: EventRepository = EventRepository(),
    val gameStateRepository: GameStateRepository = GameStateRepository("jdbc:sqlite::memory:"),
    val aiGameMaster: AiGameMaster = AiGameMaster(),
    val audioService: AudioEngineService = createDefaultAudioService()
) {

    companion object {
        const val MAX_CONCURRENT_PROJECTS = 3
    }

    // Active Policy Controls
    var activePolicy: PolicyControls = PolicyControls(
        defenseShare = 0.25,
        infraShare = 0.20,
        rdShare = 0.15,
        socialShare = 0.20,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 150.0,
        steelImportTarget = 35.0
    )

    // Active War Target (if wartime combat is ongoing)
    var activeWarTarget: WarTarget? = null

    // Multi-year Projects
    val activeProjects: MutableList<NationalProjectState> = mutableListOf()
    val completedProjectIds: MutableSet<String> = mutableSetOf()

    // Active flags triggered throughout the campaign
    val activeEventFlags: MutableSet<String> = mutableSetOf()

    // Track executed/resolved events to prevent repeat triggers of generic crises
    val resolvedEventIds: MutableSet<String> = mutableSetOf()

    // Track previous DEFCON level to detect threat escalations
    private var previousDefcon: Int = 5

    // Current pending crisis event
    private var currentCrisisEvent: HistoricalEvent? = null

    // Flow states for reactive presentation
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
            val eventsDir = listOf(
                File("data/events"),
                File("../data/events"),
                File("../../data/events")
            ).firstOrNull { it.exists() && it.isDirectory }

            if (eventsDir != null) {
                val count = eventRepository.loadFromDirectory(eventsDir)
                if (count > 0) {
                    gameStateRepository.seedHistoricalEvents(eventRepository.getAllEvents())
                }
            }
        }
    }

    /**
     * Initializes or restarts a campaign session for a specific nation.
     */
    fun startSession(
        nationId: String = "KOR",
        nationName: String? = null,
        leaderName: String? = null
    ) {
        val iso = nationId.trim().uppercase()
        val simulationState = NationStateFactory.createSimulationState(iso)
        engine = IronMillenniumEngine(simulationState)

        val nationSummary = NationStateFactory.listPlayableNations().firstOrNull { it.id.equals(iso, ignoreCase = true) }
        val nationDef = try { NationStateFactory.loadNationDefinition(iso) } catch (_: Exception) { null }

        val resolvedNationName = nationName.takeIf { !it.isNullOrBlank() }
            ?: nationDef?.name
            ?: nationSummary?.name
            ?: when (iso) {
                "USA" -> "미국"
                "JPN" -> "일본"
                "CHN" -> "중국"
                "RUS" -> "러시아"
                "DEU" -> "독일"
                "GBR" -> "영국"
                "FRA" -> "프랑스"
                "IND" -> "인도"
                "BRA" -> "브라질"
                else -> "대한민국"
            }

        val resolvedLeaderName = leaderName.takeIf { !it.isNullOrBlank() }
            ?: nationDef?.leader
            ?: nationSummary?.leader
            ?: when (iso) {
                "USA" -> "빌 클린턴"
                "JPN" -> "오부치 게이조"
                "CHN" -> "장쩌민"
                "RUS" -> "블라디미르 푸틴 (대행)"
                "DEU" -> "게르하르트 슈뢰더"
                "GBR" -> "토니 블레어"
                "FRA" -> "자크 시라크"
                "IND" -> "아탈 비하리 바지파이"
                "BRA" -> "페르난두 엔히키 카르도주"
                else -> "김대중"
            }

        val resolvedIdeology = nationDef?.ideology ?: nationSummary?.ideology ?: "민주주의"

        // Scale strategic resource import targets according to national consumption
        val monthlyGdpB = (engine.state.gdp / 12.0) / 1e9
        val civOil = 0.12 * monthlyGdpB
        val civSteel = 0.08 * engine.state.industrialTier * monthlyGdpB
        var milOil = 0.0
        var milSteel = 0.0
        for ((code, count) in engine.state.forces) {
            val u = UnitRegistry.REGISTRY[code]
            if (u != null && count > 0) {
                milOil += u.oilUpkeep * count
                milSteel += u.steelUpkeep * count
            }
        }
        val baseOilProd = engine.state.baseProduction.getOrDefault("oil", 0.0)
        val baseSteelProd = engine.state.baseProduction.getOrDefault("steel", 0.0)
        val neededOil = max(150.0, (civOil + milOil - baseOilProd) * 1.1)
        val neededSteel = max(35.0, (civSteel + milSteel - baseSteelProd) * 1.1)
        activePolicy = activePolicy.copy(
            oilImportTarget = neededOil,
            steelImportTarget = neededSteel
        )

        activeProjects.clear()
        completedProjectIds.clear()
        activeEventFlags.clear()
        resolvedEventIds.clear()
        previousDefcon = calculateDefcon()

        _sessionState.value = SessionState(
            activeView = WarRoomScreenView.BRIEFING,
            currentTurn = 1,
            maxTurns = 120,
            playerNationId = iso,
            playerNationName = resolvedNationName,
            playerLeaderName = resolvedLeaderName,
            isGameOver = false,
            finalScorecard = null,
            eventFlags = activeEventFlags
        )

        // Initial save slot setup
        val saveRecord = SaveGameRecord(
            slotId = 0,
            saveName = "$resolvedNationName-2000-Autosave",
            currentYear = 2000,
            currentMonth = 1,
            currentTurn = 1,
            playerNationId = iso,
            playerNationName = resolvedNationName,
            playerLeader = resolvedLeaderName,
            ideology = resolvedIdeology
        )
        gameStateRepository.saveGame(saveRecord)

        audioService.playLoop(AudioClipId.BUNKER_AMBIENT)
        prepareTurn()
    }

    /**
     * Prepares turn content (evaluates crisis events, AI briefing, updates screen states).
     */
    private fun prepareTurn() {
        val turn = engine.state.turn
        val year = 2000 + (turn - 1) / 12
        val month = ((turn - 1) % 12) + 1
        val nationId = _sessionState.value.playerNationId

        // Dispatch teletype audio cue on briefing dossier arrival
        audioService.playSfx(AudioClipId.TELETYPE_KEY)

        // 1. Adapt AI Persona based on geopolitical environment
        val currentDefcon = calculateDefcon()
        val persona = aiGameMaster.adaptPersona(
            stability = engine.state.stability.toInt(),
            defcon = currentDefcon,
            isAtWar = engine.state.isAtWar,
            approvalRating = engine.state.publicOpinion.toInt()
        )

        // 2. Query matching crisis events including dynamic state flags
        val dynamicFlags = deriveDynamicStateFlags(engine.state, currentDefcon)
        val allFlags = activeEventFlags + dynamicFlags

        val candidateEvents = eventRepository.getEventsMatchingTriggers(
            year = year,
            month = month,
            nationId = nationId,
            activeFlags = allFlags
        ).filter { !resolvedEventIds.contains(it.id) }

        // Prioritize nation-specific events, then scheduled historical, then generic
        currentCrisisEvent = candidateEvents.sortedByDescending { ev ->
            when {
                ev.trigger.targetCountry?.equals(nationId, ignoreCase = true) == true -> 3
                ev.trigger.year != null -> 2
                else -> 1
            }
        }.firstOrNull()

        // Audio dispatching for crisis presentation & DEFCON worsening
        val defconWorsened = (previousDefcon > currentDefcon) && (currentDefcon <= 2)
        previousDefcon = currentDefcon

        val crisis = currentCrisisEvent
        if (crisis != null) {
            if (currentDefcon <= 2 || crisis.isBlackSwan || defconWorsened) {
                audioService.playSfx(AudioClipId.ALERT_KLAXON)
            } else {
                audioService.playSfx(AudioClipId.fromCue(crisis.sfxCue))
            }
        } else if (defconWorsened) {
            audioService.playSfx(AudioClipId.ALERT_KLAXON)
        }

        // 3. Update Briefing State with historical headlines or previous turn audit
        val scheduledEvent = currentCrisisEvent ?: eventRepository.getEventsForTurn(year, month).firstOrNull()
        val scheduledNews = scheduledEvent?.let { ev ->
            "${ev.title}: ${ev.description}"
        }

        val lastCmd = _commandState.value.lastFeedback?.let {
            "- 직전 통치 명령: \"${it.rawCommand}\" (${it.dispositionBadge}) 행정 반영 완료."
        }
        val lastChoice = _crisisState.value?.selectedChoiceId?.let {
            "- 직전 위기 결단: $it 조치 채택 및 현장 집행 착수."
        }
        val lastActionSummary = listOfNotNull(lastCmd, lastChoice).joinToString("\n").ifBlank { null }

        _briefingState.value = BriefingReportPresenter.present(
            state = engine.state,
            report = null,
            persona = persona,
            isSigned = false,
            scheduledEventNews = scheduledNews,
            lastActionSummary = lastActionSummary
        )

        // 4. Update Crisis Modal State
        val crisisModal = currentCrisisEvent?.let { ev ->
            CrisisModalPresenter.present(ev, engine.state)
        }
        _crisisState.value = crisisModal

        // 5. Update Dashboard State
        val activeCrisisDisplay = crisisModal?.let { cm ->
            ActiveCrisisDisplay(
                id = cm.eventId,
                title = cm.title,
                category = cm.category,
                description = cm.description,
                choices = cm.choices.map { c ->
                    CrisisChoiceItem(
                        choiceId = c.choiceId,
                        label = c.label,
                        expectedImpact = c.expectedImpact,
                        isAffordable = c.isAffordable,
                        costSummary = c.costSummary,
                        stateModifiers = c.rawModifiers
                    )
                },
                imageAssetPath = cm.imageAssetPath ?: "",
                fallbackKey = cm.imageFallbackKey ?: "fallback_general",
                sfxCue = cm.sfxCue ?: "alarm_siren"
            )
        }
        _dashboardState.value = DashboardPresenter.present(
            state = engine.state,
            activeCrisis = activeCrisisDisplay,
            nationId = _sessionState.value.playerNationId,
            nationName = _sessionState.value.playerNationName,
            leaderName = _sessionState.value.playerLeaderName
        )

        // 6. Update Command Console State
        _commandState.value = CommandConsolePresenter.present(
            state = engine.state,
            policyControls = activePolicy,
            selectedMinistry = _commandState.value.selectedMinistry,
            activeProjects = activeProjects
        )

        // 7. Update Session State
        _sessionState.value = _sessionState.value.copy(
            currentTurn = turn,
            eventFlags = allFlags
        )
    }

    /**
     * Signs and acknowledges the monthly confidential briefing dossier.
     */
    fun signBriefing() {
        audioService.playSfx(AudioClipId.CLASSIFIED_STAMP)
        _briefingState.value = _briefingState.value.copy(isSigned = true)
        // If an unresolved crisis is active, navigate to crisis modal; otherwise to dashboard
        if (_crisisState.value != null && _crisisState.value?.isResolved == false) {
            _sessionState.value = _sessionState.value.copy(activeView = WarRoomScreenView.CRISIS_MODAL)
        } else {
            _sessionState.value = _sessionState.value.copy(activeView = WarRoomScreenView.DASHBOARD)
        }
    }

    /**
     * Selects and resolves a crisis event choice (Option A, B, C, etc.).
     */
    fun selectCrisisChoice(choiceId: String): Boolean {
        val event = currentCrisisEvent ?: return false
        val choice = event.choices.firstOrNull { it.choiceId.equals(choiceId, ignoreCase = true) } ?: return false

        audioService.playSfx(AudioClipId.CLASSIFIED_STAMP)

        // Mark event as resolved to prevent recurring loops
        resolvedEventIds.add(event.id)

        // Apply state modifiers
        applyStateModifiers(choice.stateModifiers)

        // Update crisis modal state to resolved
        _crisisState.value = _crisisState.value?.copy(
            selectedChoiceId = choice.choiceId,
            isResolved = true
        )

        // Update session stats
        val wasBlackSwan = event.isBlackSwan
        _sessionState.value = _sessionState.value.copy(
            totalCrisesResolved = _sessionState.value.totalCrisesResolved + 1,
            totalBlackSwansEncountered = if (wasBlackSwan) _sessionState.value.totalBlackSwansEncountered + 1 else _sessionState.value.totalBlackSwansEncountered
        )

        // Refresh dashboard state
        _dashboardState.value = DashboardPresenter.present(
            state = engine.state,
            activeCrisis = null,
            nationId = _sessionState.value.playerNationId,
            nationName = _sessionState.value.playerNationName,
            leaderName = _sessionState.value.playerLeaderName
        )

        return true
    }

    /**
     * Evaluates a player free-text command using RealismFilter, applies immediate effects,
     * and provides instant ministerial response.
     */
    fun submitPlayerCommand(commandText: String): CommandFeedbackState {
        audioService.playSfx(AudioClipId.CLASSIFIED_STAMP)
        val feedback = CommandConsolePresenter.evaluateCommand(commandText, engine.state)
        val result = RealismFilter.evaluate(commandText, engine.state.techTier)
        val im = result.immediateModifiers

        engine.state.stability = max(0.0, min(100.0, engine.state.stability + im.stabilityDelta))
        engine.state.money = max(0.0, engine.state.money + im.moneyDelta)
        if (im.politicalPowerDelta != 0) {
            engine.state.publicOpinion = max(0.0, min(100.0, engine.state.publicOpinion + (im.politicalPowerDelta * 0.5)))
        }

        // If converted to multi-year national project, add to active projects
        if (result.disposition == CommandDisposition.ADAPTED_PROJECT && feedback.convertedProject != null) {
            activeProjects.add(feedback.convertedProject)
        }

        // Update command console state
        _commandState.value = _commandState.value.copy(
            lastFeedback = feedback,
            activeProjects = activeProjects.toList()
        )

        // Update session stats
        _sessionState.value = _sessionState.value.copy(
            totalDirectivesIssued = _sessionState.value.totalDirectivesIssued + 1
        )

        // Refresh dashboard state
        _dashboardState.value = DashboardPresenter.present(
            state = engine.state,
            activeCrisis = null,
            nationId = _sessionState.value.playerNationId,
            nationName = _sessionState.value.playerNationName,
            leaderName = _sessionState.value.playerLeaderName
        )

        return feedback
    }

    /**
     * Selects active ministry tab in the Command Console (View 4).
     */
    fun selectMinistry(ministryKey: String) {
        val validKey = when (ministryKey.uppercase()) {
            "1", "DEFENSE", "DEF" -> "DEFENSE"
            "2", "FINANCE", "FIN" -> "FINANCE"
            "3", "FOREIGN", "FOR" -> "FOREIGN"
            "4", "INTEL" -> "INTEL"
            "5", "SCIENCE_TECH", "SCI", "TECH" -> "SCIENCE_TECH"
            else -> ministryKey.uppercase()
        }
        if (CommandConsolePresenter.DEFAULT_MINISTERS.containsKey(validKey)) {
            _commandState.value = _commandState.value.copy(selectedMinistry = validKey)
        }
    }

    /**
     * Updates policy controls (budget allocation shares, import targets, doctrine).
     */
    fun updatePolicy(
        defenseShare: Double = activePolicy.defenseShare,
        infraShare: Double = activePolicy.infraShare,
        rdShare: Double = activePolicy.rdShare,
        socialShare: Double = activePolicy.socialShare,
        oilImport: Double = activePolicy.oilImportTarget,
        steelImport: Double = activePolicy.steelImportTarget,
        doctrine: TacticalDoctrine = activePolicy.targetDoctrine
    ) {
        activePolicy = PolicyControls(
            defenseShare = defenseShare,
            infraShare = infraShare,
            rdShare = rdShare,
            socialShare = socialShare,
            targetDoctrine = doctrine,
            oilImportTarget = oilImport,
            steelImportTarget = steelImport,
            recruitUnits = activePolicy.recruitUnits,
            disarmUnits = activePolicy.disarmUnits
        )

        _commandState.value = _commandState.value.copy(
            policy = PolicyAdjustmentState(
                defenseShare = defenseShare,
                infraShare = infraShare,
                rdShare = rdShare,
                socialShare = socialShare,
                oilImportTarget = oilImport,
                steelImportTarget = steelImport,
                targetDoctrine = doctrine.name
            )
        )
    }

    /**
     * Advances to the next monthly turn (1..120), executing simulation formulas,
     * deducting active project costs, committing to SQLite database, and preparing the next turn.
     */
    fun advanceTurn(): TurnSnapshot {
        val completedTurn = engine.state.turn
        val completedYear = 2000 + (completedTurn - 1) / 12
        val completedMonth = ((completedTurn - 1) % 12) + 1
        val wasRegimeCollapsed = engine.state.stability <= 0.0

        // 1. Advance multi-year projects & deduct monthly maintenance
        for (i in activeProjects.indices.reversed()) {
            val proj = activeProjects[i]
            val newRemaining = proj.remainingMonths - 1
            engine.state.money = max(0.0, engine.state.money - proj.monthlyCost)
            if (newRemaining <= 0) {
                // Project completed!
                activeProjects.removeAt(i)
                completedProjectIds.add(proj.projectId)
                val canonical = NationalProjectCatalog.getById(proj.projectId)
                if (canonical != null) {
                    val flagsList = mutableListOf<String>()
                    NationalProjectCatalog.applyRewards(canonical, engine.state, flagsList)
                    activeEventFlags.addAll(flagsList)
                } else {
                    engine.state.techTier = max(engine.state.techTier, proj.requiredTechTier)
                    engine.state.unlockedTechs += 1
                    engine.state.stability = min(100.0, engine.state.stability + 3.0)
                }
            } else {
                val progress = ((proj.durationMonths - newRemaining) * 100) / proj.durationMonths
                activeProjects[i] = proj.copy(
                    remainingMonths = newRemaining,
                    progressPercent = progress
                )
            }
        }
        _commandState.value = _commandState.value.copy(activeProjects = activeProjects.toList())

        // 2. Step engine simulation (pure deterministic mathematics)
        var snapshot = engine.step(activePolicy, activeWarTarget)
        if (wasRegimeCollapsed) {
            engine.state.stability = 0.0
            snapshot = snapshot.copy(stability = 0.0)
        }

        // 3. Persist turn history and save record into SQLite DB
        val historyRecord = TurnHistoryRecord(
            slotId = 0,
            turnNumber = completedTurn,
            year = completedYear,
            month = completedMonth,
            worldNews = _briefingState.value.worldNews,
            previousTurnEval = _briefingState.value.previousTurnAudit,
            activeCrisisId = currentCrisisEvent?.id,
            activeCrisisTitle = currentCrisisEvent?.title,
            selectedChoiceId = _crisisState.value?.selectedChoiceId,
            selectedChoiceLabel = _crisisState.value?.selectedChoiceId,
            eventFlags = activeEventFlags.toList(),
            customPlayerCommand = _commandState.value.lastFeedback?.rawCommand
        )
        gameStateRepository.recordTurnHistory(historyRecord)

        val nextTurn = engine.state.turn
        val nextYear = 2000 + (nextTurn - 1) / 12
        val nextMonth = ((nextTurn - 1) % 12) + 1

        val updatedSaveRecord = SaveGameRecord(
            slotId = 0,
            saveName = "${_sessionState.value.playerNationName}-$nextYear-Autosave",
            currentYear = nextYear.coerceIn(2000, 2009),
            currentMonth = nextMonth.coerceIn(1, 12),
            currentTurn = nextTurn.coerceIn(1, 120),
            playerNationId = _sessionState.value.playerNationId,
            playerNationName = _sessionState.value.playerNationName,
            playerLeader = _sessionState.value.playerLeaderName,
            ideology = "민주주의",
            eventFlags = activeEventFlags.toList()
        )
        gameStateRepository.saveGame(updatedSaveRecord)

        // 4. Check for campaign finish (turn > 120) or defeat (stability <= 0)
        if (completedTurn >= 120 || wasRegimeCollapsed || engine.state.stability <= 0.0 || snapshot.stability <= 0.0) {
            audioService.stopAll()
            val scorecard = engine.getEndingScorecard()
            _sessionState.value = _sessionState.value.copy(
                activeView = WarRoomScreenView.SCORECARD,
                isGameOver = true,
                finalScorecard = scorecard,
                turnsCompleted = completedTurn
            )
            return snapshot
        }

        // 5. Prepare next monthly turn
        _sessionState.value = _sessionState.value.copy(
            activeView = WarRoomScreenView.BRIEFING,
            turnsCompleted = completedTurn
        )
        prepareTurn()

        return snapshot
    }

    /**
     * Navigates between the 4 Situation Room views.
     */
    fun navigateTo(view: WarRoomScreenView) {
        _sessionState.value = _sessionState.value.copy(activeView = view)
    }

    fun deriveDynamicStateFlags(state: SimulationState, defcon: Int): Set<String> {
        val flags = mutableSetOf<String>()
        if (state.stability < 40.0) flags.add("state_stability_low")
        if (defcon <= 3) flags.add("state_defcon_le_3")
        if (state.inflation > 0.06) flags.add("state_inflation_high")
        if (state.gdp > 0 && (state.debt / state.gdp) > 0.60) flags.add("state_debt_ratio_high")
        if (state.publicOpinion < 35.0 || state.riotsCount > 0) flags.add("state_unrest_high")
        val pp = state.stability * 0.8 + state.publicOpinion * 0.2
        if (pp < 30.0) flags.add("state_pp_low")
        if (state.bilateralRelations < 30.0) flags.add("state_relation_crisis")
        if (state.borderProvocations > 0 || state.isAtWar) flags.add("state_border_tension_high")
        if (state.coercionEvents > 0) flags.add("state_intel_exposed")
        if (state.techTier >= 2) flags.add("state_covert_active")
        return flags
    }

    private fun calculateDefcon(): Int {
        return when {
            engine.state.isAtWar -> 1
            engine.state.stability < 35.0 -> 2
            engine.state.stability < 55.0 -> 3
            engine.state.stability < 75.0 -> 4
            else -> 5
        }
    }

    private fun applyStateModifiers(modifiers: Map<String, Any>) {
        val stab = (modifiers["stability_delta"] as? Number)?.toDouble() ?: 0.0
        val money = (modifiers["money_delta"] as? Number)?.toDouble() ?: 0.0
        val pp = (modifiers["political_power_delta"] as? Number)?.toDouble() ?: 0.0
        val op = (modifiers["opinion_delta"] as? Number)?.toDouble() ?: 0.0
        val readiness = (modifiers["military_readiness_delta"] as? Number)?.toDouble() ?: 0.0
        val flag = modifiers["add_flag"] as? String

        if (stab != 0.0) {
            engine.state.stability = max(0.0, min(100.0, engine.state.stability + stab))
        }
        if (money != 0.0) {
            engine.state.money = max(0.0, engine.state.money + money)
        }
        if (pp != 0.0) {
            engine.state.publicOpinion = max(0.0, min(100.0, engine.state.publicOpinion + pp))
        }
        if (op != 0.0) {
            engine.state.publicOpinion = max(0.0, min(100.0, engine.state.publicOpinion + op))
        }
        if (readiness != 0.0) {
            engine.state.supplyLevel = max(0.0, min(100.0, engine.state.supplyLevel + readiness))
        }
        if (!flag.isNullOrBlank()) {
            activeEventFlags.add(flag)
        }
    }

    /**
     * Returns canonical projects from catalog eligible for current tech tier and not active/completed.
     */
    fun getAvailableProjects(): List<CanonicalNationalProject> {
        return NationalProjectCatalog.getAll().filter { proj ->
            proj.requiredTier <= engine.state.techTier &&
            activeProjects.none { it.projectId.equals(proj.id, ignoreCase = true) } &&
            !completedProjectIds.contains(proj.id)
        }
    }

    /**
     * Initiates a national project checking tech tier requirements, treasury funds, and concurrency cap.
     */
    fun startProject(projectId: String): Boolean {
        val project = NationalProjectCatalog.getById(projectId) ?: return false
        if (activeProjects.size >= MAX_CONCURRENT_PROJECTS) return false
        if (engine.state.techTier < project.requiredTier) return false
        if (engine.state.money < project.monthlyCost) return false
        if (activeProjects.any { it.projectId.equals(project.id, ignoreCase = true) }) return false
        if (completedProjectIds.contains(project.id)) return false

        val instance = NationalProjectState(
            projectId = project.id,
            projectName = project.name,
            durationMonths = project.durationMonths,
            remainingMonths = project.durationMonths,
            monthlyCost = project.monthlyCost,
            requiredTechTier = project.requiredTier,
            progressPercent = 0
        )
        activeProjects.add(instance)
        _commandState.value = _commandState.value.copy(activeProjects = activeProjects.toList())
        return true
    }

    /**
     * Cancels an active project and applies partial political power / treasury refund.
     */
    fun cancelProject(projectId: String): Boolean {
        val index = activeProjects.indexOfFirst { it.projectId.equals(projectId, ignoreCase = true) }
        if (index == -1) return false
        val active = activeProjects[index]
        val canonical = NationalProjectCatalog.getById(active.projectId)

        val monthsElapsed = active.durationMonths - active.remainingMonths
        val spentMoney = monthsElapsed * active.monthlyCost
        val treasuryRefundRate = canonical?.treasuryRefundRate ?: 0.0
        val ppRefundRate = canonical?.politicalPowerRefundRate ?: 0.50

        val treasuryRefund = spentMoney * treasuryRefundRate
        if (treasuryRefund > 0.0) {
            engine.state.money += treasuryRefund
        }
        val ppRefund = ppRefundRate * 10.0
        engine.state.publicOpinion = min(100.0, engine.state.publicOpinion + ppRefund)

        activeProjects.removeAt(index)
        _commandState.value = _commandState.value.copy(activeProjects = activeProjects.toList())
        return true
    }
}

/**
 * Extension helper bridging NationalProjectCatalog.applyRewards with Set<String> session state.
 */
fun NationalProjectCatalog.applyRewards(
    project: CanonicalNationalProject,
    state: SimulationState,
    eventFlags: Set<String>
) {
    val list = mutableListOf<String>()
    applyRewards(project, state, list)
    if (eventFlags is MutableSet<*>) {
        @Suppress("UNCHECKED_CAST")
        (eventFlags as MutableSet<String>).addAll(list)
    }
}

