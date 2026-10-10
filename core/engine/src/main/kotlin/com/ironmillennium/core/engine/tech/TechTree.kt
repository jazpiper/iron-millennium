package com.ironmillennium.core.engine.tech

/**
 * Directed Acyclic Graph (DAG) manager for the Iron Millennium Technology Tree.
 */
class TechTree(
    val nodes: Map<String, TechNode> = TechCatalog.ALL_NODES
) {

    init {
        validateAcyclicity()
    }

    /**
     * Validates that all prerequisites exist and the graph contains zero directed cycles.
     * Throws [IllegalStateException] if a prerequisite is missing or a cycle is detected.
     */
    fun validateAcyclicity() {
        // 1. Validate that all prerequisites exist in the node set
        for (node in nodes.values) {
            for (prereqId in node.prerequisites) {
                if (!nodes.containsKey(prereqId)) {
                    throw IllegalStateException("Tech '${node.id}' references missing prerequisite '$prereqId'")
                }
            }
        }

        // 2. Validate acyclicity using Kahn's algorithm (in-degree reduction)
        val inDegree = mutableMapOf<String, Int>()
        val dependents = mutableMapOf<String, MutableList<String>>()

        for (id in nodes.keys) {
            inDegree[id] = 0
            dependents[id] = mutableListOf()
        }

        for (node in nodes.values) {
            inDegree[node.id] = node.prerequisites.size
            for (prereqId in node.prerequisites) {
                dependents[prereqId]?.add(node.id)
            }
        }

        val queue = ArrayDeque<String>()
        for ((id, degree) in inDegree) {
            if (degree == 0) {
                queue.add(id)
            }
        }

        var visitedCount = 0
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            visitedCount++

            for (dep in dependents[current] ?: emptyList()) {
                val updatedDegree = (inDegree[dep] ?: 1) - 1
                inDegree[dep] = updatedDegree
                if (updatedDegree == 0) {
                    queue.add(dep)
                }
            }
        }

        if (visitedCount < nodes.size) {
            val unvisited = inDegree.filter { it.value > 0 }.keys
            throw IllegalStateException("Cycle detected in TechTree DAG! Unresolved nodes: $unvisited")
        }
    }

    /**
     * Checks if a specific technology node is eligible to be researched given the set of completed technologies.
     *
     * Returns true if:
     * - The tech exists in the tree
     * - The tech has NOT already been completed
     * - All prerequisites are present in [completedTechs]
     */
    fun canResearch(techId: String, completedTechs: Set<String>): Boolean {
        val node = nodes[techId] ?: return false
        if (completedTechs.contains(techId)) return false
        return node.prerequisites.all { completedTechs.contains(it) }
    }

    /**
     * Returns all technology nodes that are currently eligible for research.
     * Ordered deterministically by Tier, Discipline, and ID.
     */
    fun getAvailableNodes(completedTechs: Set<String>): List<TechNode> {
        return nodes.values
            .filter { canResearch(it.id, completedTechs) }
            .sortedWith(compareBy({ it.tier.level }, { it.discipline.name }, { it.id }))
    }

    /**
     * Returns all direct and indirect prerequisites for a given tech.
     */
    fun getAllPrerequisitesRecursive(techId: String): Set<String> {
        val result = mutableSetOf<String>()
        fun dfs(id: String) {
            val node = nodes[id] ?: return
            for (p in node.prerequisites) {
                if (result.add(p)) {
                    dfs(p)
                }
            }
        }
        dfs(techId)
        return result
    }

    /**
     * Returns all immediate child nodes that directly depend on [techId].
     */
    fun getDirectDependents(techId: String): List<TechNode> {
        return nodes.values.filter { it.prerequisites.contains(techId) }
    }

    fun getNode(techId: String): TechNode? = nodes[techId]
}
