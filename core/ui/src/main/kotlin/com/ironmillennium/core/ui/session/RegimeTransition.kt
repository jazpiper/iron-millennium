package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.TurnEngine
import com.ironmillennium.core.ui.model.GovernmentChangeCause

/**
 * Extended-reign regime-transition crisis (POLITICS_PLAN §3.3): the first [MAX_CRISES] collapses of an extended reign raise
 * it instead of ENDED, and the turn cannot advance until one choice is taken. Built in code, never drawn from the event
 * repository. The headless auto-player takes the first listed choice (군부 집권, the highest stability reset).
 */
object RegimeTransition {

    const val EVENT_ID = "regime_transition_crisis"
    const val MAX_CRISES = 2
    /** GDD §8.1's second collapse condition, judged in the extended reign only: stability under this for [LOW_STABILITY_TURNS] turns. */
    const val LOW_STABILITY = 20.0
    const val LOW_STABILITY_TURNS = 3
    const val MILITARY_RELATION_DELTA = -15.0
    const val REVOLUTION_TREASURY_LOSS = 0.10
    const val MARTIAL_LAW_OPPOSITION = 20.0

    /** [newRegime] choices also lift public opinion to at least [stability]; martial law keeps the old government's opinion. */
    enum class Choice(val id: String, val cause: GovernmentChangeCause, val stability: Double, val newRegime: Boolean) {
        MILITARY("regime_military", GovernmentChangeCause.MILITARY_TAKEOVER, 40.0, newRegime = true),
        REVOLUTION("regime_revolution", GovernmentChangeCause.REVOLUTION, 35.0, newRegime = true),
        MARTIAL_LAW("regime_martial_law", GovernmentChangeCause.MARTIAL_LAW, 25.0, newRegime = false);

        fun target(current: Government): Government = when (this) {
            MILITARY -> Government.MILITARY
            REVOLUTION -> revolutionTarget(current)
            MARTIAL_LAW -> current
        }

        companion object {
            fun byId(id: String): Choice? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
        }
    }

    /** The revolution swings to the opposite camp: a democracy falls to one-party rule, any other regime to democracy. */
    fun revolutionTarget(current: Government): Government =
        if (current == Government.DEMOCRACY) Government.ONE_PARTY else Government.DEMOCRACY

    /** Martial law can be declared once per reign: after it the next crisis offers only the two transitions. */
    fun available(martialLawUsed: Boolean): List<Choice> =
        if (martialLawUsed) Choice.entries - Choice.MARTIAL_LAW else Choice.entries

    fun event(current: Government, choices: List<Choice>): HistoricalEvent = HistoricalEvent(
        id = EVENT_ID,
        title = "체제 전환 위기",
        description = "정부가 통치력을 잃었습니다. 전국에서 시위가 이어지고 각 부처가 지시를 따르지 않습니다. " +
            "군 지휘부와 재야 세력, 현 정부가 저마다 수습안을 내놓았습니다. 결단하기 전에는 다음 달로 넘어갈 수 없습니다.",
        category = "정치",
        trigger = EventTrigger(),
        choices = choices.map { choice(it, current) }
    )

    private fun choice(choice: Choice, current: Government): EventChoice {
        val target = choice.target(current)
        val democracyExit = current == Government.DEMOCRACY && target != Government.DEMOCRACY
        val exitNote = if (democracyExit) " 민주국가와의 관계는 추가로 ${(-SimulationConstants.DEMOCRACY_EXIT_RELATION_DELTA).toInt()} 내려가고 이후에도 계속 멀어집니다." else ""
        return when (choice) {
            Choice.MILITARY -> EventChoice(
                choiceId = choice.id,
                label = "군부 집권: 군 지휘부에 정부를 넘긴다",
                expectedImpact = "체제 ${current.labelKo} → ${target.labelKo}, 새 지도자 취임. 안정도 ${choice.stability.toInt()}, " +
                    "지지율 최소 ${choice.stability.toInt()}, 모든 주요국과의 관계 ${MILITARY_RELATION_DELTA.toInt()}, 야당 압력 0.$exitNote",
                ministerQuip = "군 지휘부: \"질서 회복이 먼저입니다. 정치는 그다음입니다.\""
            )
            Choice.REVOLUTION -> EventChoice(
                choiceId = choice.id,
                label = "혁명 정부 수립: 재야 세력이 새 체제를 세운다",
                expectedImpact = "체제 ${current.labelKo} → ${target.labelKo}, 새 지도자 취임. 안정도 ${choice.stability.toInt()}, " +
                    "지지율 최소 ${choice.stability.toInt()}, 국고 −${(REVOLUTION_TREASURY_LOSS * 100).toInt()}%, ${SimulationConstants.REGIME_GROWTH_DRAG_TURNS}개월간 성장률 " +
                    "−${(SimulationConstants.REGIME_GROWTH_DRAG_ANNUAL * 100).toInt()}%p.$exitNote",
                ministerQuip = "재야 대표: \"낡은 체제로는 이 위기를 넘을 수 없습니다.\""
            )
            Choice.MARTIAL_LAW -> EventChoice(
                choiceId = choice.id,
                label = "체제 유지: 계엄을 선포하고 강경 진압한다",
                expectedImpact = "현 체제(${current.labelKo})와 지도자를 유지합니다. 안정도 ${choice.stability.toInt()}, " +
                    "야당 압력 +${MARTIAL_LAW_OPPOSITION.toInt()}. 다음 체제 위기에서는 고를 수 없습니다.",
                ministerQuip = "치안 책임자: \"계엄은 시간을 벌 뿐, 불만을 없애지는 못합니다.\""
            )
        }
    }

    /** The choice's own costs and stability reset on the live state; the government change itself is the session's. */
    fun applyCosts(choice: Choice, turnEngine: TurnEngine) {
        val state = turnEngine.playerEngine.state
        when (choice) {
            Choice.MILITARY -> {
                turnEngine.shiftPlayerRelations(MILITARY_RELATION_DELTA)
                state.opposition = 0.0
            }
            Choice.REVOLUTION -> {
                state.money *= 1.0 - REVOLUTION_TREASURY_LOSS
                state.regimeGrowthDragTurns = SimulationConstants.REGIME_GROWTH_DRAG_TURNS
            }
            Choice.MARTIAL_LAW -> state.opposition += MARTIAL_LAW_OPPOSITION
        }
        state.stability = choice.stability
        // New-regime support: without it stability sinks back toward the old government's opinion trough.
        if (choice.newRegime) state.publicOpinion = maxOf(state.publicOpinion, choice.stability)
    }
}
