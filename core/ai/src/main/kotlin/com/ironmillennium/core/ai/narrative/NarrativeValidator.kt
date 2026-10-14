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

    /**
     * The offending span: a percentage/points figure, a money amount within 10 chars of 국고/예산/GDP, or a metric keyword
     * within 4 chars of a digit. Dates, durations, ordinals, counts and names like G20 are masked first and pass.
     */
    fun stateNumber(text: String): String? {
        // Same-length masking keeps match ranges aligned with the original text.
        val masked = NON_STATE_NUMBER.replace(text) { "#".repeat(it.value.length) }
        val hit = PERCENT.find(masked) ?: MONEY_NEAR_DIGIT.find(masked) ?: METRIC_NEAR_DIGIT.find(masked) ?: return null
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
    private const val AMOUNT = "\\d[\\d,.]*\\s*(?:억|조|달러|원)"
    private val MONEY_NEAR_DIGIT = Regex("(?:국고|예산|GDP).{0,10}$AMOUNT|$AMOUNT.{0,10}(?:국고|예산|GDP)", RegexOption.IGNORE_CASE)
    private val PERCENT = Regex("\\d+(?:\\.\\d+)?\\s*(?:[%％]|퍼센트|프로(?!그램|젝트)|포인트)")
    // Dates, durations, ordinals (제2차, 1위), counts of countries/people/things, and alphanumeric names (G20, K9).
    private val NON_STATE_NUMBER = Regex(
        "\\d{4}[./-]\\d{1,2}(?:[./-]\\d{1,2})?" +
            "|\\d+\\s*(?:개년|개월|개국가|개국|개|년대|년|월|일|주년|주|분기|시간|시|세기|차|회|번째|위|명)" +
            "|(?<![A-Za-z])[A-Za-z]{1,2}-?\\d+"
    )
}
