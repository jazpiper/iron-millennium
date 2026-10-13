package com.ironmillennium.core.ai.parser

import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.ActiveCrisis
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.model.CrisisChoice
import com.ironmillennium.core.ai.model.ImmediateModifiers
import com.ironmillennium.core.ai.model.ProjectConversion
import com.ironmillennium.core.ai.model.StateModifiers
import com.ironmillennium.core.ai.model.SuggestedAction
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import org.json.JSONArray
import org.json.JSONObject
import java.util.regex.Matcher
import java.util.regex.Pattern

sealed interface ParseOutcome {
    val report: TurnNarrativeReport

    data class Strict(override val report: TurnNarrativeReport) : ParseOutcome

    /** Regex rescue; [recovered] names the JSON fields actually taken from the model output. */
    data class Recovered(override val report: TurnNarrativeReport, val recovered: Set<String>) : ParseOutcome

    data class Fallback(override val report: TurnNarrativeReport, val cause: Throwable?) : ParseOutcome
}

sealed interface CommandParseOutcome {
    data class Parsed(val result: CommandInterpretationResult) : CommandParseOutcome

    data class Unusable(val cause: String) : CommandParseOutcome
}

/**
 * Resilient Regex-Based Fallback Recovery Parser for On-Device SLM.
 * Recovers truncated, malformed, or markdown-wrapped JSON outputs from mobile 0.5B-2B models.
 * Conforms to docs/AI_PROMPT_ENGINEERING.md §8.
 */
object JsonGuardFallbackParser {

    const val FIELD_WORLD_NEWS = "world_news"
    const val FIELD_PREVIOUS_TURN_EVALUATION = "previous_turn_evaluation"
    const val FIELD_BETRAYAL_ALERT = "betrayal_alert"
    const val FIELD_ACTIVE_CRISES = "active_crises"
    const val FIELD_SUGGESTED_ACTIONS = "suggested_actions"

