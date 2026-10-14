package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.parser.NarrativeReportValidator

/**
 * Narrow rule checks on model text, never run on templates (NARRATIVE_PLAN §1): denied real names, stated state
 * numbers, and fictional-pool names outside the current cast. Not NER: an open-ended unknown-name check is out of scope.
 */
object NarrativeValidator {

    enum class Rule { DENIED_NAME, STATE_NUMBER, OFF_CAST_NAME }

    data class Violation(val rule: Rule, val match: String)

    /** First violation in [texts]; [namePool] minus [cast] are the off-cast names (an empty pool disables the rule). */
    fun check(
        texts: List<String>,
        denied: Set<String>,
        namePool: Set<String> = emptySet(),
        cast: Set<String> = emptySet()
    ): Violation? = checkNames(texts, denied, namePool, cast) ?: checkNumbers(texts)

    /** Names across every report field; numbers only in the displayed narrative fields (the session draws its own crises). */
    fun check(
        report: TurnNarrativeReport,
        denied: Set<String>,
        namePool: Set<String> = emptySet(),
        cast: Set<String> = emptySet()
    ): Violation? = checkNames(NarrativeReportValidator.texts(report), denied, namePool, cast)
        ?: checkNumbers(listOfNotNull(report.worldNews, report.previousTurnEvaluation, report.betrayalAlert))

    /** The offending span: a metric keyword within 4 chars of a digit, or a percentage. Years, month counts and dates pass. */
    fun stateNumber(text: String): String? {
        // Same-length masking keeps match ranges aligned with the original text.
        val masked = TIME_EXPRESSION.replace(text) { "#".repeat(it.value.length) }
        val hit = PERCENT.find(masked) ?: METRIC_NEAR_DIGIT.find(masked) ?: return null
        return text.substring(hit.range)
    }

    fun offCastName(texts: List<String>, namePool: Set<String>, cast: Set<String>): String? =
        NarrativeReportValidator.deniedName(texts, namePool - cast)

    private fun checkNames(texts: List<String>, denied: Set<String>, namePool: Set<String>, cast: Set<String>): Violation? =
        NarrativeReportValidator.deniedName(texts, denied)?.let { Violation(Rule.DENIED_NAME, it) }
            ?: offCastName(texts, namePool, cast)?.let { Violation(Rule.OFF_CAST_NAME, it) }

    private fun checkNumbers(texts: List<String>): Violation? =
        texts.firstNotNullOfOrNull(::stateNumber)?.let { Violation(Rule.STATE_NUMBER, it) }

    private const val METRIC = "안정도|지지율|GDP|실업률|물가|국고|정치력"
    private val METRIC_NEAR_DIGIT = Regex("(?:$METRIC).{0,4}\\d|\\d.{0,4}(?:$METRIC)", RegexOption.IGNORE_CASE)
    private val PERCENT = Regex("\\d+(?:\\.\\d+)?\\s*[%％]")
    private val TIME_EXPRESSION = Regex(
        "\\d{4}[./-]\\d{1,2}(?:[./-]\\d{1,2})?|\\d+\\s*(?:개년|개월|년대|년|월|일|주년|주|분기|시간|시|세기)"
    )
}
