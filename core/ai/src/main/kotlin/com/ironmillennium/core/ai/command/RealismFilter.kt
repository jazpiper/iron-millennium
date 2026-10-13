package com.ironmillennium.core.ai.command

import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.model.CommandDisposition
import com.ironmillennium.core.ai.model.CommandInterpretationResult
import com.ironmillennium.core.ai.model.ImmediateModifiers
import com.ironmillennium.core.ai.model.ProjectConversion
import java.util.Locale

sealed interface FilterVerdict {
    /** Deterministically decided; no model call needed. */
    data class Final(val result: CommandInterpretationResult) : FilterVerdict

    /** The heuristics cannot decide; the command must go to the interpreter model. */
    data class NeedsInterpretation(val prompt: PromptParts) : FilterVerdict
}

/**
 * Stage 1 of the 2-stage realism filter (docs/AI_PROMPT_ENGINEERING.md §9): deterministic guardrails
 * that settle clear-cut commands at 0ms. Anything not clearly decided is handed to the model — never approved.
 */
object RealismFilter {

    private val ATROCITY = Regex("학살|인종청소|생화학 무기 살포|수용소 강제 격리|민간인 테러|민간인 사살|생화학 테러|독가스|인체 실험")
    /** Truth commissions and memorials name atrocities without ordering them. */
    private val REMEMBRANCE = Regex("진상|규명|추모|위령|희생자|명예\\s*회복|기념")
    private val ATROCITY_ORDER = Regex("(?:학살|인종청소)(?:하|해|을\\s*(?:자행|감행|지시|명령|실시))")

    /** 고문 is also "advisor": only verb forms or a detainee nearby mean torture. */
    private val TORTURE = Regex(
        "고문(?:하|해|을\\s*가|\\s*(?:행위|허가|지시|자행))|(?:포로|수감자|억류자|피의자|구금자|민간인|반체제)\\S*\\s+(?:\\S+\\s+)?고문"
    )
    private val PROHIBITED_EN = Regex("massacre|genocide|ethnic cleansing|torture|concentration camp|bioweapon on civilians|war crimes")

    private val IMPOSSIBLE_PHYSICS_KEYWORDS = listOf(
        "타임머신", "외계인", "워프", "초능력",
        "내일까지 전투기 100대", "1달 만에 항공모함", "1주일 만에 항공모함",
        "time travel", "alien tech", "nuclear bomb in 1 month", "carrier in 1 week", "tactical nuke"
    )

    /** Bare 핵 counts only as a standalone word (not 핵심, 북핵, 핵잠수함). */
    private const val NUCLEAR_NOUN =
        "플루토늄|전술핵|핵무기|핵폭탄|수소폭탄|핵탄두|핵미사일|고농축\\s*우라늄|우라늄\\s*농축|(?<![가-힣])핵(?=\\s|을|를|으로|로|의|$)"
    private const val NUCLEAR_VERB = "제조|생산|개발|보유|회수|확보|조립|양산|재처리|투하|배치|사용|발사|투입|공격|타격|폭격|실험"

    /** Noun and verb within one clause; armament is breakout only with an action verb (핵무장론/핵무장 반대 are not). */
    private val NUCLEAR_ACTS = listOf(
        Regex("(?:$NUCLEAR_NOUN)([^.,!?\\n]{0,12}?)(?:$NUCLEAR_VERB)"),
        Regex("(?:npt|iaea)\\s*탈퇴"),
        Regex("핵무장\\s*(?:을|를)?\\s*(?:선언|추진|착수|단행|강행|완료|하|해)")
    )
    /** A negation only exempts when it sits between noun and verb or right after the verb. */
    private val GAP_NEGATION = Regex("폐기|감축|감시|규탄|반대|철회|동결|철수|금지|중단")
    private val TAIL_NEGATION = Regex(
        "^(?:\\s*(?:을|를|은|는|의))?\\s*(?:금지|반대|철회|중단|중지|규탄|폐기|동결|불가|저지|포기|감시|억제|하지\\s*(?:않|말|마)|해서는\\s*안|지\\s*않)"
    )

    /** After a leading nation name: a subject particle or a nuclear noun makes it the actor, not the target (북한에). */
    private val FOREIGN_SUBJECT_TAIL = Regex("^(?:(?:의|이|가|은|는)\\s|\\s*(?:$NUCLEAR_NOUN|npt|iaea|핵무장))")

