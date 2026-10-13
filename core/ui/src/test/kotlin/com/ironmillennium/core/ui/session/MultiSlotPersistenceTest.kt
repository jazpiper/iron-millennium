package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.ui.model.NationalProjectState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class MultiSlotPersistenceTest {

    private lateinit var controller: GameSessionController
    private lateinit var gameStateRepo: GameStateRepository

    @BeforeEach
    fun setUp() {
        gameStateRepo = GameStateRepository("jdbc:sqlite::memory:")
        val eventRepo = EventRepository()
        controller = GameSessionController(
            engine = IronMillenniumEngine(),
            eventRepository = eventRepo,
            gameStateRepository = gameStateRepo
        )
        controller.startSession("KOR", "대한민국", "김대중")
    }

    @Test
    fun testManualSaveSlots1To10() {
        for (slot in 1..10) {
            val saveName = "Checkpoint-Slot-$slot"
            val success = controller.saveSession(slot, saveName)
            assertTrue(success, "Failed to save slot $slot")
        }

        val slots = controller.listSaveSlots()
        // startSession no longer writes the autosave slot, so only manual slots 1..10 exist
        assertEquals(10, slots.size)
        assertNull(slots.firstOrNull { it.slotId == 0 }, "startSession must not create autosave slot 0")

        for (slot in 1..10) {
            val meta = slots.firstOrNull { it.slotId == slot }
            assertNotNull(meta, "Slot $slot metadata not found")
            assertEquals("Checkpoint-Slot-$slot", meta!!.saveName)
            assertEquals("KOR", meta.nationCode)
            assertEquals(1, meta.turnNumber)
            assertEquals(controller.calculateDefcon(), meta.defconLevel)
            assertEquals(controller.engine.state.money / 1e9, meta.treasuryBillions, 0.001)
            assertEquals(controller.engine.state.stability, meta.domesticStability, 0.001)
            assertFalse(meta.isAutosave)
        }
    }

    @Test
    fun testAutosaveSlot0() {
        // startSession must not overwrite/create an autosave; only an explicit saveAutosave or a turn commit does
        assertFalse(controller.hasAutosave())

        val ok = controller.saveAutosave("대한민국-2000-Autosave-Custom")
        assertTrue(ok)
        assertTrue(controller.hasAutosave())

        val slots = controller.listSaveSlots()
        val slot0 = slots.firstOrNull { it.slotId == 0 }
        assertNotNull(slot0)
        assertTrue(slot0!!.isAutosave)
        assertEquals("대한민국-2000-Autosave-Custom", slot0.saveName)
        assertEquals(1, slot0.turnNumber)

        val loadOk = controller.loadSession(0)
        assertTrue(loadOk)
    }

    @Test
    fun testSaveSessionRejectsSlot0() {
        // Manual saving to slot 0 is forbidden because slot 0 is strictly reserved for autosave
        val result = controller.saveSession(0, "Illegal Manual Autosave")
        assertFalse(result, "saveSession must reject slot 0")
    }

    @Test
    fun testInvalidSlotIdRejection() {
        assertFalse(controller.saveSession(-1, "InvalidNeg"), "saveSession must reject negative slot ID")
        // 11..13 are read-only act-checkpoint slots: manual saves are rejected there
        assertFalse(controller.saveSession(11, "Invalid11"), "saveSession must reject act checkpoint slot 11")
        assertFalse(controller.saveSession(100, "Invalid100"), "saveSession must reject slot 100")

        assertFalse(controller.loadSession(-1), "loadSession must reject negative slot ID")
        assertFalse(controller.loadSession(11), "loadSession must fail for an empty checkpoint slot 11")
        assertFalse(controller.loadSession(14), "loadSession must reject slot 14 (above the last checkpoint slot)")
        assertFalse(controller.loadSession(99), "loadSession must reject slot 99")

        assertFalse(controller.deleteSession(-1), "deleteSession must reject negative slot ID")
        assertFalse(controller.deleteSession(14), "deleteSession must reject slot 14")
        assertFalse(controller.deleteSession(50), "deleteSession must reject slot 50")
    }

    @Test
    fun testRoundtripStateIntegrity() {
        // Mutate simulation state variables
        val state = controller.engine.state
        state.money = 123_456_789_000.0
        state.debt = 98_765_432_000.0
        state.gdp = 750_000_000_000.0
        state.potentialGdp = 1_800_000_000_000.0
        state.techTier = 3
        state.unlockedTechs = 7
        // bilateralRelations / alliesCount are coupled from the persisted WorldState on load, so they keep world values.
        val coupledRelations = state.bilateralRelations
        val coupledAllies = state.alliesCount
        state.stability = 65.5
        state.publicOpinion = 72.0
        state.supplyLevel = 88.0
        state.isAtWar = true
        state.warMonths = 5
        state.armisticePressure = 22.5
        state.totalCasualties = 1500
        state.victories = 3
        state.defeats = 1
        state.taxRate = 0.28
        state.unemployment = 5.5
        state.inflation = 0.035
        state.riotsCount = 2
        state.corruptionTier = 2
        state.industrialTier = 4
        state.coercionEvents = 1
        state.borderProvocations = 3
        state.tradeExtortions = 2
        state.alliesLost = 1
        state.tributePaid = 500_000_000.0
        state.deterrenceGapMonths = 3
        state.severeGapMonths = 1

        state.forces["ARMORED_DIV"] = 15
        state.forces["SUBMARINE_SQUADRON"] = 8
        state.stockpiles["oil"] = 5555.0
        state.stockpiles["steel"] = 1234.0
        state.baseProduction["steel"] = 45.0

        // Add active multi-year projects & flags
        controller.projects.restore(
            listOf(
                NationalProjectState(
                    projectId = "PROJ_AEGIS_DESTROYER",
                    projectName = "이지스 구축함 건조 사업",
                    durationMonths = 36,
                    remainingMonths = 24,
                    monthlyCost = 450_000_000.0,
                    requiredTechTier = 2,
                    progressPercent = 33
                )
            ),
            setOf("TECH_AERO_01", "TECH_IT_BROADBAND"),
            0
        )
        controller.addEventFlags(listOf("FLAG_SPECIAL_OPERATION", "FLAG_CRISIS_RESOLVED"))

        // Save session to slot 5
        val saveOk = controller.saveSession(5, "Roundtrip-Save-5")
        assertTrue(saveOk, "Failed to save slot 5")

        // Corrupt/overwrite memory state
        state.money = 1.0
        state.debt = 0.0
        state.gdp = 100.0
        state.potentialGdp = 200.0
        state.techTier = 1
        state.unlockedTechs = 0
        state.bilateralRelations = -50.0
        state.alliesCount = 0
        state.stability = 10.0
        state.publicOpinion = 15.0
        state.supplyLevel = 20.0
        state.isAtWar = false
        state.forces["ARMORED_DIV"] = 0
        controller.projects.clear()
        controller.crisis.restore(emptySet(), emptySet())

        // Restore from slot 5
        val loadOk = controller.loadSession(5)
        assertTrue(loadOk, "Failed to load slot 5")

        // Assert exact roundtrip numerical equality
        val restored = controller.engine.state
        assertEquals(123_456_789_000.0, restored.money, 0.001)
        assertEquals(98_765_432_000.0, restored.debt, 0.001)
        assertEquals(750_000_000_000.0, restored.gdp, 0.001)
        assertEquals(1_800_000_000_000.0, restored.potentialGdp, 0.001)
        assertEquals(3, restored.techTier)
        assertEquals(7, restored.unlockedTechs)
        assertEquals(coupledRelations, restored.bilateralRelations, 0.001)
        assertEquals(coupledAllies, restored.alliesCount)
        assertEquals(65.5, restored.stability, 0.001)
        assertEquals(72.0, restored.publicOpinion, 0.001)
        assertEquals(88.0, restored.supplyLevel, 0.001)
        assertTrue(restored.isAtWar)
        assertEquals(5, restored.warMonths)
        assertEquals(22.5, restored.armisticePressure, 0.001)
        assertEquals(1500, restored.totalCasualties)
        assertEquals(3, restored.victories)
        assertEquals(1, restored.defeats)
        assertEquals(0.28, restored.taxRate, 0.001)
        assertEquals(5.5, restored.unemployment, 0.001)
        assertEquals(0.035, restored.inflation, 0.001)
        assertEquals(2, restored.riotsCount)
        assertEquals(2, restored.corruptionTier)
        assertEquals(4, restored.industrialTier)
        assertEquals(1, restored.coercionEvents)
        assertEquals(3, restored.borderProvocations)
        assertEquals(2, restored.tradeExtortions)
        assertEquals(1, restored.alliesLost)
        assertEquals(500_000_000.0, restored.tributePaid, 0.001)
        assertEquals(3, restored.deterrenceGapMonths)
        assertEquals(1, restored.severeGapMonths)

        assertEquals(15, restored.forces["ARMORED_DIV"])
        assertEquals(8, restored.forces["SUBMARINE_SQUADRON"])
        assertEquals(5555.0, restored.stockpiles["oil"] ?: 0.0, 0.001)
        assertEquals(1234.0, restored.stockpiles["steel"] ?: 0.0, 0.001)
        assertEquals(45.0, restored.baseProduction["steel"] ?: 0.0, 0.001)

        // Verify active projects restored
        assertEquals(1, controller.activeProjects.size)
        val proj = controller.activeProjects[0]
        assertEquals("PROJ_AEGIS_DESTROYER", proj.projectId)
        assertEquals("이지스 구축함 건조 사업", proj.projectName)
        assertEquals(36, proj.durationMonths)
        assertEquals(24, proj.remainingMonths)
        assertEquals(450_000_000.0, proj.monthlyCost, 0.001)
        assertEquals(2, proj.requiredTechTier)
        assertEquals(33, proj.progressPercent)

        // Verify tech completed IDs and flags restored
        assertTrue(controller.completedProjectIds.contains("TECH_AERO_01"))
        assertTrue(controller.completedProjectIds.contains("TECH_IT_BROADBAND"))
        assertTrue(controller.activeEventFlags.contains("FLAG_SPECIAL_OPERATION"))
        assertTrue(controller.activeEventFlags.contains("FLAG_CRISIS_RESOLVED"))
    }

    @Test
    fun testDeleteSessionAndMetadataListing() {
        controller.saveSession(1, "Save-1")
        controller.saveSession(2, "Save-2")
        controller.saveSession(7, "Save-7")

        val initialList = controller.listSaveSlots()
        assertTrue(initialList.any { it.slotId == 1 })
        assertTrue(initialList.any { it.slotId == 2 })
        assertTrue(initialList.any { it.slotId == 7 })

        // Delete slot 2
        val delOk = controller.deleteSession(2)
        assertTrue(delOk)

        val updatedList = controller.listSaveSlots()
        assertFalse(updatedList.any { it.slotId == 2 }, "Slot 2 should be deleted")
        assertTrue(updatedList.any { it.slotId == 1 }, "Slot 1 should remain")
        assertTrue(updatedList.any { it.slotId == 7 }, "Slot 7 should remain")

        // Attempting to load deleted slot 2 must fail
        assertFalse(controller.loadSession(2))

        // Slots 1 and 7 should still load successfully
        assertTrue(controller.loadSession(1))
        assertTrue(controller.loadSession(7))
    }

    @Test
    fun testAdvanceTurnAutosavesSlot0() {
        val initialTurn = controller.engine.state.turn
        assertEquals(1, initialTurn)

        // Step to turn 2
        controller.advanceTurn()
        assertEquals(2, controller.engine.state.turn)

        val slots = controller.listSaveSlots()
        val autosave = slots.firstOrNull { it.slotId == 0 }
        assertNotNull(autosave)
        assertEquals(2, autosave!!.turnNumber)

        // Alter memory and restore from autosave
        controller.engine.state.turn = 99
        val loadOk = controller.loadSession(0)
        assertTrue(loadOk)
        assertEquals(2, controller.engine.state.turn)
    }

    @Test
    fun testLoadNonexistentSlotReturnsFalse() {
        // Slot 8 has never been saved
        val result = controller.loadSession(8)
        assertFalse(result, "Loading an unallocated slot must return false")
    }

    @Test
    fun testSaveWithBlankNameUsesSensibleFallback() {
        val ok = controller.saveSession(4, "   ")
        assertTrue(ok)

        val meta = controller.getSaveSlot(4)
        assertNotNull(meta)
        assertTrue(meta!!.saveName.isNotBlank())
        assertTrue(meta.saveName.contains("대한민국") || meta.saveName.contains("Slot4") || meta.saveName.contains("Turn"))
    }
}
