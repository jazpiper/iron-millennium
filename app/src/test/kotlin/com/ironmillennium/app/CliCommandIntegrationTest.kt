package com.ironmillennium.app

import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.ui.model.TechNodeStatus
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CliCommandIntegrationTest {

    @Test
    fun testDiplomacyStatePresentationAndNavigation() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // 1. Navigation to DIPLOMACY view
        controller.navigateTo(WarRoomScreenView.DIPLOMACY)
        assertEquals(WarRoomScreenView.DIPLOMACY, controller.sessionState.value.activeView)

        // 2. State presentation
        val dipState = controller.diplomacyState()
        assertEquals("KOR", dipState.playerNationId)
        assertEquals("대한민국", dipState.playerNationName)
        assertEquals("2000.01", dipState.dateFormatted)

        // 3. Matrix must contain exactly 10 nations
        assertEquals(10, dipState.relations.size)
        val nationIds = dipState.relations.map { it.nationId }.toSet()
        val expectedNations = setOf("USA", "JPN", "CHN", "RUS", "DEU", "GBR", "FRA", "IND", "BRA", "PRK")
        assertEquals(expectedNations, nationIds)

        // Verify specific bilateral relations
        val usa = dipState.relations.first { it.nationId == "USA" }
        assertTrue(usa.treaties.contains("상호방위조약"))
        assertTrue(usa.relationScore > 0.0)

        val prk = dipState.relations.first { it.nationId == "PRK" }
        assertEquals("HOSTILE", prk.statusLabel)
        // Derived from the saved world state (KOR-PRK relation -25 at turn 1): -50 < r <= -20 -> HI, risk = (100 - r) / 2
        assertEquals(-25.0, prk.relationScore, 0.01)
        assertEquals("HI", prk.threatLevel)
        assertEquals(62.5, prk.betrayalRisk, 0.01)

        // P5 Veto counts
        val vetoes = dipState.p5VetoCount
        assertTrue(vetoes.containsKey("USA"))
        assertTrue(vetoes.containsKey("RUS"))
        assertTrue(vetoes.containsKey("CHN"))
        assertTrue(vetoes.containsKey("GBR"))
        assertTrue(vetoes.containsKey("FRA"))

        // Render verification
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val rendered = renderer.renderDiplomacyMatrix(dipState)
        assertTrue(rendered.contains("GLOBAL DIPLOMACY"))
        assertTrue(rendered.contains("USA") && rendered.contains("ALLIANCE"), "Diplomacy matrix must show the USA alliance")
        assertTrue(rendered.contains("PRK"))
    }

    @Test
    fun testCovertOpsValidationAndExecution() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // 1. Empty intel args navigates to COVERT_OPS
        val blankNavigated = handleIntelCommand(controller, "")
        assertTrue(blankNavigated)
        assertEquals(WarRoomScreenView.COVERT_OPS, controller.sessionState.value.activeView)

        // 2. Target validation
        assertFalse(handleIntelCommand(controller, "XYZ 1"), "Invalid target must be rejected")
        assertFalse(handleIntelCommand(controller, "KOR 1"), "Player nation cannot be target")

        // 3. Tier validation
        assertFalse(handleIntelCommand(controller, "PRK 0"), "Tier < 1 must be rejected")
        assertFalse(handleIntelCommand(controller, "PRK 6"), "Tier > 5 must be rejected")

        // 4. Initial balance and cost deduction
        val initialMoney = controller.engine.state.money
        assertTrue(initialMoney >= 100_000_000.0)

        val ok = handleIntelCommand(controller, "PRK 1")
        assertTrue(ok, "Valid intel operation must succeed")
        assertEquals(1, controller.activeCovertOps.size)
        assertEquals("PRK", controller.activeCovertOps[0].targetCountry)
        assertEquals(1, controller.activeCovertOps[0].tier)
        assertEquals("SIGINT/HUMINT", controller.activeCovertOps[0].opType)
        assertEquals(0, controller.activeCovertOps[0].progressPercent)
        assertEquals(initialMoney - 100_000_000.0, controller.engine.state.money, 0.01)

        // 5. Max concurrent operations limit
        // Current tech tier is 1, maxOps is 1
        val rejectedByLimit = handleIntelCommand(controller, "CHN 1")
        assertFalse(rejectedByLimit, "Should reject when max concurrent covert ops reached")

        // 6. Presentation State
        val covertState = controller.covertOpsState()
        assertEquals(1, covertState.activeOps.size)
        assertEquals("PRK", covertState.activeOps[0].targetCountry)

        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val rendered = renderer.renderCovertOpsBoard(covertState)
        assertTrue(rendered.contains("COVERT OPS"))
        assertTrue(rendered.contains("PRK"))
    }

    @Test
    fun testTechTreeBrowsingAndResearchAssignment() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        val rm = controller.engine.research

        // 1. Presentation State: 4 disciplines
        val techState = controller.techTreeState()
        assertEquals(4, techState.nodesByDiscipline.size)
        assertTrue(techState.nodesByDiscipline.containsKey("MIL"))
        assertTrue(techState.nodesByDiscipline.containsKey("IT"))
        assertTrue(techState.nodesByDiscipline.containsKey("MAT"))
        assertTrue(techState.nodesByDiscipline.containsKey("AERO"))

        val totalNodes = techState.nodesByDiscipline.values.sumOf { it.size }
        assertEquals(TechCatalog.ALL_NODES.size, totalNodes)

        // 2. Research Command Validation
        assertFalse(handleResearchCommand(controller, ""), "Empty research command must fail")
        assertFalse(handleResearchCommand(controller, "non_existent_node"), "Unknown tech node must fail")

        // 3. Assign Tier 1 valid project
        val validT1 = "tech_mil_t1_jdam"
        assertTrue(TechCatalog.ALL_NODES.containsKey(validT1))

        val assigned = handleResearchCommand(controller, validT1)
        assertTrue(assigned, "Assigning valid Tier 1 project without prereqs must succeed")
        assertEquals(1, rm.activeProjects.size)
        assertTrue(rm.activeProjects.containsKey(validT1))

        // 4. Duplicate assignment rejected
        assertFalse(handleResearchCommand(controller, validT1), "Already active project must fail")

        // 5. Max slot limit (Turn 1 allows 1 slot)
        val anotherT1 = "tech_it_t1_broadband"
        assertFalse(handleResearchCommand(controller, anotherT1), "Exceeding available slots must fail")

        // 6. Renderer
        val updatedTechState = controller.techTreeState()
        assertEquals(1, updatedTechState.activeSlotsCount)
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val rendered = renderer.renderTechTree(updatedTechState)
        assertTrue(rendered.contains("ADVANCED STRATEGIC TECHNOLOGY TREE"))
        assertTrue(rendered.contains(validT1))
    }

    @Test
    fun testCrashProgramToggling() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        assertTrue(handleResearchCommand(controller, "tech_mil_t1_jdam"))
        val project = controller.engine.research.activeProjects["tech_mil_t1_jdam"]
        assertNotNull(project)
        assertFalse(project!!.isAccelerated)

        // 1. Activate crash
        val onResult = handleCrashCommand(controller, "on")
        assertTrue(onResult)
        assertTrue(project.isAccelerated)

        // 2. Deactivate crash
        val offResult = handleCrashCommand(controller, "off")
        assertFalse(offResult)
        assertFalse(project.isAccelerated)

        // 3. Invalid parameter changes nothing (still off; and still on after re-enabling)
        assertFalse(handleCrashCommand(controller, "invalid_param"))
        handleCrashCommand(controller, "on")
        assertTrue(handleCrashCommand(controller, "invalid_param"), "Invalid argument must not toggle the crash program")
        assertTrue(project.isAccelerated)
    }

    @Test
    fun testMultiSlotSaveAndLoadCommands() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // 1. Slot 0 is reserved for autosave
        val saveSlot0 = handleSaveCommand(controller, "0 AutosaveAttempt")
        assertFalse(saveSlot0, "Slot 0 manual save must be rejected")

        // 2. Out of bounds slots rejected
        assertFalse(handleSaveCommand(controller, "11 OutOfRange"), "Slot 11 must be rejected")
        assertFalse(handleSaveCommand(controller, "-1 NegativeSlot"), "Slot -1 must be rejected")
        assertFalse(handleSaveCommand(controller, "abc NonNumeric"), "Non-numeric slot must be rejected")

        // 3. Advance to Turn 3 and Save to Slot 2
        controller.advanceTurn()
        controller.advanceTurn()
        assertEquals(3, controller.engine.state.turn)

        val saveSlot2 = handleSaveCommand(controller, "2 Turn3Checkpoint")
        assertTrue(saveSlot2, "Valid slot 2 save must succeed")

        val slots = controller.listSaveSlots()
        val slot2Meta = slots.firstOrNull { it.slotId == 2 }
        assertNotNull(slot2Meta)
        assertEquals("Turn3Checkpoint", slot2Meta!!.saveName)
        assertEquals(3, slot2Meta.turnNumber)
        assertEquals("KOR", slot2Meta.nationCode)

        // 4. Advance to Turn 6
        controller.advanceTurn()
        controller.advanceTurn()
        controller.advanceTurn()
        assertEquals(6, controller.engine.state.turn)

        // 5. Load invalid or empty slots
        assertFalse(handleLoadCommand(controller, "99"), "Slot 99 must fail")
        assertFalse(handleLoadCommand(controller, "9"), "Empty slot 9 must fail")

        // 6. Restore from Slot 2
        val loadOk = handleLoadCommand(controller, "2")
        assertTrue(loadOk, "Loading saved slot 2 must succeed")
        assertEquals(3, controller.engine.state.turn, "Turn state must be restored to 3")

        // 7. The saves view lists the named slot
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        assertTrue(renderer.renderSaveSlots(controller.listSaveSlots()).contains("Turn3Checkpoint"), "Save slots view must show slot 2's name")
    }

    @Test
    fun testAdvanceTurnWithSubsystemsIntegration() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        val rm = controller.engine.research

        // 1. Setup active op and research
        handleIntelCommand(controller, "PRK 1")
        assertEquals(1, controller.activeCovertOps.size)
        val initialOpMonths = controller.activeCovertOps[0].remainingMonths

        handleResearchCommand(controller, "tech_mil_t1_jdam")
        assertEquals(1, rm.activeProjects.size)

        assertEquals(1, controller.engine.state.turn)

        // 2. Advance turn with subsystems
        controller.advanceTurn()

        assertEquals(2, controller.engine.state.turn)

        // A tier-1 op runs 2 months, so it is still active and one month along
        assertEquals(1, controller.activeCovertOps.size)
        val op = controller.activeCovertOps[0]
        assertEquals(initialOpMonths - 1, op.remainingMonths)
        assertTrue(op.progressPercent > 0)

        // Autosave updated
        val slots = controller.listSaveSlots()
        val autoSlot = slots.firstOrNull { it.slotId == 0 }
        assertNotNull(autoSlot)
        assertEquals(2, autoSlot!!.turnNumber)
    }
}
