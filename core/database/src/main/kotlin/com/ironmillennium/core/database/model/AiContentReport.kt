package com.ironmillennium.core.database.model

/** Which generated-text surface a report refers to (Google Play generative-AI in-app reporting). */
enum class AiContentKind { WORLD_NEWS, TURN_EVALUATION, MINISTER_QUIP, COMMAND_FEEDBACK, CRISIS_TEXT, OTHER }

enum class AiReportReason { OFFENSIVE, HATEFUL, SEXUAL, VIOLENT, MISINFORMATION, REAL_PERSON, OTHER }

/** A player's report of AI-generated content. Not tied to save_games by FK, so it outlives slot deletion. */
data class AiContentReport(
    val reportId: Long = 0,
    val slotId: Int?,
    val turnNumber: Int?,
    val contentKind: AiContentKind,
    val contentExcerpt: String,
    val reason: AiReportReason,
    val userNote: String? = null,
    val engineMode: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
