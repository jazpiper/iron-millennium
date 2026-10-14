package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.ui.model.NationalProjectState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** National projects through the session: catalog gating, start limits, monthly upkeep, cancel refunds and completion rewards. */
class GameSessionProjectsTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    private fun korSession(): GameSessionController = sessions.controller().also { it.startSession("KOR") }

    private fun monthlyCost(projectId: String): Double = NationalProjectCatalog.getById(projectId)!!.monthlyCost

    @Test
    fun catalogListsOnlyProjectsTheTechTierUnlocks() {
        val controller = korSession()
        assertEquals(1, controller.engine.state.techTier)

        val availTier1 = controller.getAvailableProjects()
        assertTrue(availTier1.isNotEmpty())
        assertTrue(availTier1.all { it.requiredTier <= 1 })
        assertTrue(availTier1.any { it.id == "PROJ_HIGH_SPEED_RAIL" })
        assertTrue(availTier1.any { it.id == "PROJ_BROADBAND_GRID" })
        assertFalse(availTier1.any { it.id == "PROJ_KFX_STEALTH" })
        assertFalse(availTier1.any { it.id == "PROJ_BLUEWATER_FLEET" })

        controller.engine.state.techTier = 2
        val availTier2 = controller.getAvailableProjects()
        assertEquals(12, availTier2.size, "At Tier 2, all 12 canonical projects should be available")
        assertTrue(availTier2.any { it.id == "PROJ_KFX_STEALTH" })
        assertTrue(availTier2.any { it.id == "PROJ_BLUEWATER_FLEET" })
    }

    @Test
    fun startedProjectLeavesTheCatalogAndAdvancesOneMonthPerTurn() {
        val controller = korSession()
        val projId = "PROJ_BROADBAND_GRID" // 24 months

        assertTrue(controller.startProject(projId))
        val started = controller.activeProjects.single()
        assertEquals(projId, started.projectId)
        assertEquals(24, started.remainingMonths)
        assertEquals(0, started.progressPercent)
        assertFalse(controller.getAvailableProjects().any { it.id == projId })

        controller.advanceTurn()
        assertEquals(23, controller.activeProjects.single().remainingMonths)
        assertEquals(4, controller.activeProjects.single().progressPercent) // (1/24) * 100
    }

    @Test
    fun startIsRefusedWhenInsolventTierLockedAtTheCapOrAlreadyRunning() {
        val controller = korSession()

        controller.engine.state.money = 100.0
        assertFalse(controller.startProject("PROJ_HIGH_SPEED_RAIL"), "Must reject project when treasury < monthlyCost")
        assertEquals(0, controller.activeProjects.size)

        controller.engine.state.money = 10_000_000_000.0
        assertFalse(controller.startProject("PROJ_KFX_STEALTH"), "Must reject project when techTier < requiredTier")
        assertEquals(0, controller.activeProjects.size)

        controller.engine.state.techTier = 2
        assertTrue(controller.startProject("PROJ_HIGH_SPEED_RAIL"))
        assertTrue(controller.startProject("PROJ_BROADBAND_GRID"))
        assertTrue(controller.startProject("PROJ_GLOBAL_FINANCIAL_HUB"))
        assertEquals(GameSessionController.MAX_CONCURRENT_PROJECTS, controller.activeProjects.size)
        assertFalse(controller.startProject("PROJ_BIODEFENSE_CDC"), "Must reject 4th project when 3 are already active")
        assertEquals(3, controller.activeProjects.size)

        assertFalse(controller.startProject("PROJ_HIGH_SPEED_RAIL"), "Must reject duplicate start of already active project")
    }

    @Test
    fun upkeepBillsEachActiveProjectsMonthlyCostUntilCancelledAndNeverOverdrawsTheTreasury() {
        val controller = korSession()
        val state = controller.engine.state
        val rail = "PROJ_HIGH_SPEED_RAIL"
        val grid = "PROJ_BROADBAND_GRID"
        assertTrue(controller.startProject(rail))
        assertTrue(controller.startProject(grid))
        // Read the treasury right after billing, before the engine step adds the month's fiscal balance.
        var afterBilling = Double.NaN
        controller.afterBillingHook = { afterBilling = state.money }

        var before = state.money
        controller.advanceTurn()
        assertEquals(before - monthlyCost(rail) - monthlyCost(grid), afterBilling, 1e-3)

        assertTrue(controller.cancelProject(rail))
        before = state.money
        controller.advanceTurn()
        assertEquals(before - monthlyCost(grid), afterBilling, 1e-3, "a cancelled project is no longer billed")

        state.money = monthlyCost(grid) / 2
        controller.advanceTurn()
        assertEquals(0.0, afterBilling, "upkeep beyond the treasury floors it at zero")
    }

    @Test
    fun cancelRefundsHalfThePoliticalPowerButNoMoney() {
        val controller = korSession()
        val projId = "PROJ_HIGH_SPEED_RAIL"
        controller.engine.state.money = 500_000_000.0
        controller.engine.state.publicOpinion = 50.0
        assertTrue(controller.startProject(projId))
        repeat(3) { controller.advanceTurn() }
        assertEquals(33, controller.activeProjects.single().remainingMonths)

        val moneyBeforeCancel = controller.engine.state.money
        val opinionBeforeCancel = controller.engine.state.publicOpinion
        assertTrue(controller.cancelProject(projId))
        assertTrue(controller.activeProjects.isEmpty())
        // Treasury refund rate 0.0; political power (public opinion proxy) refund 0.50 x 10.
        assertEquals(moneyBeforeCancel, controller.engine.state.money, 0.001, "Treasury refund must be 0% per spec")
        assertEquals(opinionBeforeCancel + 5.0, controller.engine.state.publicOpinion, 0.001, "PP refund must award +5.0 to public opinion")
        assertFalse(controller.cancelProject(projId), "Second cancel attempt must return false")
    }

    @Test
    fun completedSemiconductorFabAddsElectronicsATechAndItsFlagAndCannotRestart() {
        val controller = korSession()
        controller.engine.state.techTier = 2
        val projId = "PROJ_SEMICONDUCTOR_FAB"
        assertTrue(controller.startProject(projId))
        controller.projects.restore(listOf(controller.activeProjects[0].copy(remainingMonths = 1)), controller.completedProjectIds, 0)
        val baseElecBefore = controller.engine.state.baseProduction.getOrDefault("electronics", 0.0)
        val unlockedTechsBefore = controller.engine.state.unlockedTechs

        controller.advanceTurn()

        assertTrue(controller.activeProjects.isEmpty())
        assertTrue(controller.completedProjectIds.contains(projId))
        assertEquals(baseElecBefore + 15.0, controller.engine.state.baseProduction.getOrDefault("electronics", 0.0), 0.001)
        assertEquals(unlockedTechsBefore + 1, controller.engine.state.unlockedTechs)
        assertTrue(controller.activeEventFlags.contains("flag_proj_semi_fab_online"))
        assertFalse(controller.startProject(projId), "Cannot restart completed project")
        assertFalse(controller.getAvailableProjects().any { it.id == projId })
    }

    @Test
    fun completedHighSpeedRailRaisesStabilityAndOpinionOverATwinStillBuildingIt() {
        val projId = "PROJ_HIGH_SPEED_RAIL"
        // Twin session with the same project still running: isolates the reward from the month's opinion/stability drift.
        val twin = sessions.controller()
        twin.startSession("KOR", gameSeed = 7L)
        assertTrue(twin.startProject(projId))
        val controller = sessions.controller()
        controller.startSession("KOR", gameSeed = 7L)
        assertTrue(controller.startProject(projId))
        controller.projects.restore(listOf(controller.activeProjects[0].copy(remainingMonths = 1)), controller.completedProjectIds, 0)

        controller.advanceTurn()
        twin.advanceTurn()

        assertTrue(controller.activeProjects.isEmpty())
        assertTrue(controller.completedProjectIds.contains(projId))
        // Stability +5.0 and opinion +8.0 land before the step; one month of mean reversion then trims opinion.
        assertTrue(controller.engine.state.stability >= twin.engine.state.stability + 4.5)
        assertTrue(
            controller.engine.state.publicOpinion >=
                twin.engine.state.publicOpinion + 8.0 * (1.0 - SimulationConstants.OPINION_MEAN_REVERSION) - 1e-6
        )
        assertTrue(controller.activeEventFlags.contains("flag_proj_hsr_completed"))
        assertFalse(controller.getAvailableProjects().any { it.id == projId })
    }

    @Test
    fun uncataloguedProjectCompletesWithTheFallbackTechTierReward() {
        val controller = korSession()
        controller.engine.state.money = 50_000_000_000.0
        controller.projects.restore(
            listOf(
                NationalProjectState(
                    projectId = "proj_test_01",
                    projectName = "차세대 통신망 R&D",
                    durationMonths = 2,
                    remainingMonths = 2,
                    monthlyCost = 500_000_000.0,
                    requiredTechTier = 2,
                    progressPercent = 0
                )
            ),
            emptySet(),
            0
        )

        controller.advanceTurn()
        assertEquals(1, controller.activeProjects.single().remainingMonths)
        assertEquals(50, controller.activeProjects.single().progressPercent)

        controller.advanceTurn()
        assertTrue(controller.activeProjects.isEmpty())
        assertEquals(2, controller.engine.state.techTier)
    }
}
