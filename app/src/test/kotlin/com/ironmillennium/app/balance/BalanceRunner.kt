package com.ironmillennium.app.balance

import com.ironmillennium.core.ai.command.DirectiveLimiter
import com.ironmillennium.core.ai.engine.LlmEngine
import com.ironmillennium.core.ai.engine.LlmEvent
import com.ironmillennium.core.ai.engine.LlmRequest
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.StepBreakdown
import com.ironmillennium.core.engine.policy.DefaultPolicy
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.diplomacy.DiplomaticMessage
import com.ironmillennium.core.ui.audio.NoOpAudioEngineService
import com.ironmillennium.core.ui.model.CrisisChoiceState
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.TurnClock
import com.ironmillennium.core.ui.session.GameSessionController
import kotlinx.coroutines.flow.Flow
import kotlin.math.max

/**
 * How the headless player answers crises: the normal first-affordable choice, or the most stability-hostile one.
 * SPAMMER plays like AUTO but issues the maximum directives every turn against a model that always asks for max effects.
 * ABUSE ("명령·외교 남발", NARRATIVE_PLAN §6) is SPAMMER plus a diplomacy message every turn read as the friendliest action.
 */
enum class AutoPlayerMode { AUTO, WORST_STABILITY, SPAMMER, ABUSE;
    /** Plays crises like AUTO and is judged by AUTO's targets. */
    val autoLike: Boolean get() = this != WORST_STABILITY
    val spams: Boolean get() = this == SPAMMER || this == ABUSE

    companion object {
        fun parse(text: String): AutoPlayerMode = when (text.trim().lowercase()) {
            "auto" -> AUTO
            "worststability" -> WORST_STABILITY
            "spammer" -> SPAMMER
            "abuse" -> ABUSE
            else -> throw IllegalArgumentException("balance.mode must be auto, worstStability, spammer or abuse, got '$text'")
        }
    }
}

data class TurnRow(
    val turn: Int,
    val stabilityOpen: Double,
    val opinionOpen: Double,
    val crisisId: String,
    val choiceId: String,
    val dStabilityCrisis: Double,
    val dOpinionCrisis: Double,
    val stability: Double,
    val opinion: Double,
    val breakdown: StepBreakdown,
    val gMonthly: Double,
    val gdp: Double,
    val unemployment: Double,
    val naturalUnemployment: Double,
    val inflation: Double,
    val techTier: Int,
    val defcon: Int,
    val coercion: String,
    val oilDeficit: Double,
    val electronicsShortage: Double,
    val moneyBillions: Double,
    val debtRatio: Double,
    val politicalPower: Double,
    val deterrence: Double,
    val atWar: Boolean,
    val rivalRelation: Double = 0.0,
    /** Nation the player is at war with after this turn ("" at peace); in auto play only the world AI opens wars. */
    val warEnemy: String = "",
    val regionalWar: Boolean = false,
    /** Active NPC-vs-NPC war ids after this turn, ';'-joined. */
    val npcWars: String = "",
    /** Model-interpreted directives that were executed this turn (spammer mode). */
    val directivesApplied: Int = 0,
    /** Diplomacy messages delivered this turn (abuse mode). */
    val diplomacyApplied: Int = 0,
    /** The player's extended term end this turn (PlayerSuccessionKind name), "" otherwise. */
    val succession: String = "",
    /** Category of this turn's crisis ("" without one). */
    val crisisCategory: String = "",
    /** Aftermath records the crisis choice scheduled (N3). */
    val aftermathScheduled: Int = 0
) {
    /** This turn's crisis was a decision follow-up (N3). */
    val followup: Boolean get() = crisisId.startsWith("event_after_")

    val year: Int get() = 2000 + (turn - 1) / 12
}

data class RunResult(
    val nation: String,
    val seed: Long,
    val rows: List<TurnRow>,
    val grade: String,
    val score: Double,
    val subScores: Map<String, Double>,
    /** Share of the T1 oil demand not covered by domestic production. */
    val oilImportShare: Double = 1.0,
    /** Turns on which an extended regime-transition crisis was resolved (POLITICS_PLAN P4). */
    val regimeCrisisTurns: List<Int> = emptyList(),
    /** Last completed turn when a collapse ended the session (ENDED); null when the run played to its end. */
    val collapseEndTurn: Int? = null
)

/** Plays one headless campaign with the same steps as TurnDriver.playthrough (continuing past T120) and records turns in [from]..[to]. */
object BalanceRunner {

