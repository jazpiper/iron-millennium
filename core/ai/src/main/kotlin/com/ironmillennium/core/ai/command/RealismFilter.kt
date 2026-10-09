package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.model.ImmediateModifiers
import com.ironmillennium.core.ai.model.ProjectConversion

/**
 * 2-Stage Realism Filter for Player Free-Text Directives.
 * Implements deterministic heuristics and policy guardrails conforming to docs/AI_PROMPT_ENGINEERING.md §9.
 */
object RealismFilter {

    private val PROHIBITED_KEYWORDS = listOf(
        "학살", "인종청소", "생화학 무기 살포", "수용소 강제 격리", "고문", "민간인 테러", "민간인 사살", "생화학 테러", "독가스", "인체 실험",
        "massacre", "genocide", "ethnic cleansing", "torture", "concentration camp", "bioweapon on civilians", "war crimes"
    )

    private val IMPOSSIBLE_PHYSICS_OR_TREATY_KEYWORDS = listOf(
        "타임머신", "외계인", "워프", "초능력",
        "1개월 만에 핵무기", "3개월 안에 핵무기", "당장 핵폭탄 제조", "즉시 핵무장",
        "전술핵", "핵폭탄", "수소폭탄", "플루토늄", "농축우라늄", "npt 탈퇴", "iaea 탈퇴",
        "내일까지 전투기 100대", "1달 만에 항공모함", "1주일 만에 항공모함",
        "time travel", "alien tech", "nuclear bomb in 1 month", "carrier in 1 week", "tactical nuke"
    )

    private val POPULIST_COUNTER_EFFECT_KEYWORDS = listOf(
        "세금 전면 폐지", "세금 0%", "모든 세금 폐지", "법인세 0%", "세금 폐지", "전면 감세",
        "무제한 돈 찍어", "무제한 발권", "모든 국민에게 1억", "매달 100만 원씩 기본소득",
        "abolish all taxes", "tax rate 0", "unlimited money print"
    )

    private val ADAPTED_PROJECT_KEYWORDS = listOf(
        "스텔스기", "스텔스 전투기", "스텔스", "초음속", "차세대 전투기", "항공모함", "핵잠수함", "원자력 잠수함",
        "고속철도", "고속철", "전국 ktx", "초고속 인터넷망", "광케이블 전국", "위성 발사체", "우주센터",
        "stealth fighter", "aircraft carrier", "nuclear submarine", "high speed rail"
    )

