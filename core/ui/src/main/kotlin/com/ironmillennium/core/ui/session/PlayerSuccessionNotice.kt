package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.GovernmentSystem
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.agent.PlayerSuccession
import com.ironmillennium.core.engine.world.agent.PlayerSuccessionKind
import java.util.Locale

/** Briefing lines (Korean) for the player's extended elections and successions (POLITICS_PLAN P3). */
object PlayerSuccessionNotice {

    private val HONEYMOON = "새 정부 허니문으로 야당 압력이 ${SimulationConstants.OPPOSITION_HONEYMOON.toInt()} 줄어듭니다."

    /** Presidential systems elect a president; every other democracy goes to a general election. */
    fun electionName(nation: NationId): String =
        if (LeaderSuccession.RULES[nation]?.system == GovernmentSystem.PRESIDENTIAL) "대통령 선거" else "총선"

    /** The term-end result shown in the next briefing's last-action summary. */
    fun result(s: PlayerSuccession, nation: NationId): String {
        val old = s.previous.name
        val new = s.next.name
        val shift = "정부 성향 ${lean(s.previous.ideology)} → ${lean(s.next.ideology)}."
        val vote = s.rulingVoteShare?.let { share ->
            "여당 득표율 ${pct(share, 1)}% (선거 당시 지지율 ${pct(s.opinion, 0)}%, 여당 유지 확률 ${pct(100.0 * (s.keepProbability ?: 0.0), 0)}%)."
        }.orEmpty()
        return when (s.kind) {
            PlayerSuccessionKind.RE_ELECTED -> "- ${electionName(nation)}: 현직 $old 재선. $vote"
            PlayerSuccessionKind.RULING_SUCCESSOR ->
                "- ${electionName(nation)}: 여당 후보 $new 당선, $old 퇴임. $vote ${if (lean(s.previous.ideology) == lean(s.next.ideology)) "정부 성향(${lean(s.next.ideology)})은 그대로입니다." else shift} $HONEYMOON"
            PlayerSuccessionKind.OPPOSITION_WIN -> "- ${electionName(nation)}: 야당 후보 $new 당선, 정권 교체. $vote $shift $HONEYMOON"
            PlayerSuccessionKind.RECONFIRMED -> "- 지도부 재신임: $old 연임."
            PlayerSuccessionKind.DESIGNATED_SUCCESSOR -> "- 지명 후계자 승계: $old → $new. $shift $HONEYMOON"
            PlayerSuccessionKind.POWER_STRUGGLE ->
                "- 권력 투쟁: $old 실각, $new 집권. $shift ${SimulationConstants.POWER_STRUGGLE_TURNS}개월간 외교 행동은 " +
                    "한 달 1건으로 제한되고 다른 나라와의 관계 변화가 절반으로 줄어듭니다."
        }
    }

    /** The chronicle fact of a term end (NARRATIVE_PLAN N2): no figures, Korean names only. */
    fun chronicle(s: PlayerSuccession): String {
        val old = s.previous.name.substringBefore(" (")
        val new = s.next.name.substringBefore(" (")
        return when (s.kind) {
            PlayerSuccessionKind.RE_ELECTED -> "선거에서 현직 $old 재선"
            PlayerSuccessionKind.RULING_SUCCESSOR -> "선거에서 여당 후보 $new 당선"
            PlayerSuccessionKind.OPPOSITION_WIN -> "선거에서 야당 $new 당선, 정권 교체"
            PlayerSuccessionKind.RECONFIRMED -> "지도부 재신임, $old 연임"
            PlayerSuccessionKind.DESIGNATED_SUCCESSOR -> "지명 후계자 $new 승계"
            PlayerSuccessionKind.POWER_STRUGGLE -> "권력 투쟁 끝에 $new 집권"
        }
    }

    /** The [MEMORY] memo of a term end: outcome and the whole Korean name, never cut (at most about 12 chars). */
    fun memo(s: PlayerSuccession): String {
        val old = s.previous.name.substringBefore(" (")
        val new = s.next.name.substringBefore(" (")
        return when (s.kind) {
            PlayerSuccessionKind.RE_ELECTED -> "선거: $old 재선"
            PlayerSuccessionKind.RULING_SUCCESSOR -> "선거: 여당 $new 당선"
            PlayerSuccessionKind.OPPOSITION_WIN -> "선거: 야당 $new 집권"
            PlayerSuccessionKind.RECONFIRMED -> "$old 연임"
            PlayerSuccessionKind.DESIGNATED_SUCCESSOR -> "후계자 $new 승계"
            PlayerSuccessionKind.POWER_STRUGGLE -> "권력 투쟁: $new 집권"
        }
    }

    /** The term-end month's warning: the election odds on today's opinion, or the power-struggle line for other regimes. */
    fun upcoming(term: LeaderTerm, government: Government, opinion: Double, nation: NationId): String {
        if (government == Government.DEMOCRACY) {
            val p = LeaderSuccession.keepProbability(opinion)
            return "- 이번 달 말 ${electionName(nation)}: 현재 지지율 ${pct(opinion, 0)}%면 여당 유지 확률 ${pct(100.0 * p, 0)}%입니다. " +
                "이번 달 결정 뒤의 지지율로 판정합니다."
        }
        val threshold = government.powerStruggleBelow?.let { " 안정도가 ${it.toInt()} 미만이면 권력 투쟁이 벌어집니다." }.orEmpty()
        return "- 이번 달 말 ${term.name} 지도부 임기 만료.$threshold"
    }

    private fun lean(ideology: Double) = Leaning.of(ideology).labelKo

    private fun pct(v: Double, digits: Int) = String.format(Locale.US, "%.${digits}f", v)
}
