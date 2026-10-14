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

        for (node in TechCatalog.ALL_NODES.values) {
            assertTrue(node.costMoneyUsd > 0, "${node.id} must have positive money cost")
            assertTrue(node.baseDurationMonths in 4..24, "${node.id} duration must be between 4 and 24 months")
            assertTrue(node.nameKo.isNotBlank() && node.nameEn.isNotBlank(), "${node.id} must have Korean and English names")
        }
    }

    @Test
    fun `test DAG acyclicity validation succeeds on canonical tree`() {
        assertDoesNotThrow {
            tree.validateAcyclicity()
        }
    }

    @Test
    fun `every catalog node is researchable exactly when its direct prerequisites are complete`() {
        for (node in TechCatalog.ALL_NODES.values) {
            assertEquals(node.prerequisites.isEmpty(), tree.canResearch(node.id, emptySet()), "${node.id} with nothing completed")
            assertTrue(tree.canResearch(node.id, node.prerequisites.toSet()), "${node.id} with its prerequisites completed")
        }
    }

    private fun node(id: String, tier: TechTier = TechTier.TIER_1, prerequisites: List<String> = emptyList()) = TechNode(
        id = id, discipline = Discipline.MIL, tier = tier, nameKo = id, nameEn = id, description = id,
        prerequisites = prerequisites, costs = TechCosts(100L), baseDurationMonths = 1
    )

    @Test
    fun `test DAG validation detects and rejects cycle`() {
        // Each graph maps to the ids on its cycle; the error must name one of them.
        val graphs = mapOf(
            listOf(node("node_a", prerequisites = listOf("node_c")), node("node_b", prerequisites = listOf("node_a")), node("node_c", prerequisites = listOf("node_b"))) to
                listOf("node_a", "node_b", "node_c"),
            listOf(node("node_self", prerequisites = listOf("node_self"))) to listOf("node_self"),
            listOf(
                node("node_a"), node("node_b", TechTier.TIER_2, listOf("node_a")),
                node("node_c", prerequisites = listOf("node_e")), node("node_d", TechTier.TIER_2, listOf("node_c")), node("node_e", TechTier.TIER_3, listOf("node_d"))
            ) to listOf("node_c", "node_d", "node_e")
        )
        for ((nodes, cycle) in graphs) {
            val ex = assertThrows<IllegalStateException>("$cycle") { TechTree(nodes.associateBy { it.id }) }
            assertTrue(ex.message!!.contains("Cycle detected"), "$cycle: ${ex.message}")
            assertTrue(cycle.any { ex.message!!.contains(it) }, "error must name a node on $cycle: ${ex.message}")
        }
    }

    @Test
    fun `wide and deep multi-prerequisite chain unlocks only when every branch is complete`() {
        val roots = (1..5).map { node("root_$it") }
        val nodes = roots + listOf(
            node("mid_1", TechTier.TIER_2, listOf("root_1", "root_2", "root_3")),
            node("mid_2", TechTier.TIER_2, listOf("root_3", "root_4", "root_5")),
            node("apex", TechTier.TIER_3, listOf("mid_1", "mid_2"))
        )
        val customTree = TechTree(nodes.associateBy { it.id })

        val completed = mutableSetOf("root_1", "root_2", "root_3")
        assertTrue(customTree.canResearch("mid_1", completed))
        assertFalse(customTree.canResearch("mid_2", completed))
        completed.add("mid_1")
        assertFalse(customTree.canResearch("apex", completed))
        completed.addAll(listOf("root_4", "root_5"))
        assertTrue(customTree.canResearch("mid_2", completed))
        completed.add("mid_2")
        assertTrue(customTree.canResearch("apex", completed))

        assertEquals(setOf("mid_1", "mid_2", "root_1", "root_2", "root_3", "root_4", "root_5"), customTree.getAllPrerequisitesRecursive("apex"))
    }

    @Test
    fun `unknown and blank ids are rejected without throwing`() {
        for (id in listOf("NON_EXISTENT_TECH_XYZ", "", "   ")) assertFalse(tree.canResearch(id, emptySet()), "'$id'")
        assertNull(tree.getNode("DOES_NOT_EXIST"))
        assertNull(tree.getNode(""))
        assertTrue(tree.getAllPrerequisitesRecursive("UNKNOWN_NODE").isEmpty())
        assertTrue(tree.getDirectDependents("UNKNOWN_NODE").isEmpty())

        val emptyTree = TechTree(emptyMap())
        assertDoesNotThrow { emptyTree.validateAcyclicity() }
        assertTrue(emptyTree.getAvailableNodes(emptySet()).isEmpty())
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
