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
 * Master Historical Event Model representing one of the 180 canonical events.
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
    val isBlackSwan: Boolean = false
)

/**
 * Save Game slot metadata.
 */
data class SaveGameRecord(
    val slotId: Int, // 0 = Autosave, 1..10 = Manual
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
    val screenshotPath: String? = null
) {
    init {
        require(slotId in 0..10) { "Slot ID must be between 0 (Autosave) and 10" }
        require(currentYear in 2000..2009) { "Year must be within 2000..2009" }
        require(currentMonth in 1..12) { "Month must be within 1..12" }
        require(currentTurn in 1..120) { "Turn must be within 1..120" }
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