    private val MARKDOWN_CODE_BLOCK_PATTERN = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```")
    private val MARKDOWN_UNCLOSED_PATTERN = Pattern.compile("```(?:json)?\\s*([\\s\\S]*)")
    private val WORLD_NEWS_PATTERN = Pattern.compile("\"world_news\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|(?=\\n\\s*\"|\\s*\\}|$))")
    private val PREV_EVAL_PATTERN = Pattern.compile("\"previous_turn_evaluation\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|(?=\\n\\s*\"|\\s*\\}|$))")
    private val BETRAYAL_ALERT_PATTERN = Pattern.compile("\"betrayal_alert\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|(?=\\n\\s*\"|\\s*\\}|$))")
    private val SUGGESTED_ACTION_PATTERN = Pattern.compile("\\{\\s*\"category\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"action_text\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|\\s*\\}|$)", Pattern.MULTILINE)

    fun createDefaultFallbackReport(
        news: String = "국제 정세가 긴박하게 전개되는 가운데 각국 정부는 비상 대응 체제를 유지하고 있습니다.",
        eval: String = "지난 턴 하달된 정부 정책이 각 부처에서 점진적으로 집행되고 있습니다."
    ): TurnNarrativeReport {
        return TurnNarrativeReport(
            worldNews = news,
            previousTurnEvaluation = eval,
            betrayalAlert = null,
            activeCrises = listOf(
                ActiveCrisis(
                    id = "crisis_fallback_contingency",
                    title = "정세 긴급 현안 점검",
                    description = "국내외 주요 지표의 변동성이 확대됨에 따라 내각의 기민한 정책 조율이 요구됩니다.",
                    category = "정치",
                    isBlackSwan = false,
                    choices = listOf(
                        CrisisChoice(
                            choiceId = "opt_contingency_status_quo",
                            label = "비상 당직 체제 유지 및 상황 관망",
                            expectedImpact = "단기 안정도를 유지하며 추가 사태 전개를 면밀히 주시합니다.",
                            ministerQuip = "국무총리: '현 정국에서는 섣부른 개입보다 시장과 여론의 자율 조정을 지켜보는 것이 현명합니다.'",
                            stateModifiers = StateModifiers(stabilityDelta = 1, moneyDelta = 0.0, politicalPowerDelta = 5)
                        ),
                        CrisisChoice(
                            choiceId = "opt_contingency_fiscal_support",
                            label = "민생 안정 예비비 특별 편성",
                            expectedImpact = "서민 경제 충격을 완화하지만 재정 지출이 수반됩니다.",
                            ministerQuip = "기획예산처 장관: '국가 곳간을 풀어 서민과 취약 계층의 불만을 조기에 달래야 합니다.'",
                            stateModifiers = StateModifiers(stabilityDelta = 3, moneyDelta = -300000000.0, politicalPowerDelta = 10)
                        ),
                        CrisisChoice(
                            choiceId = "opt_contingency_security_drill",
                            label = "전군 및 치안 전력 경계태세 강화",
                            expectedImpact = "안보 태세를 확립하지만 사회적 긴장도가 일부 상승합니다.",
                            ministerQuip = "국방부 장관: '평화는 오직 빈틈없는 경계에서 비롯됩니다.'",
                            stateModifiers = StateModifiers(stabilityDelta = -1, moneyDelta = -100000000.0, politicalPowerDelta = 15, militaryReadinessDelta = 5)
                        )
                    )
                )
            ),
            suggestedActions = listOf(
                SuggestedAction("경제", "외환시장 및 거시경제 지표 변동성 집중 모니터링"),
                SuggestedAction("군사", "전방 및 해안 경계태세 점검 및 즉응 작전태세 유지")
            )
        )
    }

    /** Deterministic fallback dated to [turn] (turn 1 = 2000-01). */
    fun createTurnFallbackReport(turn: Int): TurnNarrativeReport {
        val year = 2000 + (turn - 1).coerceAtLeast(0) / 12
        val month = (turn - 1).coerceAtLeast(0) % 12 + 1
        val base = createDefaultFallbackReport(
            news = "[${year}년 ${month}월 정세] 국제 정세가 긴박하게 전개되는 가운데 각국 정부는 비상 대응 체제를 유지하고 있습니다."
        )
        return base.copy(activeCrises = base.activeCrises.map { it.copy(id = "crisis_fallback_t$turn") })
    }

    /**
     * Main TurnNarrativeReport parsing and recovery entry point.
     * 1. Strips markdown fences if present (including unclosed blocks)
     * 2. Attempts strict JSON parsing
     * 3. Falls back to multi-regex field rescue
     * 4. Safe fallback return if nothing could be rescued
     */
    fun parse(
        rawOutput: String,
        fallbackReport: TurnNarrativeReport = createDefaultFallbackReport()
    ): ParseOutcome {
        val sanitized = stripMarkdown(rawOutput).trim()

        val strictError = try {
            return ParseOutcome.Strict(parseStrictJson(sanitized))
        } catch (e: Exception) {
            e
        }

        return try {
            val (report, recovered) = recoverViaRegex(sanitized, fallbackReport)
            if (recovered.isEmpty()) ParseOutcome.Fallback(fallbackReport, strictError)
            else ParseOutcome.Recovered(report, recovered)
        } catch (e: Exception) {
            ParseOutcome.Fallback(fallbackReport, e)
        }
    }

    fun parseOrRecover(
        rawOutput: String,
        fallbackReport: TurnNarrativeReport = createDefaultFallbackReport()
    ): TurnNarrativeReport = parse(rawOutput, fallbackReport).report

    private fun stripMarkdown(input: String): String {
        val matcher = MARKDOWN_CODE_BLOCK_PATTERN.matcher(input)
        if (matcher.find()) {
            return matcher.group(1) ?: input
        }
        val unclosedMatcher = MARKDOWN_UNCLOSED_PATTERN.matcher(input)
        if (unclosedMatcher.find()) {
            return unclosedMatcher.group(1) ?: input
        }
        return input
    }

    private fun parseStrictJson(jsonStr: String): TurnNarrativeReport {
        val obj = JSONObject(jsonStr)
        val worldNews = obj.getString("world_news")
        val prevEval = obj.getString("previous_turn_evaluation")
        val betrayalAlert = if (obj.has("betrayal_alert") && !obj.isNull("betrayal_alert")) {
            val str = obj.optString("betrayal_alert")
            if (str.equals("null", ignoreCase = true) || str.isBlank()) null else str
        } else null

        val crises = mutableListOf<ActiveCrisis>()
        if (obj.has("active_crises")) {
            val crisesArray = obj.getJSONArray("active_crises")
            for (i in 0 until crisesArray.length()) {
                val cObj = crisesArray.getJSONObject(i)
                val isBlackSwan = if (cObj.has("is_black_swan")) cObj.optBoolean("is_black_swan", false) else null
                val choices = mutableListOf<CrisisChoice>()
                if (cObj.has("choices")) {
                    val choicesArr = cObj.getJSONArray("choices")
                    for (j in 0 until choicesArr.length()) {
                        val chObj = choicesArr.getJSONObject(j)
                        val ministerQuip = if (chObj.has("minister_quip") && !chObj.isNull("minister_quip")) {
                            val qStr = chObj.optString("minister_quip")
                            if (qStr.equals("null", ignoreCase = true) || qStr.isBlank()) null else qStr
                        } else null
                        val modifiers = if (chObj.has("state_modifiers") && !chObj.isNull("state_modifiers")) {
                            val mObj = chObj.getJSONObject("state_modifiers")
                            val eventFlags = if (mObj.has("event_flags") && !mObj.isNull("event_flags")) {
                                val fArr = mObj.getJSONArray("event_flags")
                                (0 until fArr.length()).map { fArr.getString(it) }
                            } else null

                            val dipRelDelta = if (mObj.has("diplomacy_relation_delta") && !mObj.isNull("diplomacy_relation_delta")) {
                                val dObj = mObj.getJSONObject("diplomacy_relation_delta")
                                val map = mutableMapOf<String, Int>()
                                val keys = dObj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    map[k] = dObj.getInt(k)
                                }
                                map
                            } else null

                            val resDeltas = if (mObj.has("resource_deltas") && !mObj.isNull("resource_deltas")) {
                                val rObj = mObj.getJSONObject("resource_deltas")
                                val map = mutableMapOf<String, Int>()
                                val keys = rObj.keys()
                                while (keys.hasNext()) {
                                    val k = keys.next()
                                    map[k] = rObj.getInt(k)
                                }
                                map
                            } else null

                            StateModifiers(
                                stabilityDelta = mObj.optInt("stability_delta", 0),
                                moneyDelta = mObj.optDouble("money_delta", 0.0),
                                politicalPowerDelta = mObj.optInt("political_power_delta", 0),
                                militaryReadinessDelta = if (mObj.has("military_readiness_delta") && !mObj.isNull("military_readiness_delta")) mObj.getInt("military_readiness_delta") else null,
                                casualtyCount = if (mObj.has("casualty_count") && !mObj.isNull("casualty_count")) mObj.getInt("casualty_count") else null,
                                eventFlags = eventFlags,
                                diplomacyRelationDelta = dipRelDelta,
                                resourceDeltas = resDeltas
                            )
                        } else null

                        choices.add(
                            CrisisChoice(
                                choiceId = chObj.getString("choice_id"),
                                label = chObj.getString("label"),
                                expectedImpact = chObj.getString("expected_impact"),
                                ministerQuip = ministerQuip,
                                stateModifiers = modifiers
                            )
                        )
                    }
                }
                crises.add(
                    ActiveCrisis(
                        id = cObj.getString("id"),
                        title = cObj.getString("title"),
                        description = cObj.getString("description"),
                        category = cObj.getString("category"),
                        isBlackSwan = isBlackSwan,
                        choices = choices
                    )
                )
            }
        }

        val suggested = mutableListOf<SuggestedAction>()
        if (obj.has("suggested_actions")) {
            val sArr = obj.getJSONArray("suggested_actions")
            for (i in 0 until sArr.length()) {
                val sObj = sArr.getJSONObject(i)
                suggested.add(
                    SuggestedAction(
                        category = sObj.optString("category", "일반"),
                        actionText = sObj.optString("action_text", "")
                    )
                )
            }
        }

        return TurnNarrativeReport(
            worldNews = worldNews,
            previousTurnEvaluation = prevEval,
            betrayalAlert = betrayalAlert,
            activeCrises = crises,
            suggestedActions = suggested
        )
    }

    private fun recoverViaRegex(raw: String, fallback: TurnNarrativeReport): Pair<TurnNarrativeReport, Set<String>> {
        val recovered = mutableSetOf<String>()

        // 1. world_news rescue
        val newsMatcher = WORLD_NEWS_PATTERN.matcher(raw)
        val worldNews = if (newsMatcher.find()) {
            recovered += FIELD_WORLD_NEWS
            unescapeJsonString(newsMatcher.group(1))
        } else fallback.worldNews

        // 2. previous_turn_evaluation rescue
        val evalMatcher = PREV_EVAL_PATTERN.matcher(raw)
        val prevEval = if (evalMatcher.find()) {
            recovered += FIELD_PREVIOUS_TURN_EVALUATION
            unescapeJsonString(evalMatcher.group(1))
        } else fallback.previousTurnEvaluation

        // 3. betrayal_alert rescue
        val betrayalMatcher = BETRAYAL_ALERT_PATTERN.matcher(raw)
        val betrayalAlert = if (betrayalMatcher.find()) {
            recovered += FIELD_BETRAYAL_ALERT
            val s = unescapeJsonString(betrayalMatcher.group(1))
            if (s.equals("null", ignoreCase = true) || s.isBlank()) null else s
        } else fallback.betrayalAlert

        // 4. active_crises rescue with independent field search (immune to key ordering differences)
        val crises = mutableListOf<ActiveCrisis>()
        val crisisBlockMatcher = Pattern.compile("\\{\\s*\"id\"\\s*:\\s*\"([^\"]+)\"([\\s\\S]*?)(?=(?:\\{\\s*\"id\"\\s*:)|(?:\\]\\s*\\})|(?:\\]\\s*,\\s*\"suggested_actions\")|$)").matcher(raw)

        while (crisisBlockMatcher.find()) {
            val id = crisisBlockMatcher.group(1)
            val blockBody = crisisBlockMatcher.group(2) ?: ""

            val titleMatcher = Pattern.compile("\"title\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)").matcher(blockBody)
            val descMatcher = Pattern.compile("\"description\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)").matcher(blockBody)
            val catMatcher = Pattern.compile("\"category\"\\s*:\\s*\"([^\"]+)\"").matcher(blockBody)
            val bsMatcher = Pattern.compile("\"is_black_swan\"\\s*:\\s*(true|false)").matcher(blockBody)

            val title = if (titleMatcher.find()) unescapeJsonString(titleMatcher.group(1)) else "정세 긴급 현안"
            val desc = if (descMatcher.find()) unescapeJsonString(descMatcher.group(1)) else "현장 보고가 집계 중입니다."
            val cat = if (catMatcher.find()) catMatcher.group(1) else "정치"
            val isBlackSwan = if (bsMatcher.find()) bsMatcher.group(1).toBoolean() else null

            // Choices extraction
            val choices = mutableListOf<CrisisChoice>()
            val choiceBlockMatcher = Pattern.compile("\\{\\s*\"choice_id\"\\s*:\\s*\"([^\"]+)\"([\\s\\S]*?)(?=(?:\\{\\s*\"choice_id\"\\s*:)|(?:\\]\\s*\\})|(?:\\]\\s*,)|$)").matcher(blockBody)

            while (choiceBlockMatcher.find()) {
                val cId = choiceBlockMatcher.group(1)
                val cBody = choiceBlockMatcher.group(2) ?: ""

                val labelMatcher = Pattern.compile("\"label\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)").matcher(cBody)
                val impactMatcher = Pattern.compile("\"expected_impact\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)").matcher(cBody)
                val quipMatcher = Pattern.compile("\"minister_quip\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)").matcher(cBody)

                val label = if (labelMatcher.find()) unescapeJsonString(labelMatcher.group(1)) else "현상 유지"
                val impact = if (impactMatcher.find()) unescapeJsonString(impactMatcher.group(1)) else "추가 사태를 관망합니다."
                val rawQuip = if (quipMatcher.find()) unescapeJsonString(quipMatcher.group(1)) else null
                val ministerQuip = if (rawQuip.isNullOrBlank() || rawQuip.equals("null", ignoreCase = true)) null else rawQuip

                val mods = parseModifiersFromRaw(cBody)
                choices.add(CrisisChoice(cId, label, impact, ministerQuip, mods))
            }

            if (choices.isNotEmpty()) {
                crises.add(ActiveCrisis(id, title, desc, cat, isBlackSwan, choices))
            }
        }

        if (crises.isNotEmpty()) recovered += FIELD_ACTIVE_CRISES
        val finalCrises = if (crises.isNotEmpty()) crises else fallback.activeCrises

        // 5. suggested_actions rescue
        val suggested = mutableListOf<SuggestedAction>()
        val actionMatcher = SUGGESTED_ACTION_PATTERN.matcher(raw)
        while (actionMatcher.find()) {
            val cat = actionMatcher.group(1) ?: "일반"
            val text = unescapeJsonString(actionMatcher.group(2) ?: "")
            if (text.isNotBlank()) {
                suggested.add(SuggestedAction(cat, text))
            }
        }
        if (suggested.isNotEmpty()) recovered += FIELD_SUGGESTED_ACTIONS
        val finalSuggested = if (suggested.isNotEmpty()) suggested else fallback.suggestedActions

        val report = TurnNarrativeReport(
            worldNews = worldNews,
            previousTurnEvaluation = prevEval,
            betrayalAlert = betrayalAlert,
            activeCrises = finalCrises,
            suggestedActions = finalSuggested
        )
        return report to recovered
    }

    private fun parseModifiersFromRaw(rawMods: String?): StateModifiers? {
        if (rawMods.isNullOrBlank() || !rawMods.contains("state_modifiers")) return null
        return try {
            val stab = extractNumber("\"stability_delta\"\\s*:\\s*(-?\\d+)", rawMods)?.toInt() ?: 0
            val money = extractNumber("\"money_delta\"\\s*:\\s*(-?[\\d\\.]+)", rawMods)?.toDouble() ?: 0.0
            val pp = extractNumber("\"political_power_delta\"\\s*:\\s*(-?\\d+)", rawMods)?.toInt() ?: 0
            val mil = extractNumber("\"military_readiness_delta\"\\s*:\\s*(-?\\d+)", rawMods)?.toInt()
            val cas = extractNumber("\"casualty_count\"\\s*:\\s*(-?\\d+)", rawMods)?.toInt()
            StateModifiers(
                stabilityDelta = stab,
                moneyDelta = money,
                politicalPowerDelta = pp,
                militaryReadinessDelta = mil,
                casualtyCount = cas
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractNumber(patternStr: String, text: String): String? {
        val p = Pattern.compile(patternStr)
        val m = p.matcher(text)
        return if (m.find()) m.group(1) else null
    }

    private fun unescapeJsonString(s: String?): String {
        if (s == null) return ""
        var text = s.replace("\\\"", "\"")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\\", "\\")

        // Decode \\uXXXX unicode escapes
        val unicodePattern = Pattern.compile("\\\\u([0-9a-fA-F]{4})")
        val matcher = unicodePattern.matcher(text)
        val sb = StringBuffer()
        while (matcher.find()) {
            val hex = matcher.group(1)
            val charCode = hex.toInt(16)
            matcher.appendReplacement(sb, Matcher.quoteReplacement(charCode.toChar().toString()))
        }
        matcher.appendTail(sb)
        text = sb.toString()

        // Clean up any trailing incomplete \\u escape at end of truncated string
        text = text.replace(Regex("\\\\u[0-9a-fA-F]{0,3}$"), "")
        return text
    }

    /** Upper bound for a converted project's duration (spec §9.3: 5-15 years of R&D). */
    const val MAX_PROJECT_MONTHS: Int = 180

    /**
     * Parses Command Interpreter output. A missing or unknown disposition is [CommandParseOutcome.Unusable]
     * (never defaulted to approval); modifiers are clamped to [bounds], rejection costs come from
     * [RealismFilter.fixedCost], and a project conversion is validated against [currentTechTier].
     * [strictOnly] skips the regex rescue (for truncated output, where rescued numbers may be cut short).
     */
    fun parseCommand(
        rawOutput: String,
        bounds: ModifierBounds = ModifierBounds(),
        currentTechTier: Int = 1,
        strictOnly: Boolean = false
    ): CommandParseOutcome {
        val sanitized = stripMarkdown(rawOutput).trim()
        val parsed = parseStrictCommand(sanitized) ?: (if (strictOnly) null else recoverCommandViaRegex(sanitized))
            ?: return CommandParseOutcome.Unusable("no recognizable disposition in model output")
        val fixedCost = RealismFilter.fixedCost(parsed.disposition)
        val project = if (fixedCost != null || parsed.disposition == CommandDisposition.COUNTER_EFFECT) null
        else parsed.projectConversion?.let {
            validateProject(it, bounds, currentTechTier)
                ?: return CommandParseOutcome.Unusable("invalid project_conversion: $it")
        }
        return CommandParseOutcome.Parsed(
            parsed.copy(
                projectConversion = project,
                immediateModifiers = fixedCost ?: NarrativeReportValidator.clamp(parsed.immediateModifiers, bounds)
            )
        )
    }

    /** Null when the model's numbers are unusable (blank name, duration < 1, cost not > 0); otherwise clamped. */
    private fun validateProject(p: ProjectConversion, bounds: ModifierBounds, currentTechTier: Int): ProjectConversion? {
        if (p.projectName.isBlank() || p.durationMonths < 1 || !(p.monthlyCost > 0.0) || p.monthlyCost.isInfinite()) return null
        return p.copy(
            durationMonths = p.durationMonths.coerceAtMost(MAX_PROJECT_MONTHS),
            monthlyCost = p.monthlyCost.coerceAtMost(bounds.money),
            requiredTechTier = p.requiredTechTier.coerceIn(1, currentTechTier.coerceAtLeast(1) + 1)
        )
    }

    private fun parseStrictCommand(sanitized: String): CommandInterpretationResult? {
        try {
            val obj = JSONObject(sanitized)
            val dispStr = obj.getString("disposition")
            val disp = CommandDisposition.valueOf(dispStr)
            val title = obj.getString("minister_title")
            val report = obj.getString("official_report")

            var project: ProjectConversion? = null
            val pObj = obj.optJSONObject("project_conversion")
            // Schema §9.3 allows {"project_name": null, ...} for "no project".
            if (pObj != null && !pObj.isNull("project_name")) {
                project = ProjectConversion(
                    projectName = pObj.getString("project_name"),
                    durationMonths = pObj.getInt("duration_months"),
                    monthlyCost = pObj.getDouble("monthly_cost"),
                    requiredTechTier = pObj.optInt("required_tech_tier", 1)
                )
            }

            var imm = ImmediateModifiers()
            if (obj.has("immediate_modifiers") && !obj.isNull("immediate_modifiers")) {
                val mObj = obj.getJSONObject("immediate_modifiers")
                imm = ImmediateModifiers(
                    stabilityDelta = mObj.optInt("stability_delta", 0),
                    moneyDelta = mObj.optDouble("money_delta", 0.0),
                    politicalPowerDelta = mObj.optInt("political_power_delta", 0)
                )
            }

            return CommandInterpretationResult(disp, title, report, project, imm)
        } catch (_: Exception) {
            return null
        }
    }

    private fun recoverCommandViaRegex(raw: String): CommandInterpretationResult? {
        val dispPattern = Pattern.compile("\"disposition\"\\s*:\\s*\"([^\"]+)\"")
        val titlePattern = Pattern.compile("\"minister_title\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)")
        val reportPattern = Pattern.compile("\"official_report\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)")

        val dispMatcher = dispPattern.matcher(raw)
        val titleMatcher = titlePattern.matcher(raw)
        val reportMatcher = reportPattern.matcher(raw)

        if (!dispMatcher.find()) return null
        val disposition = CommandDisposition.entries.firstOrNull { it.name == dispMatcher.group(1) } ?: return null

        val title = if (titleMatcher.find()) unescapeJsonString(titleMatcher.group(1)) else "관계부처 합동 실무위원회"
        val report = if (reportMatcher.find()) unescapeJsonString(reportMatcher.group(1)) else "명령 처리 결과 보고가 복구되었습니다."

        // Attempt recovery of project_conversion
        var project: ProjectConversion? = null
        val pNameMatcher = Pattern.compile("\"project_name\"\\s*:\\s*\"((?:\\\\\"|[^\"])*?)(?:\"|$)").matcher(raw)
        if (pNameMatcher.find()) {
            val pName = unescapeJsonString(pNameMatcher.group(1))
            if (pName.isNotBlank() && !pName.equals("null", ignoreCase = true)) {
                val duration = extractNumber("\"duration_months\"\\s*:\\s*(\\d+)", raw)?.toIntOrNull() ?: 60
                val cost = extractNumber("\"monthly_cost\"\\s*:\\s*([\\d\\.]+)", raw)?.toDoubleOrNull() ?: 45000000.0
                val tier = extractNumber("\"required_tech_tier\"\\s*:\\s*(\\d+)", raw)?.toIntOrNull() ?: 2
                project = ProjectConversion(pName, duration, cost, tier)
            }
        }

        // Attempt recovery of immediate_modifiers
        val stab = extractNumber("\"stability_delta\"\\s*:\\s*(-?\\d+)", raw)?.toIntOrNull() ?: 0
        val money = extractNumber("\"money_delta\"\\s*:\\s*(-?[\\d\\.]+)", raw)?.toDoubleOrNull() ?: 0.0
        val pp = extractNumber("\"political_power_delta\"\\s*:\\s*(-?\\d+)", raw)?.toIntOrNull() ?: 0
        val imm = ImmediateModifiers(stab, money, pp)

        return CommandInterpretationResult(
            disposition = disposition,
            ministerTitle = title,
            officialReport = report,
            projectConversion = project,
            immediateModifiers = imm
        )
    }
}
