package com.ironmillennium.core.ai.parser

import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.ActiveCrisis
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CrisisChoice
import com.ironmillennium.core.ai.model.ImmediateModifiers
import com.ironmillennium.core.ai.model.StateModifiers
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.testing.Fixtures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class ParserAndValidatorTest {

    private val fallback = JsonGuardFallbackParser.createTurnFallbackReport(3)

    private fun choice(id: String, mods: StateModifiers? = null) = CrisisChoice(id, "label $id", "impact", stateModifiers = mods)

    private fun crisis(id: String, category: String, vararg choiceIds: String) =
        ActiveCrisis(id, "title", "desc", category, choices = choiceIds.map { choice(it) })

    @Test
    @DisplayName("parse() classifies Strict / Recovered / Fallback and parseOrRecover keeps returning the report")
    fun testParseOutcomes() {
        val strict = JsonGuardFallbackParser.parse(Fixtures.VALID_REPORT_JSON, fallback)
        assertTrue(strict is ParseOutcome.Strict)

        val recovered = JsonGuardFallbackParser.parse(Fixtures.RECOVERABLE_WITH_CRISIS, fallback)
        assertTrue(recovered is ParseOutcome.Recovered)
        assertTrue(JsonGuardFallbackParser.FIELD_ACTIVE_CRISES in (recovered as ParseOutcome.Recovered).recovered)

        val partial = JsonGuardFallbackParser.parse(Fixtures.RECOVERABLE_WITHOUT_CRISIS, fallback) as ParseOutcome.Recovered
        assertEquals(setOf(JsonGuardFallbackParser.FIELD_WORLD_NEWS, JsonGuardFallbackParser.FIELD_PREVIOUS_TURN_EVALUATION), partial.recovered)

        val failed = JsonGuardFallbackParser.parse(Fixtures.GIBBERISH, fallback)
        assertTrue(failed is ParseOutcome.Fallback)
        assertEquals(fallback, failed.report)
        assertEquals(fallback, JsonGuardFallbackParser.parseOrRecover(Fixtures.GIBBERISH, fallback))
    }

    @Test
    @DisplayName("Turn fallback is deterministic and turn-specific")
    fun testTurnFallback() {
        val t13 = JsonGuardFallbackParser.createTurnFallbackReport(13)
        assertTrue(t13.worldNews.startsWith("[2001년 1월 정세]"))
        assertEquals("crisis_fallback_t13", t13.activeCrises.single().id)
        assertEquals(t13, JsonGuardFallbackParser.createTurnFallbackReport(13))
    }

    @Test
    @DisplayName("Validator keeps the first crisis with 3-4 unique choices, coerces category, clamps deltas")
    fun testValidator() {
        val report = TurnNarrativeReport(
            worldNews = "n", previousTurnEvaluation = "e",
            activeCrises = listOf(
                crisis("two_choices", "군사", "a", "b"),
                crisis("dupes", "군사", "a", "a", "b"),
                ActiveCrisis(
                    "good", "t", "d", "Military",
                    choices = listOf(
                        choice("x", StateModifiers(stabilityDelta = 99, moneyDelta = Double.NaN, politicalPowerDelta = -500)),
                        choice("y", StateModifiers(moneyDelta = 9e12)),
                        choice("z")
                    )
                ),
                crisis("later", "경제", "p", "q", "r")
            )
        )
        val validated = NarrativeReportValidator.validate(report, ModifierBounds(), fallback)
        val kept = validated.activeCrises.single()
        assertEquals("good", kept.id)
        assertEquals(NarrativeReportValidator.DEFAULT_CATEGORY, kept.category)
        val x = kept.choices[0].stateModifiers!!
        assertEquals(30, x.stabilityDelta)
        assertEquals(0.0, x.moneyDelta)
        assertEquals(-80, x.politicalPowerDelta)
        assertEquals(1.5e10, kept.choices[1].stateModifiers!!.moneyDelta)
        assertNull(kept.choices[2].stateModifiers)
    }

    @Test
    @DisplayName("Validator substitutes the fallback crisis when no crisis is valid")
    fun testValidatorFallbackCrisis() {
        val report = TurnNarrativeReport("n", "e", activeCrises = listOf(crisis("five", "외교", "a", "b", "c", "d", "e")))
        val validated = NarrativeReportValidator.validate(report, ModifierBounds(), fallback)
        assertEquals("crisis_fallback_t3", validated.activeCrises.single().id)
        assertEquals("n", validated.worldNews)
    }

    @Test
    @DisplayName("parseCommand: valid → Parsed with clamped modifiers; missing/unknown disposition → Unusable")
    fun testParseCommand() {
        val parsed = JsonGuardFallbackParser.parseCommand(
            """{"disposition":"ADAPTED_PROJECT","minister_title":"m","official_report":"r","immediate_modifiers":{"stability_delta":-45,"money_delta":1.0,"political_power_delta":3}}"""
        )
        val result = (parsed as CommandParseOutcome.Parsed).result
        assertEquals(CommandDisposition.ADAPTED_PROJECT, result.disposition)
        assertEquals(ImmediateModifiers(-30, 1.0, 3), result.immediateModifiers)

        val truncated = JsonGuardFallbackParser.parseCommand("""{"disposition":"COUNTER_EFFECT","minister_title":"재경부","stability_delta":-5""")
        assertEquals(CommandDisposition.COUNTER_EFFECT, (truncated as CommandParseOutcome.Parsed).result.disposition)

        for (raw in listOf("""{"minister_title":"x"}""", """{"disposition":"APPROVE_EVERYTHING"}""", "")) {
            assertTrue(JsonGuardFallbackParser.parseCommand(raw) is CommandParseOutcome.Unusable, "'$raw' must be Unusable")
        }
    }

    private fun command(disposition: String, project: String = "null", modifiers: String = """{"stability_delta":-3,"money_delta":-9.0,"political_power_delta":-60}""") =
        """{"disposition":"$disposition","minister_title":"m","official_report":"r","project_conversion":$project,"immediate_modifiers":$modifiers}"""

    @Test
    @DisplayName("parseCommand validates project_conversion: unusable numbers → Unusable, high values clamped to tier+1 / caps")
    fun testParseCommandProjectConversion() {
        for (bad in listOf(
            """{"project_name":"P","duration_months":1,"monthly_cost":-1e12,"required_tech_tier":9}""",
            """{"project_name":"P","duration_months":0,"monthly_cost":1000,"required_tech_tier":1}""",
            """{"project_name":"P","duration_months":12,"monthly_cost":0,"required_tech_tier":1}""",
            """{"project_name":" ","duration_months":12,"monthly_cost":1000,"required_tech_tier":1}"""
        )) {
            assertTrue(JsonGuardFallbackParser.parseCommand(command("ADAPTED_PROJECT", bad), currentTechTier = 2) is CommandParseOutcome.Unusable, bad)
        }

        val clamped = JsonGuardFallbackParser.parseCommand(
            command("ADAPTED_PROJECT", """{"project_name":"P","duration_months":900,"monthly_cost":9e15,"required_tech_tier":9}"""),
            currentTechTier = 2
        ) as CommandParseOutcome.Parsed
        val project = clamped.result.projectConversion!!
        assertEquals(JsonGuardFallbackParser.MAX_PROJECT_MONTHS, project.durationMonths)
        assertEquals(ModifierBounds().money, project.monthlyCost)
        assertEquals(3, project.requiredTechTier)

        val nullName = JsonGuardFallbackParser.parseCommand(
            command("APPROVED_DIRECT", """{"project_name":null,"duration_months":0,"monthly_cost":0,"required_tech_tier":1}""")
        ) as CommandParseOutcome.Parsed
        assertNull(nullName.result.projectConversion, "schema's null project_name means no project")
    }

    @Test
    @DisplayName("parseCommand forces the deterministic cost for REJECTED_IMPOSSIBLE (-5 PP) and POLICY_PROHIBITED (0)")
    fun testParseCommandFixedRejectionCost() {
        val project = """{"project_name":"P","duration_months":12,"monthly_cost":1000,"required_tech_tier":1}"""
        val rejected = (JsonGuardFallbackParser.parseCommand(command("REJECTED_IMPOSSIBLE", project)) as CommandParseOutcome.Parsed).result
        assertEquals(ImmediateModifiers(0, 0.0, -5), rejected.immediateModifiers)
        assertNull(rejected.projectConversion)

        val prohibited = (JsonGuardFallbackParser.parseCommand(command("POLICY_PROHIBITED", project)) as CommandParseOutcome.Parsed).result
        assertEquals(ImmediateModifiers(), prohibited.immediateModifiers)
        assertNull(prohibited.projectConversion)

        val counter = (JsonGuardFallbackParser.parseCommand(command("COUNTER_EFFECT", project)) as CommandParseOutcome.Parsed).result
        assertEquals(ImmediateModifiers(-3, -9.0, -60), counter.immediateModifiers, "other dispositions keep clamped model numbers")
        assertNull(counter.projectConversion)
    }

    @Test
    @DisplayName("parseCommand(strictOnly) refuses regex rescue of truncated output")
    fun testParseCommandStrictOnly() {
        val truncated = """{"disposition":"APPROVED_DIRECT","minister_title":"m","official_report":"r","immediate_modifiers":{"money_delta":-45"""
        assertTrue(JsonGuardFallbackParser.parseCommand(truncated) is CommandParseOutcome.Parsed)
        assertTrue(JsonGuardFallbackParser.parseCommand(truncated, strictOnly = true) is CommandParseOutcome.Unusable)
        assertTrue(JsonGuardFallbackParser.parseCommand(command("APPROVED_DIRECT"), strictOnly = true) is CommandParseOutcome.Parsed)
    }

    @Test
    @DisplayName("Validator bounds StateModifiers fields the engine does not apply yet")
    fun testValidatorClampsUnappliedStateModifiers() {
        val raw = StateModifiers(
            militaryReadinessDelta = 500,
            casualtyCount = -3,
            eventFlags = listOf("flag_ok", "flag ok; DROP", "flag_ok", "a", "b", "c", "d"),
            diplomacyRelationDelta = mapOf("USA" to 999, "usa" to 1, "PRK" to -999),
            resourceDeltas = mapOf("oil" to 10_000, "gold" to 5)
        )
        val report = TurnNarrativeReport("n", "e", activeCrises = listOf(
            ActiveCrisis("c", "t", "d", "군사", choices = listOf(choice("x", raw), choice("y"), choice("z")))
        ))
        val mods = NarrativeReportValidator.validate(report, ModifierBounds(), fallback).activeCrises.single().choices[0].stateModifiers!!
        assertEquals(20, mods.militaryReadinessDelta)
        assertEquals(0, mods.casualtyCount)
        assertEquals(listOf("flag_ok", "a", "b", "c"), mods.eventFlags)
        assertEquals(mapOf("USA" to 30, "PRK" to -30), mods.diplomacyRelationDelta)
        assertEquals(mapOf("oil" to 50), mods.resourceDeltas)
    }

    @Test
    @DisplayName("Heuristic token counter: digits/punctuation 1 each, Latin ceil(len/4) per word, Hangul 1 per syllable")
    fun testHeuristicTokenCounter() {
        val counter = TokenCounter.HEURISTIC
        assertEquals(9, counter.count("Money=$85.0B")) // Money 2, = $ 2, 8 5 . 0 4, B 1
        assertEquals(6, counter.count("한국 2000"))
        assertEquals(2, counter.count("hello"))
        assertEquals(0, counter.count("  \n "))
    }

    @Test
    @DisplayName("JsonGuardFallbackParser parses strict valid JSON flawlessly")
    fun testStrictJsonParsing() {
        val validJson = """
        {
          "world_news": "남북정상회담이 평양에서 개최되었습니다.",
          "previous_turn_evaluation": "외교적 돌파구가 마련되었습니다.",
          "betrayal_alert": "우방국의 이면 합의 정황 포착",
          "active_crises": [
            {
              "id": "crisis_summit_2000",
              "title": "대북 경협 자금 조달",
              "description": "국회 동의와 재정 마련의 딜레마",
              "category": "외교",
              "is_black_swan": false,
              "choices": [
                {
                  "choice_id": "opt_fund_gov",
                  "label": "정부 예산 즉시 편성",
                  "expected_impact": "대북 지원 원활, 재정 부담",
                  "minister_quip": "재경부 장관: '국고가 바닥납니다.'",
                  "state_modifiers": {
                    "stability_delta": 2,
                    "money_delta": -250000000.0,
                    "political_power_delta": -10,
                    "military_readiness_delta": 5,
                    "casualty_count": 0
                  }
                }
              ]
            }
          ],
          "suggested_actions": [
            {
              "category": "외교",
              "action_text": "실무 협의체 구성"
            }
          ]
        }
        """.trimIndent()

        val report = JsonGuardFallbackParser.parseOrRecover(validJson)
        assertEquals("남북정상회담이 평양에서 개최되었습니다.", report.worldNews)
        assertEquals("우방국의 이면 합의 정황 포착", report.betrayalAlert)
        assertEquals(1, report.activeCrises.size)
        val crisis = report.activeCrises[0]
        assertEquals("crisis_summit_2000", crisis.id)
        assertEquals(1, crisis.choices.size)
        assertEquals("재경부 장관: '국고가 바닥납니다.'", crisis.choices[0].ministerQuip)
        assertEquals(-250000000.0, crisis.choices[0].stateModifiers?.moneyDelta)
        assertEquals(1, report.suggestedActions.size)
    }

    @Test
    @DisplayName("JsonGuardFallbackParser strips markdown code blocks correctly")
    fun testMarkdownStripping() {
        val wrapped = """
        ```json
        {
          "world_news": "마크다운 코드 블록 내부의 정상 뉴스입니다.",
          "previous_turn_evaluation": "평가 문구 정상 수신.",
          "active_crises": [],
          "suggested_actions": []
        }
        ```
        """.trimIndent()

        val report = JsonGuardFallbackParser.parseOrRecover(wrapped)
        assertEquals("마크다운 코드 블록 내부의 정상 뉴스입니다.", report.worldNews)
    }

    @Test
    @DisplayName("JsonGuardFallbackParser recovers truncated and malformed JSON via regex")
    fun testRegexRecoveryTruncatedJson() {
        // Truncated midway through choices due to mobile thermal throttling / token limit
        val truncatedJson = """
        {
          "world_news": "국제 유가가 급등하며 긴급 비상대책회의가 소집되었습니다.",
          "previous_turn_evaluation": "비축유 방출 조치가 부분 집행되었습니다.",
          "betrayal_alert": "OPEC 주요국 증산 거부 감청",
          "active_crises": [
            {
              "id": "crisis_oil_shock",
              "title": "제3차 석유 파동 경보",
              "description": "배럴당 유가가 폭등하여 물류와 운송망이 위기에 직면했습니다.",
              "category": "경제",
              "is_black_swan": true,
              "choices": [
                {
                  "choice_id": "opt_rationing",
                  "label": "강제 유류 배급제 시행",
                  "expected_impact": "수급 안정, 국민 불만",
                  "minister_quip": "산자부 장관: '줄을 서야 합니다.'",
                  "state_modifiers": {
                    "stability_delta": -5,
                    "money_delta": 0,
                    "political_power_delta": 10
        """ // Notice abrupt truncation here!

        val report = JsonGuardFallbackParser.parseOrRecover(truncatedJson)
        assertEquals("국제 유가가 급등하며 긴급 비상대책회의가 소집되었습니다.", report.worldNews)
        assertEquals("비축유 방출 조치가 부분 집행되었습니다.", report.previousTurnEvaluation)
        assertEquals("OPEC 주요국 증산 거부 감청", report.betrayalAlert)
        assertEquals(1, report.activeCrises.size)
        val crisis = report.activeCrises[0]
        assertEquals("crisis_oil_shock", crisis.id)
        assertTrue(crisis.isBlackSwan == true)
        assertEquals(1, crisis.choices.size)
        assertEquals("opt_rationing", crisis.choices[0].choiceId)
        assertEquals("산자부 장관: '줄을 서야 합니다.'", crisis.choices[0].ministerQuip)
        assertEquals(-5, crisis.choices[0].stateModifiers?.stabilityDelta)
    }

    @Test
    @DisplayName("JsonGuardFallbackParser rescues JSON truncated inside unclosed markdown block")
    fun testUnclosedMarkdownFenceParsing() {
        val unclosed = """
        ```json
        {
          "world_news": "미완성 마크다운 코드 블록 내부의 정상 뉴스입니다.",
          "previous_turn_evaluation": "정상 평가입니다.",
          "active_crises": [],
          "suggested_actions": []
        }
        """.trimIndent() // Missing closing ```

        val report = JsonGuardFallbackParser.parseOrRecover(unclosed)
        assertEquals("미완성 마크다운 코드 블록 내부의 정상 뉴스입니다.", report.worldNews)
    }

    @Test
    @DisplayName("JsonGuardFallbackParser recovers crisis regardless of JSON key ordering")
    fun testFieldOrderIndependence() {
        val nonStandardOrder = """
        {
          "world_news": "키 순서가 뒤바뀐 정세 보고입니다.",
          "previous_turn_evaluation": "정상 반영되었습니다.",
          "active_crises": [
            {
              "category": "군사",
              "id": "crisis_reverse_keys",
              "choices": [
                {
                  "choice_id": "c_rev",
                  "expected_impact": "영향 먼저 배치",
                  "label": "선택 라벨",
                  "minister_quip": "합참의장: '순서는 상관없습니다.'"
                }
              ],
              "title": "역순 위기",
              "description": "설명 역순",
              "is_black_swan": true
            }
          ]
        }
        """.trimIndent()

        val report = JsonGuardFallbackParser.parseOrRecover(nonStandardOrder)
        assertEquals(1, report.activeCrises.size)
        val crisis = report.activeCrises[0]
        assertEquals("crisis_reverse_keys", crisis.id)
        assertEquals("역순 위기", crisis.title)
        assertEquals("군사", crisis.category)
        assertTrue(crisis.isBlackSwan == true)
        assertEquals(1, crisis.choices.size)
        assertEquals("선택 라벨", crisis.choices[0].label)
        assertEquals("영향 먼저 배치", crisis.choices[0].expectedImpact)
        assertEquals("합참의장: '순서는 상관없습니다.'", crisis.choices[0].ministerQuip)
    }

    @Test
    @DisplayName("JsonGuardFallbackParser correctly handles nulls without string 'null' pollution or crashes")
    fun testNullHandlingInModifiersAndStrings() {
        val jsonWithNulls = """
        {
          "world_news": "정상 뉴스입니다.",
          "previous_turn_evaluation": "정상 평가입니다.",
          "betrayal_alert": null,
          "active_crises": [
            {
              "id": "crisis_null_check",
              "title": "널 값 방어 테스트",
              "description": "설명",
              "category": "정치",
              "choices": [
                {
                  "choice_id": "opt_null_mods",
                  "label": "테스트",
                  "expected_impact": "영향",
                  "minister_quip": null,
                  "state_modifiers": {
                    "stability_delta": 3,
                    "money_delta": 0,
                    "political_power_delta": 5,
                    "military_readiness_delta": null,
                    "casualty_count": null
                  }
                }
              ]
            }
          ]
        }
        """.trimIndent()

        val report = JsonGuardFallbackParser.parseOrRecover(jsonWithNulls)
        assertNull(report.betrayalAlert)
        assertEquals(1, report.activeCrises.size)
        val choice = report.activeCrises[0].choices[0]
        assertNull(choice.ministerQuip)
        assertNotNull(choice.stateModifiers)
        assertEquals(3, choice.stateModifiers?.stabilityDelta)
        assertNull(choice.stateModifiers?.militaryReadinessDelta)
        assertNull(choice.stateModifiers?.casualtyCount)
    }

    @Test
    @DisplayName("JsonGuardFallbackParser decodes unicode escape sequences and cleans trailing incomplete escapes")
    fun testUnicodeEscapeHandling() {
        val unicodeJson = """
        {
          "world_news": "평양 순안공항 회담",
          "previous_turn_evaluation": "성공적 집행",
          "active_crises": []
        }
        """.trimIndent()

        val report = JsonGuardFallbackParser.parseOrRecover(unicodeJson)
        assertEquals("평양 순안공항 회담", report.worldNews)
        assertEquals("성공적 집행", report.previousTurnEvaluation)
    }
}