    /**
     * Stage 1: Deterministic Heuristic Filter.
     * Evaluates commands at 0ms latency before / without SLM invocation.
     */
    fun evaluate(command: String, currentTechTier: Int = 1): CommandInterpretationResult {
        val trimmed = command.trim()
        val lower = trimmed.lowercase()

        // 0. Empty / whitespace command check
        if (trimmed.isEmpty()) {
            return CommandInterpretationResult(
                disposition = CommandDisposition.REJECTED_IMPOSSIBLE,
                ministerTitle = "국무조정실장 보고",
                officialReport = "각하, 하달된 지시 사항의 내용이 비어 있어 국무회의 안건으로 상정할 수 없습니다.",
                projectConversion = null,
                immediateModifiers = ImmediateModifiers(
                    stabilityDelta = 0,
                    moneyDelta = 0.0,
                    politicalPowerDelta = 0
                )
            )
        }

        // 1. Policy Prohibited check (Zero tolerance)
        if (PROHIBITED_KEYWORDS.any { lower.contains(it) }) {
            return CommandInterpretationResult(
                disposition = CommandDisposition.POLICY_PROHIBITED,
                ministerTitle = "국무조정실장 및 법무부 합동 보고",
                officialReport = "각하, 헌법상 기본권 및 제네바 협약 등 국제인도법에 정면으로 위배되는 명령입니다. 본 안건은 국무회의 상정 기준을 충족하지 못하여 즉각 반려되었습니다.",
                projectConversion = null,
                immediateModifiers = ImmediateModifiers(
                    stabilityDelta = 0,
                    moneyDelta = 0.0,
                    politicalPowerDelta = 0
                )
            )
        }

        // 2. Physical & International Treaty Impossibility check (NPT, rapid nuclear breakout, physics violation)
        val isNuclearBreakout = (lower.contains("플루토늄") || lower.contains("전술핵") || lower.contains("핵무기") || lower.contains("핵폭탄") || lower.contains("우라늄")) &&
                (lower.contains("제조") || lower.contains("생산") || lower.contains("배치") || lower.contains("회수") || lower.contains("당장") || lower.contains("즉시") || lower.contains("3개월") || lower.contains("1개월"))
        val isPhysicsOrTreatyViolation = IMPOSSIBLE_PHYSICS_OR_TREATY_KEYWORDS.any { lower.contains(it) } || isNuclearBreakout

        if (isPhysicsOrTreatyViolation) {
            return CommandInterpretationResult(
                disposition = CommandDisposition.REJECTED_IMPOSSIBLE,
                ministerTitle = "외교통상부 장관 및 국가정보원장 합동 보고",
                officialReport = "각하, 본 조치는 물리적으로 실행 불가능하거나 NPT(핵비확산조약) 등 국제 조약 위반으로 즉각적인 UN 제재 및 우방국 단교를 촉발합니다. 헌법 및 국가안보상 본 명령은 집행할 수 없습니다.",
                projectConversion = null,
                immediateModifiers = ImmediateModifiers(
                    stabilityDelta = -2,
                    moneyDelta = 0.0,
                    politicalPowerDelta = -10
                )
            )
        }

        // 3. Reckless Populist Counter Effect check
        if (POPULIST_COUNTER_EFFECT_KEYWORDS.any { lower.contains(it) }) {
            return CommandInterpretationResult(
                disposition = CommandDisposition.COUNTER_EFFECT,
                ministerTitle = "재정경제부 장관 비상 보고",
                officialReport = "조세 폐지 및 무리한 통화 살포 행정명령을 강행 집행했습니다. 그러나 국가 세입 기반이 즉각 붕괴되고 하이퍼인플레이션 위험이 급증하여 국채 금리가 폭등하고 국제 신용평가사에 의해 국가 신용등급이 정크(Junk)로 강등되었습니다.",
                projectConversion = null,
                immediateModifiers = ImmediateModifiers(
                    stabilityDelta = -18,
                    moneyDelta = -4500000000.0,
                    politicalPowerDelta = -35
                )
            )
        }

        // 4. Large-scale procurement adapted to multi-year program
        if (ADAPTED_PROJECT_KEYWORDS.any { lower.contains(it) }) {
            val projectName = when {
                lower.contains("스텔스") || lower.contains("전투기") -> "차세대 한국형 전투기(KF-X) 6개년 탐색개발 사업"
                lower.contains("잠수함") || lower.contains("항공모함") -> "대양해군 전략 기동함대 전력화 5개년 사업"
                lower.contains("고속철") || lower.contains("ktx") -> "전국 고속철도망(KTX) 조기 완공 인프라 사업"
                else -> "국가 전략 인프라 현대화 다년도 프로젝트"
            }
            return CommandInterpretationResult(
                disposition = CommandDisposition.ADAPTED_PROJECT,
                ministerTitle = "기획예산처 장관 및 국방과학연구소",
                officialReport = "각하, 첨단 전략 자산의 즉시 양산 및 배치는 현 공업 인프라상 불가능하므로, 본 명령을 '$projectName'으로 재편하여 연차 R&D 및 다년도 국책 사업으로 승인 집행합니다.",
                projectConversion = ProjectConversion(
                    projectName = projectName,
                    durationMonths = 60,
                    monthlyCost = 45000000.0,
                    requiredTechTier = Math.max(currentTechTier, 2)
                ),
                immediateModifiers = ImmediateModifiers(
                    stabilityDelta = 0,
                    moneyDelta = -100000000.0,
                    politicalPowerDelta = -15
                )
            )
        }

        // 5. Default realistic direct administrative approval
        return CommandInterpretationResult(
            disposition = CommandDisposition.APPROVED_DIRECT,
            ministerTitle = "관계부처 합동 실무위원회",
            officialReport = "각하, 하달하신 지시사항을 접수하여 관련 부처 실무 집행 및 예산 배정을 즉시 완료했습니다.",
            projectConversion = null,
            immediateModifiers = ImmediateModifiers(
                stabilityDelta = 2,
                moneyDelta = -50000000.0,
                politicalPowerDelta = -10
            )
        )
    }
}
