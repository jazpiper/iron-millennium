package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.engine.PromptParts

/** Free-text prompts of the N2 kinds: one Korean line each, accepted only in the shape [line] checks. */
object NarrativePrompts {
    const val CHRONICLE_MAX_TOKENS: Int = 60
    const val CAST_MAX_TOKENS: Int = 80
    const val CHRONICLE_MAX_CHARS: Int = 90
    const val CAST_MAX_CHARS: Int = 120

    const val CHRONICLE_PREFIX: String = """Iron Millennium chronicler. Write in Korean.
한 문장(60자 이내)으로 사실과 의미만 서술. 수치 없이.
No real living persons by name."""

    const val CAST_PREFIX: String = """Iron Millennium character sketch. Write in Korean.
인물 배경 한 문장(80자 이내). 수치 없이, 주어진 이름 외 인명 금지."""

    fun chronicle(fact: String): PromptParts = PromptParts(CHRONICLE_PREFIX, "[FACT] $fact")

    fun castBackground(profile: String): PromptParts = PromptParts(CAST_PREFIX, "[PERSON] $profile")

    /** The trimmed text when it is one line of at most [maxChars] with no JSON braces; null otherwise. */
    fun line(text: String, maxChars: Int): String? =
        text.trim().takeIf { it.isNotEmpty() && '\n' !in it && '{' !in it && it.length <= maxChars }
}
