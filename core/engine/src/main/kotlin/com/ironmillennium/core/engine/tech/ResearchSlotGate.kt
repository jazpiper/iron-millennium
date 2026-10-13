package com.ironmillennium.core.engine.tech

/**
 * Evaluates the anti-snowballing research slot unlock gates.
 *
 * - Slot 1: Turn 1 baseline (unconditional for all playable nations).
 * - Slot 2: Turn >= 37 AND completedTechs contains "tech_it_t2_cyber_command" AND completed T1 count >= 4.
 * - Slot 3: Turn >= 73 AND completedTechs contains "tech_it_t3_cloud_soc" AND completed T2 count >= 3 AND globalGdpRank <= 7.
 */
object ResearchSlotGate {

    const val SLOT_2_REQUIRED_TECH = "tech_it_t2_cyber_command"
    const val SLOT_2_MIN_TURN = 37
    const val SLOT_2_MIN_T1_COUNT = 4

    const val SLOT_3_REQUIRED_TECH = "tech_it_t3_cloud_soc"
    const val SLOT_3_MIN_TURN = 73
    const val SLOT_3_MIN_T2_COUNT = 3
    const val SLOT_3_MAX_GDP_RANK = 7

    data class GateStatus(
        val isUnlocked: Boolean,
        val turnSatisfied: Boolean,
        val techSatisfied: Boolean,
        val tierCountSatisfied: Boolean,
        val gdpRankSatisfied: Boolean = true,
        val missingRequirements: List<String> = emptyList()
    )

    fun checkSlot2(
        turn: Int,
        completedTechs: Set<String>,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): GateStatus {
        val turnOk = turn >= SLOT_2_MIN_TURN
        val techOk = completedTechs.contains(SLOT_2_REQUIRED_TECH)
        val t1Count = completedTechs.count { id -> catalog[id]?.tier == TechTier.TIER_1 }
        val tierOk = t1Count >= SLOT_2_MIN_T1_COUNT

        val missing = mutableListOf<String>()
        if (!turnOk) missing.add("Turn must be >= $SLOT_2_MIN_TURN (Current: $turn)")
        if (!techOk) missing.add("Must complete '$SLOT_2_REQUIRED_TECH'")
        if (!tierOk) missing.add("Must complete >= $SLOT_2_MIN_T1_COUNT Tier 1 techs (Current: $t1Count)")

        val unlocked = turnOk && techOk && tierOk
        return GateStatus(
            isUnlocked = unlocked,
            turnSatisfied = turnOk,
            techSatisfied = techOk,
            tierCountSatisfied = tierOk,
            missingRequirements = missing
        )
    }

    fun checkSlot3(
        turn: Int,
        completedTechs: Set<String>,
        globalGdpRank: Int = 1,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): GateStatus {
        val slot2Status = checkSlot2(turn, completedTechs, catalog)
        val turnOk = turn >= SLOT_3_MIN_TURN
        val techOk = completedTechs.contains(SLOT_3_REQUIRED_TECH)
        val t2Count = completedTechs.count { id -> catalog[id]?.tier == TechTier.TIER_2 }
        val tierOk = t2Count >= SLOT_3_MIN_T2_COUNT
        val gdpOk = globalGdpRank <= SLOT_3_MAX_GDP_RANK

        val missing = mutableListOf<String>()
        if (!slot2Status.isUnlocked) missing.add("Slot 2 must be unlocked first")
        if (!turnOk) missing.add("Turn must be >= $SLOT_3_MIN_TURN (Current: $turn)")
        if (!techOk) missing.add("Must complete '$SLOT_3_REQUIRED_TECH'")
        if (!tierOk) missing.add("Must complete >= $SLOT_3_MIN_T2_COUNT Tier 2 techs (Current: $t2Count)")
        if (!gdpOk) missing.add("Global GDP rank must be <= $SLOT_3_MAX_GDP_RANK (Current: #$globalGdpRank)")

        val unlocked = slot2Status.isUnlocked && turnOk && techOk && tierOk && gdpOk
        return GateStatus(
            isUnlocked = unlocked,
            turnSatisfied = turnOk,
            techSatisfied = techOk,
            tierCountSatisfied = tierOk,
            gdpRankSatisfied = gdpOk,
            missingRequirements = missing
        )
    }

    /**
     * Calculates the total active research capacity (1, 2, or 3 slots).
     */
    fun calculateUnlockedSlots(
        turn: Int,
        completedTechs: Set<String>,
        globalGdpRank: Int = 1,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Int {
        if (!isSlot2Open(turn, completedTechs, catalog)) return 1
        return if (isSlot3Open(turn, completedTechs, globalGdpRank, catalog)) 3 else 2
    }

    // Boolean-only fast paths: same rules as checkSlot2/checkSlot3 without building diagnostic messages.
    private fun isSlot2Open(turn: Int, completedTechs: Set<String>, catalog: Map<String, TechNode>): Boolean =
        turn >= SLOT_2_MIN_TURN &&
            completedTechs.contains(SLOT_2_REQUIRED_TECH) &&
            completedTechs.count { id -> catalog[id]?.tier == TechTier.TIER_1 } >= SLOT_2_MIN_T1_COUNT

    private fun isSlot3Open(
        turn: Int,
        completedTechs: Set<String>,
        globalGdpRank: Int,
        catalog: Map<String, TechNode>
    ): Boolean =
        turn >= SLOT_3_MIN_TURN &&
            globalGdpRank <= SLOT_3_MAX_GDP_RANK &&
            completedTechs.contains(SLOT_3_REQUIRED_TECH) &&
            completedTechs.count { id -> catalog[id]?.tier == TechTier.TIER_2 } >= SLOT_3_MIN_T2_COUNT

    /**
     * Checks if a specific slot index (1..3) is unlocked.
     */
    fun isSlotUnlocked(
        slotIndex: Int,
        turn: Int,
        completedTechs: Set<String>,
        globalGdpRank: Int = 1,
        catalog: Map<String, TechNode> = TechCatalog.ALL_NODES
    ): Boolean {
        require(slotIndex in 1..3) { "Slot index must be between 1 and 3, got: $slotIndex" }
        return slotIndex <= calculateUnlockedSlots(turn, completedTechs, globalGdpRank, catalog)
    }
}
