package com.ironmillennium.core.ai.parser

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
import java.util.regex.Pattern

/**
 * Resilient Regex-Based Fallback Recovery Parser for On-Device SLM.
 * Recovers truncated, malformed, or markdown-wrapped JSON outputs from mobile 0.5B-2B models.
 * Conforms to docs/AI_PROMPT_ENGINEERING.md §8.
 */
object JsonGuardFallbackParser {

    private val MARKDOWN_CODE_BLOCK_PATTERN = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)\\s*```")
    private val WORLD_NEWS_PATTERN = Pattern.compile("\"world_news\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")
    private val PREV_EVAL_PATTERN = Pattern.compile("\"previous_turn_evaluation\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")
    private val BETRAYAL_ALERT_PATTERN = Pattern.compile("\"betrayal_alert\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")
    private val CRISIS_BLOCK_PATTERN = Pattern.compile("\\{\\s*\"id\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"title\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"description\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"category\"\\s*:\\s*\"([^\"]+)\"(?:[\\s\\S]*?\"is_black_swan\"\\s*:\\s*(true|false))?[\\s\\S]*?\"choices\"\\s*:\\s*\\[([\\s\\S]*?)(?:\\]\\s*\\}|(?=\\{\\s*\"id\")|$)")
    private val CHOICE_ITEM_PATTERN = Pattern.compile("\\{\\s*\"choice_id\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"label\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"[\\s\\S]*?\"expected_impact\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"(?:[\\s\\S]*?\"minister_quip\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\")?(?:[\\s\\S]*?\"state_modifiers\"\\s*:\\s*\\{([\\s\\S]*?)(?:\\}|(?=\\{\\s*\"choice_id\")|$))?")
    private val SUGGESTED_ACTION_PATTERN = Pattern.compile("\\{\\s*\"category\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"action_text\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"\\s*\\}?")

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

    /**
     * Main TurnNarrativeReport parsing and recovery entry point.
     * 1. Strips markdown fences if present
     * 2. Attempts strict JSON parsing
     * 3. Falls back to multi-regex field rescue
     * 4. Safe fallback return if all else fails
     */
    fun parseOrRecover(
        rawOutput: String,
        fallbackReport: TurnNarrativeReport = createDefaultFallbackReport()
    ): TurnNarrativeReport {
        val sanitized = stripMarkdown(rawOutput).trim()

        try {
            return parseStrictJson(sanitized)
        } catch (_: Exception) {
            // Strict JSON parse failed, proceed to regex rescue pipeline
        }

        return try {
            recoverViaRegex(sanitized, fallbackReport)
        } catch (_: Exception) {
            fallbackReport
        }
    }

    private fun stripMarkdown(input: String): String {
        val matcher = MARKDOWN_CODE_BLOCK_PATTERN.matcher(input)
        return if (matcher.find()) matcher.group(1) ?: input else input
    }

    private fun parseStrictJson(jsonStr: String): TurnNarrativeReport {
        val obj = JSONObject(jsonStr)
        val worldNews = obj.getString("world_news")
        val prevEval = obj.getString("previous_turn_evaluation")
        val betrayalAlert = if (obj.has("betrayal_alert") && !obj.isNull("betrayal_alert")) obj.optString("betrayal_alert", null) else null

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
                        val ministerQuip = if (chObj.has("minister_quip") && !chObj.isNull("minister_quip")) chObj.optString("minister_quip", null) else null
                        val modifiers = if (chObj.has("state_modifiers")) {
                            val mObj = chObj.getJSONObject("state_modifiers")
                            StateModifiers(
                                stabilityDelta = mObj.optInt("stability_delta", 0),
                                moneyDelta = mObj.optDouble("money_delta", 0.0),
                                politicalPowerDelta = mObj.optInt("political_power_delta", 0),
                                militaryReadinessDelta = if (mObj.has("military_readiness_delta")) mObj.getInt("military_readiness_delta") else null,
                                casualtyCount = if (mObj.has("casualty_count")) mObj.getInt("casualty_count") else null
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

    private fun recoverViaRegex(raw: String, fallback: TurnNarrativeReport): TurnNarrativeReport {
        // 1. world_news rescue
        val newsMatcher = WORLD_NEWS_PATTERN.matcher(raw)
        val worldNews = if (newsMatcher.find()) unescapeJsonString(newsMatcher.group(1)) else fallback.worldNews

        // 2. previous_turn_evaluation rescue
        val evalMatcher = PREV_EVAL_PATTERN.matcher(raw)
        val prevEval = if (evalMatcher.find()) unescapeJsonString(evalMatcher.group(1)) else fallback.previousTurnEvaluation

        // 3. betrayal_alert rescue
        val betrayalMatcher = BETRAYAL_ALERT_PATTERN.matcher(raw)
        val betrayalAlert = if (betrayalMatcher.find()) unescapeJsonString(betrayalMatcher.group(1)) else fallback.betrayalAlert

        // 4. active_crises rescue
        val crises = mutableListOf<ActiveCrisis>()
        val crisisMatcher = CRISIS_BLOCK_PATTERN.matcher(raw)
        while (crisisMatcher.find()) {
            val id = crisisMatcher.group(1) ?: "crisis_salvaged"
            val title = unescapeJsonString(crisisMatcher.group(2) ?: "정세 긴급 현안")
            val desc = unescapeJsonString(crisisMatcher.group(3) ?: "현장 보고가 집계 중입니다.")
            val cat = crisisMatcher.group(4) ?: "정치"
            val isBlackSwan = crisisMatcher.group(5)?.toBoolean()
            val rawChoices = crisisMatcher.group(6) ?: ""

            val choices = mutableListOf<CrisisChoice>()
            val choiceMatcher = CHOICE_ITEM_PATTERN.matcher(rawChoices)
            while (choiceMatcher.find()) {
                val cId = choiceMatcher.group(1) ?: "opt_default"
                val label = unescapeJsonString(choiceMatcher.group(2) ?: "현상 유지")
                val impact = unescapeJsonString(choiceMatcher.group(3) ?: "추가 사태를 관망합니다.")
                val rawQuip = choiceMatcher.group(4)
                val ministerQuip = if (!rawQuip.isNullOrBlank()) unescapeJsonString(rawQuip) else null
                val rawMods = choiceMatcher.group(5)

                val mods = parseModifiersFromRaw(rawMods)
                choices.add(CrisisChoice(cId, label, impact, ministerQuip, mods))
            }

            if (choices.isNotEmpty()) {
                crises.add(ActiveCrisis(id, title, desc, cat, isBlackSwan, choices))
            }
        }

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
        val finalSuggested = if (suggested.isNotEmpty()) suggested else fallback.suggestedActions

        return TurnNarrativeReport(
            worldNews = worldNews,
            previousTurnEvaluation = prevEval,
            betrayalAlert = betrayalAlert,
            activeCrises = finalCrises,
            suggestedActions = finalSuggested
        )
    }

    private fun parseModifiersFromRaw(rawMods: String?): StateModifiers? {
        if (rawMods.isNullOrBlank()) return null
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
        return s.replace("\\\"", "\"")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\\", "\\")
    }

    /**
     * Parses Command Interpreter output or performs safe fallback recovery.
     */
    fun parseCommandInterpretation(rawOutput: String): CommandInterpretationResult {
        val sanitized = stripMarkdown(rawOutput).trim()
        try {
            val obj = JSONObject(sanitized)
            val dispStr = obj.getString("disposition")
            val disp = CommandDisposition.valueOf(dispStr)
            val title = obj.getString("minister_title")
            val report = obj.getString("official_report")

            var project: ProjectConversion? = null
            if (obj.has("project_conversion") && !obj.isNull("project_conversion")) {
                val pObj = obj.getJSONObject("project_conversion")
                project = ProjectConversion(
                    projectName = pObj.getString("project_name"),
                    durationMonths = pObj.getInt("duration_months"),
                    monthlyCost = pObj.getDouble("monthly_cost"),
                    requiredTechTier = pObj.optInt("required_tech_tier", 1)
                )
            }

            var imm = ImmediateModifiers()
            if (obj.has("immediate_modifiers")) {
                val mObj = obj.getJSONObject("immediate_modifiers")
                imm = ImmediateModifiers(
                    stabilityDelta = mObj.optInt("stability_delta", 0),
                    moneyDelta = mObj.optDouble("money_delta", 0.0),
                    politicalPowerDelta = mObj.optInt("political_power_delta", 0)
                )
            }

            return CommandInterpretationResult(disp, title, report, project, imm)
        } catch (_: Exception) {
            // Regex recovery for CommandInterpretation
            return recoverCommandViaRegex(sanitized)
        }
    }

    private fun recoverCommandViaRegex(raw: String): CommandInterpretationResult {
        val dispPattern = Pattern.compile("\"disposition\"\\s*:\\s*\"([^\"]+)\"")
        val titlePattern = Pattern.compile("\"minister_title\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")
        val reportPattern = Pattern.compile("\"official_report\"\\s*:\\s*\"((?:\\\\\"|[^\"])*)\"")

        val dispMatcher = dispPattern.matcher(raw)
        val titleMatcher = titlePattern.matcher(raw)
        val reportMatcher = reportPattern.matcher(raw)

        val disposition = if (dispMatcher.find()) {
            val str = dispMatcher.group(1)
            try { CommandDisposition.valueOf(str) } catch (_: Exception) { CommandDisposition.APPROVED_DIRECT }
        } else {
            CommandDisposition.APPROVED_DIRECT
        }

        val title = if (titleMatcher.find()) unescapeJsonString(titleMatcher.group(1)) else "관계부처 합동 실무위원회"
        val report = if (reportMatcher.find()) unescapeJsonString(reportMatcher.group(1)) else "명령 처리 결과 보고가 복구되었습니다."

        return CommandInterpretationResult(
            disposition = disposition,
            ministerTitle = title,
            officialReport = report
        )
    }
}
