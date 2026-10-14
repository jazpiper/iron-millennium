package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.engine.PromptParts

/** Free-text prompts of the N2/N4/N6 kinds: one Korean line each, accepted only in the shape [line] checks. */
object NarrativePrompts {
    const val CHRONICLE_MAX_TOKENS: Int = 60
    const val CAST_MAX_TOKENS: Int = 80
    const val CHRONICLE_MAX_CHARS: Int = 90
    const val CAST_MAX_CHARS: Int = 120

    /** N4 output caps (tokens / accepted characters) and input caps: each builder clips its fields to stay under the latter. */
    const val ADVISOR_MAX_TOKENS: Int = 70
    const val ADVISOR_MAX_CHARS: Int = 100
    const val PRESS_MAX_TOKENS: Int = 80
    const val PRESS_MAX_CHARS: Int = 110
    const val LETTER_MAX_TOKENS: Int = 110
    const val LETTER_MAX_CHARS: Int = 150
    const val ADVISOR_INPUT_MAX_TOKENS: Int = 200
    const val PRESS_INPUT_MAX_TOKENS: Int = 200
    const val LETTER_INPUT_MAX_TOKENS: Int = 200

    /** Longest field each N4 builder keeps (characters). */
    const val NAME_FIELD_CHARS: Int = 24
    const val STYLE_FIELD_CHARS: Int = 24
    const val TOPIC_FIELD_CHARS: Int = 48
    const val CHOICE_FIELD_CHARS: Int = 32

    const val CHRONICLE_PREFIX: String = """Iron Millennium chronicler. Write in Korean.
한 문장(60자 이내)으로 사실과 의미만 서술. 수치 없이.
No real living persons by name."""

    const val CAST_PREFIX: String = """Iron Millennium character sketch. Write in Korean.
인물 배경 한 문장(80자 이내). 수치 없이, 주어진 이름 외 인명 금지."""

    fun chronicle(fact: String): PromptParts = PromptParts(CHRONICLE_PREFIX, "[FACT] $fact")

    fun castBackground(profile: String): PromptParts = PromptParts(CAST_PREFIX, "[PERSON] $profile")

    const val ADVISOR_PREFIX: String = """Iron Millennium cabinet meeting. Write in Korean.
화자의 말투로 권고 한 문장(70자 이내). 수치 없이, 주어진 이름 외 인명 금지."""

    const val PRESS_PREFIX: String = """Iron Millennium newspaper editorial. Write in Korean.
언론사 성향에 맞는 논평 한 문장(80자 이내). 수치 없이 논평만.
No real living persons by name."""

    const val LETTER_PREFIX: String = """Iron Millennium head-of-state letter. Write in Korean.
친서 본문 두 문장 이내(110자). 수치 없이, 주어진 이름 외 인명 금지."""

    /** [speaker] "국방 장관 표진우 강경", [style] the speech tag, [advice] the choice label the speaker argues for. */
    fun advisor(speaker: String, style: String, crisis: String, advice: String): PromptParts = PromptParts(
        ADVISOR_PREFIX,
        "[ADVISOR] ${speaker.take(NAME_FIELD_CHARS)}, ${style.take(STYLE_FIELD_CHARS)}\n" +
            "[CRISIS] ${crisis.take(TOPIC_FIELD_CHARS)}\n[ADVICE] ${advice.take(CHOICE_FIELD_CHARS)}"
    )

    /** [stance] "지지" / "비판" / "관망" of the outlet toward [news]; a [scoop] marks the reporter's exclusive. */
    fun press(outlet: String, tone: String, news: String, stance: String, scoop: Boolean = false): PromptParts = PromptParts(
        PRESS_PREFIX,
        "[OUTLET] ${outlet.take(NAME_FIELD_CHARS)}, ${tone.take(STYLE_FIELD_CHARS)}\n" +
            "[${if (scoop) "SCOOP" else "NEWS"}] ${news.take(TOPIC_FIELD_CHARS)}\n[STANCE] ${stance.take(STYLE_FIELD_CHARS)}"
    )

    /** Only for fictional senders: a real leader's letter is never model-written (NARRATIVE_PLAN §3.6). */
    fun letter(sender: String, recipient: String, action: String, tone: String): PromptParts = PromptParts(
        LETTER_PREFIX,
        "[LETTER] ${sender.take(NAME_FIELD_CHARS)} → ${recipient.take(NAME_FIELD_CHARS)}\n" +
            "[ACTION] ${action.take(CHOICE_FIELD_CHARS)}\n[TONE] ${tone.take(STYLE_FIELD_CHARS)}"
    )

    /** N6 era chapter paragraph: output cap, accepted characters, input cap and the clipped facts field. */
    const val ERA_MAX_TOKENS: Int = 100
    const val ERA_MAX_CHARS: Int = 130
    const val ERA_INPUT_MAX_TOKENS: Int = 200
    const val ERA_FIELD_CHARS: Int = 12
    const val FACTS_FIELD_CHARS: Int = 80

    const val ERA_PREFIX: String = """Iron Millennium history book. Write in Korean.
역사서 문단 하나(120자 이내, 두세 문장). 숫자·연도·인명 없이 사실의 흐름과 의미만 서술."""

    /** [facts] carry no numbers or person names (the caller's job); the paragraph is judged by [line] and a no-digit rule. */
    fun era(nation: String, era: String, part: String, facts: List<String>): PromptParts = PromptParts(
        ERA_PREFIX,
        "[ERA] ${nation.take(ERA_FIELD_CHARS)} · ${era.take(ERA_FIELD_CHARS)}\n[PART] ${part.take(ERA_FIELD_CHARS)}\n" +
            "[FACTS] ${facts.joinToString("; ").take(FACTS_FIELD_CHARS)}"
    )

    /** The trimmed text when it is one line of at most [maxChars] with no JSON braces; null otherwise. */
    fun line(text: String, maxChars: Int): String? =
        text.trim().takeIf { it.isNotEmpty() && '\n' !in it && '{' !in it && it.length <= maxChars }
}
