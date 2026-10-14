package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.cast.CastRole

/** Kinds of turn facts the chronicle keeps (NARRATIVE_PLAN §3.2), with their default importance for [MEMORY]. */
enum class ChronicleType(val importance: Int) {
    CRISIS(1),
    WAR_START(3),
    WAR_END(2),
    GOVERNMENT(3),
    ELECTION(2),
    REGIME(3),
    CABINET(1),
    CAST(2),
    /** A follow-up crisis of an earlier decision fired (N3). */
    AFTERMATH(2),
    /** The player's message to a foreign leader and its answer (N5). */
    DIPLOMACY(1);

    companion object {
        fun parse(code: String?): ChronicleType? = entries.firstOrNull { it.name == code }
    }
}

/**
 * One structured fact of [turn]. [body] is the template sentence (without the date), [memo] the compact form for the
 * 40-token [MEMORY] block; [category] and [roles] let relevance favour records that match the current crisis and cast.
 * [effect] (state changes) is shown in the briefing notice only, never sent to the model.
 */
data class ChronicleRecord(
    val seq: Int,
    val turn: Int,
    val type: ChronicleType,
    val importance: Int,
    val body: String,
    val memo: String,
    val category: String? = null,
    val roles: Set<CastRole> = emptySet(),
    val effect: String = ""
) {
    /** Store key of this record's one-line summary. */
    val key: String get() = "c$seq"

    val templateLine: String get() = "${TurnClock.dotted(turn)} $body"
}

/** One cast member as the CLI `cast` view shows it. */
data class CastMemberView(
    val role: String,
    val name: String,
    val leaning: String,
    val speech: String,
    val loyalty: Int,
    val influence: Int,
    val background: String
)

data class CastRosterState(val members: List<CastMemberView>, val chronicle: List<String>)
