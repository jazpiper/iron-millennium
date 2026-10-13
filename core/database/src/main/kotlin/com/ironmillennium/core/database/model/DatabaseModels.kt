package com.ironmillennium.core.database.model

/**
 * Event Choice representation for Historical Events.
 * Conforms to docs/DATA_SCHEMA.md and docs/DATABASE_SCHEMA.md.
 */
data class EventChoice(
    val choiceId: String,
    val label: String,
    val expectedImpact: String,
    val stateModifiers: Map<String, Any> = emptyMap(),
    val ministerQuip: String? = null
)

/**
 * Trigger condition for Historical Events.
 */
data class EventTrigger(
    val year: Int? = null,
    val month: Int? = null,
    val targetCountry: String? = null,
    val requiredFlags: List<String> = emptyList()
)

/**
 * Extended-reign recurrence of a conditional generic event (EXTENDED_RULE_PLAN §3.2). Events without one recur
 * with the default cooldown; [extendedOnly] events never appear in the 120-turn campaign.
 */
data class EventRecurrence(
    val cooldownTurns: Int = DEFAULT_COOLDOWN_TURNS,
    val extendedOnly: Boolean = false
) {
    companion object {
        const val DEFAULT_COOLDOWN_TURNS = 24
    }
}

/**
 * Master Historical Event Model: the 180 campaign events plus the extended-reign procedural templates.
 */
data class HistoricalEvent(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val trigger: EventTrigger,
    val choices: List<EventChoice>,
    val imageAssetPath: String? = null,
    val imageFallbackKey: String? = null,
    val sfxCue: String? = null,
    val isDeterministic: Boolean = true,
    val isBlackSwan: Boolean = false,
    val recurrence: EventRecurrence? = null
)

/**
 * Save Game slot metadata.
 */
data class SaveGameRecord(
    val slotId: Int, // 0 = Autosave, 1..10 = Manual, 11..13 = act checkpoints
    val saveName: String,
    val currentYear: Int,
    val currentMonth: Int,
    val currentTurn: Int,
    val playerNationId: String,
    val playerNationName: String,
    val playerLeader: String,
    val ideology: String,
    val difficulty: String = "NORMAL",
    val engineMode: String = "SLM_FAST",
    val eventFlags: List<String> = emptyList(),
    val playTimeSeconds: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val screenshotPath: String? = null,
    /** Opaque UI-serialized session payloads (world AI state, resolved events, policy/research/covert-op state). */
    val worldStateJson: String? = null,
    val resolvedEventIdsJson: String? = null,
    val sessionExtrasJson: String? = null
) {
    init {
        require(slotId in ALL_SLOTS) { "Slot ID must be between 0 (Autosave) and $MAX_SLOT_ID" }
        // No upper bound: the extended reign continues past T120 (2009.12).
        require(currentYear >= 2000) { "Year must be 2000 or later" }
        require(currentMonth in 1..12) { "Month must be within 1..12" }
        require(currentTurn >= 1) { "Turn must be 1 or later" }
    }

    companion object {
        const val AUTOSAVE_SLOT = 0
        const val MAX_SLOT_ID = 13
        val MANUAL_SLOTS: IntRange = 1..10
        val ACT_CHECKPOINT_SLOTS: IntRange = 11..MAX_SLOT_ID
        val ALL_SLOTS: IntRange = AUTOSAVE_SLOT..MAX_SLOT_ID
    }
}

/**
 * Turn History Record tracking narrative, choices, and world state for a single turn.
 */
data class TurnHistoryRecord(
    val historyId: Long = 0L,
    val slotId: Int,
    val turnNumber: Int,
    val year: Int,
    val month: Int,
    val worldNews: String,
    val previousTurnEval: String,
    val activeCrisisId: String? = null,
    val activeCrisisTitle: String? = null,
    val selectedChoiceId: String? = null,
    val selectedChoiceLabel: String? = null,
    val appliedModifiersJson: String? = null,
    val eventFlags: List<String> = emptyList(),
    val activeCrisesJson: String? = null,
    val customPlayerCommand: String? = null,
    val recordedAt: Long = System.currentTimeMillis()
)

/**
 * Nation State record for a specific save slot.
 */
data class NationStateRecord(
    val slotId: Int,
    val nationId: String,
    val nationName: String,
    val leaderName: String,
    val ideology: String,
    val defconLevel: Int = 4,
    val tensionIndex: Double = 30.0,
    val militaryReadiness: Int = 80,
    val resourcesJson: String = "{}",
    val economyJson: String = "{}",
    val militaryJson: String = "{}",
    val domesticJson: String = "{}",
    val intelligenceJson: String = "{}",
    val diplomacyJson: String = "{}",
    val isPlayer: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Cabinet Minister record for a specific save slot and nation.
 */
data class CabinetMinisterRecord(
    val slotId: Int,
    val nationId: String,
    val ministerId: String,
    val name: String,
    val role: String,
    val loyalty: Int = 80,
    val personaSeed: String = "[SEED:P1_CYNIC]",
    val faction: String = "정통관료",
    val dissentLevel: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Tech Progress record for a specific save slot and nation.
 */
data class TechProgressRecord(
    val slotId: Int,
    val nationId: String,
    val techTier: Int = 1,
    val researchSlotsUnlocked: Int = 1,
    val activeProjectsJson: String = "[]",
    val unlockedTechsJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Full aggregated save game bundle.
 */
data class FullSaveGame(
    val saveGame: SaveGameRecord,
    val nations: List<NationStateRecord> = emptyList(),
    val cabinet: List<CabinetMinisterRecord> = emptyList(),
    val histories: List<TurnHistoryRecord> = emptyList(),
    val techProgress: List<TechProgressRecord> = emptyList()
)

/**
 * Lightweight slot-picker row. [defconLevel], [treasury] and [stability] are null when the
 * player nation row is missing or unreadable.
 */
data class SaveSlotSummary(
    val slotId: Int,
    val saveName: String,
    val updatedAt: Long,
    val playerNationId: String,
    val playerNationName: String,
    val currentTurn: Int,
    val currentYear: Int,
    val currentMonth: Int,
    val defconLevel: Int?,
    val treasury: Double?,
    val stability: Double?
)
