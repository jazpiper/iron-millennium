package com.ironmillennium.core.engine.tech

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * Adversarial empirical stress tests conducted by Challenger 1.
 * Covers:
 * 1. DAG Robustness: Cycle rejection, multi-prereq chains, invalid node handling.
 * 2. Boundary Gates: Slot 2 (Turn 36 vs 37), Slot 3 (Rank 8 vs 7, Turn 72 vs 73).
 * 3. Crash Program Circuit Breaker: Exact boundary at 1.5x cost, multi-project trigger, state rollback.
 * 4. Extreme Nation Solvency: JPN (135% debt) and RUS (95% debt) multi-turn stability & no NaN/overflow.
 */
class ChallengerAdversarialTest {

    // =========================================================================
    // Area 1: Technology Tree DAG Robustness
    // =========================================================================

    @Test
    fun `adversarial DAG - self loop cycle is rejected`() {
        val selfLoopNodes = mapOf(
            "node_self" to TechNode(
                id = "node_self", discipline = Discipline.MIL, tier = TechTier.TIER_1,
                nameKo = "Self", nameEn = "Self", description = "Self-loop node",
                prerequisites = listOf("node_self"),
                costs = TechCosts(100L), baseDurationMonths = 1
            )
        )
        val ex = assertThrows<IllegalStateException> {
            TechTree(selfLoopNodes)
        }
        assertTrue(ex.message!!.contains("Cycle detected"), "Self loop must be caught as a cycle: ${ex.message}")
    }

    @Test
    fun `adversarial DAG - disconnected graph with cycle in second component is rejected`() {
        // Component 1: valid chain A -> B
        // Component 2: cyclic chain C -> D -> E -> C
        val compositeNodes = mapOf(
            "node_a" to TechNode(
                id = "node_a", discipline = Discipline.MIL, tier = TechTier.TIER_1,
                nameKo = "A", nameEn = "A", description = "A",
                prerequisites = emptyList(),
                costs = TechCosts(100L), baseDurationMonths = 1
            ),
            "node_b" to TechNode(
                id = "node_b", discipline = Discipline.MIL, tier = TechTier.TIER_2,
                nameKo = "B", nameEn = "B", description = "B",
                prerequisites = listOf("node_a"),
                costs = TechCosts(100L), baseDurationMonths = 1
            ),
            "node_c" to TechNode(
                id = "node_c", discipline = Discipline.IT, tier = TechTier.TIER_1,
                nameKo = "C", nameEn = "C", description = "C",
                prerequisites = listOf("node_e"),
                costs = TechCosts(100L), baseDurationMonths = 1
            ),
            "node_d" to TechNode(
                id = "node_d", discipline = Discipline.IT, tier = TechTier.TIER_2,
                nameKo = "D", nameEn = "D", description = "D",
                prerequisites = listOf("node_c"),
                costs = TechCosts(100L), baseDurationMonths = 1
            ),
            "node_e" to TechNode(
                id = "node_e", discipline = Discipline.IT, tier = TechTier.TIER_3,
                nameKo = "E", nameEn = "E", description = "E",
                prerequisites = listOf("node_d"),
                costs = TechCosts(100L), baseDurationMonths = 1
            )
        )
        val ex = assertThrows<IllegalStateException> {
            TechTree(compositeNodes)
        }
        assertTrue(ex.message!!.contains("Cycle detected"), "Cycle in disconnected component must fail validation")
        assertTrue(ex.message!!.contains("node_c") || ex.message!!.contains("node_d") || ex.message!!.contains("node_e"))
    }

