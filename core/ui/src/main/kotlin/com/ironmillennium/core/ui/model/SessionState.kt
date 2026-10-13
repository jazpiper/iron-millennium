package com.ironmillennium.core.ui.model

import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.session.SaveSlotMetadata

/**
 * Top-level session state and navigation controller model.
 */
enum class WarRoomScreenView {
    DASHBOARD,
    BRIEFING,
    CRISIS_MODAL,
    COMMAND_CONSOLE,
    SCORECARD,
    DIPLOMACY,
    COVERT_OPS,
    TECH_TREE,
    SAVE_SLOTS
}

/**
 * Campaign lifecycle (docs/plans/EXTENDED_RULE_PLAN.md §3.1): CAMPAIGN (T1..120) → CAMPAIGN_COMPLETE (scorecard,
 * official score frozen) → EXTENDED (T121+) via continue, or ENDED via retire / regime collapse.
 */
enum class SessionPhase(val acceptsTurns: Boolean) {
    CAMPAIGN(true),
    CAMPAIGN_COMPLETE(false),
    EXTENDED(true),
    ENDED(false)
}

data class SessionState(
    val activeView: WarRoomScreenView = WarRoomScreenView.BRIEFING,
    val currentTurn: Int = 1,
    val playerNationId: String = "KOR",
    val playerNationName: String = "대한민국",
    val playerLeaderName: String = "김대중",
    val phase: SessionPhase = SessionPhase.CAMPAIGN,
    /** Official scorecard, frozen when the campaign completes (or the regime collapses); null while in CAMPAIGN. */
    val finalScorecard: ScorecardResult? = null,
    val turnsCompleted: Int = 0,
    val totalDirectivesIssued: Int = 0,
    val totalCrisesResolved: Int = 0,
    val totalBlackSwansEncountered: Int = 0,
    val eventFlags: Set<String> = emptySet()
) {
    /** No turn can be advanced: the scorecard awaits continue/retire, or the session has ended. */
    val isGameOver: Boolean get() = !phase.acceptsTurns
}

// -----------------------------------------------------------------------------
// Milestone M4 Terminal UI Models (Diplomacy, Covert Ops, Tech Tree, Save Slots)
// -----------------------------------------------------------------------------

/**
 * Bilateral diplomatic relation item for the 10-nation matrix.
 */
data class NationRelationItem(
    val nationId: String,             // USA, CHN, RUS, JPN, DEU, GBR, FRA, IND, BRA, PRK
    val nationNameKo: String,         // 미국, 중국, 러시아, 일본 등
    val relationScore: Double,        // -100.0..100.0
    val statusLabel: String,          // ALLIANCE, FRIENDLY, NEUTRAL, HOSTILE, CRISIS
    val treaties: List<String> = emptyList(), // e.g. ["상호방위조약", "한미연합사"]
    val betrayalRisk: Double = 0.0,   // 0.0..100.0 (BHI %)
    val threatLevel: String = "LOW"   // LOW, MED, HI, CRIT
)

/**
 * UN Security Council resolution or sanctions item.
 */
data class UnResolutionItem(
    val resId: String,                // e.g. "UNSC Res. 1718"
    val title: String,                // e.g. "대북 안보리 제재 결의안"
    val status: String,               // "통과 (PASSED)" or "거부 (VETOED)"
    val globalCoverage: Double = 0.0  // 0.0..100.0 (%)
)

/**
 * Presentation state for 10-nation Diplomacy Matrix terminal view.
 */
data class DiplomacyMatrixUiState(
    val playerNationId: String = "KOR",
    val playerNationName: String = "대한민국",
    val dateFormatted: String = "2000.01",
    val relations: List<NationRelationItem> = emptyList(),
    val unResolutions: List<UnResolutionItem> = emptyList(),
    val p5VetoCount: Map<String, Int> = emptyMap()
)

/**
 * Active covert operation deployed against a foreign target.
 */
data class ActiveCovertOpItem(
    val opId: String,
    val targetCountry: String,
    val opNameKo: String,
    val opType: String,               // SIGINT, HUMINT, DISINFO, TECH, CYBER, DECEPTION
    val tier: Int = 1,                // 1..5
    val progressPercent: Int = 0,     // 0..100
    val remainingMonths: Int = 1,
    val monthlyCost: Double = 0.0,
    val successRate: Double = 50.0,   // 0.0..100.0
    val detectionRisk: Double = 10.0, // 0.0..100.0
    val blowbackSeverity: String = "MED", // LOW, MED, HI, CRIT
    val description: String = ""
)

/**
 * National intelligence network deployed in target country.
 */
data class IntelNetworkItem(
    val targetCountry: String,
    val networkStrength: Int = 0,     // 0..100
    val maxStrength: Int = 60,        // based on tier (40, 60, 75, 90, 100)
    val statusLabel: String = "MED"   // LOW, MED, HI, MAX
)

/**
 * Presentation state for Covert Operations Status Board terminal view.
 */
data class CovertOpsUiState(
    val playerNationId: String = "KOR",
    val intelTier: Int = 1,           // 1..5
    val maxConcurrentOps: Int = 2,    // 1..5
    val counterIntelLevel: Double = 2.0, // CI score (e.g. 2.5)
    val isSweepActive: Boolean = false,
    val activeOps: List<ActiveCovertOpItem> = emptyList(),
    val networks: List<IntelNetworkItem> = emptyList()
)

/**
 * Lifecycle status of a technology node in the Tech Tree browser.
 */
enum class TechNodeStatus {
    RESEARCHED,   // Unlocked and completed [✓]
    IN_PROGRESS,  // Currently active in research slot [▶]
    AVAILABLE,    // Prerequisites met and ready to start [▶]
    LOCKED        // Missing prerequisites or tier lock [🔒]
}

/**
 * Display item for a single technology node in the DAG browser.
 */
data class TechNodeDisplayItem(
    val nodeId: String,
    val discipline: String,           // "MIL", "IT", "MAT", "AERO"
    val tier: Int = 1,                // 1..4
    val nameKo: String,
    val status: TechNodeStatus = TechNodeStatus.LOCKED,
    val baseDurationMonths: Int = 12,
    val costMoneyUsd: Long = 1_000_000_000L,
    val prerequisites: List<String> = emptyList()
)

/**
 * Display item for an active research project slot.
 */
data class ActiveResearchDisplayItem(
    val techId: String,
    val techNameKo: String,
    val discipline: String,
    val progressPercent: Double = 0.0,
    val remainingMonths: Int = 1,
    val monthlyCost: Double = 0.0,
    val isAccelerated: Boolean = false
)

/**
 * Display item for a discipline's post-Tier-4 repeatable research track ("연구 반복 Lv.N").
 */
data class RepeatableResearchDisplayItem(
    val techId: String,
    val discipline: String,
    val level: Int,
    val isInProgress: Boolean,
    val nextCostMoneyUsd: Long,
    val nextDurationMonths: Int
)

/**
 * Presentation state for Advanced Strategic Technology Tree terminal view.
 */
data class TechTreeUiState(
    val currentTier: Int = 1,
    val activeSlotsCount: Int = 0,
    val maxSlotsAvailable: Int = 1,
    val isCrashProgramActive: Boolean = false,
    val activeProjects: List<ActiveResearchDisplayItem> = emptyList(),
    val nodesByDiscipline: Map<String, List<TechNodeDisplayItem>> = emptyMap(),
    val totalResearchedCount: Int = 0,
    val totalNodeCount: Int = 36,
    /** Tracks that are open or already levelled; empty throughout the 120-turn campaign. */
    val repeatables: List<RepeatableResearchDisplayItem> = emptyList()
)

