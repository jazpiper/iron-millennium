package com.ironmillennium.core.engine.tech

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.assertThrows

class TechTreeTest {

    private val tree = TechTree()

    @Test
    fun `test all 44 canonical tech nodes exist in catalog`() {
        assertEquals(44, TechCatalog.ALL_NODES.size, "Catalog must contain exactly 44 tech nodes")

        val t1Nodes = TechCatalog.getNodesByTier(TechTier.TIER_1)
        val t2Nodes = TechCatalog.getNodesByTier(TechTier.TIER_2)
        val t3Nodes = TechCatalog.getNodesByTier(TechTier.TIER_3)
        val t4Nodes = TechCatalog.getNodesByTier(TechTier.TIER_4)

        assertEquals(12, t1Nodes.size, "Tier 1 must have 12 nodes")
        assertEquals(12, t2Nodes.size, "Tier 2 must have 12 nodes")
        assertEquals(12, t3Nodes.size, "Tier 3 must have 12 nodes")
        assertEquals(8, t4Nodes.size, "Tier 4 must have 8 nodes")

        val milNodes = TechCatalog.getNodesByDiscipline(Discipline.MIL)
        val itNodes = TechCatalog.getNodesByDiscipline(Discipline.IT)
        val matNodes = TechCatalog.getNodesByDiscipline(Discipline.MAT)
        val aeroNodes = TechCatalog.getNodesByDiscipline(Discipline.AERO)

        assertEquals(11, milNodes.size, "MIL discipline must have 11 nodes")
        assertEquals(11, itNodes.size, "IT discipline must have 11 nodes")
        assertEquals(11, matNodes.size, "MAT discipline must have 11 nodes")
        assertEquals(11, aeroNodes.size, "AERO discipline must have 11 nodes")
    }

    @Test
    fun `test DAG acyclicity validation succeeds on canonical tree`() {
        assertDoesNotThrow {
            tree.validateAcyclicity()
        }
    }

    @Test
    fun `test DAG validation detects and rejects cycle`() {
        // Construct a synthetic cyclic graph: A -> B -> C -> A
        val cyclicNodes = mapOf(
            "node_a" to TechNode(
                id = "node_a", discipline = Discipline.MIL, tier = TechTier.TIER_1,
                nameKo = "A", nameEn = "A", description = "A",
                prerequisites = listOf("node_c"),
                costs = TechCosts(100L), baseDurationMonths = 1
            ),
            "node_b" to TechNode(
                id = "node_b", discipline = Discipline.MIL, tier = TechTier.TIER_1,
                nameKo = "B", nameEn = "B", description = "B",
                prerequisites = listOf("node_a"),
                costs = TechCosts(100L), baseDurationMonths = 1
            ),
            "node_c" to TechNode(
                id = "node_c", discipline = Discipline.MIL, tier = TechTier.TIER_1,
                nameKo = "C", nameEn = "C", description = "C",
                prerequisites = listOf("node_b"),
                costs = TechCosts(100L), baseDurationMonths = 1
            )
        )

        val ex = assertThrows<IllegalStateException> {
            TechTree(cyclicNodes)
        }
        assertTrue(ex.message!!.contains("Cycle detected"), "Should report cycle detection: ${ex.message}")
    }

    @Test
    fun `test DAG validation detects missing prerequisite`() {
        val brokenNodes = mapOf(
            "node_valid" to TechNode(
                id = "node_valid", discipline = Discipline.MIL, tier = TechTier.TIER_1,
                nameKo = "V", nameEn = "V", description = "V",
                prerequisites = listOf("missing_prereq_id"),
                costs = TechCosts(100L), baseDurationMonths = 1
            )
        )

        val ex = assertThrows<IllegalStateException> {
            TechTree(brokenNodes)
        }
        assertTrue(ex.message!!.contains("missing prerequisite"), "Should report missing prerequisite: ${ex.message}")
    }

