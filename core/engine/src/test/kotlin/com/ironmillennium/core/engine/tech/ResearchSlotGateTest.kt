package com.ironmillennium.core.engine.tech

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Anti-snowballing research slot gates: slot 2 from T37, slot 3 from T73 for the GDP top 7. */
class ResearchSlotGateTest {

    private val slot2Techs = setOf(
        "tech_it_t2_cyber_command",
        "tech_mil_t1_jdam",
        "tech_it_t1_3g_mobile",
        "tech_mat_t1_composite_armor",
        "tech_aero_t1_aegis_bmd"
    )

    @Test
    fun `slot 2 needs the turn, four T1 techs and cyber command`() {
        // Turn 1 baseline: only slot 1
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(1, emptySet()))
        assertTrue(ResearchSlotGate.isSlotUnlocked(1, 1, emptySet()))
        assertFalse(ResearchSlotGate.isSlotUnlocked(2, 1, emptySet()))
        assertFalse(ResearchSlotGate.isSlotUnlocked(3, 1, emptySet()))

        // E1: turn 18 with 3 T1 techs + cyber command -> turn and tier count both fail
        val threeT1 = setOf("tech_it_t1_3g_mobile", "tech_it_t1_gigabit_fiber", "tech_mat_t1_composite_armor", "tech_it_t2_cyber_command")
        val statusE1 = ResearchSlotGate.checkSlot2(18, threeT1)
        assertFalse(statusE1.isUnlocked)
        assertFalse(statusE1.turnSatisfied)
        assertFalse(statusE1.tierCountSatisfied)
        assertTrue(statusE1.techSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(18, threeT1))

        // Turn 37 with 3 T1 techs: only the tier count fails
        val statusDeficit = ResearchSlotGate.checkSlot2(37, threeT1)
        assertFalse(statusDeficit.isUnlocked)
        assertTrue(statusDeficit.turnSatisfied)
        assertTrue(statusDeficit.techSatisfied)
        assertFalse(statusDeficit.tierCountSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(37, threeT1))

        // E2: turn 37 with 5 T1 techs but no cyber command
        val fiveT1 = mutableSetOf(
            "tech_mil_t1_jdam", "tech_mil_t1_c4i_tactical", "tech_it_t1_3g_mobile", "tech_it_t1_gigabit_fiber", "tech_mat_t1_composite_armor"
        )
        val statusE2 = ResearchSlotGate.checkSlot2(37, fiveT1)
        assertFalse(statusE2.isUnlocked)
        assertTrue(statusE2.turnSatisfied)
        assertTrue(statusE2.tierCountSatisfied)
        assertFalse(statusE2.techSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(37, fiveT1))

        fiveT1.add("tech_it_t2_cyber_command")
        assertTrue(ResearchSlotGate.checkSlot2(37, fiveT1).isUnlocked)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(37, fiveT1))
        assertTrue(ResearchSlotGate.isSlotUnlocked(2, 37, fiveT1))
        assertFalse(ResearchSlotGate.isSlotUnlocked(3, 37, fiveT1))
    }

    @Test
    fun `slot 2 is blocked at turn 36 and unlocked at turn 37`() {
        val status36 = ResearchSlotGate.checkSlot2(36, slot2Techs)
        assertFalse(status36.isUnlocked, "Slot 2 MUST be locked at Turn 36")
        assertFalse(status36.turnSatisfied)
        assertTrue(status36.techSatisfied)
        assertTrue(status36.tierCountSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(36, slot2Techs))
        assertTrue(ResearchSlotGate.isSlotUnlocked(1, 36, slot2Techs))
        assertFalse(ResearchSlotGate.isSlotUnlocked(2, 36, slot2Techs))

        val status37 = ResearchSlotGate.checkSlot2(37, slot2Techs)
        assertTrue(status37.isUnlocked, "Slot 2 MUST be unlocked at Turn 37")
        assertTrue(status37.turnSatisfied)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(37, slot2Techs))
        assertTrue(ResearchSlotGate.isSlotUnlocked(2, 37, slot2Techs))

        assertThrows<IllegalArgumentException> { ResearchSlotGate.isSlotUnlocked(0, 37, slot2Techs) }
        assertThrows<IllegalArgumentException> { ResearchSlotGate.isSlotUnlocked(4, 37, slot2Techs) }
    }

    @Test
    fun `slot 3 is blocked at turn 72 and for GDP rank 8 or lower`() {
        val completed = slot2Techs + setOf(
            "tech_it_t3_cloud_soc",
            "tech_mil_t2_standoff_cruise",
            "tech_mat_t2_carbon_nanotube",
            "tech_aero_t2_stealth_airframe"
        )

        val statusTurn72 = ResearchSlotGate.checkSlot3(72, completed, globalGdpRank = 1)
        assertFalse(statusTurn72.isUnlocked, "Slot 3 MUST be blocked at Turn 72")
        assertFalse(statusTurn72.turnSatisfied)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(72, completed, globalGdpRank = 1))

        val statusRank8 = ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = 8)
        assertFalse(statusRank8.isUnlocked, "Slot 3 MUST be blocked for GDP Rank 8")
        assertFalse(statusRank8.gdpRankSatisfied)
        assertTrue(statusRank8.turnSatisfied)
        assertTrue(statusRank8.techSatisfied)
        assertTrue(statusRank8.tierCountSatisfied)
        assertFalse(ResearchSlotGate.isSlotUnlocked(3, 73, completed, globalGdpRank = 8))

        val statusRank7 = ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = 7)
        assertTrue(statusRank7.isUnlocked, "Slot 3 MUST be unlocked for GDP Rank 7")
        assertTrue(statusRank7.gdpRankSatisfied)
        assertTrue(ResearchSlotGate.isSlotUnlocked(3, 73, completed, globalGdpRank = 7))

        for (rank in 1..10) {
            val expected = if (rank <= 7) 3 else 2
            assertEquals(rank <= 7, ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = rank).isUnlocked, "rank $rank")
            assertEquals(expected, ResearchSlotGate.calculateUnlockedSlots(73, completed, globalGdpRank = rank), "rank $rank")
        }
    }
}