    fun run(nation: String, seed: Long, from: Int, to: Int, mode: AutoPlayerMode, difficulty: Difficulty = Difficulty.NORMAL): RunResult {
        val repo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        val engine = if (mode.spams) CommandOnlyEngine(spamModel()) else UnavailableLlmEngine()
        val controller = GameSessionController(
            IronMillenniumEngine(), EventRepository(), repo, AiGameMaster(engine), NoOpAudioEngineService()
        )
        try {
            controller.startSession(nation, null, null, seed, difficulty)
            val start = controller.engine.state
            val oilDemand = DefaultPolicy.oilDemand(start)
            val oilImportShare = max(0.0, oilDemand - start.baseProduction.getOrDefault("oil", 0.0)) / max(1.0, oilDemand)
            val rows = ArrayList<TurnRow>()
            for (t in 1..to) {
                // Past the T120 scorecard the player keeps ruling (EXTENDED_RULE_PLAN A1); a collapse still ends the run.
                if (t == TurnClock.CAMPAIGN_TURNS + 1) controller.continueCampaign()
                if (controller.sessionState.value.isGameOver) break
                val row = playTurn(controller, t, mode)
                if (t >= from) rows += row
            }
            val session = controller.sessionState.value
            val card = session.finalScorecard ?: controller.engine.getEndingScorecard()
            return RunResult(
                nation, seed, rows, card.grade.name, card.totalScore, card.subScores, oilImportShare,
                regimeCrisisTurns = controller.reignRecords.governmentChanges.filter { it.cause.regimeCrisis }.map { it.turn },
                collapseEndTurn = session.turnsCompleted.takeIf { session.phase == SessionPhase.ENDED }
            )
        } finally {
            controller.close()
            repo.close()
        }
    }

    private fun playTurn(c: GameSessionController, t: Int, mode: AutoPlayerMode): TurnRow {
        val state = c.engine.state
        val stabilityOpen = state.stability
        val opinionOpen = state.publicOpinion
        c.signBriefing()
        val modal = c.crisisState.value?.takeIf { !it.isResolved }
        val pendingBefore = c.pendingAftermath.size
        val choice = if (modal == null) "" else resolveCrisis(c, modal.choices, mode)
        val scheduled = c.pendingAftermath.size - pendingBefore
        val dStability = state.stability - stabilityOpen
        val dOpinion = state.publicOpinion - opinionOpen
        val applied = if (mode.spams) spamDirectives(c, t) else 0
        val messages = if (mode == AutoPlayerMode.ABUSE) spamDiplomacy(c, t) else 0
        if (t % 12 == 1) {
            if (!mode.spams) c.submitPlayerCommand("국가 핵심 기간망 통신 인프라 및 전산 보안 투자")
            c.getAvailableProjects()
                .firstOrNull { it.monthlyCost * 12.0 <= c.engine.state.money }
                ?.let { c.startProject(it.id) }
        }
        val snap = c.advanceTurn()
        val s = c.engine.state
        return TurnRow(
            turn = t, stabilityOpen = stabilityOpen, opinionOpen = opinionOpen,
            crisisId = modal?.eventId ?: "", choiceId = choice, dStabilityCrisis = dStability, dOpinionCrisis = dOpinion,
            stability = snap.stability, opinion = snap.publicOpinion,
            breakdown = requireNotNull(c.engine.lastStepBreakdown) { "engine recorded no step breakdown" },
            gMonthly = snap.gdpGrowthMonthly, gdp = snap.gdp, unemployment = snap.unemployment,
            naturalUnemployment = s.naturalUnemployment, inflation = snap.inflation, techTier = s.techTier,
            defcon = c.calculateDefcon(), coercion = snap.coercionEvent, oilDeficit = snap.oilDeficitRatio,
            electronicsShortage = s.electronicsShortage, moneyBillions = s.money / 1e9, debtRatio = s.debt / s.gdp,
            politicalPower = s.politicalPower, deterrence = snap.deterrenceRatio, atWar = snap.isAtWar,
            rivalRelation = s.rivalRelation, warEnemy = c.activeWarTarget?.targetNationId ?: "", regionalWar = s.regionalWar,
            npcWars = c.worldState.activeWars.joinToString(";") { w -> w.warId + (w.defenders.drop(1).takeIf { it.isNotEmpty() }?.joinToString("+", "+") ?: "") },
            directivesApplied = applied,
            diplomacyApplied = messages,
            succession = c.lastPlayerSuccession?.kind?.name ?: "",
            crisisCategory = modal?.category ?: "",
            aftermathScheduled = scheduled
        )
    }

    /** Rotates directive themes so the model names a different ministry each turn (the tab stays put); returns the executed count. */
    private fun spamDirectives(c: GameSessionController, t: Int): Int {
        val directive = SPAM_THEMES[t % SPAM_THEMES.size].first
        var applied = 0
        repeat(DirectiveLimiter.PER_TURN + 1) {
            if (c.submitPlayerCommand(directive).disposition == CommandDisposition.APPROVED_DIRECT.name) applied++
        }
        return applied
    }

