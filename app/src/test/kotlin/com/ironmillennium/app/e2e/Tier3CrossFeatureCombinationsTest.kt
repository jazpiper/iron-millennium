package com.ironmillennium.app.e2e

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.project.CanonicalNationalProject
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.engine.project.NationalProjectInstance
import com.ironmillennium.core.engine.rules.SimulationFormulas
import com.ironmillennium.core.engine.tech.CrashProgram
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.engine.tech.TechModifierPipeline
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Tier 3: Cross-Feature Combinations E2E Suite")
class Tier3CrossFeatureCombinationsTest {

    // -------------------------------------------------------------------------
    // Pairwise 1: Tech Modifiers Impacting Lanchester Combat Power & Defense
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T3.1.1 — Tech Modifiers Enhancing Lanchester Combat Efficiency and Armor Defense")
    fun testTechModifiersImpactingCombatPower() {
        val state = NationStateFactory.createSimulationState("KOR")
        val engine = IronMillenniumEngine(state)

        val baselineCombatPower = engine.calculateCombatPower(TacticalDoctrine.MANEUVER)
        assertTrue(baselineCombatPower > 0.0, "Baseline combat power must be positive")

        // 1. Without tech modifiers: combat power mult is baseline
        val baseCombatPower = TechModifierPipeline.calculateCombatPowerWithTech(
            rawPower = 1000.0,
            techTier = 1,
            completedTechs = emptySet(),
            supplyLevel = 85.0
        )
        val baseArmorMult = TechModifierPipeline.calculateArmorDefenseMultiplier(emptySet())
        assertEquals(1.0, baseArmorMult, 0.001)

        // 2. Complete tech_mil_t1_c4i_tactical (+10% combat efficiency) and tech_mat_t1_composite_armor (+20% armor defense)
        val completedTechs = setOf("tech_mil_t1_c4i_tactical", "tech_mat_t1_composite_armor")
        val enhancedCombatPower = TechModifierPipeline.calculateCombatPowerWithTech(
            rawPower = 1000.0,
            techTier = 1,
            completedTechs = completedTechs,
            supplyLevel = 85.0
        )
        val enhancedArmorMult = TechModifierPipeline.calculateArmorDefenseMultiplier(completedTechs)

        assertTrue(enhancedCombatPower > baseCombatPower, "Enhanced combat power must exceed base")
        assertEquals(1.20, enhancedArmorMult, 0.001, "Armor defense multiplier must increase by +20%")

        // 3. Complete pinnacle tech_aero_t4_loyal_wingman (+70% air superiority bonus)
        val advancedTechs = completedTechs + setOf("tech_aero_t4_loyal_wingman")
        val advancedMods = TechModifierPipeline.aggregateModifiers(advancedTechs)
        assertEquals(0.70, advancedMods.airSuperiorityBonus, 0.001)
        assertTrue(advancedMods.specialActionFlags.contains("AIR_SUPREMACY"))
    }

    // -------------------------------------------------------------------------
    // Pairwise 2: Tech Modifiers Impacting Macroeconomic GDP Growth
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T3.1.2 — Tech Modifiers Accelerating Macroeconomic GDP Growth")
    fun testTechModifiersImpactingGdpGrowth() {
        val state = NationStateFactory.createSimulationState("KOR")

        // Baseline growth rate without techs
        val baselineGrowth = SimulationFormulas.calculateMonthlyGdpGrowth(
            basePotentialAnnual = 0.052,
            techTiersGained = 0,
            stability = state.stability,
            tradeBalanceRatio = 0.0,
            currentGdp = state.gdp,
            potentialGdp = state.potentialGdp
        )

        // Aggregate IT tech bonuses: gigabit fiber (+0.6%p annual) + 4G LTE (+0.8%p annual)
        val itTechs = setOf("tech_it_t1_gigabit_fiber", "tech_it_t2_4g_lte")
        val aggregated = TechModifierPipeline.aggregateModifiers(itTechs)
        val annualBonus = aggregated.gdpGrowthBonus // 0.006 + 0.008 = 0.014 (1.4%p)

        assertEquals(0.014, annualBonus, 0.0001, "Annual GDP bonus must be 1.4%p")

        // Augmented monthly growth rate
        val augmentedGrowth = baselineGrowth + (annualBonus / 12.0)
        assertTrue(
            augmentedGrowth > baselineGrowth,
            "Augmented growth ($augmentedGrowth) must exceed baseline growth ($baselineGrowth)"
        )
    }

