package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.HistoryGrade

/** A chronicle record kept for its period's chapter (NARRATIVE_PLAN §3.8). */
data class EraFact(val turn: Int, val type: ChronicleType, val importance: Int, val body: String, val memo: String)

/**
 * Engine values as of a chapter's last [turn], rendered by templates only. A null value was no longer in the engine
 * history (a chapter rebuilt from an older save); [grade] is the official one for chapter 1, else the 10-year window's.
 */
data class EraMetrics(
    val turn: Int,
    val gdpStart: Double? = null,
    val gdpEnd: Double? = null,
    val stabilityStart: Double? = null,
    val stabilityEnd: Double? = null,
    val approval: Double? = null,
    val peaceMonths: Int? = null,
    val grade: HistoryGrade? = null,
    val gradeTitle: String? = null,
    val gradeScore: Double? = null
)

/**
 * One period's condensed chronicle: every record counted, a few bounded [facts] kept, so a chapter still has its war,
 * government change and crisis after the 48-record chronicle has dropped them. [metrics] is set when the period closes.
 * [partial]: rebuilt from an older save whose bounded chronicle may have lost some of the period ("기록 부족").
 */
data class EraDigest(
    val chapter: Int,
    val fromTurn: Int,
    val counts: Map<ChronicleType, Int> = emptyMap(),
    val categories: Map<String, Int> = emptyMap(),
    val facts: List<EraFact> = emptyList(),
    val partial: Boolean = false,
    val metrics: EraMetrics? = null
) {
    fun count(vararg types: ChronicleType): Int = types.sumOf { counts[it] ?: 0 }
}

/** The open period's digest and the closed ones (oldest first), persisted as `session_extras_json.era`. */
data class EraState(val open: EraDigest = EraDigest(1, 1), val closed: List<EraDigest> = emptyList())

/** One paragraph of a chapter; a null [text] is still being written by the model. */
data class EraParagraphState(val text: String?, val isAiGenerated: Boolean)

/** A written chapter as the result and record screens show it: "제1장 · 포화의 시대", "2000.01~2009.12". */
data class EraChapterState(val number: Int, val title: String, val period: String, val paragraphs: List<EraParagraphState>)