    @Test
    fun `adversarial DAG - complex multi-prerequisite wide and deep chain`() {
        // Build a wide root set (R1..R5) feeding into intermediate layers (M1, M2) feeding into Target
        val nodes = mutableMapOf<String, TechNode>()
        for (i in 1..5) {
            val rid = "root_$i"
            nodes[rid] = TechNode(
                id = rid, discipline = Discipline.MAT, tier = TechTier.TIER_1,
                nameKo = "R$i", nameEn = "R$i", description = "Root $i",
                prerequisites = emptyList(), costs = TechCosts(100L), baseDurationMonths = 1
            )
        }
        nodes["mid_1"] = TechNode(
            id = "mid_1", discipline = Discipline.MAT, tier = TechTier.TIER_2,
            nameKo = "M1", nameEn = "M1", description = "Mid 1",
            prerequisites = listOf("root_1", "root_2", "root_3"), costs = TechCosts(100L), baseDurationMonths = 1
        )
        nodes["mid_2"] = TechNode(
            id = "mid_2", discipline = Discipline.MAT, tier = TechTier.TIER_2,
            nameKo = "M2", nameEn = "M2", description = "Mid 2",
            prerequisites = listOf("root_3", "root_4", "root_5"), costs = TechCosts(100L), baseDurationMonths = 1
        )
        nodes["apex"] = TechNode(
            id = "apex", discipline = Discipline.MAT, tier = TechTier.TIER_3,
            nameKo = "Apex", nameEn = "Apex", description = "Apex target",
            prerequisites = listOf("mid_1", "mid_2"), costs = TechCosts(100L), baseDurationMonths = 1
        )

        val customTree = TechTree(nodes)
        assertDoesNotThrow { customTree.validateAcyclicity() }

        val completed = mutableSetOf<String>()
        assertFalse(customTree.canResearch("apex", completed))

        // Partially complete roots
        completed.addAll(listOf("root_1", "root_2", "root_3"))
        assertTrue(customTree.canResearch("mid_1", completed))
        assertFalse(customTree.canResearch("mid_2", completed))
        assertFalse(customTree.canResearch("apex", completed))

        completed.add("mid_1")
        assertFalse(customTree.canResearch("apex", completed))

        // Complete remaining roots
        completed.addAll(listOf("root_4", "root_5"))
        assertTrue(customTree.canResearch("mid_2", completed))
        completed.add("mid_2")

        // Now both mid_1 and mid_2 are completed -> apex is researchable
        assertTrue(customTree.canResearch("apex", completed))

        // Check recursive prereqs contains all 7 dependencies
        val allPrereqs = customTree.getAllPrerequisitesRecursive("apex")
        assertEquals(7, allPrereqs.size)
        assertTrue(allPrereqs.containsAll(listOf("mid_1", "mid_2", "root_1", "root_2", "root_3", "root_4", "root_5")))
    }

    @Test
    fun `adversarial DAG - invalid and edge case tech node IDs do not crash engine`() {
        val tree = TechTree()

        // 1. canResearch with invalid ID
        assertFalse(tree.canResearch("NON_EXISTENT_TECH_XYZ", emptySet()))
        assertFalse(tree.canResearch("", emptySet()))
        assertFalse(tree.canResearch("   ", emptySet()))

        // 2. getNode with invalid ID
        assertNull(tree.getNode("DOES_NOT_EXIST"))
        assertNull(tree.getNode(""))

        // 3. getAllPrerequisitesRecursive with invalid ID
        val prereqs = tree.getAllPrerequisitesRecursive("UNKNOWN_NODE")
        assertTrue(prereqs.isEmpty())

        // 4. getDirectDependents with invalid ID
        val dependents = tree.getDirectDependents("UNKNOWN_NODE")
        assertTrue(dependents.isEmpty())

        // 5. Empty TechTree validation
        val emptyTree = TechTree(emptyMap())
        assertDoesNotThrow { emptyTree.validateAcyclicity() }
        assertTrue(emptyTree.getAvailableNodes(emptySet()).isEmpty())
    }

    // =========================================================================
    // Area 2: Boundary Value Testing on Research Slot Gates
    // =========================================================================

    @Test
    fun `adversarial boundary - Slot 2 is strictly blocked at Turn 36 and unlocked at Turn 37`() {
        val completed = mutableSetOf(
            "tech_it_t2_cyber_command",
            "tech_mil_t1_jdam",
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_composite_armor",
            "tech_aero_t1_aegis_bmd"
        ) // 4 T1 techs + cyber_command satisfied

        // Turn 36 (Act 1 terminal turn): MUST BE STRICTLY BLOCKED
        val status36 = ResearchSlotGate.checkSlot2(36, completed)
        assertFalse(status36.isUnlocked, "Slot 2 MUST be locked at Turn 36")
        assertFalse(status36.turnSatisfied)
        assertTrue(status36.techSatisfied)
        assertTrue(status36.tierCountSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(36, completed))
        assertTrue(ResearchSlotGate.isSlotUnlocked(1, 36, completed))
        assertFalse(ResearchSlotGate.isSlotUnlocked(2, 36, completed))

        // Turn 37 (Act 2 opening turn): MUST BE UNLOCKED
        val status37 = ResearchSlotGate.checkSlot2(37, completed)
        assertTrue(status37.isUnlocked, "Slot 2 MUST be unlocked at Turn 37")
        assertTrue(status37.turnSatisfied)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(37, completed))
        assertTrue(ResearchSlotGate.isSlotUnlocked(2, 37, completed))