    @Test
    fun `test canResearch prerequisite checks`() {
        val completed = mutableSetOf<String>()

        // Tier 1 nodes have no prereqs and should be researchable immediately
        assertTrue(tree.canResearch("tech_mil_t1_jdam", completed))
        assertTrue(tree.canResearch("tech_it_t1_gigabit_fiber", completed))
        assertTrue(tree.canResearch("tech_mat_t1_composite_armor", completed))
        assertTrue(tree.canResearch("tech_aero_t1_aegis_bmd", completed))

        // Tier 2 APS armor requires both composite armor and aegis bmd (E7)
        assertFalse(tree.canResearch("tech_mil_t2_aps_armor", completed))

        // Complete only one prerequisite
        completed.add("tech_mat_t1_composite_armor")
        assertFalse(tree.canResearch("tech_mil_t2_aps_armor", completed))

        // Complete both prerequisites
        completed.add("tech_aero_t1_aegis_bmd")
        assertTrue(tree.canResearch("tech_mil_t2_aps_armor", completed))

        // Once completed, cannot be researched again
        completed.add("tech_mil_t2_aps_armor")
        assertFalse(tree.canResearch("tech_mil_t2_aps_armor", completed))

        // Non-existent tech returns false
        assertFalse(tree.canResearch("tech_unknown_404", completed))
    }

    @Test
    fun `test getAvailableNodes progression`() {
        val completed = mutableSetOf<String>()

        // Initially, exactly the 12 Tier 1 nodes are available
        val initialAvailable = tree.getAvailableNodes(completed)
        assertEquals(12, initialAvailable.size)
        assertTrue(initialAvailable.all { it.tier == TechTier.TIER_1 })

        // Complete all 12 Tier 1 nodes
        val t1Ids = initialAvailable.map { it.id }.toSet()
        completed.addAll(t1Ids)

        val act2Available = tree.getAvailableNodes(completed)
        // All Tier 2 nodes whose prereqs are solely Tier 1 should now be available
        assertTrue(act2Available.any { it.id == "tech_mil_t2_aps_armor" })
        assertTrue(act2Available.any { it.id == "tech_it_t2_cyber_command" })
        assertTrue(act2Available.any { it.id == "tech_aero_t2_stealth_airframe" })

        // When all 44 nodes are completed, no available nodes remain (E10)
        val allIds = TechCatalog.ALL_NODES.keys
        val noneAvailable = tree.getAvailableNodes(allIds)
        assertTrue(noneAvailable.isEmpty(), "No available nodes should remain when all 44 are completed")
    }

    @Test
    fun `test cross-discipline Tier 4 prerequisite chain`() {
        // Hypersonic glide requires tech_mil_t3_hypersonic_concept and tech_mat_t3_uhtc_ceramics (E8)
        val hgvNode = tree.getNode("tech_aero_t4_hypersonic_glide")
        assertNotNull(hgvNode)
        assertEquals(listOf("tech_mil_t3_hypersonic_concept", "tech_mat_t3_uhtc_ceramics"), hgvNode!!.prerequisites)

        val completed = mutableSetOf<String>()
        assertFalse(tree.canResearch("tech_aero_t4_hypersonic_glide", completed))

        completed.add("tech_mil_t3_hypersonic_concept")
        assertFalse(tree.canResearch("tech_aero_t4_hypersonic_glide", completed))

        completed.add("tech_mat_t3_uhtc_ceramics")
        assertTrue(tree.canResearch("tech_aero_t4_hypersonic_glide", completed))

        val allPrereqs = tree.getAllPrerequisitesRecursive("tech_aero_t4_hypersonic_glide")
        assertTrue(allPrereqs.contains("tech_mat_t2_high_temp_alloy"))
        assertTrue(allPrereqs.contains("tech_mat_t1_composite_armor"))
        assertTrue(allPrereqs.contains("tech_aero_t2_stealth_airframe"))
        assertTrue(allPrereqs.contains("tech_mat_t1_ram_coating"))
    }

    @Test
    fun `test direct dependents query`() {
        val dependentsOfFiber = tree.getDirectDependents("tech_it_t1_gigabit_fiber")
        val dependentIds = dependentsOfFiber.map { it.id }.toSet()
        assertTrue(dependentIds.contains("tech_it_t2_4g_lte"))
        assertTrue(dependentIds.contains("tech_it_t2_cyber_command"))
    }
}