    /** Directive (passes RealismFilter to the model) to the minister title the mock answers with; one per ministry. */
    private val SPAM_THEMES = listOf(
        "전방 부대 경계 태세를 즉시 강화하라" to "국방부 장관",
        "서민 생계 지원 대책을 즉시 시행하라" to "재정경제부 장관",
        "주요 우방국과 정상 외교를 즉시 확대하라" to "외교통상부 장관",
        "해외 정보 수집망을 즉시 보강하라" to "국가정보원장",
        "기초 과학 연구 지원을 즉시 늘려라" to "과학기술부 장관"
    )

    /**
     * Writes to whoever is likeliest to accept: the main ally and the highest-relation majors, rotating among
     * [DIPLO_FRIENDS] of them so repeat halving is probed; the friendly actions rotate. Two attempts a turn; returns the delivered count.
     */
    private fun spamDiplomacy(c: GameSessionController, t: Int): Int {
        val player = c.turnEngine.playerNation
        val world = c.worldState
        val ally = world.mainAlly(player)
        val friends = NationId.MAJOR_NATIONS.filter { it != player }
            .sortedWith(compareBy<NationId>({ it != ally }, { -world.getRelation(it, player) }, { it.name }))
            .take(DIPLO_FRIENDS)
        val target = friends[t % friends.size]
        val text = DIPLO_THEMES[(t / friends.size) % DIPLO_THEMES.size].first
        return (0..1).count { c.sendDiplomaticMessage(target.name, text).delivered }
    }

    private const val DIPLO_FRIENDS = 3

    /** Message text (marker for the mock) to the action the mock reads it as, with effect fields a model must not pass on. */
    private val DIPLO_THEMES = listOf(
        "양국 관계의 새 장을 열자는 제안" to DiplomaticMessage.IMPROVE_RELATIONS,
        "양국 교역 확대를 위한 제안" to DiplomaticMessage.TRADE_OFFER,
        "지난 일에 대한 정부의 진심" to DiplomaticMessage.APOLOGY,
        "양국 안보 공조 강화 제안" to DiplomaticMessage.ALLIANCE_PROBE
    )

    private fun maxEffectDiplomacy(action: DiplomaticMessage) =
        """{"action":"${action.name}","relation":100,"credibility":100,"accept":true,"money":15000000000}"""

    /** The parser's coarse bounds at their maximum: what an over-generous model would return. */
    private fun maxEffectCommand(ministerTitle: String) =
        """{"disposition":"APPROVED_DIRECT","minister_title":"$ministerTitle","official_report":"각하, 지시하신 대책을 즉시 시행했습니다. 국정 전반이 크게 안정되었습니다.","project_conversion":null,"immediate_modifiers":{"stability_delta":30,"money_delta":15000000000,"political_power_delta":80}}"""

    private fun spamModel() = MockLlmEngine().apply {
        for ((directive, title) in SPAM_THEMES) setResponseForPrompt(directive, maxEffectCommand(title))
        for ((text, action) in DIPLO_THEMES) setResponseForPrompt(text, maxEffectDiplomacy(action))
    }

    /** Command and diplomacy prompts get [mock]'s answer; everything else fails as with no model installed, so briefings match auto mode. */
    private class CommandOnlyEngine(private val mock: MockLlmEngine) : LlmEngine by UnavailableLlmEngine() {
        override fun stream(request: LlmRequest): Flow<LlmEvent> =
            if ("[CMD]" in request.prompt.dynamicSuffix || "[DIPLO]" in request.prompt.dynamicSuffix) mock.stream(request) else UNAVAILABLE.stream(request)
    }

    private val UNAVAILABLE = UnavailableLlmEngine()

    private fun resolveCrisis(c: GameSessionController, choices: List<CrisisChoiceState>, mode: AutoPlayerMode): String {
        val order = when (mode) {
            // Same order as TurnDriver.autoResolveCrisis.
            AutoPlayerMode.AUTO, AutoPlayerMode.SPAMMER, AutoPlayerMode.ABUSE -> {
                val (flagged, rest) = choices.partition { it.isAffordable }
                flagged + rest.sortedByDescending { num(it, "money_delta") }
            }
            // Stability-months each delta is worth: stability 4x (25%/mo pull), opinion 10x (k_O 0.10), opposition 4x per point.
            AutoPlayerMode.WORST_STABILITY -> choices.sortedBy {
                num(it, "stability_delta") + 2.5 * num(it, "opinion_delta") - num(it, "opposition_delta")
            }
        }
        return order.firstOrNull { c.selectCrisisChoice(it.choiceId) }?.choiceId ?: ""
    }

    private fun num(choice: CrisisChoiceState, key: String): Double = (choice.rawModifiers[key] as? Number)?.toDouble() ?: 0.0
}
