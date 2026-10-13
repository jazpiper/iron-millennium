package com.ironmillennium.core.engine.tech

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class ResearchManagerTest {

    @Test
    fun `test anti-snowballing slot unlock gates`() {
        val completed = mutableSetOf<String>()

        // 1. Slot 1 baseline at Turn 1
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(1, completed))
        assertTrue(ResearchSlotGate.isSlotUnlocked(1, 1, completed))
        assertFalse(ResearchSlotGate.isSlotUnlocked(2, 1, completed))
        assertFalse(ResearchSlotGate.isSlotUnlocked(3, 1, completed))

        // 2. Edge Case E1: Turn 18, 3 T1 techs completed + cyber command -> REJECTED (Turn < 37, T1 < 4)
        completed.add("tech_it_t1_3g_mobile")
        completed.add("tech_it_t1_gigabit_fiber")
        completed.add("tech_mat_t1_composite_armor")
        completed.add("tech_it_t2_cyber_command")
        val statusE1 = ResearchSlotGate.checkSlot2(18, completed)
        assertFalse(statusE1.isUnlocked)
        assertFalse(statusE1.turnSatisfied)
        assertFalse(statusE1.tierCountSatisfied) // only 3 T1 techs
        assertTrue(statusE1.techSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(18, completed))

        // 3. Edge Case E2: Turn 37, 5 T1 techs completed, NO cyber command -> REJECTED (Missing cyber command)
        completed.clear()
        completed.add("tech_mil_t1_jdam")
        completed.add("tech_mil_t1_c4i_tactical")
        completed.add("tech_it_t1_3g_mobile")
        completed.add("tech_it_t1_gigabit_fiber")
        completed.add("tech_mat_t1_composite_armor")
        val statusE2 = ResearchSlotGate.checkSlot2(37, completed)
        assertFalse(statusE2.isUnlocked)
        assertTrue(statusE2.turnSatisfied)
        assertTrue(statusE2.tierCountSatisfied) // 5 T1 techs
        assertFalse(statusE2.techSatisfied) // missing cyber command
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(37, completed))

        // 4. Valid Slot 2 Unlock: Turn 37, 4 T1 techs, and cyber command completed
        completed.add("tech_it_t2_cyber_command")
        val statusSlot2Ok = ResearchSlotGate.checkSlot2(37, completed)
        assertTrue(statusSlot2Ok.isUnlocked)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(37, completed))
        assertTrue(ResearchSlotGate.isSlotUnlocked(2, 37, completed))
        assertFalse(ResearchSlotGate.isSlotUnlocked(3, 37, completed))

        // 5. Edge Case E3: Turn 75, 4 T2 techs, cloud soc completed, but GDP rank #8 -> REJECTED (Rank > 7)
        completed.add("tech_it_t2_4g_lte")
        completed.add("tech_it_t2_data_grid")
        completed.add("tech_mat_t2_carbon_nanotube")
        completed.add("tech_it_t3_cloud_soc")
        val statusE3 = ResearchSlotGate.checkSlot3(75, completed, globalGdpRank = 8)
        assertFalse(statusE3.isUnlocked)
        assertTrue(statusE3.turnSatisfied)
        assertTrue(statusE3.techSatisfied)
        assertTrue(statusE3.tierCountSatisfied) // 4 T2 techs
        assertFalse(statusE3.gdpRankSatisfied) // Rank #8 exceeds Top 7
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(75, completed, globalGdpRank = 8))

        // 6. Valid Slot 3 Unlock: Turn 73, 3 T2 techs, cloud soc completed, GDP rank #7
        val statusSlot3Ok = ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = 7)
        assertTrue(statusSlot3Ok.isUnlocked)
        assertEquals(3, ResearchSlotGate.calculateUnlockedSlots(73, completed, globalGdpRank = 7))
        assertTrue(ResearchSlotGate.isSlotUnlocked(3, 73, completed, globalGdpRank = 7))
    }

    @Test
    fun `test research slot capacity limits and project start`() {
        val manager = ResearchManager()

        // At turn 1, capacity is 1 slot
        assertEquals(1, manager.getMaxSlots(1))

        // Start first project
        assertTrue(manager.startResearch("tech_mil_t1_jdam", turn = 1))
        assertEquals(1, manager.activeProjects.size)

        // Attempting to start a second project at turn 1 fails due to slot gate
        assertFalse(manager.startResearch("tech_it_t1_gigabit_fiber", turn = 1))
        assertEquals(1, manager.activeProjects.size)

        // Cancel first project (E6)
        assertTrue(manager.cancelResearch("tech_mil_t1_jdam"))
        assertEquals(0, manager.activeProjects.size)

        // Can now start another project in the freed slot
        assertTrue(manager.startResearch("tech_it_t1_gigabit_fiber", turn = 1))
        assertEquals(1, manager.activeProjects.size)
    }

    @Test
    fun `test crash program costs surge and diminishing speed bonus`() {
        val manager = ResearchManager()
        // jdam: cost $2.0B, duration 5 mo -> base monthly cost = $400M, elec = 10 -> base elec = 2.0/mo
        assertTrue(manager.startResearch("tech_mil_t1_jdam", turn = 1, isAccelerated = true))

        val project = manager.getProject("tech_mil_t1_jdam")
        assertNotNull(project)
        assertTrue(project!!.isAccelerated)

        val ampleTreasury = 50_000_000_000.0 // $50B

        // Month 1 of acceleration: +30% speed -> progress delta = 1.30
        val tick1 = manager.tickMonth(turn = 1, treasuryMoney = ampleTreasury)
        assertEquals(400_000_000.0 * 3.0, tick1.moneyCostSpent, 1e-4, "Treasury cost surge should be 300%")
        assertEquals(2.0 * 2.0, tick1.electronicsSpent, 1e-4, "Resource cost surge should be 200%")
        assertEquals(1.0, tick1.stabilityPenalty, "Domestic stability penalty must be -1.0 per accelerated project")
        assertEquals(1.30, project.progressMonths, 1e-4, "Month 1 progress should be 1.30 (+30% speed bonus)")

        // Month 2 of acceleration: +25% speed -> progress delta = 1.25 -> total progress = 2.55
        val tick2 = manager.tickMonth(turn = 2, treasuryMoney = ampleTreasury)
        assertEquals(400_000_000.0 * 3.0, tick2.moneyCostSpent, 1e-4)
        assertEquals(2.55, project.progressMonths, 1e-4, "Month 2 progress should be 2.55 (+25% speed bonus)")

        // Month 3 of acceleration: +15% speed (floor) -> progress delta = 1.15
        // Pass roll = 0.50 (no burnout failure: 0.50 >= 0.05)
        val tick3 = manager.tickMonth(turn = 3, treasuryMoney = ampleTreasury, rngRolls = mapOf("tech_mil_t1_jdam" to 0.50))
        assertEquals(2.55 + 1.15, project.progressMonths, 1e-4, "Month 3 progress should be 3.70 (+15% speed bonus)")
        assertTrue(tick3.burnoutFailures.isEmpty())
    }

    @Test
    fun `test crash program burnout failure risk and progress loss`() {
        val manager = ResearchManager()
        // c4i_tactical: base duration 6 mo
        manager.startResearch("tech_mil_t1_c4i_tactical", turn = 1, isAccelerated = true)
        val project = manager.getProject("tech_mil_t1_c4i_tactical")!!
        val ampleMoney = 50_000_000_000.0

        // Month 1: 0% burnout risk
        manager.tickMonth(turn = 1, treasuryMoney = ampleMoney)
        assertEquals(1, project.consecutiveAcceleratedMonths)

        // Month 2: 0% burnout risk
        manager.tickMonth(turn = 2, treasuryMoney = ampleMoney)
        assertEquals(2, project.consecutiveAcceleratedMonths)

        // Month 3: failure probability = min(0.25, 0.05 * (3 - 2)) = 0.05 (5%)
        assertEquals(0.05, CrashProgram.calculateBurnoutProbability(3), 1e-6)
        // Force burnout failure by passing roll = 0.01 (< 0.05)
        val progressBeforeM3 = project.progressMonths // ~2.55
        val tick3 = manager.tickMonth(turn = 3, treasuryMoney = ampleMoney, rngRolls = mapOf("tech_mil_t1_c4i_tactical" to 0.01))
        assertTrue(tick3.burnoutFailures.contains("tech_mil_t1_c4i_tactical"))
        // Expected progress: (progressBeforeM3 - 2.0) + 1.15
        val expectedProgress = (progressBeforeM3 - 2.0) + 1.15
        assertEquals(expectedProgress, project.progressMonths, 1e-4)

        // Edge Case E5: Progress clamped to 0 when progress is < 2.0 upon failure
        project.progressMonths = 0.50
        val clampedProgress = CrashProgram.applyBurnoutProgressLoss(0.50)
        assertEquals(0.0, clampedProgress, "Progress loss must clamp to 0.0 (no negative progress)")
    }

    @Test
    fun `test burnout probability escalation up to 25 percent ceiling`() {
        assertEquals(0.00, CrashProgram.calculateBurnoutProbability(1))
        assertEquals(0.00, CrashProgram.calculateBurnoutProbability(2))
        assertEquals(0.05, CrashProgram.calculateBurnoutProbability(3), 1e-6)
        assertEquals(0.10, CrashProgram.calculateBurnoutProbability(4), 1e-6)
        assertEquals(0.15, CrashProgram.calculateBurnoutProbability(5), 1e-6)
        assertEquals(0.20, CrashProgram.calculateBurnoutProbability(6), 1e-6)
        assertEquals(0.25, CrashProgram.calculateBurnoutProbability(7), 1e-6)
        assertEquals(0.25, CrashProgram.calculateBurnoutProbability(8), 1e-6) // capped at 25%
        assertEquals(0.25, CrashProgram.calculateBurnoutProbability(12), 1e-6)
    }

    @Test
    fun `test crowding out drag on GDP growth`() {
        // Condition: >= 2 accelerated slots OR consecutive months >= 6 -> drag = -0.001 (-0.1%p)
        assertEquals(0.0, CrashProgram.calculateCrowdingOutDrag(activeAcceleratedSlotCount = 1, maxConsecutiveMonths = 2))
        assertEquals(0.0, CrashProgram.calculateCrowdingOutDrag(activeAcceleratedSlotCount = 1, maxConsecutiveMonths = 5))

        // 2 active accelerated slots
        assertEquals(-0.001, CrashProgram.calculateCrowdingOutDrag(activeAcceleratedSlotCount = 2, maxConsecutiveMonths = 1))

        // 1 active slot running for 6 consecutive months
        assertEquals(-0.001, CrashProgram.calculateCrowdingOutDrag(activeAcceleratedSlotCount = 1, maxConsecutiveMonths = 6))
        assertEquals(-0.001, CrashProgram.calculateCrowdingOutDrag(activeAcceleratedSlotCount = 1, maxConsecutiveMonths = 8))
    }

    @Test
    fun `test emergency circuit breaker forces normal speed`() {
        val manager = ResearchManager()
        // jdam: base monthly cost = $400M ($2.0B / 5).
        // Accelerated monthly cost = $400M * 3.0 = $1,200,000,000 ($1.2B)
        // Circuit breaker threshold = 1.5 * $1.2B = $1,800,000,000 ($1.8B)
        manager.startResearch("tech_mil_t1_jdam", turn = 1, isAccelerated = true)
        val project = manager.getProject("tech_mil_t1_jdam")!!
        assertTrue(project.isAccelerated)

        // Case A: Treasury has $1.5B (< $1.8B threshold) -> Circuit breaker fires (E4)
        val lowTreasury = 1_500_000_000.0 // $1.5B
        val tickResult = manager.tickMonth(turn = 1, treasuryMoney = lowTreasury)

        assertTrue(tickResult.circuitBreakerTriggered, "Circuit breaker must trigger when money < 1.5 * accelerated cost")
        assertFalse(project.isAccelerated, "Project acceleration must be force-cancelled")
        assertEquals(0, project.consecutiveAcceleratedMonths, "Consecutive months counter must reset to 0")

        // Money deducted is at normal 1x speed ($400M) rather than accelerated 3x ($1.2B)
        assertEquals(400_000_000.0, tickResult.moneyCostSpent, 1e-4)
        assertEquals(2.0, tickResult.electronicsSpent, 1e-4) // 1x normal resource
        assertEquals(0.0, tickResult.stabilityPenalty, "No stability penalty under normal speed")
    }

    @Test
    fun `test full research completion lifecycle`() {
        val manager = ResearchManager()
        // specops: duration 4 mo, base money $1.5B
        assertTrue(manager.startResearch("tech_mil_t1_specops", turn = 1, isAccelerated = false))
        val ampleMoney = 20_000_000_000.0

        // Month 1
        val r1 = manager.tickMonth(turn = 1, treasuryMoney = ampleMoney)
        assertTrue(r1.completedTechIds.isEmpty())
        assertFalse(manager.completedTechs.contains("tech_mil_t1_specops"))

        // Month 2
        val r2 = manager.tickMonth(turn = 2, treasuryMoney = ampleMoney)
        assertTrue(r2.completedTechIds.isEmpty())

        // Month 3
        val r3 = manager.tickMonth(turn = 3, treasuryMoney = ampleMoney)
        assertTrue(r3.completedTechIds.isEmpty())

        // Month 4: Reaches 4.0 months duration -> completed!
        val r4 = manager.tickMonth(turn = 4, treasuryMoney = ampleMoney)
        assertTrue(r4.completedTechIds.contains("tech_mil_t1_specops"))
        assertTrue(manager.completedTechs.contains("tech_mil_t1_specops"))
        assertNull(manager.getProject("tech_mil_t1_specops"), "Completed project must be removed from active projects")
    }

    @Test
    fun `test tech modifier pipeline and formula hooks`() {
        val completed = setOf(
            "tech_it_t1_3g_mobile",       // gdp +0.004, opinion +3, elec +5
            "tech_it_t1_gigabit_fiber",   // gdp +0.006, stability +3, trade +$500M
            "tech_mat_t1_composite_armor",// armorDef +0.20
            "tech_mil_t1_c4i_tactical",   // combatEff +0.10, stability +2
            "tech_mil_t2_standoff_cruise" // deterrence +15.0
        )

        val agg = TechModifierPipeline.aggregateModifiers(completed)
        assertEquals(0.010, agg.gdpGrowthBonus, 1e-6)
        assertEquals(500_000_000L, agg.monthlyTradeBalanceBonus)
        assertEquals(5, agg.monthlyElectronicsDelta)
        assertEquals(5, agg.stabilityDelta)
        assertEquals(3, agg.publicOpinionDelta)
        assertEquals(0.10, agg.combatEfficiencyBonus, 1e-6)
        assertEquals(0.20, agg.armorDefenseBonus, 1e-6)
        assertEquals(15.0, agg.deterrencePowerBonus, 1e-6)
        assertEquals(TechTier.TIER_2, agg.highestTier)
        assertEquals(5, agg.completedCount)

        // Effective GDP growth hook with crowding out drag: tech bonus and drag are annual, base is monthly
        val baseGrowth = 0.003
        val crowdingOutDrag = -0.001
        val effGrowth = TechModifierPipeline.calculateEffectiveGdpGrowth(baseGrowth, completed, crowdingOutDrag)
        // 0.003 + (0.010 - 0.001) / 12 = 0.00375
        assertEquals(0.00375, effGrowth, 1e-9)
        // 0.0079 + 0.009 / 12 = 0.00865 -> clamped to 0.008 max
        assertEquals(0.008, TechModifierPipeline.calculateEffectiveGdpGrowth(0.0079, completed, crowdingOutDrag), 1e-9)

        // Effective combat power hook
        val rawCp = 1000.0
        val techTier = 2
        val supplyLevel = 90.0
        val cp = TechModifierPipeline.calculateCombatPowerWithTech(rawCp, techTier, completed, supplyLevel)
        assertTrue(cp > 1000.0)

        // Deterrence ratio hook
        val detRatio = TechModifierPipeline.calculateDeterrenceRatio(
            combatPower = 8000.0,
            alliesCount = 2,
            bilateralRelations = 60.0,
            rivalThreat = 7500.0,
            completedTechs = completed
        )
        // Effective CP = 8000.0 + 15.0 = 8015.0
        // Allies bonus = 2 * 900 * 0.60 = 1080.0
        // Total = 9095.0 / 7500.0 = 1.21267
        assertEquals((8015.0 + 1080.0) / 7500.0, detRatio, 1e-4)

        // Scorecard points: clamp(30 * Tier(2) + 10 * Count(5), 0, 150) = 60 + 50 = 110.0
        val scorecardPoints = TechModifierPipeline.calculateTechScorecardPoints(completed)
        assertEquals(110.0, scorecardPoints, 1e-4)
    }

    @Test
    fun `test initial tech matrix for all 10 playable nations`() {
        val nations = listOf("KOR", "USA", "CHN", "RUS", "JPN", "GBR", "DEU", "FRA", "IND", "BRA")

        for (n in nations) {
            val techs = InitialTechMatrix.getInitialTechs(n)
            assertFalse(techs.isEmpty(), "Nation $n must have starting techs")
            // All initial techs must exist in canonical catalog
            for (tid in techs) {
                assertTrue(TechCatalog.ALL_NODES.containsKey(tid), "Starting tech $tid for $n must exist in TechCatalog")
            }
        }

        // Spot-check KOR
        val korTechs = InitialTechMatrix.getInitialTechs("KOR")
        assertTrue(korTechs.contains("tech_it_t1_gigabit_fiber"))
        assertTrue(korTechs.contains("tech_mat_t1_composite_armor"))
        assertTrue(korTechs.contains("tech_mat_t1_lithium_battery"))

        // Spot-check USA
        val usaTechs = InitialTechMatrix.getInitialTechs("USA")
        assertEquals(5, usaTechs.size)
        assertTrue(usaTechs.contains("tech_mil_t1_jdam"))
        assertTrue(usaTechs.contains("tech_aero_t1_aegis_bmd"))
    }
}
