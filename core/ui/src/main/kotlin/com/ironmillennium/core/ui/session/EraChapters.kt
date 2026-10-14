package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.narrative.NarrativeEntry
import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativePrompts
import com.ironmillennium.core.ai.narrative.NarrativeSource
import com.ironmillennium.core.ui.model.ChronicleType
import com.ironmillennium.core.ui.model.EraChapterState
import com.ironmillennium.core.ui.model.EraDigest
import com.ironmillennium.core.ui.model.EraFact
import com.ironmillennium.core.ui.model.EraParagraphState
import com.ironmillennium.core.ui.model.TurnClock
import java.util.Locale

/**
 * The text of an era chapter ("역사책", NARRATIVE_PLAN §3.8) from a closed [EraDigest]: overview, war and diplomacy,
 * politics and cabinet, then the closing figures. Each paragraph has a template that reads alone; the model may rewrite
 * the first three from name- and number-free facts, the closing one with the engine's numbers is always the template.
 */
object EraChapters {

    /** Paragraphs the model may write; low-end mode keeps it to the first (overview). */
    const val MODEL_PARAGRAPHS: Int = 3

    private val PARTS = listOf("개관", "전쟁과 외교", "정치와 내각")
    private val NO_PROMPT = PromptParts("", "")

    /** Every catalog leader name form: chapter text never names a real person, whichever era it covers. */
    private val DENIED: Set<String> by lazy { AiBriefingCoordinator.deniedLeaderNames(emptySet()) }

    fun key(chapter: Int, paragraph: Int): String = "e$chapter.p$paragraph"

    /** The chapter's items, stored at its last turn; [templateOnly] for a chapter with no screen left to write it on. */
    fun items(d: EraDigest, nation: String, lowEnd: Boolean, templateOnly: Boolean = false): List<NarrationItem> {
        val turn = requireNotNull(d.metrics) { "chapter ${d.chapter} is not closed" }.turn
        val templates = listOf(overview(d, nation), wars(d, nation), politics(d), closing(d))
        val facts = listOf(overviewFacts(d), warFacts(d), politicsFacts(d))
        return templates.mapIndexed { i, template ->
            val model = i < MODEL_PARAGRAPHS && !templateOnly && !(lowEnd && i > 0)
            NarrationItem(
                NarrativeKind.ERA, turn, key(d.chapter, i + 1),
                if (model) NarrativePrompts.era(nation, eraLabel(d), PARTS[i], facts[i]) else NO_PROMPT, template,
                NarrativePrompts.ERA_MAX_TOKENS, NarrativePrompts.ERA_MAX_CHARS, templateOnly = !model, denied = DENIED, noDigits = true
            )
        }
    }

    /** The chapter as shown: stored paragraphs, null for one the model is still [writing], else its template. */
    fun state(d: EraDigest, items: List<NarrationItem>, stored: (NarrationItem) -> NarrativeEntry?, writing: (NarrationItem) -> Boolean): EraChapterState {
        val paragraphs = items.map { item ->
            val entry = stored(item)
            when {
                entry != null -> EraParagraphState(entry.text, entry.source == NarrativeSource.AI)
                writing(item) -> EraParagraphState(null, false)
                else -> EraParagraphState(item.template, false)
            }
        }
        return EraChapterState(d.chapter, "제${d.chapter}장 · ${theme(d)}", period(d), paragraphs)
    }

    fun period(d: EraDigest): String = "${TurnClock.dotted(d.fromTurn)}~${TurnClock.dotted(d.metrics?.turn ?: d.fromTurn)}"

    private fun eraLabel(d: EraDigest): String = if (d.chapter == 1) "캠페인 시대" else "연장 통치 시대"

    private fun growth(d: EraDigest): Double? {
        val m = d.metrics ?: return null
        val start = m.gdpStart ?: return null
        val end = m.gdpEnd ?: return null
        return if (start > 0.0) end / start - 1.0 else null
    }

    private fun theme(d: EraDigest): String {
        val stability = d.metrics?.stabilityEnd
        val growth = growth(d)
        return when {
            d.count(ChronicleType.WAR_START) > 0 -> "포화의 시대"
            d.count(ChronicleType.REGIME) > 0 -> "격변의 시대"
            d.count(ChronicleType.GOVERNMENT, ChronicleType.ELECTION) >= 2 -> "교체의 시대"
            stability != null && stability < 30.0 -> "흔들린 시대"
            growth != null && growth >= 0.1 -> "성장의 시대"
            else -> "인내의 시대"
        }
    }

