package com.ironmillennium.core.ui.model

/** One minister's line in the crisis modal's advisor debate (NARRATIVE_PLAN §3.5); [optionKey] is the choice it backs. */
data class AdvisorLineState(
    val speaker: String,
    val optionKey: String,
    val text: String,
    val isAiGenerated: Boolean
)

/** One outlet's piece in the monthly press (§3.4): template headline, model or template editorial. */
data class PressArticleState(
    val outlet: String,
    val leaning: String,
    val headline: String,
    val editorial: String,
    val isExclusive: Boolean,
    val isAiGenerated: Boolean
)

/** The month's press; [poll] is rendered from engine values only (null before the first completed turn). */
data class PressState(
    val dateFormatted: String,
    val poll: String?,
    val articles: List<PressArticleState>,
    /** Why there is no press (data file missing or unreadable); null when the press is on. */
    val unavailable: String? = null
)

/** A head of state's letter delivering one world-AI action on the player (§3.6). */
data class LetterState(
    val sender: String,
    val title: String,
    val action: String,
    val body: String,
    val isAiGenerated: Boolean
)

/** [unavailable]: why there are no letters (data file missing or unreadable); null when the letters are on. */
data class LettersState(val dateFormatted: String, val letters: List<LetterState>, val unavailable: String? = null)