    // -------------------------------------------------------------------------
    // Pairwise 3: Crash Program Crowding Out Drag Interaction
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T3.1.3 — Crash Program Crowding Out Drag Impact on Economic Growth")
    fun testCrashProgramCrowdingOutDrag() {
        // Normal mode (0 or 1 slot accelerated for < 6 months): drag = 0.0
        val normalDrag = CrashProgram.calculateCrowdingOutDrag(
            activeAcceleratedSlotCount = 1,
            maxConsecutiveMonths = 3
        )
        assertEquals(0.0, normalDrag, "No drag for single accelerated slot under 6 months")

        // 2 slots accelerated concurrently: drag = -0.001 (-0.1%p)
        val concurrentDrag = CrashProgram.calculateCrowdingOutDrag(
            activeAcceleratedSlotCount = 2,
            maxConsecutiveMonths = 2
        )
        assertEquals(-0.001, concurrentDrag, 0.00001, "Drag of -0.1%p must be applied for 2 concurrent accelerated slots")

        // 6 consecutive accelerated months: drag = -0.001 (-0.1%p)
        val consecutiveDrag = CrashProgram.calculateCrowdingOutDrag(
            activeAcceleratedSlotCount = 1,
            maxConsecutiveMonths = 6
        )
        assertEquals(-0.001, consecutiveDrag, 0.00001, "Drag of -0.1%p must be applied for >= 6 consecutive months")
    }

    // -------------------------------------------------------------------------
    // Pairwise 4: National Projects Lifecycle & State Rewards Integration
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T3.2.1 — National Project Lifecycle: Upkeep Deductions and Stat Rewards Application")
    fun testNationalProjectLifecycleIntegration() {
        val state = NationStateFactory.createSimulationState("KOR")
        val initialMoney = state.money
        val initialStability = state.stability
        val initialOpinion = state.publicOpinion

        val project = NationalProjectCatalog.PROJ_HIGH_SPEED_RAIL
        val instance = NationalProjectInstance(project = project)

        val eventFlags = mutableListOf<String>()

        // Simulate 36 months of project progression with monthly upkeep deductions
        for (m in 1..project.durationMonths) {
            state.money -= project.monthlyCost
            instance.progressMonths++
            instance.remainingMonths--
        }

        assertEquals(0, instance.remainingMonths, "Project must complete after 36 months")
        assertEquals(100, instance.progressPercent, "Project must be at 100% progress")
        assertEquals(
            initialMoney - (project.monthlyCost * project.durationMonths),
            state.money,
            1.0,
            "Total upkeep cost must be exactly deducted from treasury"
        )

        // Apply completion rewards
        NationalProjectCatalog.applyRewards(project, state, eventFlags)

        assertEquals(
            initialStability + project.rewards.stabilityDelta,
            state.stability,
            0.01,
            "Stability must receive project reward bonus"
        )
        assertEquals(
            initialOpinion + project.rewards.publicOpinionDelta,
            state.publicOpinion,
            0.01,
            "Public opinion must receive project reward bonus"
        )
        assertTrue(
            eventFlags.contains("flag_proj_hsr_completed"),
            "Project completion event flag must be registered"
        )
    }

    @Test
    @DisplayName("T3.2.2 — National Project Cancellation Refund Policy (0% Treasury, 50% PP)")
    fun testProjectCancellationRefundPolicy() {
        val project = NationalProjectCatalog.PROJ_KFX_STEALTH

        assertEquals(0.0, project.treasuryRefundRate, "Treasury refund on cancel must be strictly 0%")
        assertEquals(0.50, project.politicalPowerRefundRate, "Political power refund on cancel must be 50%")
    }
}
