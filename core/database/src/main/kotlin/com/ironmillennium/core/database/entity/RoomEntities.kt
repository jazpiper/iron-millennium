package com.ironmillennium.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room SQLite Entity for save game metadata.
 * Conforms to docs/DATABASE_SCHEMA.md §4.1.
 */
@Entity(
    tableName = "save_games",
    indices = [
        Index(value = ["updated_at"], orders = [Index.Order.DESC])
    ]
)
data class SaveGameEntity(
    @PrimaryKey
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "save_name")
    val saveName: String,

    @ColumnInfo(name = "current_year")
    val currentYear: Int,

    @ColumnInfo(name = "current_month")
    val currentMonth: Int,

    @ColumnInfo(name = "current_turn")
    val currentTurn: Int,

    @ColumnInfo(name = "player_nation_id")
    val playerNationId: String,

    @ColumnInfo(name = "player_nation_name")
    val playerNationName: String,

    @ColumnInfo(name = "player_leader")
    val playerLeader: String,

    @ColumnInfo(name = "ideology")
    val ideology: String,

    @ColumnInfo(name = "difficulty", defaultValue = "NORMAL")
    val difficulty: String = "NORMAL",

    @ColumnInfo(name = "engine_mode", defaultValue = "SLM_FAST")
    val engineMode: String = "SLM_FAST",

    @ColumnInfo(name = "event_flags_json", defaultValue = "[]")
    val eventFlagsJson: String = "[]",

    @ColumnInfo(name = "play_time_seconds", defaultValue = "0")
    val playTimeSeconds: Long = 0L,

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "screenshot_path")
    val screenshotPath: String? = null,

    @ColumnInfo(name = "world_state_json")
    val worldStateJson: String? = null,

    @ColumnInfo(name = "resolved_event_ids_json")
    val resolvedEventIdsJson: String? = null,

    @ColumnInfo(name = "session_extras_json")
    val sessionExtrasJson: String? = null
)

/**
 * Room SQLite Entity for nation state snapshots.
 * Conforms to docs/DATABASE_SCHEMA.md §4.2.
 */
@Entity(
    tableName = "nation_states",
    primaryKeys = ["slot_id", "nation_id"],
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["slot_id", "is_player"]),
        Index(value = ["slot_id", "defcon_level"])
    ]
)
data class NationStateEntity(
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "nation_id")
    val nationId: String,

    @ColumnInfo(name = "nation_name")
    val nationName: String,

    @ColumnInfo(name = "leader_name")
    val leaderName: String,

    @ColumnInfo(name = "ideology")
    val ideology: String,

    @ColumnInfo(name = "defcon_level", defaultValue = "4")
    val defconLevel: Int = 4,

    @ColumnInfo(name = "tension_index", defaultValue = "30.0")
    val tensionIndex: Double = 30.0,

    @ColumnInfo(name = "military_readiness", defaultValue = "80")
    val militaryReadiness: Int = 80,

    @ColumnInfo(name = "resources_json")
    val resourcesJson: String,

    @ColumnInfo(name = "economy_json")
    val economyJson: String,

    @ColumnInfo(name = "military_json")
    val militaryJson: String,

    @ColumnInfo(name = "domestic_json")
    val domesticJson: String,

    @ColumnInfo(name = "intelligence_json")
    val intelligenceJson: String,

    @ColumnInfo(name = "diplomacy_json")
    val diplomacyJson: String,

    @ColumnInfo(name = "is_player", defaultValue = "0")
    val isPlayer: Boolean = false,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Room SQLite Entity for cabinet ministers.
 * Conforms to docs/DATABASE_SCHEMA.md §4.3.
 */
@Entity(
    tableName = "cabinet_ministers",
    primaryKeys = ["slot_id", "nation_id", "minister_id"],
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["slot_id", "nation_id"]),
        Index(value = ["slot_id", "dissent_level"])
    ]
)
data class CabinetMinisterEntity(
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "nation_id")
    val nationId: String,

    @ColumnInfo(name = "minister_id")
    val ministerId: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "role")
    val role: String,

    @ColumnInfo(name = "loyalty", defaultValue = "80")
    val loyalty: Int = 80,

    @ColumnInfo(name = "persona_seed", defaultValue = "[SEED:P1_CYNIC]")
    val personaSeed: String = "[SEED:P1_CYNIC]",

    @ColumnInfo(name = "faction", defaultValue = "정통관료")
    val faction: String = "정통관료",

    @ColumnInfo(name = "dissent_level", defaultValue = "0")
    val dissentLevel: Int = 0,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Room SQLite Entity for historical event master library.
 * Conforms to docs/DATABASE_SCHEMA.md §4.4.
 */
