package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.ui.model.NationalProjectState

/**
 * Constitutional-amendment national project (POLITICS_PLAN §3.3, P5), extended reign only and never started by the
 * headless player. It shares the project cap and billing; its target is encoded in the project id so saves carry it.
 */
object ConstitutionalAmendment {

    const val ID_PREFIX = "PROJ_AMENDMENT_"
    const val DURATION_MONTHS = 36
    const val MONTHLY_COST = 30_000_000.0
    /** Spent from the political-power offset on start; cancel refunds like any project, not this. */
    const val POLITICAL_POWER_COST = 25.0
    /** Opposition added each billed month (democracy's 5% decay rests it at +20 while the project runs). */
    const val OPPOSITION_MONTHLY = 1.0

    /** A junta comes from a coup, not an amendment, so MILITARY is never a target. */
    fun targets(current: Government): List<Government> =
        Government.entries.filter { it != current && it != Government.MILITARY }

    fun projectId(target: Government): String = ID_PREFIX + target.name

    /** The amendment's target government, or null when [projectId] is not an amendment. */
    fun targetOf(projectId: String): Government? =
        if (projectId.startsWith(ID_PREFIX)) Government.parse(projectId.removePrefix(ID_PREFIX)) else null

    fun project(current: Government, target: Government): NationalProjectState = NationalProjectState(
        projectId = projectId(target),
        projectName = "개헌: ${current.labelKo} → ${target.labelKo}",
        durationMonths = DURATION_MONTHS,
        remainingMonths = DURATION_MONTHS,
        monthlyCost = MONTHLY_COST,
        requiredTechTier = 1,
        progressPercent = 0
    )

    /** Korean reason a start was refused (CLI and UI feedback). */
    fun refusalKo(result: ProjectStartResult): String = when (result) {
        ProjectStartResult.STARTED -> "개헌 착수"
        ProjectStartResult.NOT_EXTENDED -> "개헌은 연장 통치(T121 이후)에서만 할 수 있습니다"
        ProjectStartResult.REGIME_CRISIS_PENDING -> "체제 전환 위기를 먼저 결단해야 합니다"
        ProjectStartResult.INVALID_TARGET -> "개헌 대상 체제가 아닙니다"
        ProjectStartResult.ALREADY_ACTIVE -> "이미 개헌이 진행 중입니다"
        ProjectStartResult.INSUFFICIENT_POLITICAL_POWER -> "정치력이 ${POLITICAL_POWER_COST.toInt()} 이상 필요합니다"
        ProjectStartResult.CAP_REACHED -> "동시 국책사업 한도 초과"
        ProjectStartResult.INSUFFICIENT_FUNDS -> "국고 부족"
        else -> "개헌을 시작할 수 없습니다"
    }
}
