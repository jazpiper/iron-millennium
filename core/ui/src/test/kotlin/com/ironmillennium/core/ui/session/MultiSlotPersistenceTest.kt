package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.ui.model.NationalProjectState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.DriverManager

class MultiSlotPersistenceTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    @TempDir
    lateinit var tempDir: Path

    private lateinit var controller: GameSessionController
    private lateinit var gameStateRepo: GameStateRepository

    @BeforeEach
    fun setUp() {
        gameStateRepo = GameStateRepository(GameStateRepository.IN_MEMORY_URL)
        controller = sessions.controller(repo = gameStateRepo)
        controller.startSession("KOR", "대한민국", "김대중")
    }

    /** A KOR session on a file database, so a raw JDBC connection can corrupt its rows; returns the session and its URL. */
    private fun fileBackedSession(): Pair<GameSessionController, String> {
        val url = "jdbc:sqlite:${tempDir.resolve("corrupt.db").toAbsolutePath()}"
        val session = sessions.controller(repo = GameStateRepository(url))
        session.startSession("KOR")
        return session to url
    }

    private fun executeRaw(url: String, vararg updates: String) =
        DriverManager.getConnection(url).use { conn -> conn.createStatement().use { stmt -> updates.forEach { stmt.executeUpdate(it) } } }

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
    fun slotBoundsAllowManual1To10AndAutosave0AndRejectEverythingElse() {
        // Slot 0 is reserved for the autosave; 11..13 are read-only act-checkpoint slots.
        for (slot in listOf(-999, -1, 0, 11, 99, 100)) {
            assertFalse(controller.saveSession(slot, "Invalid$slot"), "saveSession($slot) must be rejected")
        }
        assertTrue(controller.saveSession(1, "ValidSlot1"))
        assertTrue(controller.saveSession(10, "ValidSlot10"))
        assertTrue(controller.saveAutosave("AutosaveTest"), "saveAutosave must write slot 0")

        // 11 is in range but empty; 14 is the first slot above the checkpoints.
        for (slot in listOf(-1, 11, 14, 99)) assertFalse(controller.loadSession(slot), "loadSession($slot) must fail")
        for (slot in listOf(0, 1, 10)) assertTrue(controller.loadSession(slot), "loadSession($slot) must succeed")

        for (slot in listOf(-1, 14, 50, 99)) assertFalse(controller.deleteSession(slot), "deleteSession($slot) must be rejected")
        assertTrue(controller.deleteSession(1))
        assertTrue(controller.deleteSession(10))

        for (slot in listOf(-1, 11, 99)) assertNull(controller.getSaveSlot(slot), "getSaveSlot($slot) must be null")
    }

    @Test
    fun corruptedProjectTechAndNationJsonLoadsWithEmptyDefaults() {
        val (session, url) = fileBackedSession()
        assertTrue(session.saveSession(3, "BeforeCorruption"))
        executeRaw(
            url,
            "UPDATE tech_progress SET active_projects_json = '{malformed: [broken json' WHERE slot_id = 3",
            "UPDATE tech_progress SET unlocked_techs_json = '<<NOT_JSON>>' WHERE slot_id = 3",
            "UPDATE nation_states SET resources_json = '{\"money\": \"not_a_number\", [corrupt' WHERE slot_id = 3",
            "UPDATE nation_states SET economy_json = 'INVALID_JSON_STREAM' WHERE slot_id = 3"
        )

        assertNotNull(session.listSaveSlots().firstOrNull { it.slotId == 3 }, "Slot 3 metadata must still be readable")
        assertTrue(session.loadSession(3), "loadSession(3) must recover without crashing")
        assertTrue(session.activeProjects.isEmpty(), "Corrupted projects JSON must parse as an empty list")
        assertTrue(session.completedProjectIds.isEmpty(), "Corrupted unlocked techs JSON must parse as an empty set")
    }

    @Test
    fun corruptedEventFlagsJsonLoadsWithNoFlags() {
        val (session, url) = fileBackedSession()
        assertTrue(session.saveSession(5, "BeforeFlagCorruption"))
        executeRaw(url, "UPDATE save_games SET event_flags_json = '{\"unclosed\":' WHERE slot_id = 5")

        assertNotNull(session.listSaveSlots().firstOrNull { it.slotId == 5 }, "Slot 5 must still be listed")
        assertTrue(session.loadSession(5), "loadSession(5) must recover cleanly")
        assertTrue(session.activeEventFlags.isEmpty(), "Corrupted event flags must default to empty")
    }

    @Test
    fun aFreshControllerOnAnotherNationRestoresTheSavedNationLeaderProjectAndFlags() {
        val state = controller.engine.state
        state.gdp = 654_321_000_000.0
        state.stability = 85.5
        state.publicOpinion = 72.0
        state.techTier = 2
        controller.addEventFlags(listOf("flag_sunshine_policy", "flag_semi_fab_online"))
        assertTrue(controller.startProject("PROJ_HIGH_SPEED_RAIL"))
        assertTrue(controller.saveSession(7, "HighFidelitySlot7"))

        val other = sessions.controller(repo = gameStateRepo)
        other.startSession("USA", "미국", "빌 클린턴")
        assertEquals("USA", other.sessionState.value.playerNationId)
        assertTrue(other.loadSession(7))

        assertEquals("KOR", other.sessionState.value.playerNationId)
        assertEquals("대한민국", other.sessionState.value.playerNationName)
        assertEquals("김대중", other.sessionState.value.playerLeaderName)
        assertEquals(85.5, other.engine.state.stability, 0.001)
        assertEquals(72.0, other.engine.state.publicOpinion, 0.001)
        assertEquals(2, other.engine.state.techTier)
        assertEquals(654_321_000_000.0, other.engine.state.gdp, 1.0)
        assertEquals(listOf("PROJ_HIGH_SPEED_RAIL"), other.activeProjects.map { it.projectId })
        assertTrue(other.activeEventFlags.containsAll(listOf("flag_sunshine_policy", "flag_semi_fab_online")))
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
