package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.command.DirectiveLimiter
import com.ironmillennium.core.ai.command.DirectiveUse
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.narrativeSeed
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.TurnEngine
import com.ironmillennium.core.engine.world.diplomacy.MessageVerdict
import com.ironmillennium.core.engine.world.diplomacy.PlayerDiplomacyRules
import com.ironmillennium.core.engine.world.diplomacy.PlayerMessageResolver
import com.ironmillennium.core.ui.model.DiplomacyFeedbackState
import kotlinx.coroutines.runBlocking
import java.util.Locale

/** A delivered message: the engine's [verdict] on [target] and the relation change actually applied. */
data class DiplomacyExchange(val target: NationId, val label: String, val verdict: MessageVerdict, val relationChange: Double)

data class DiplomacyOutcome(val feedback: DiplomacyFeedbackState, val exchange: DiplomacyExchange? = null)

/**
 * Free diplomacy (NARRATIVE_PLAN §3.7): a player's message to a major nation's leader is read as one closed action (model,
 * else keywords), judged and applied by the engine, and answered by that leader's reply letter next month. Its own CMD-style
 * budget: [DirectiveLimiter.PER_TURN] message a turn, the review PP cost, halving per earlier message to the same nation.
 */
class DiplomacyDirector(private val aiGameMaster: AiGameMaster) {

    /** Messages inside the window, keyed by target nation; persisted in the session extras. */
    val limiter = DirectiveLimiter()

    /** This turn's answer, delivered with next turn's letters; persisted so a mid-turn save or rollback keeps it. */
    var pendingReply: LetterFact? = null
        private set

    fun restore(uses: List<DirectiveUse>, pending: LetterFact?) {
        limiter.restore(uses)
        pendingReply = pending
    }

    /** Hands this turn's answer to the desk (turn end). */
    fun takeReply(): LetterFact? = pendingReply.also { pendingReply = null }

    /**
     * Refusals (bad target, [enemy] at war with the player, text, data or budget) cost nothing and call no model. Blocks
     * via runBlocking for the model's deadline: call off the UI thread.
     */
    fun send(targetCode: String, text: String, turnEngine: TurnEngine, gameSeed: Long, enemy: NationId?): DiplomacyOutcome {
        val rules = PlayerDiplomacyRules.CURRENT
            ?: return refused("외교 서한 데이터를 읽지 못했습니다: ${PlayerDiplomacyRules.loadFailure ?: "messages.json 없음"}")
        val player = turnEngine.playerNation
        val world = turnEngine.worldState
        val target = NationId.fromString(targetCode.trim())?.takeIf { it.isMajor && it != player }
            ?: return refused("서한은 주요국 정상에게만 보낼 수 있습니다: ${NationId.MAJOR_NATIONS.filter { it != player }.joinToString(", ") { it.name }}")
        // No player-requested ceasefire exists, and a friendly action must not soften the war's own course.
        if (target == enemy) return refused("${target.displayName}과(와)는 전쟁 중이라 서한을 보낼 수 없습니다. 전쟁은 휴전 협정으로만 끝납니다.")
        val leader = world.leaders[target] ?: return refused("${target.displayName}에는 서한을 받을 지도자가 없습니다.")
        val message = text.trim()
        if (message.isEmpty() || message.length > rules.maxChars) return refused("서한은 1~${rules.maxChars}자로 작성하십시오 (현재 ${message.length}자).")
        val turn = turnEngine.turn
        if (limiter.remaining(turn) == 0) {
            return refused("이번 달 정상 서한 ${DirectiveLimiter.PER_TURN}건을 이미 보냈습니다. 다음 달에 다시 보내십시오.")
        }

        val read = runBlocking {
            aiGameMaster.interpretDiplomacy(message, player.name, target.name, narrativeSeed(gameSeed, turn, NarrativeKind.LETTER, "diplo.${target.name}"))
        }
        val action = read ?: rules.classify(message)
        val prior = limiter.priorUses(target.name, turn)
        val verdict = PlayerMessageResolver.judge(world, player, target, action, rules, prior, gameSeed)
        limiter.take(target.name, turn)
        val relation = turnEngine.applyPlayerMessage(target, verdict.effect)
        CrisisDirector.adjustPoliticalPower(turnEngine.playerEngine.state, -DirectiveLimiter.BASE_PP_COST.toDouble())
        pendingReply = LetterFact(target, leader, action.name, verdict.accepted)

        val label = rules.rule(action).label
        val effects = listOfNotNull(
            "관계 ${signed(relation)}",
            verdict.effect.credibility.takeIf { it != 0.0 }?.let { "신뢰도 ${signed(it)}" },
            verdict.effect.grievanceRelief.takeIf { it > 0.0 }?.let { "상대 불만 -${fmt(it)}" },
            verdict.effect.tradeGdpShare.takeIf { it > 0.0 }?.let { "수출 계약 +$${fmt(it * turnEngine.playerEngine.state.gdp / 1e9)}B" },
            "정치력 -${DirectiveLimiter.BASE_PP_COST}"
        )
        val report = "${target.displayName} 정상에게 '$label' 서한을 전달했습니다. 결과: ${if (verdict.accepted) "수용" else "거부"} " +
            "(${effects.joinToString(", ")}). 답신은 다음 달 서한함에 도착합니다."
        return DiplomacyOutcome(
            DiplomacyFeedbackState(true, report, target.displayName, label, byModel = read != null, accepted = verdict.accepted),
            DiplomacyExchange(target, label, verdict, relation)
        )
    }

    private fun refused(report: String) = DiplomacyOutcome(DiplomacyFeedbackState(delivered = false, report = report))

    private fun signed(v: Double) = String.format(Locale.US, "%+.1f", v)

    private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)
}
