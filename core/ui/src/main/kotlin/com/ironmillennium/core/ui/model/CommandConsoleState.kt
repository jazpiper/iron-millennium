package com.ironmillennium.core.ui.model

/**
 * UI State representations for View 4: Ministry Council & Command Console.
 * Strictly adheres to docs/UI_UX_SPEC.md §5.4 and docs/ARCHITECTURE.md §2 & §3.3.
 */

data class MinisterProfileState(
    val ministryKey: String, // "DEFENSE", "FINANCE", "FOREIGN", "INTEL", "SCIENCE_TECH"
    val ministryTitle: String,
    val ministerName: String,
    val quote: String,
    val loyalty: Int, // 0..100
    val stance: String, // e.g. "강경 억제책", "재정 건전화", "실용 외교"
    val personaSeed: String
)

data class PolicyAdjustmentState(
    val defenseShare: Double = 0.25,
    val infraShare: Double = 0.20,
    val rdShare: Double = 0.15,
    val socialShare: Double = 0.20,
    val oilImportTarget: Double = 0.0,
    val steelImportTarget: Double = 0.0,
    val targetDoctrine: String = "MANEUVER"
)

data class CommandFeedbackState(
    val rawCommand: String,
    val disposition: String, // "APPROVED_DIRECT", "ADAPTED_PROJECT", "REJECTED_IMPOSSIBLE", "COUNTER_EFFECT", "POLICY_PROHIBITED"
    val dispositionBadge: String, // e.g. "[즉시 집행 승인]", "[다년도 국책사업 전환]"
    val ministerTitle: String,
    val officialReport: String,
    val convertedProject: NationalProjectState? = null,
    val appliedModifiers: List<ModifierDiffChipState> = emptyList(),
    val isSuccess: Boolean
)

data class NationalProjectState(
    val projectId: String,
    val projectName: String,
    val durationMonths: Int,
    val remainingMonths: Int,
    val monthlyCost: Double,
    val requiredTechTier: Int,
    val progressPercent: Int
)

data class CommandConsoleState(
    val politicalPower: Double,
    val cabinetSupportRate: Double,
    val selectedMinistry: String = "DEFENSE",
    val ministers: Map<String, MinisterProfileState> = emptyMap(),
    val policy: PolicyAdjustmentState = PolicyAdjustmentState(),
    val commandInputText: String = "",
    val lastFeedback: CommandFeedbackState? = null,
    val activeProjects: List<NationalProjectState> = emptyList(),
    val isExecuting: Boolean = false
)
