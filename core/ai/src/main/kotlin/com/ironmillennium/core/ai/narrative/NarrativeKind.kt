package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.pregen.PreGenKey

/** Generated narrative kinds; declaration order is the generation priority (NARRATIVE_PLAN §2). */
enum class NarrativeKind {
    BRIEFING,
    ADVISOR,
    PRESS,
    LETTER,
    CHRONICLE;

    /** SPECULATIVE-lane priority: higher starts first, so the briefing outranks every other kind. */
    val schedulerPriority: Int get() = entries.size - ordinal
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
