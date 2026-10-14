package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.pregen.PreGenKey

/** Generated narrative kinds; declaration order is the generation priority (NARRATIVE_PLAN §2). */
enum class NarrativeKind {
    BRIEFING,
    ADVISOR,
    PRESS,
    LETTER,
    CHRONICLE,
    /** A cast member's one-line background (N2), written once when the member joins. */
    CAST,
    /** A paragraph of an era chapter (N6 "역사책"); last, except in the turn its chapter is requested ([CHAPTER_TURN_ORDER]). */
    ERA;

    /**
     * SPECULATIVE-lane priority, higher starts first: the advisor debate (read this turn) before next turn's briefing
     * speculation, then declaration order. The budget still admits in declaration order.
     */
    val schedulerPriority: Int get() = schedulerPriority(entries)

    /** [schedulerPriority] with [order] in place of declaration order (a chapter's turn, [CHAPTER_TURN_ORDER]). */
    fun schedulerPriority(order: List<NarrativeKind>): Int = if (this == ADVISOR) entries.size + 1 else entries.size - order.indexOf(this)

    companion object {
        /** The turn a chapter is requested in: its paragraphs follow the letters, ahead of chronicle lines and cast backgrounds. */
        val CHAPTER_TURN_ORDER: List<NarrativeKind> = listOf(BRIEFING, ADVISOR, PRESS, LETTER, ERA, CHRONICLE, CAST)
    }
}

enum class NarrativeSource { AI, TEMPLATE }

/** One displayed text; [key] tells parts of the same (turn, kind) apart (e.g. a briefing's news and evaluation). */
data class NarrativeEntry(
    val turn: Int,
    val kind: NarrativeKind,
    val key: String,
    val text: String,
    val source: NarrativeSource
)

/** Sampling seed for real engines: same game, turn and kind → same seed. No cross-device promise. */
fun narrativeSeed(gameSeed: Long, turn: Int, kind: NarrativeKind): Long =
    PreGenKey.fnv1a64(gameSeed.toString(), turn.toString(), kind.name)

/** [narrativeSeed] for one of several texts of the same (turn, kind), told apart by [key]. */
fun narrativeSeed(gameSeed: Long, turn: Int, kind: NarrativeKind, key: String): Long =
    PreGenKey.fnv1a64(gameSeed.toString(), turn.toString(), kind.name, key)
