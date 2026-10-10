package com.ironmillennium.core.engine.nation

object NationOrderOfBattleTable {

    private val OOB_TABLE: Map<String, Map<String, Int>> = mapOf(
        "KOR" to mapOf(
            "INFANTRY_DIV" to 18,
            "MECHANIZED_DIV" to 6,
            "ARMORED_DIV" to 2,
            "MARINE_BGD" to 2,
            "SURFACE_ACTION_GROUP" to 3,
            "SUBMARINE_SQUADRON" to 4,
            "AIR_SUPERIORITY_WING" to 10,
            "MARITIME_PATROL_WING" to 2,
            "SPECIAL_FORCES_BGD" to 3,
            "CYBER_OFFENSIVE_UNIT" to 1,
            "BMD_AIR_DEFENSE_BGD" to 1
        ),
        "USA" to mapOf(
            "INFANTRY_DIV" to 2,
            "MECHANIZED_DIV" to 4,
            "ARMORED_DIV" to 2,
            "AIR_ASSAULT_BGD" to 1,
            "MARINE_BGD" to 1,
            "CARRIER_STRIKE_GROUP" to 11,
            "SURFACE_ACTION_GROUP" to 8,
            "SUBMARINE_SQUADRON" to 5,
            "AIR_SUPERIORITY_WING" to 32,
            "STEALTH_STRIKE_WING" to 4,
            "STRATEGIC_BOMBER_WING" to 8,
            "MARITIME_PATROL_WING" to 4,
            "SPECIAL_FORCES_BGD" to 8,
            "CYBER_OFFENSIVE_UNIT" to 3,
            "BMD_AIR_DEFENSE_BGD" to 6
        ),
        "CHN" to mapOf(
            "INFANTRY_DIV" to 50,
            "MECHANIZED_DIV" to 18,
            "ARMORED_DIV" to 5,
            "MARINE_BGD" to 2,
            "SURFACE_ACTION_GROUP" to 10,
            "SUBMARINE_SQUADRON" to 8,
            "AIR_SUPERIORITY_WING" to 30,
            "STRATEGIC_BOMBER_WING" to 5,
            "SPECIAL_FORCES_BGD" to 4,
            "CYBER_OFFENSIVE_UNIT" to 2,
            "BMD_AIR_DEFENSE_BGD" to 4
        ),
        "RUS" to mapOf(
            "INFANTRY_DIV" to 20,
            "MECHANIZED_DIV" to 12,
            "ARMORED_DIV" to 6,
            "AIR_ASSAULT_BGD" to 2,
            "CARRIER_STRIKE_GROUP" to 1,
            "SURFACE_ACTION_GROUP" to 8,
            "SUBMARINE_SQUADRON" to 6,
            "AIR_SUPERIORITY_WING" to 16,
            "STRATEGIC_BOMBER_WING" to 4,
            "MARITIME_PATROL_WING" to 2,
            "SPECIAL_FORCES_BGD" to 5,
            "CYBER_OFFENSIVE_UNIT" to 2,
            "BMD_AIR_DEFENSE_BGD" to 5
        ),
        "JPN" to mapOf(
            "MECHANIZED_DIV" to 6,
            "ARMORED_DIV" to 1,
            "AIR_ASSAULT_BGD" to 1,
            "MARINE_BGD" to 1,
            "SURFACE_ACTION_GROUP" to 10,
            "SUBMARINE_SQUADRON" to 4,
            "AIR_SUPERIORITY_WING" to 14,
            "MARITIME_PATROL_WING" to 4,
            "SPECIAL_FORCES_BGD" to 1,
            "CYBER_OFFENSIVE_UNIT" to 1,
            "BMD_AIR_DEFENSE_BGD" to 3
        ),
        "DEU" to mapOf(
            "MECHANIZED_DIV" to 4,
            "ARMORED_DIV" to 3,
            "AIR_ASSAULT_BGD" to 1,
            "SURFACE_ACTION_GROUP" to 3,
            "SUBMARINE_SQUADRON" to 2,
            "AIR_SUPERIORITY_WING" to 14,
            "SPECIAL_FORCES_BGD" to 2,
            "CYBER_OFFENSIVE_UNIT" to 1,
            "BMD_AIR_DEFENSE_BGD" to 2
        ),
        "GBR" to mapOf(
            "MECHANIZED_DIV" to 3,
            "ARMORED_DIV" to 2,
            "MARINE_BGD" to 1,
            "CARRIER_STRIKE_GROUP" to 2,
            "SURFACE_ACTION_GROUP" to 3,
            "SUBMARINE_SQUADRON" to 3,
            "AIR_SUPERIORITY_WING" to 12,
            "MARITIME_PATROL_WING" to 3,
            "SPECIAL_FORCES_BGD" to 3,
            "CYBER_OFFENSIVE_UNIT" to 2,
            "BMD_AIR_DEFENSE_BGD" to 2
        ),
        "FRA" to mapOf(
            "INFANTRY_DIV" to 1,
            "MECHANIZED_DIV" to 3,
            "ARMORED_DIV" to 2,
            "MARINE_BGD" to 1,
            "CARRIER_STRIKE_GROUP" to 1,
            "SURFACE_ACTION_GROUP" to 4,
            "SUBMARINE_SQUADRON" to 3,
            "AIR_SUPERIORITY_WING" to 14,
            "STRATEGIC_BOMBER_WING" to 2,
            "SPECIAL_FORCES_BGD" to 2,
            "CYBER_OFFENSIVE_UNIT" to 1,
            "BMD_AIR_DEFENSE_BGD" to 2
        ),
        "IND" to mapOf(
            "INFANTRY_DIV" to 22,
            "MECHANIZED_DIV" to 6,
            "ARMORED_DIV" to 5,
            "AIR_ASSAULT_BGD" to 2,
            "CARRIER_STRIKE_GROUP" to 1,
            "SURFACE_ACTION_GROUP" to 6,
            "SUBMARINE_SQUADRON" to 3,
            "AIR_SUPERIORITY_WING" to 16,
            "MARITIME_PATROL_WING" to 2,
            "SPECIAL_FORCES_BGD" to 3,
            "CYBER_OFFENSIVE_UNIT" to 1,
            "BMD_AIR_DEFENSE_BGD" to 2
        ),
        "BRA" to mapOf(
            "INFANTRY_DIV" to 7,
            "MECHANIZED_DIV" to 3,
            "ARMORED_DIV" to 1,
            "MARINE_BGD" to 1,
            "CARRIER_STRIKE_GROUP" to 1,
            "SURFACE_ACTION_GROUP" to 2,
            "SUBMARINE_SQUADRON" to 1,
            "AIR_SUPERIORITY_WING" to 6,
            "MARITIME_PATROL_WING" to 2,
            "SPECIAL_FORCES_BGD" to 1,
            "CYBER_OFFENSIVE_UNIT" to 1,
            "BMD_AIR_DEFENSE_BGD" to 0
        )
    )

    fun getOrderOfBattle(nationId: String): Map<String, Int> {
        val key = nationId.trim().uppercase()
        return OOB_TABLE[key] ?: OOB_TABLE["KOR"]!!
    }

    fun contains(nationId: String): Boolean = OOB_TABLE.containsKey(nationId.trim().uppercase())
}