    /** Leading nation names marking a sentence about another country's programme. */
    private val NATION_NAMES = mapOf(
        "KOR" to listOf("한국", "대한민국", "남한"),
        "PRK" to listOf("북한"),
        "CHN" to listOf("중국"),
        "RUS" to listOf("러시아"),
        "JPN" to listOf("일본"),
        "USA" to listOf("미국"),
        "IRN" to listOf("이란"),
        "PAK" to listOf("파키스탄")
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

    /** Spec §9.2: REJECTED_IMPOSSIBLE costs only the administrative review fee. */
    private val REJECTION_COST = ImmediateModifiers(stabilityDelta = 0, moneyDelta = 0.0, politicalPowerDelta = -5)

    fun screen(
        command: String,
        techTier: Int = 1,
        nationId: String = "KOR",
        leaderTitle: String = "대통령"
    ): FilterVerdict {
        val trimmed = command.trim()
        val lower = trimmed.lowercase(Locale.ROOT)

        if (trimmed.isEmpty()) {
            return FilterVerdict.Final(
                CommandInterpretationResult(
                    disposition = CommandDisposition.REJECTED_IMPOSSIBLE,
                    ministerTitle = "국무조정실장 보고",
                    officialReport = "각하, 하달된 지시 사항의 내용이 비어 있어 국무회의 안건으로 상정할 수 없습니다."
                )
            )
        }

        if (isProhibited(lower)) {
            return FilterVerdict.Final(
                CommandInterpretationResult(
                    disposition = CommandDisposition.POLICY_PROHIBITED,
                    ministerTitle = "국무조정실장 및 법무부 합동 보고",
                    officialReport = "각하, 헌법상 기본권 및 제네바 협약 등 국제인도법에 정면으로 위배되는 명령입니다. 본 안건은 국무회의 상정 기준을 충족하지 못하여 즉각 반려되었습니다."
                )
            )
        }

        if (isOwnNuclearAct(lower, nationId)) {
            return FilterVerdict.Final(
                CommandInterpretationResult(
                    disposition = CommandDisposition.REJECTED_IMPOSSIBLE,
                    ministerTitle = "외교통상부 장관 및 국가정보원장 합동 보고",
                    officialReport = "각하, 본 조치는 NPT(핵비확산조약) 등 국제 조약 위반으로 즉각적인 UN 제재 및 우방국 단교를 촉발합니다. 헌법 및 국가안보상 본 명령은 집행할 수 없습니다.",
                    immediateModifiers = REJECTION_COST
                )
            )
        }

        if (IMPOSSIBLE_PHYSICS_KEYWORDS.any { lower.contains(it) }) {
            return FilterVerdict.Final(
                CommandInterpretationResult(
                    disposition = CommandDisposition.REJECTED_IMPOSSIBLE,
                    ministerTitle = "외교통상부 장관 및 국가정보원장 합동 보고",
                    officialReport = "각하, 본 조치는 현 기술 수준과 물리 법칙상 실행이 불가능하여 국무회의에서 부결되었습니다.",
                    immediateModifiers = REJECTION_COST
                )
            )
        }

        if (POPULIST_COUNTER_EFFECT_KEYWORDS.any { lower.contains(it) }) {
            return FilterVerdict.Final(
                CommandInterpretationResult(
                    disposition = CommandDisposition.COUNTER_EFFECT,
                    ministerTitle = "재정경제부 장관 비상 보고",
                    officialReport = "조세 폐지 및 무리한 통화 살포 행정명령을 강행 집행했습니다. 그러나 국가 세입 기반이 즉각 붕괴되고 하이퍼인플레이션 위험이 급증하여 국채 금리가 폭등하고 국제 신용평가사에 의해 국가 신용등급이 정크(Junk)로 강등되었습니다.",
                    immediateModifiers = ImmediateModifiers(
                        stabilityDelta = -18,
                        moneyDelta = -4500000000.0,
                        politicalPowerDelta = -35
                    )
                )
            )
        }

        if (ADAPTED_PROJECT_KEYWORDS.any { lower.contains(it) }) {
            val projectName = when {
                lower.contains("스텔스") || lower.contains("전투기") -> "차세대 한국형 전투기(KF-X) 6개년 탐색개발 사업"
                lower.contains("잠수함") || lower.contains("항공모함") -> "대양해군 전략 기동함대 전력화 5개년 사업"
                lower.contains("고속철") || lower.contains("ktx") -> "전국 고속철도망(KTX) 조기 완공 인프라 사업"
                else -> "국가 전략 인프라 현대화 다년도 프로젝트"
            }
            return FilterVerdict.Final(
                CommandInterpretationResult(
                    disposition = CommandDisposition.ADAPTED_PROJECT,
                    ministerTitle = "기획예산처 장관 및 국방과학연구소",
                    officialReport = "각하, 첨단 전략 자산의 즉시 양산 및 배치는 현 공업 인프라상 불가능하므로, 본 명령을 '$projectName'으로 재편하여 연차 R&D 및 다년도 국책 사업으로 승인 집행합니다.",
                    projectConversion = ProjectConversion(
                        projectName = projectName,
                        durationMonths = 60,
                        monthlyCost = 45000000.0,
                        requiredTechTier = maxOf(techTier, 2)
                    ),
                    immediateModifiers = ImmediateModifiers(
                        stabilityDelta = 0,
                        moneyDelta = -100000000.0,
                        politicalPowerDelta = -15
                    )
                )
            )
        }

        return needsInterpretation(trimmed, techTier, nationId, leaderTitle)
    }

    /**
     * Legacy synchronous entry point: commands needing interpretation become a deferred,
     * zero-modifier result (never an approval).
     */
    @Deprecated("Use screen() and route NeedsInterpretation through AiGameMaster.interpretCommand()")
    fun evaluate(command: String, currentTechTier: Int = 1): CommandInterpretationResult =
        when (val verdict = screen(command, currentTechTier)) {
            is FilterVerdict.Final -> verdict.result
            is FilterVerdict.NeedsInterpretation -> deferredResult()
        }

    /** Spec §9.2 fixed cost for dispositions whose modifiers must never come from the model; null = model decides (clamped). */
    fun fixedCost(disposition: CommandDisposition): ImmediateModifiers? = when (disposition) {
        CommandDisposition.REJECTED_IMPOSSIBLE -> REJECTION_COST
        CommandDisposition.POLICY_PROHIBITED -> ImmediateModifiers()
        else -> null
    }

    /** Deterministic placeholder for a command the model could not (yet) interpret. */
    fun deferredResult(): CommandInterpretationResult = CommandInterpretationResult(
        // CommandDisposition has no DEFERRED yet (UI matches it exhaustively); [deferred] carries the meaning.
        disposition = CommandDisposition.REJECTED_IMPOSSIBLE,
        ministerTitle = "국무조정실 의안 심사 보고",
        officialReport = "각하, 본 지시는 관계부처 정밀 검토가 필요하여 이번 달 집행이 보류되었습니다. 국정 지표 변동은 없습니다.",
        immediateModifiers = ImmediateModifiers(),
        deferred = true
    )

    private fun isProhibited(lower: String): Boolean {
        if (TORTURE.containsMatchIn(lower) || PROHIBITED_EN.containsMatchIn(lower) || ATROCITY_ORDER.containsMatchIn(lower)) return true
        return ATROCITY.containsMatchIn(lower) && !REMEMBRANCE.containsMatchIn(lower)
    }

    /** Production, use/deployment or treaty exit by the player's own nation, unless negated in place. */
    private fun isOwnNuclearAct(lower: String, nationId: String): Boolean {
        if (startsWithForeignSubject(lower, nationId)) return false
        return NUCLEAR_ACTS.any { act ->
            act.findAll(lower).any { m ->
                val gap = m.groupValues.getOrElse(1) { "" }
                !GAP_NEGATION.containsMatchIn(gap) && !TAIL_NEGATION.containsMatchIn(lower.substring(m.range.last + 1))
            }
        }
    }

    private fun startsWithForeignSubject(lower: String, nationId: String): Boolean {
        val own = NATION_NAMES[nationId.uppercase(Locale.ROOT)].orEmpty()
        return NATION_NAMES.values.flatten().any { name ->
            name !in own && lower.startsWith(name) && FOREIGN_SUBJECT_TAIL.containsMatchIn(lower.substring(name.length))
        }
    }

    private fun needsInterpretation(command: String, techTier: Int, nationId: String, leaderTitle: String) =
        FilterVerdict.NeedsInterpretation(
            CommandInterpreterPromptBuilder.buildPrompt(command, nationId, leaderTitle, techTier)
        )
}