    private fun facts(d: EraDigest, vararg types: ChronicleType): List<EraFact> = d.facts.filter { it.type in types }.sortedBy { it.turn }

    /**
     * [word] with the particle its last sound takes: [closed] after a final consonant, else [open]; "로" counts ㄹ as open.
     * Digits are read as Sino-Korean numerals; anything else keeps both forms ("은(는)").
     */
    internal fun josa(word: String, closed: String, open: String): String {
        val last = word.trimEnd().lastOrNull() ?: return word
        val batchim = when (last) {
            in '가'..'힣' -> (last - '가') % 28
            in '0'..'9' -> DIGIT_BATCHIM[last - '0']
            else -> return "$word$closed($open)"
        }
        val takesClosed = batchim != 0 && !(open == "로" && batchim == RIEUL)
        return word + if (takesClosed) closed else open
    }

    private const val RIEUL = 8
    /** Final consonant index of 영 일 이 삼 사 오 육 칠 팔 구. */
    private val DIGIT_BATCHIM = intArrayOf(21, 8, 0, 16, 0, 0, 1, 8, 8, 0)

    // ---- Templates (engine values and stored records only) ----

    private fun overview(d: EraDigest, nation: String): String {
        val period = period(d)
        if (d.partial && d.counts.isEmpty()) return "${period}의 연대기 기록은 남아 있지 않다. 이 시기는 마지막 장의 국정 지표로만 전해진다."
        val crises = d.count(ChronicleType.CRISIS)
        val sb = StringBuilder()
        val subject = josa(nation, "은", "는")
        sb.append(if (crises == 0) "이 시기 $subject 큰 결단을 요구하는 위기 없이 시간을 보냈다." else "이 시기 $subject ${crises}건의 위기 앞에서 결단을 내렸다.")
        d.categories.entries.maxWithOrNull(compareBy<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key })?.let { sb.append(" 가장 잦은 시련은 ${it.key} 분야였다.") }
        d.facts.filter { it.type == ChronicleType.CRISIS }.maxWithOrNull(compareBy<EraFact> { it.importance }.thenByDescending { it.turn })
            ?.let { sb.append(" ${TurnClock.dotted(it.turn)} ${josa(it.body, "이", "가")} 이 시기를 상징한다.") }
        if (d.partial) sb.append(" 이 시기의 기록은 일부만 남아 있다.")
        return sb.toString()
    }

    private fun wars(d: EraDigest, nation: String): String {
        val wars = facts(d, ChronicleType.WAR_START, ChronicleType.WAR_END)
        val starts = d.count(ChronicleType.WAR_START)
        val sb = StringBuilder(
            when {
                starts > 0 -> "이 시기 ${josa(nation, "은", "는")} ${starts}차례 전쟁에 휘말렸다."
                wars.isNotEmpty() -> "앞 시대의 전쟁은 이 시기에 끝났다."
                else -> "${josa(nation, "은", "는")} 이 시기 전쟁 없이 국경을 지켰다."
            }
        )
        wars.take(3).forEach { sb.append(" ${TurnClock.dotted(it.turn)} ${it.body}.") }
        val letters = d.count(ChronicleType.DIPLOMACY)
        val first = facts(d, ChronicleType.DIPLOMACY).firstOrNull()
        sb.append(
            if (letters == 0) " 정상에게 직접 서한을 보낸 일은 없었다."
            else " 정상에게 직접 보낸 외교 서한은 ${letters}통이었다" + (first?.let { "(${TurnClock.dotted(it.turn)} ${it.body})" } ?: "") + "."
        )
        return sb.toString()
    }

    private fun politics(d: EraDigest): String {
        val changes = d.count(ChronicleType.GOVERNMENT, ChronicleType.ELECTION, ChronicleType.REGIME)
        val sb = StringBuilder(if (changes == 0) "정부는 큰 교체 없이 임기를 이어 갔다." else "정권의 향방을 가른 사건은 ${changes}건이었다.")
        facts(d, ChronicleType.GOVERNMENT, ChronicleType.ELECTION, ChronicleType.REGIME).take(2).forEach { sb.append(" ${TurnClock.dotted(it.turn)} ${it.body}.") }
        val people = d.count(ChronicleType.CAST)
        val cabinets = d.count(ChronicleType.CABINET)
        sb.append(if (people + cabinets == 0) " 내각은 끝까지 자리를 지켰다." else " 내각에서는 장관 사임·경질·복귀가 ${people}건, 내각 교체가 ${cabinets}회 있었다.")
        d.count(ChronicleType.AFTERMATH).takeIf { it > 0 }?.let { sb.append(" 지난 결정의 후폭풍도 ${it}차례 돌아왔다.") }
        return sb.toString()
    }

    private fun closing(d: EraDigest): String {
        val m = requireNotNull(d.metrics)
        val parts = mutableListOf<String>()
        m.gdpEnd?.let { end ->
            val change = growth(d)?.let { String.format(Locale.US, "(시작 대비 %+.1f%%)", it * 100.0) }.orEmpty()
            parts += String.format(Locale.US, "%s 기준 GDP는 $%,.1fB%s였다.", TurnClock.dotted(m.turn), end / 1e9, change)
        }
        val stability = m.stabilityEnd?.let { end ->
            val to = String.format(Locale.US, "%.1f", end)
            m.stabilityStart?.let { String.format(Locale.US, "안정도는 %.1f에서 %s", it, josa(to, "으로", "로")) } ?: "안정도는 $to"
        }
        val approval = m.approval?.let { String.format(Locale.US, "지지율은 %.1f%%", it) }
        listOfNotNull(stability, approval).takeIf { it.isNotEmpty() }?.let { parts += it.joinToString(", ") + "였다." }
        m.peaceMonths?.let { parts += "평화로운 달은 ${m.turn - d.fromTurn + 1}개월 중 ${it}개월이었다." }
        m.grade?.let { grade ->
            val label = when {
                d.chapter == 1 -> "공식 평가"
                (m.turn - d.fromTurn + 1) < EraChronicle.PERIOD_TURNS -> "최근 10년 평가"
                else -> "10년 평가"
            }
            val score = m.gradeScore?.let { String.format(Locale.US, ", %.1f점", it) }.orEmpty()
            parts += "$label: $grade 등급(${m.gradeTitle.orEmpty()}$score)."
        }
        return if (parts.isEmpty()) "이 시기 말의 국정 지표는 기록에 남아 있지 않다." else parts.joinToString(" ")
    }

    // ---- Model facts: no digits and no person names (catalog leaders and cast stay out of the prompt) ----

    private fun overviewFacts(d: EraDigest): List<String> {
        val crises = d.count(ChronicleType.CRISIS)
        val frequency = when {
            crises >= 60 -> "잦음"
            crises >= 20 -> "여러 차례"
            crises > 0 -> "드묾"
            else -> "없음"
        }
        val fields = d.categories.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(2).map { it.key }
        val growth = growth(d)
        val stability = d.metrics?.stabilityEnd
        return clean(
            listOfNotNull(
                "위기 결단 $frequency",
                fields.takeIf { it.isNotEmpty() }?.let { "주요 분야 ${it.joinToString("·")}" },
                growth?.let { "국력 ${if (it >= 0.1) "성장" else if (it <= -0.05) "위축" else "정체"}" },
                stability?.let { "민심 ${if (it >= 50.0) "안정" else if (it < 30.0) "동요" else "긴장"}" },
                "기록 일부 유실".takeIf { d.partial }
            )
        )
    }

    private fun warFacts(d: EraDigest): List<String> {
        val wars = facts(d, ChronicleType.WAR_START, ChronicleType.WAR_END).map { it.memo }
        val letters = facts(d, ChronicleType.DIPLOMACY).map { "서한 ${it.memo}" }
        return clean(wars.ifEmpty { listOf("전쟁 없음") } + letters.ifEmpty { listOf("정상 서한 없음") })
    }

    private fun politicsFacts(d: EraDigest): List<String> {
        val changes = facts(d, ChronicleType.GOVERNMENT, ChronicleType.ELECTION, ChronicleType.REGIME).map {
            when (it.type) {
                ChronicleType.GOVERNMENT -> "정권 교체"
                ChronicleType.ELECTION -> "지도자 선거"
                else -> it.memo
            }
        }.distinct()
        return clean(
            changes.ifEmpty { listOf("정권 유지") } + listOfNotNull(
                "내각 교체".takeIf { d.count(ChronicleType.CABINET) > 0 },
                "장관 사임·경질".takeIf { d.count(ChronicleType.CAST) > 0 },
                "과거 결정의 후폭풍".takeIf { d.count(ChronicleType.AFTERMATH) > 0 }
            )
        )
    }

    /** Facts with a digit never reach the prompt, so the model has no number to copy. */
    private fun clean(facts: List<String>): List<String> = facts.filter { f -> f.none(Char::isDigit) }
}
