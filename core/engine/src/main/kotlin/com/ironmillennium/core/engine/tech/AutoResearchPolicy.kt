package com.ironmillennium.core.engine.tech

/**
 * Deterministic fallback research picker used while the player has no active project,
 * so headless playthroughs still climb the tech tiers.
 *
 * Focus field = the discipline holding the largest share of completed techs (ties: enum order).
 * Within the focus field (or all fields if it has nothing startable) it takes the highest
 * era-unlocked tier, then the cheapest node, then the lowest id.
 */
object AutoResearchPolicy {

    /** Minimum policy R&D budget share for auto-research to start projects (legacy tier-up threshold). */
    const val MIN_RD_SHARE = 0.15

    fun pickNext(manager: ResearchManager, turn: Int): TechNode? {
        val startable = manager.tree.getAvailableNodes(manager.completedTechs)
            .filter { turn >= it.tier.turnsRange.first && !manager.activeProjects.containsKey(it.id) }
        if (startable.isEmpty()) return null

        val focus = focusDiscipline(manager)
        val pool = startable.filter { it.discipline == focus }.ifEmpty { startable }
        val topTier = pool.maxOf { it.tier.level }
        return pool.filter { it.tier.level == topTier }
            .minWithOrNull(compareBy<TechNode>({ it.costMoneyUsd }, { it.id }))
    }

    fun focusDiscipline(manager: ResearchManager): Discipline {
        val counts = manager.completedTechs.mapNotNull { manager.tree.getNode(it)?.discipline }
            .groupingBy { it }.eachCount()
        return Discipline.values().maxWithOrNull(
            compareBy<Discipline>({ counts[it] ?: 0 }, { -it.ordinal })
        ) ?: Discipline.MIL
    }
}
