package com.ironmillennium.core.engine.project

import com.ironmillennium.core.engine.nation.NationStateFactory
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class NationalProjectCatalogTest {

    private val expectedProjectIds = listOf(
        "PROJ_KFX_STEALTH",
        "PROJ_BLUEWATER_FLEET",
        "PROJ_HIGH_SPEED_RAIL",
        "PROJ_BROADBAND_GRID",
        "PROJ_SPACE_LAUNCH_SATELLITE",
        "PROJ_DEEPWATER_RESERVE",
        "PROJ_THEATER_BMD",
        "PROJ_CYBER_C4ISR",
        "PROJ_SEMICONDUCTOR_FAB",
        "PROJ_CLEAN_NUCLEAR_ENERGY",
        "PROJ_GLOBAL_FINANCIAL_HUB",
        "PROJ_BIODEFENSE_CDC"
    )

    @Test
    fun testAllTwelveCanonicalProjectsExist() {
        val allProjects = NationalProjectCatalog.getAll()
        assertEquals(12, allProjects.size, "Must have exactly 12 canonical projects")

        val ids = allProjects.map { it.id }.toSet()
        for (expectedId in expectedProjectIds) {
            assertTrue(ids.contains(expectedId), "Catalog missing project: $expectedId")
            val p = NationalProjectCatalog.getById(expectedId)
            assertNotNull(p, "Lookup failed for $expectedId")
            assertTrue(p!!.name.isNotBlank(), "Project name must not be blank: $expectedId")
            assertTrue(p.durationMonths in 24..60, "Duration must be 24-60 months: $expectedId")
            assertTrue(p.monthlyCost in 18_000_000.0..55_000_000.0, "Monthly cost must be \$18M-\$55M: $expectedId")
            assertTrue(p.requiredTier in 1..2, "Required tier must be 1 or 2: $expectedId")
            assertEquals(0.0, p.treasuryRefundRate, "Treasury refund on cancel must be 0%: $expectedId")
            assertEquals(0.50, p.politicalPowerRefundRate, "PP refund on cancel must be 50%: $expectedId")
            assertNotNull(p.rewards, "Rewards must not be null: $expectedId")
            assertNotNull(p.rewards.eventFlag, "Event flag must not be null: $expectedId")
        }
    }

    @Test
    fun testDisciplineFiltering() {
        assertEquals(2, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.MIL).size)
        assertEquals(2, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.AERO).size)
        assertEquals(2, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.IT).size)
        assertEquals(2, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.ENERGY).size)
        assertEquals(1, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.INFRA).size)
        assertEquals(1, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.MAT).size)
        assertEquals(1, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.ECON).size)
        assertEquals(1, NationalProjectCatalog.getByDiscipline(ProjectDiscipline.SOCIAL).size)
    }

    @Test
    fun testTierAvailability() {
        val tier1 = NationalProjectCatalog.getAvailableForTier(1)
        assertEquals(4, tier1.size, "Tier 1 should have 4 projects")
        assertTrue(tier1.all { it.requiredTier <= 1 })

        val tier2 = NationalProjectCatalog.getAvailableForTier(2)
        assertEquals(12, tier2.size, "Tier 2 should unlock all 12 projects")
    }

    @Test
    fun testRewardApplicationOnState() {
        val state = NationStateFactory.createSimulationState("KOR")
        val initialStability = state.stability
        val initialOpinion = state.publicOpinion
        val initialBmdUnits = state.forces.getOrDefault("BMD_AIR_DEFENSE_BGD", 0)
        val initialOilProd = state.baseProduction.getOrDefault("oil", 0.0)
        val initialOilStock = state.stockpiles.getOrDefault("oil", 0.0)
        val eventFlags = mutableListOf<String>()

        // 1. Apply PROJ_THEATER_BMD
        val bmdProj = NationalProjectCatalog.PROJ_THEATER_BMD
        NationalProjectCatalog.applyRewards(bmdProj, state, eventFlags)

        assertEquals(initialOpinion + 6.0, state.publicOpinion, 0.01)
        assertEquals(initialBmdUnits + 2, state.forces["BMD_AIR_DEFENSE_BGD"])
        assertTrue(eventFlags.contains("flag_proj_bmd_shield"))

        // 2. Apply PROJ_DEEPWATER_RESERVE
        val oilProj = NationalProjectCatalog.PROJ_DEEPWATER_RESERVE
        NationalProjectCatalog.applyRewards(oilProj, state, eventFlags)

        assertEquals(initialStability + 3.0, state.stability, 0.01)
        assertEquals(initialOilProd + 1.5, state.baseProduction["oil"]!!, 0.01)
        assertEquals(initialOilStock + 5000.0, state.stockpiles["oil"]!!, 0.01)
        assertTrue(eventFlags.contains("flag_proj_oil_security"))

        // 3. Apply PROJ_KFX_STEALTH
        val kfxProj = NationalProjectCatalog.PROJ_KFX_STEALTH
        NationalProjectCatalog.applyRewards(kfxProj, state, eventFlags)
        assertTrue(eventFlags.contains("flag_proj_stealth_ready"))

        // 4. Apply PROJ_HIGH_SPEED_RAIL: stability and opinion move by the catalog deltas
        val hsr = NationalProjectCatalog.PROJ_HIGH_SPEED_RAIL
        val stabilityBefore = state.stability
        val opinionBefore = state.publicOpinion
        NationalProjectCatalog.applyRewards(hsr, state, eventFlags)
        assertEquals(stabilityBefore + hsr.rewards.stabilityDelta, state.stability, 0.01)
        assertEquals(opinionBefore + hsr.rewards.publicOpinionDelta, state.publicOpinion, 0.01)
        assertTrue(eventFlags.contains("flag_proj_hsr_completed"))
    }

    @Test
    fun testProjectInstanceProgress() {
        val proj = NationalProjectCatalog.PROJ_BROADBAND_GRID
        val instance = NationalProjectInstance(project = proj)

        assertEquals(24, instance.remainingMonths)
        assertEquals(0, instance.progressPercent)

        instance.remainingMonths = 12
        assertEquals(50, instance.progressPercent)

        instance.remainingMonths = 0
        assertEquals(100, instance.progressPercent)
    }
}
