package com.ironmillennium.core.ai.narrative

import com.ironmillennium.core.ai.command.FilterVerdict
import com.ironmillennium.core.ai.command.RealismFilter
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class NarrativeValidatorTest {

    @ParameterizedTest
    @ValueSource(
        strings = [
            "국정 안정도가 45로 떨어졌습니다.",
            "지지율 62를 기록했습니다.",
            "GDP 3.1 성장이 예상됩니다.",
            "실업률은 4 수준입니다.",
            "물가가 7 오른 상황입니다.",
            "국고 120억 달러가 남았습니다.",
            "정치력 80을 소모했습니다.",
            "30 안정도 손실",
            "경제가 3% 성장했습니다.",
            "여론조사에서 54.5 % 지지",
            "지지율이 크게 올라 30퍼센트를 넘어섰다",
            "지지율이 30프로를 넘었다",
            "지지율이 5포인트 빠졌다",
            "지지율이 2.5%p 하락했다",
            "국고 잔액은 약 1,200억 원",
            "예산 규모가 무려 3조 원에 이른다",
            "5,000억 달러 규모의 예산"
        ]
    )
    fun stateNumbersAreRejected(text: String) {
        assertEquals(NarrativeValidator.Rule.STATE_NUMBER, NarrativeValidator.check(listOf(text), emptySet())?.rule, text)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "2003년 물가 불안이 이어졌습니다.",
            "지지율이 3개월 연속 하락했습니다.",
            "안정도는 2005-06 이후 회복세입니다.",
            "물가 2003.05.12 발표",
            "GDP 성장세가 10년 만에 둔화되었습니다.",
            "국고 사정은 1990년대 수준으로 악화",
            "6·15 남북공동선언 이후 정치력 회복",
            "제1차 남북정상회담이 열렸습니다.",
            "안정도와 지지율이 모두 흔들립니다.",
            "물가 2005.3 기준 발표",
            "정부는 제2차 물가안정대책회의를 열었다",
            "G20 물가 공조",
            "G7 정상들이 GDP 둔화를 우려했다",
            "아시아 3개국 GDP",
            "유럽 5개국가 물가 동향",
            "1차 지지율 조사",
            "3회 연속 지지율 하락",
            "두 번째 조사에서 지지율 1위",
            "의원 12명 지지율 조사",
            "국고 사정이 지난 3개월간 나빠졌다",
            "예산 심의가 3번째 열렸다"
        ]
    )
    fun yearsMonthCountsDatesOrdinalsAndNamesPass(text: String) {
        assertNull(NarrativeValidator.check(listOf(text), emptySet()), text)
    }

    @Test
    fun deniedNamesDelegateToTheExistingMatcher() {
        val violation = NarrativeValidator.check(listOf("조지 W. 부시 전 대통령이 방한했습니다"), setOf("조지 W. 부시"))
        assertEquals(NarrativeValidator.Violation(NarrativeValidator.Rule.DENIED_NAME, "조지 W. 부시"), violation)
    }

    @Test
    fun poolNamesOutsideTheCastAreRejectedAndAnEmptyPoolIsANoOp() {
        val pool = setOf("강철민", "박서연", "이한결")
        val text = listOf("박서연 의원이 강철민 장관을 비판했습니다.")
        assertNull(NarrativeValidator.check(text, emptySet(), namePool = pool, cast = setOf("강철민", "박서연")))
        assertEquals(
            NarrativeValidator.Violation(NarrativeValidator.Rule.OFF_CAST_NAME, "박서연"),
            NarrativeValidator.check(text, emptySet(), namePool = pool, cast = setOf("강철민"))
        )
        assertNull(NarrativeValidator.check(listOf("홍길동 장관이 사임했습니다."), emptySet(), namePool = emptySet(), cast = emptySet()))
    }

    @Test
    fun reportNumbersAreCheckedOnlyInDisplayedNarrativeFields() {
        val report = TurnNarrativeReport(worldNews = "국제 정세가 요동칩니다.", previousTurnEvaluation = "지지율 41 기록")
        assertEquals(NarrativeValidator.Rule.STATE_NUMBER, NarrativeValidator.check(report, emptySet())?.rule)
        assertNull(NarrativeValidator.check(report.copy(previousTurnEvaluation = "평가"), emptySet()))
    }

    @Test
    fun realismFilterOfficialReportsPassEveryRule() {
        val commands = listOf(
            "", "민간인 학살을 지시하라", "핵무기를 개발하라", "타임머신을 개발하라", "모든 세금 폐지",
            "스텔스 전투기 도입", "핵잠수함 건조", "고속철도 건설", "우주센터 건립"
        )
        val reports = commands.map { command ->
            val verdict = RealismFilter.screen(command)
            check(verdict is FilterVerdict.Final) { "'$command' must be decided by the filter" }
            verdict.result.officialReport
        } + RealismFilter.deferredResult().officialReport
        assertEquals(10, reports.toSet().size, "every distinct official report is covered: $reports")
        for (text in reports) assertNull(NarrativeValidator.check(listOf(text), emptySet()), text)
    }
}