        // Negative boundary: Slot index out of bounds must fail
        assertThrows<IllegalArgumentException> {
            ResearchSlotGate.isSlotUnlocked(0, 37, completed)
        }
        assertThrows<IllegalArgumentException> {
            ResearchSlotGate.isSlotUnlocked(4, 37, completed)
        }
    }

    @Test
    fun `adversarial boundary - Slot 3 is strictly blocked for GDP Rank 8 and unlocked for Rank 7`() {
        val completed = mutableSetOf(
            // Slot 2 prereqs
            "tech_it_t2_cyber_command",
            "tech_mil_t1_jdam",
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_composite_armor",
            "tech_aero_t1_aegis_bmd",
            // Slot 3 prereqs
            "tech_it_t3_cloud_soc",
            "tech_mil_t2_standoff_cruise",
            "tech_mat_t2_carbon_nanotube",
            "tech_aero_t2_stealth_airframe" // 4 T2 techs (3 required)
        )

        // Turn 72 (Act 2 terminal turn) at Rank 1: MUST BE BLOCKED
        val statusTurn72 = ResearchSlotGate.checkSlot3(72, completed, globalGdpRank = 1)
        assertFalse(statusTurn72.isUnlocked, "Slot 3 MUST be blocked at Turn 72")
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(72, completed, globalGdpRank = 1))

        // Turn 73 with GDP Rank 8: MUST BE STRICTLY BLOCKED (Rank 8 > 7)
        val statusRank8 = ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = 8)
        assertFalse(statusRank8.isUnlocked, "Slot 3 MUST be blocked for GDP Rank 8")
        assertFalse(statusRank8.gdpRankSatisfied)
        assertTrue(statusRank8.turnSatisfied)
        assertTrue(statusRank8.techSatisfied)
        assertTrue(statusRank8.tierCountSatisfied)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(73, completed, globalGdpRank = 8))
        assertFalse(ResearchSlotGate.isSlotUnlocked(3, 73, completed, globalGdpRank = 8))

        // Turn 73 with GDP Rank 7: MUST BE UNLOCKED
        val statusRank7 = ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = 7)
        assertTrue(statusRank7.isUnlocked, "Slot 3 MUST be unlocked for GDP Rank 7")
        assertTrue(statusRank7.gdpRankSatisfied)
        assertEquals(3, ResearchSlotGate.calculateUnlockedSlots(73, completed, globalGdpRank = 7))
        assertTrue(ResearchSlotGate.isSlotUnlocked(3, 73, completed, globalGdpRank = 7))

        // Turn 73 with GDP Rank 1..6: MUST BE UNLOCKED
        for (rank in 1..6) {
            val status = ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = rank)
            assertTrue(status.isUnlocked, "Slot 3 MUST be unlocked for GDP Rank $rank")
            assertEquals(3, ResearchSlotGate.calculateUnlockedSlots(73, completed, globalGdpRank = rank))
        }

        // Turn 73 with GDP Rank 9 and 10: MUST BE BLOCKED
        for (rank in 9..10) {
            val status = ResearchSlotGate.checkSlot3(73, completed, globalGdpRank = rank)
            assertFalse(status.isUnlocked, "Slot 3 MUST be blocked for GDP Rank $rank")
            assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(73, completed, globalGdpRank = rank))
        }
    }

    // =========================================================================
    // Area 3: Crash Program Circuit Breaker Boundary Dynamics
    // =========================================================================

    @Test
    fun `adversarial boundary - Circuit breaker exactly at 1 point 5 times cost threshold`() {
        // Monthly accelerated cost = $1,000,000.0
        // Threshold = 1.5 * $1,000,000.0 = $1,500,000.0
        val cost = 1_000_000.0

        // Strict inequality: money < 1.5 * cost
        // Just below ($1,499,999.99) -> TRIGGER
        assertTrue(CrashProgram.shouldTriggerCircuitBreaker(1_499_999.99, cost))

        // Exactly equal ($1,500,000.00) -> DO NOT TRIGGER
        assertFalse(CrashProgram.shouldTriggerCircuitBreaker(1_500_000.0, cost))

        // Just above ($1,500,000.01) -> DO NOT TRIGGER
        assertFalse(CrashProgram.shouldTriggerCircuitBreaker(1_500_000.01, cost))

        // Zero cost -> never triggers
        assertFalse(CrashProgram.shouldTriggerCircuitBreaker(100.0, 0.0))

        // Negative money -> triggers
        assertTrue(CrashProgram.shouldTriggerCircuitBreaker(-100.0, cost))
    }

    @Test
    fun `adversarial Crash Program - multi-project circuit breaker deactivation and state rollback`() {
        val manager = ResearchManager()
        // Unlock Slot 2 for testing dual accelerated projects
        manager.completedTechs.addAll(listOf(
            "tech_it_t2_cyber_command",
            "tech_mil_t1_jdam",
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_composite_armor",
            "tech_aero_t1_aegis_bmd"
        ))

        // Project 1: tech_mil_t1_c4i_tactical (base duration 6 mo, money $2.5B -> base mo cost $416.67M, acc cost $1.25B)
        // Project 2: tech_it_t1_gigabit_fiber (base duration 6 mo, money $2.5B -> base mo cost $416.67M, acc cost $1.25B)
        assertTrue(manager.startResearch("tech_mil_t1_c4i_tactical", turn = 37, isAccelerated = true))
        assertTrue(manager.startResearch("tech_it_t1_gigabit_fiber", turn = 37, isAccelerated = true))

        val proj1 = manager.getProject("tech_mil_t1_c4i_tactical")!!
        val proj2 = manager.getProject("tech_it_t1_gigabit_fiber")!!

        assertTrue(proj1.isAccelerated)
        assertTrue(proj2.isAccelerated)

        val baseMonthlyCost = (2_500_000_000.0 / 6.0) * 2.0 // ~$833.33M
        val totalAcceleratedMonthlyCost = baseMonthlyCost * 3.0 // ~$2.5B
        val circuitBreakerThreshold = 1.5 * totalAcceleratedMonthlyCost // ~$3.75B

        // Treasury has $3.0B (< $3.75B threshold)
        val treasuryCash = 3_000_000_000.0
        assertTrue(treasuryCash < circuitBreakerThreshold)

        val result = manager.tickMonth(turn = 37, treasuryMoney = treasuryCash)

        // Circuit breaker must fire
        assertTrue(result.circuitBreakerTriggered, "Circuit breaker must trigger when treasury < 1.5x combined accelerated cost")
        assertFalse(proj1.isAccelerated, "Project 1 acceleration must be deactivated")
        assertFalse(proj2.isAccelerated, "Project 2 acceleration must be deactivated")
        assertEquals(0, proj1.consecutiveAcceleratedMonths)
        assertEquals(0, proj2.consecutiveAcceleratedMonths)

        // Money deducted must revert to normal 1x base cost
        assertEquals(baseMonthlyCost, result.moneyCostSpent, 1e-4)
        assertEquals(0.0, result.stabilityPenalty, "Stability penalty must be 0 after deactivation")

        // Next tick with adequate treasury: verify standard execution without lingering crash flags
        val ampleTreasury = 50_000_000_000.0
        val resultTick2 = manager.tickMonth(turn = 38, treasuryMoney = ampleTreasury)
        assertFalse(resultTick2.circuitBreakerTriggered)
        assertEquals(baseMonthlyCost, resultTick2.moneyCostSpent, 1e-4)
    }

    // =========================================================================
    // Area 4: Extreme Nation Solvency (JPN 135% debt, RUS 95% debt over 24+ turns)
    // =========================================================================

    @Test
    fun `adversarial solvency - JPN 135 percent debt over 36 turns does not crash or produce NaN`() {
        val jpnState = NationStateFactory.createSimulationState("JPN")
        assertEquals(4_880_000_000_000.0, jpnState.gdp, 100.0)
        assertEquals(6_588_000_000_000.0, jpnState.debt, 100.0)
        assertEquals(1.35, jpnState.debt / jpnState.gdp, 0.001)

        val engine = IronMillenniumEngine(jpnState)

        val policy = PolicyControls(
            defenseShare = 0.20,
            infraShare = 0.25,
            rdShare = 0.25,
            socialShare = 0.30,
            targetDoctrine = TacticalDoctrine.MANEUVER,
            oilImportTarget = 150.0,
            steelImportTarget = 30.0
        )

        // Run 36 continuous turns (3 full years)
        for (turn in 1..36) {
            val snapshot = engine.step(policy)

            // Invariant checks
            assertNotNull(snapshot)
            assertTrue(snapshot.gdp > 0.0, "Turn $turn: JPN GDP must remain strictly positive")
            assertFalse(snapshot.gdp.isNaN(), "Turn $turn: JPN GDP is NaN")
            assertFalse(snapshot.gdp.isInfinite(), "Turn $turn: JPN GDP is Infinite")

            assertTrue(snapshot.debt >= 0.0, "Turn $turn: JPN Debt must remain non-negative")
            assertFalse(snapshot.debt.isNaN(), "Turn $turn: JPN Debt is NaN")

            assertTrue(snapshot.money >= 0.0, "Turn $turn: JPN Treasury money must never be negative (bankrupt): ${snapshot.money}")
            assertFalse(snapshot.money.isNaN(), "Turn $turn: JPN Treasury is NaN")

            assertTrue(snapshot.stability in 0.0..100.0, "Turn $turn: Stability bounded: ${snapshot.stability}")
            assertTrue(snapshot.publicOpinion in 0.0..100.0, "Turn $turn: Public opinion bounded: ${snapshot.publicOpinion}")
            assertFalse(snapshot.inflation.isNaN(), "Turn $turn: Inflation is NaN")
            assertFalse(snapshot.unemployment.isNaN(), "Turn $turn: Unemployment is NaN")
        }

        assertEquals(36, engine.history.size)
    }

    @Test
    fun `adversarial solvency - RUS 95 percent debt low initial treasury over 36 turns`() {
        val rusState = NationStateFactory.createSimulationState("RUS")
        assertEquals(260_000_000_000.0, rusState.gdp, 100.0)
        assertEquals(247_000_000_000.0, rusState.debt, 100.0)
        assertEquals(0.95, rusState.debt / rusState.gdp, 0.001)

        val engine = IronMillenniumEngine(rusState)

        val policy = PolicyControls(
            defenseShare = 0.30,
            infraShare = 0.20,
            rdShare = 0.20,
            socialShare = 0.30,
            targetDoctrine = TacticalDoctrine.FIREPOWER,
            oilImportTarget = 50.0,
            steelImportTarget = 20.0
        )

        // Run 36 continuous turns (3 full years)
        for (turn in 1..36) {
            val snapshot = engine.step(policy)

            assertNotNull(snapshot)
            assertTrue(snapshot.gdp > 0.0, "Turn $turn: RUS GDP must be positive")
            assertFalse(snapshot.gdp.isNaN(), "Turn $turn: RUS GDP is NaN")
            assertFalse(snapshot.gdp.isInfinite(), "Turn $turn: RUS GDP is Infinite")

            assertTrue(snapshot.debt >= 0.0, "Turn $turn: RUS Debt must be non-negative")
            assertFalse(snapshot.debt.isNaN(), "Turn $turn: RUS Debt is NaN")

            assertTrue(snapshot.money >= 0.0, "Turn $turn: RUS Treasury money must never be negative: ${snapshot.money}")
            assertFalse(snapshot.money.isNaN(), "Turn $turn: RUS Treasury is NaN")

            assertTrue(snapshot.stability in 0.0..100.0, "Turn $turn: Stability bounded: ${snapshot.stability}")
            assertTrue(snapshot.publicOpinion in 0.0..100.0, "Turn $turn: Public opinion bounded: ${snapshot.publicOpinion}")
            assertFalse(snapshot.inflation.isNaN(), "Turn $turn: Inflation is NaN")
            assertFalse(snapshot.unemployment.isNaN(), "Turn $turn: Unemployment is NaN")
        }

        assertEquals(36, engine.history.size)
    }

    @Test
    fun `adversarial stress - all 10 nations survive 48 turns under extreme austerity and defense loads`() {
        val nations = listOf("USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA", "KOR")

        for (iso in nations) {
            val state = NationStateFactory.createSimulationState(iso)
            val engine = IronMillenniumEngine(state)

            // Heavy defense allocation policy
            val policy = PolicyControls(
                defenseShare = 0.45,
                infraShare = 0.15,
                rdShare = 0.20,
                socialShare = 0.20,
                targetDoctrine = TacticalDoctrine.DEEP_DEFENSE,
                oilImportTarget = 150.0,
                steelImportTarget = 40.0
            )

            for (turn in 1..48) {
                val snap = engine.step(policy)
                assertFalse(snap.gdp.isNaN(), "$iso Turn $turn: GDP is NaN")
                assertFalse(snap.debt.isNaN(), "$iso Turn $turn: Debt is NaN")
                assertFalse(snap.money.isNaN(), "$iso Turn $turn: Money is NaN")
                assertTrue(snap.money >= 0.0, "$iso Turn $turn: Money is negative")
                assertTrue(snap.gdp > 0.0, "$iso Turn $turn: GDP non-positive")
            }
        }
    }
}