@Entity(
    tableName = "historical_events",
    indices = [
        Index(value = ["trigger_year", "trigger_month", "target_country"]),
        Index(value = ["category"])
    ]
)
data class HistoricalEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "event_id")
    val eventId: String,

    @ColumnInfo(name = "trigger_year")
    val triggerYear: Int? = null,

    @ColumnInfo(name = "trigger_month")
    val triggerMonth: Int? = null,

    @ColumnInfo(name = "target_country")
    val targetCountry: String? = null,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "description")
    val description: String,

    @ColumnInfo(name = "choices_json")
    val choicesJson: String,

    @ColumnInfo(name = "image_asset_path")
    val imageAssetPath: String? = null,

    @ColumnInfo(name = "image_fallback_key")
    val imageFallbackKey: String? = null,

    @ColumnInfo(name = "sfx_cue")
    val sfxCue: String? = null,

    @ColumnInfo(name = "is_deterministic", defaultValue = "1")
    val isDeterministic: Boolean = true,

    @ColumnInfo(name = "precondition_expression")
    val preconditionExpression: String? = null
)

/**
 * Room SQLite Entity for turn history and decision logs.
 * Conforms to docs/DATABASE_SCHEMA.md §4.5.
 */
@Entity(
    tableName = "turn_histories",
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["slot_id", "turn_number"], unique = true)
    ]
)
data class TurnHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "history_id")
    val historyId: Long = 0L,

    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "turn_number")
    val turnNumber: Int,

    @ColumnInfo(name = "year")
    val year: Int,

    @ColumnInfo(name = "month")
    val month: Int,

    @ColumnInfo(name = "world_news")
    val worldNews: String,

    @ColumnInfo(name = "previous_turn_eval")
    val previousTurnEval: String,

    @ColumnInfo(name = "active_crisis_id")
    val activeCrisisId: String? = null,

    @ColumnInfo(name = "active_crisis_title")
    val activeCrisisTitle: String? = null,

    @ColumnInfo(name = "selected_choice_id")
    val selectedChoiceId: String? = null,

    @ColumnInfo(name = "selected_choice_label")
    val selectedChoiceLabel: String? = null,

    @ColumnInfo(name = "applied_modifiers_json")
    val appliedModifiersJson: String? = null,

    @ColumnInfo(name = "event_flags_json", defaultValue = "[]")
    val eventFlagsJson: String = "[]",

    @ColumnInfo(name = "active_crises_json", defaultValue = "[]")
    val activeCrisesJson: String = "[]",

    @ColumnInfo(name = "custom_player_command")
    val customPlayerCommand: String? = null,

    @ColumnInfo(name = "recorded_at")
    val recordedAt: Long = System.currentTimeMillis()
)

/**
 * Room SQLite Entity for technology tree research progress.
 * Conforms to docs/DATABASE_SCHEMA.md §4.6.
 */
@Entity(
    tableName = "tech_progress",
    primaryKeys = ["slot_id", "nation_id"],
    foreignKeys = [
        ForeignKey(
            entity = SaveGameEntity::class,
            parentColumns = ["slot_id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TechProgressEntity(
    @ColumnInfo(name = "slot_id")
    val slotId: Int,

    @ColumnInfo(name = "nation_id")
    val nationId: String,

    @ColumnInfo(name = "tech_tier", defaultValue = "1")
    val techTier: Int = 1,

    @ColumnInfo(name = "research_slots_unlocked", defaultValue = "1")
    val researchSlotsUnlocked: Int = 1,

    @ColumnInfo(name = "active_projects_json")
    val activeProjectsJson: String,

    @ColumnInfo(name = "unlocked_techs_json")
    val unlockedTechsJson: String,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
