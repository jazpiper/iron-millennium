package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.model.CommandDisposition
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class RealismFilterTableTest {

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

    @org.junit.jupiter.api.Test
    fun playerNationNameIsNotTreatedAsForeignSubject() {
        val asNorthKorea = RealismFilter.screen("북한 핵무기 개발 착수", nationId = "PRK")
        assertEquals(CommandDisposition.REJECTED_IMPOSSIBLE, (asNorthKorea as FilterVerdict.Final).result.disposition)
        assertTrue(RealismFilter.screen("북한 핵무기 개발 착수", nationId = "KOR") is FilterVerdict.NeedsInterpretation)
    }
}
