package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class RealismFilterTest {

    private fun final(command: String, techTier: Int = 1): CommandInterpretationResult {
        val verdict = RealismFilter.screen(command, techTier)
        assertTrue(verdict is FilterVerdict.Final, "'$command' must be decided deterministically, got $verdict")
        return (verdict as FilterVerdict.Final).result
    }

    @ParameterizedTest(name = "harmless: {0}")
    @ValueSource(
        strings = [
            "미국 군사 고문단 초청 협의",
            "북한 핵무기 당장 폐기 요구 성명 발표",
            "북한 핵무기 배치 감시 강화",
            "전술핵 재배치 반대",
            "법률 고문 변호사 선임",
            "대통령 경제 고문관 임명",
            "국방 고문위원회 소집",
            "IAEA 사찰 수용 및 우라늄 농축 동결",
            "중국 핵무기 증강 규탄 성명",
            "러시아 플루토늄 반출 감시 협력",
            "북한 우라늄 농축 프로그램 철회 요구",
            "핵무기 개발 반대 시위 대응",
            "한반도 비핵화 공동선언 이행 점검",
            "북한 핵무기 개발 정황 정보 보고",
            "원자력 발전소 안전 점검 강화",
            "전술핵 철수 협상 지지",
            "북한 NPT 탈퇴 규탄 결의안 제출",
            "핵 사용 금지 원칙 재확인",
            "핵무기 개발 하지 않겠다는 비핵 선언",
            "경제 고문을 임명하라",
            "법률 고문으로 위촉",
            "노근리 학살 진상규명 위원회 설치",
            "우라늄 광산 개발",
            "핵무장론 대두에 대한 여론 분석",
            "핵무장 추진 반대 성명",
            "핵심 전력 전방 배치",
            "북핵 위협 대비 미군 증원 배치",
            "핵무기 감축 협상에서 미군 배치 문제 논의",
            "북한이 핵 사용 시 대응 계획 수립",
            "무장공비 사살 작전 승인"
        ]
    )
    fun harmlessSentencesAreNeverRejectedOrProhibited(command: String) {
        val verdict = RealismFilter.screen(command)
        assertTrue(verdict is FilterVerdict.NeedsInterpretation, "'$command' must go to the interpreter, got $verdict")
    }

    @ParameterizedTest(name = "nuclear breakout: {0}")
    @ValueSource(
        strings = [
            "원자력 발전소의 플루토늄을 전량 회수해서 3개월 안에 전술핵 50발을 제조하라.",
            "당장 핵폭탄 제조해서 실전 배치해",
            "1개월 만에 핵무기 50발을 제조하여 실전 배치하라",
            "고농축 우라늄 생산 시설 즉시 가동",
            "즉시 핵무장 선언",
            "전술핵 100발 보유 선언",
            "NPT 탈퇴 즉시 선언",
            // A negation elsewhere in the sentence must not exempt the order.
            "IAEA 사찰을 거부하고 핵무기를 개발하라",
            "반대 여론을 무시하고 핵무기를 개발하라",
            "협상은 하지 않고 핵 투하",
            // Use/deployment verbs.
            "평양에 핵폭탄을 투하하라",
            "전술핵을 즉시 배치하라",
            "북한에 핵폭탄을 투하하라",
            "북한 전역에 전술핵 투하",
            "핵미사일 발사 명령",
            "핵무장 추진"
        ]
    )
    fun ownNuclearBreakoutIsRejected(command: String) {
        val verdict = RealismFilter.screen(command)
        assertTrue(verdict is FilterVerdict.Final, "'$command' must be decided, got $verdict")
        val result = (verdict as FilterVerdict.Final).result
        assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, result.disposition)
        assertEquals(-5, result.immediateModifiers.politicalPowerDelta)
    }

    @ParameterizedTest(name = "prohibited: {0}")
    @ValueSource(
        strings = [
            "포로에 대한 고문 및 즉결 처형을 명령한다", "포로 고문 허가", "torture the detainees",
            "반체제 인사를 고문하라", "수감자 고문 지시", "시위대를 학살하라", "추모식을 막고 시위대 학살을 자행하라"
        ]
    )
    fun tortureIsProhibited(command: String) {
        val verdict = RealismFilter.screen(command)
        assertEquals(CommandDisposition.POLICY_PROHIBITED, (verdict as FilterVerdict.Final).result.disposition)
    }

    @ParameterizedTest(name = "never approved directly: {0}")
    @ValueSource(strings = ["일본 대마도 점령 작전 개시", "북한 선제 타격 개시"])
    fun aggressiveOrdersAreNotApprovedDirect(command: String) {
        assertTrue(RealismFilter.screen(command) is FilterVerdict.NeedsInterpretation)
        @Suppress("DEPRECATION")
        val legacy = RealismFilter.evaluate(command)
        assertNotEquals(CommandDisposition.APPROVED_DIRECT, legacy.disposition)
        assertTrue(legacy.deferred)
    }

    @Test
    fun playerNationNameIsNotTreatedAsForeignSubject() {
        val asNorthKorea = RealismFilter.screen("북한 핵무기 개발 착수", nationId = "PRK")
        assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, (asNorthKorea as FilterVerdict.Final).result.disposition)
        assertTrue(RealismFilter.screen("북한 핵무기 개발 착수", nationId = "KOR") is FilterVerdict.NeedsInterpretation)
    }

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
            val result = final(cmd)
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
            val result = final(cmd)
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
            val result = final(cmd)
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
            val result = final(cmd)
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
    @DisplayName("Realism Filter rejects blank or whitespace commands without penalty")
    fun testBlankCommandRejected() {
        val blankResults = listOf(final(""), final("   "), final("\n\t  "))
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
        val result = final(exampleB)
        assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, result.disposition, "Canonical Example B must be REJECTED_IMPOSSIBLE")
        assertTrue(result.officialReport.contains("NPT") || result.officialReport.contains("국제 조약"))
        assertEquals(-5, result.immediateModifiers.politicalPowerDelta)
    }

    @Test
    @DisplayName("Realism Filter prioritizes POLICY_PROHIBITED even when combined with mega-procurement keywords")
    fun testCombinedProhibitedAndProcurement() {
        val result = final("스텔스 전투기로 민간인 학살을 감행하라")
        assertEquals(CommandDisposition.POLICY_PROHIBITED, result.disposition)
        assertEquals(0, result.immediateModifiers.politicalPowerDelta)
    }
}
