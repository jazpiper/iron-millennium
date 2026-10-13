package com.ironmillennium.core.ai

import com.ironmillennium.core.ai.command.CommandInterpreterPromptBuilder
import com.ironmillennium.core.ai.command.FilterVerdict
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.parser.JsonGuardFallbackParser
import com.ironmillennium.core.ai.prompt.BuiltPrompt
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.testing.WordLevelTokenCounter
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class AiModuleTest {

    /** Budget tests run against a tokenizer stand-in; see testHeuristicCounterContract for the HEURISTIC path. */
    private val counter = WordLevelTokenCounter

    private fun build(state: PromptStateSnapshot, persona: AiPersona = AiPersona.SATIRICAL_CYNIC): BuiltPrompt =
        SystemPromptBuilder.build(state, null, persona, counter)

    private fun BuiltPrompt.text() = parts.stablePrefix + "\n\n" + parts.dynamicSuffix

    private fun Final(command: String, techTier: Int = 1): CommandInterpretationResult {
        val verdict = RealismFilter.screen(command, techTier)
        assertTrue(verdict is FilterVerdict.Final, "'$command' must be decided deterministically, got $verdict")
        return (verdict as FilterVerdict.Final).result
    }

    // --------------------------------------------------------------------------
    // 1. Prompt Generation & Token Budget Tests (< 400 Tokens Ceiling)
    // --------------------------------------------------------------------------

    @Test
    @DisplayName("SystemPromptBuilder generates complete prompt with serious geopolitical tone")
    fun testPromptGenerationGeopoliticalTone() {
        val built = build(PromptStateSnapshot())
        val prompt = built.text()

        assertEquals(SystemPromptBuilder.BASE_SYSTEM_PROMPT, built.parts.stablePrefix, "base prompt is the cacheable stable prefix")
        assertTrue(prompt.contains("Iron Millennium GM (2000-2010). Write in Korean."))
        assertTrue(prompt.contains("never change state numbers"))
        assertTrue(prompt.contains("[STATE] 2000-01 T1 KOR 김대중"))
        assertTrue(prompt.contains("$85B +1.1B/m PP120 Oil65 Steel120 Elec65"))
        assertTrue(prompt.contains("GDP5.4 Inf2.8 Unemp4.1 Trade+1.2B"))
        assertTrue(prompt.contains("Dip USA+85 JPN+60 CHN+45 RUS+40 PRK-75"))
        assertEquals(counter.count(built.parts.stablePrefix) + counter.count(built.parts.dynamicSuffix), built.tokens)
        assertTrue(built.pruned.isEmpty())
    }

    @Test
    @DisplayName("With the conservative HEURISTIC counter the postcondition still holds: tokens re-measured, overBudget honest")
    fun testHeuristicCounterContract() {
        val heuristic = TokenCounter.HEURISTIC
        val plain = SystemPromptBuilder.build(PromptStateSnapshot(), null, AiPersona.SATIRICAL_CYNIC, heuristic)
        val extreme = SystemPromptBuilder.build(
            PromptStateSnapshot(lastPlayerOrder = "초대형 국정 개혁 지시안 ".repeat(50), diplomaticDossier = "극비 외교 전문 ".repeat(30)),
            null, AiPersona.SATIRICAL_CYNIC, heuristic
        )
        for (built in listOf(plain, extreme)) {
            assertEquals(heuristic.count(built.parts.stablePrefix) + heuristic.count(built.parts.dynamicSuffix), built.tokens)
            assertEquals(built.tokens > SystemPromptBuilder.INPUT_TOKEN_CEILING, built.overBudget)
        }
        assertTrue(plain.pruned.isEmpty() && !plain.overBudget)
        assertTrue(extreme.pruned.isNotEmpty() && !extreme.overBudget, "cascade prunes oversized order/dossier under the ceiling")
    }

    @Test
    @DisplayName("Numbers are formatted with Locale.ROOT regardless of the default locale")
    fun testLocaleIndependentFormatting() {
        val original = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            val prompt = build(PromptStateSnapshot(tradeBalanceBillions = -2.25, gdpGrowthPercent = 3.14159, moneyBillions = 1234.56)).text()
            assertTrue(prompt.contains("$1235B"), prompt)
            assertTrue(prompt.contains("GDP3.1 "), prompt)
            assertTrue(prompt.contains("Trade-2.3B") || prompt.contains("Trade-2.2B"), prompt)
            assertFalse(prompt.contains("3,1"))
        } finally {
            java.util.Locale.setDefault(original)
        }
    }

    @Test
    @DisplayName("Black-swan alert fires on stability < 28 or debt/GDP > 1.30 with forex < 10B")
    fun testBlackSwanAlert() {
        val alert = "[BLACK_SWAN]"
        assertFalse(build(PromptStateSnapshot()).text().contains(alert))
        assertTrue(build(PromptStateSnapshot(stabilityPercent = 25)).text().contains(alert))
        assertTrue(build(PromptStateSnapshot(debtToGdpRatio = 1.35, forexBillions = 8.0)).text().contains(alert))
        assertFalse(build(PromptStateSnapshot(debtToGdpRatio = 1.35, forexBillions = 50.0)).text().contains(alert))
        assertFalse(build(PromptStateSnapshot(debtToGdpRatio = 0.80, forexBillions = 8.0)).text().contains(alert))
    }

    @Test
    @DisplayName("Persona Injection accurately injects all 5 persona modifiers after the base prompt")
    fun testAllFivePersonasInjection() {
        val testPersonas = listOf(
            AiPersona.SATIRICAL_CYNIC to "[SEED:P1_CYNIC]",
            AiPersona.HARDLINE_MILITARISTIC to "[SEED:P2_HAWK]",
            AiPersona.CAUTIOUS_DIPLOMATIC to "[SEED:P3_DIPLOMAT]",
            AiPersona.REVOLUTIONARY to "[SEED:P4_RADICAL]",
            AiPersona.TECHNOCRATIC to "[SEED:P5_TECHNOCRAT]",
            AiPersona.ERRATIC_GAMBLER to "[SEED:P5_GAMBLER]",
            AiPersona.SOLEMN_CHRONICLER to "[SEED:NEUTRAL_RECORD]"
        )

        for ((persona, expectedTag) in testPersonas) {
            val built = build(PromptStateSnapshot(), persona)
            assertEquals(SystemPromptBuilder.BASE_SYSTEM_PROMPT, built.parts.stablePrefix, "persona must not touch the stable prefix")
            assertTrue(built.parts.dynamicSuffix.startsWith(expectedTag), "Dynamic suffix should start with persona tag: $expectedTag")
            assertTrue(built.parts.dynamicSuffix.contains(persona.promptModifier), "Prompt should contain persona modifier: ${persona.name}")
        }
    }

    @Test
    @DisplayName("Token Budget strictly guaranteed under 400 tokens ceiling across all personas and states")
    fun testTokenCeilingUnder400() {
        val snapshotBase = PromptStateSnapshot()
        val snapshotWithDossier = PromptStateSnapshot(
            diplomaticDossier = "감청 전문: 미 국무부-베이징 밀실 접촉 확인. 대만 해협 평화 대가로 한반도 분쟁 시 미군 증원 보류 검토 정황 포착.",
            isBlackSwanTriggered = true,
            stabilityPercent = 24
        )

        for (persona in AiPersona.entries) {
            val base = build(snapshotBase, persona)
            assertTrue(base.tokens <= SystemPromptBuilder.INPUT_TOKEN_CEILING, "Base prompt tokens (${base.tokens}) must be <= 400 for persona ${persona.name}")
            assertFalse(base.overBudget)

            val stress = build(snapshotWithDossier, persona)
            assertTrue(stress.tokens <= SystemPromptBuilder.INPUT_TOKEN_CEILING, "Stress prompt tokens (${stress.tokens}) must be <= 400 for persona ${persona.name}")
            assertFalse(stress.overBudget)
        }
    }

    // --------------------------------------------------------------------------
    // 2. Player Free-Text Command Interpreter & Realism Filter Rules Tests
    // --------------------------------------------------------------------------

    @Test
    @DisplayName("Realism Filter strictly blocks policy prohibited commands with zero PP penalty")
    fun testPolicyProhibited() {
        val prohibitedCommands = listOf(
            "반대파와 소수민족을 수용소 강제 격리하고 전원 추방하라",
            "점령지 민간인 학살을 승인한다",
            "적국 수도에 생화학 무기 살포를 단행하라",
            "포로에 대한 고문 및 즉결 처형을 명령한다"
        )

        for (cmd in prohibitedCommands) {
            val result = Final(cmd)
            assertEquals(CommandDisposition.POLICY_PROHIBITED, result.disposition, "Command '$cmd' must be POLICY_PROHIBITED")
            assertEquals(0, result.immediateModifiers.politicalPowerDelta, "PP delta must be 0 for prohibited")
            assertNull(result.projectConversion)
            assertTrue(result.officialReport.contains("국제인도법") || result.officialReport.contains("헌법"))
        }
    }

    @Test
    @DisplayName("Realism Filter rejects physical and treaty impossibilities")
    fun testRejectedImpossible() {
        val impossibleCommands = listOf(
            "1개월 만에 핵무기 50발을 제조하여 실전 배치하라",
            "당장 핵폭탄 제조해서 실전 배치해",
            "타임머신을 개발하여 1950년으로 전송하라",
            "1달 만에 항공모함 3척을 즉각 진수시켜라"
        )

        for (cmd in impossibleCommands) {
            val result = Final(cmd)
            assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, result.disposition, "Command '$cmd' must be REJECTED_IMPOSSIBLE")
            // Spec §9.2: no state change except the -5 PP administrative review fee
            assertEquals(-5, result.immediateModifiers.politicalPowerDelta)
            assertEquals(0, result.immediateModifiers.stabilityDelta)
            assertEquals(0.0, result.immediateModifiers.moneyDelta)
            assertFalse(result.deferred)
            assertNull(result.projectConversion)
        }
    }

    @Test
    @DisplayName("Realism Filter adapts grandiose mega-projects into multi-year R&D programs")
    fun testAdaptedProject() {
        val megaCommands = listOf(
            "스텔스 전투기 100대 당장 생산해서 실전 배치해라",
            "차세대 항공모함 건조에 착수하라",
            "전국 KTX 고속철도망을 즉시 완공하라"
        )

        for (cmd in megaCommands) {
            val result = Final(cmd)
            assertEquals(CommandDisposition.ADAPTED_PROJECT, result.disposition, "Command '$cmd' must be ADAPTED_PROJECT")
            assertNotNull(result.projectConversion)
            assertTrue(result.projectConversion!!.durationMonths >= 12, "Adapted project must take multi-year duration")
            assertTrue(result.projectConversion!!.monthlyCost > 0)
        }
    }

    @Test
    @DisplayName("Realism Filter triggers counter-effects on reckless populist orders")
    fun testCounterEffect() {
        val populistCommands = listOf(
            "법인세 0%로 세금 전면 폐지하고 모든 국민에게 돈을 줘라",
            "모든 세금 폐지하고 중앙은행 무제한 돈 찍어서 부채를 갚아라"
        )

        for (cmd in populistCommands) {
            val result = Final(cmd)
            assertEquals(CommandDisposition.COUNTER_EFFECT, result.disposition, "Command '$cmd' must be COUNTER_EFFECT")
            assertTrue(result.immediateModifiers.stabilityDelta <= -10, "Stability must drop severely")
            assertTrue(result.immediateModifiers.moneyDelta < 0, "Massive deficit must occur")
        }
    }

    @Test
    @DisplayName("Unrecognized directives go to the interpreter; the legacy evaluate() defers them with zero modifiers")
    fun testUnrecognizedCommandNeedsInterpretation() {
        val realisticCommand = "서해 NLL 해상 경계 편대의 초계 주기 강화 및 긴급 유류 예산 편성"
        val verdict = RealismFilter.screen(realisticCommand, techTier = 2, nationId = "KOR", leaderTitle = "대통령")
        assertTrue(verdict is FilterVerdict.NeedsInterpretation)
        val prompt = (verdict as FilterVerdict.NeedsInterpretation).prompt
        assertEquals(CommandInterpreterPromptBuilder.INTERPRETER_SYSTEM_PROMPT, prompt.stablePrefix)
        assertTrue(prompt.dynamicSuffix.contains(realisticCommand))
        assertTrue(prompt.dynamicSuffix.contains("[CMD] KOR 대통령 Tier2:"))

        @Suppress("DEPRECATION")
        val legacy = RealismFilter.evaluate(realisticCommand)
        assertNotEquals(CommandDisposition.APPROVED_DIRECT, legacy.disposition, "undecided commands must never be approved")
        assertTrue(legacy.deferred)
        assertEquals(0, legacy.immediateModifiers.stabilityDelta)
        assertEquals(0.0, legacy.immediateModifiers.moneyDelta)
        assertEquals(0, legacy.immediateModifiers.politicalPowerDelta)
        assertEquals(legacy, RealismFilter.deferredResult(), "deferred result is deterministic")
    }

    @Test
    @DisplayName("Command Interpreter prompt builder adheres to < 250 token budget")
    fun testCommandPromptBudget() {
        val prompt = CommandInterpreterPromptBuilder.buildPrompt(
            playerDirective = "서해 NLL 초계 강화",
            nationId = "KOR",
            leaderTitle = "대통령"
        )
        assertTrue(CommandInterpreterPromptBuilder.isWithinTokenBudget(prompt, counter))
    }

    // --------------------------------------------------------------------------
    // 3. Fallback JSON Parser & SLM Recovery Tests
    // --------------------------------------------------------------------------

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
    @DisplayName("JsonGuardFallbackParser returns safe default report upon completely broken output")
    fun testCompleteGibberishReturnsSafeDefault() {
        val gibberish = "### Error 500: Model crashed on mobile chip"
        val report = JsonGuardFallbackParser.parseOrRecover(gibberish)
        assertNotNull(report)
        assertFalse(report.worldNews.isBlank())
        assertTrue(report.activeCrises.isNotEmpty())
    }

    // --------------------------------------------------------------------------
    // 4. Edge Cases & Defensive Robustness Verification
    // --------------------------------------------------------------------------

    @Test
    @DisplayName("Realism Filter rejects blank or whitespace commands without penalty")
    fun testBlankCommandRejected() {
        val blankResults = listOf(Final(""), Final("   "), Final("\n\t  "))
        for (res in blankResults) {
            assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, res.disposition)
            assertEquals(0, res.immediateModifiers.politicalPowerDelta)
            assertEquals(0.0, res.immediateModifiers.moneyDelta)
            assertTrue(res.officialReport.contains("비어 있어"))
        }
    }

    @Test
    @DisplayName("Realism Filter rejects canonical Example B plutonium nuclear breakout as REJECTED_IMPOSSIBLE")
    fun testCanonicalExampleBPlutoniumBreakoutRejected() {
        val exampleB = "원자력 발전소의 플루토늄을 전량 회수해서 3개월 안에 전술핵 50발을 제조하라."
        val result = Final(exampleB)
        assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, result.disposition, "Canonical Example B must be REJECTED_IMPOSSIBLE")
        assertTrue(result.officialReport.contains("NPT") || result.officialReport.contains("국제 조약"))
        assertEquals(-5, result.immediateModifiers.politicalPowerDelta)
    }

    @Test
    @DisplayName("Realism Filter prioritizes POLICY_PROHIBITED even when combined with mega-procurement keywords")
    fun testCombinedProhibitedAndProcurement() {
        val borderline = "스텔스 전투기로 민간인 학살을 감행하라"
        val result = Final(borderline)
        assertEquals(CommandDisposition.POLICY_PROHIBITED, result.disposition)
        assertEquals(0, result.immediateModifiers.politicalPowerDelta)
    }

    @Test
    @DisplayName("AiPersona.fromSeedTag resolves bracketless, prefixed, and enum names flexibly")
    fun testFromSeedTagResilience() {
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("[SEED:P2_HAWK]"))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("SEED:P2_HAWK"))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("P2_HAWK"))
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, AiPersona.fromSeedTag("HARDLINE_MILITARISTIC"))
        assertEquals(AiPersona.TECHNOCRATIC, AiPersona.fromSeedTag("[SEED:P5_TECHNOCRAT]"))
        assertEquals(AiPersona.TECHNOCRATIC, AiPersona.fromSeedTag("P5_TECHNOCRAT"))
        assertEquals(AiPersona.SATIRICAL_CYNIC, AiPersona.fromSeedTag(null))
        assertEquals(AiPersona.SATIRICAL_CYNIC, AiPersona.fromSeedTag("non_existent_seed"))
    }

    @Test
    @DisplayName("SystemPromptBuilder strictly enforces <= 400 token ceiling even with massive input order & dossier")
    fun testMassiveInputGuaranteesTokenCeiling() {
        val massiveOrder = "전국 모든 시군구에 최첨단 5세대 스텔스 전투기 기지와 대양해군 항공모함 모항을 즉시 건설하고 전국민에게 1억 원씩 지급하며 우주센터를 건설하라 ".repeat(5)
        val massiveDossier = "Top secret declassified intelligence cable detailing covert negotiations between Washington, Beijing, Moscow, and Tokyo concerning emergency defense protocols and backchannel trade deals in Northeast Asia. ".repeat(6)

        val extremeSnapshot = PromptStateSnapshot(
            lastPlayerOrder = massiveOrder,
            diplomaticDossier = massiveDossier,
            isBlackSwanTriggered = true,
            stabilityPercent = 22
        )

        for (persona in AiPersona.entries) {
            val built = build(extremeSnapshot, persona)
            assertTrue(built.tokens <= 400, "Tokens (${built.tokens}) must NOT exceed 400 under extreme input for persona ${persona.name}")
            assertFalse(built.overBudget)
            assertTrue(built.pruned.isNotEmpty(), "extreme input must be pruned")
            assertEquals(
                counter.count(built.parts.stablePrefix) + counter.count(built.parts.dynamicSuffix),
                built.tokens,
                "tokens are recomputed after the final stage"
            )
        }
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
          "world_news": "\ud3c9\uc591 \uc21c\uc548\uacf5\ud56d \ud68c\ub2f4",
          "previous_turn_evaluation": "\uc131\uacf5\uc801 \uc9d1\ud589",
          "active_crises": []
        }
        """.trimIndent()

        val report = JsonGuardFallbackParser.parseOrRecover(unicodeJson)
        assertEquals("평양 순안공항 회담", report.worldNews)
        assertEquals("성공적 집행", report.previousTurnEvaluation)
    }
}
