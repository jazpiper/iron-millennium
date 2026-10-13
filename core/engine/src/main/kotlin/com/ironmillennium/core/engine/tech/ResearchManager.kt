package com.ironmillennium.core.engine.tech

import java.util.EnumMap
import java.util.Random

/**
 * State of an active technology research project in progress.
 * Progress is advanced only by [ResearchManager]; acceleration fields stay publicly writable because
 * app/Main.kt toggles them directly (prefer [ResearchManager.setAccelerated]).
 */
class ActiveResearchProject(
    val techId: String,
    progressMonths: Double = 0.0,
    var isAccelerated: Boolean = false,
    var consecutiveAcceleratedMonths: Int = 0
) {
    var progressMonths: Double = progressMonths
        internal set
}

/**
 * Monthly execution report returned by [ResearchManager.tickMonth].
 */
data class ResearchTickResult(
    val completedTechIds: List<String>,
    val moneyCostSpent: Double,
    val electronicsSpent: Double,
    val rareEarthSpent: Double,
    val steelSpent: Double,
    val stabilityPenalty: Double,
    val crowdingOutDrag: Double,
    val circuitBreakerTriggered: Boolean,
    val burnoutFailures: List<String>,
    val activeSlotsCount: Int,
    val maxSlotsAvailable: Int,
    /** Repeatable research levels finished this month (not part of [completedTechIds]). */
    val completedRepeatables: List<Discipline> = emptyList()
)

/**
 * Full lifecycle research manager engine for Iron Millennium.
 *
 * Enforces:
 * - Anti-snowballing research slot unlock gates (Slots 1, 2, 3)
 * - Crash Program acceleration dynamics (300% treasury, 200% resources, diminishing speed)
 * - Social burnout and progress loss
 * - Emergency circuit breaker
 * - DAG prerequisite checks and completions
 */
class ResearchManager(
    val tree: TechTree = TechTree(),
    initialCompletedTechs: Set<String> = emptySet()
) {

    private val completed: MutableSet<String> = initialCompletedTechs.toMutableSet()
    private val projects: MutableMap<String, ActiveResearchProject> = mutableMapOf()
    private val repeatLevels: MutableMap<Discipline, Int> = EnumMap(Discipline::class.java)
    private var cachedModifiers: AggregatedTechModifiers? = null

    val completedTechs: Set<String> get() = completed
    val activeProjects: Map<String, ActiveResearchProject> get() = projects

    /** Completed repeatable research levels per discipline (absent = 0). */
    val repeatableLevels: Map<Discipline, Int> get() = repeatLevels

    /** Aggregated modifiers of all completed techs and repeatable levels, recomputed only when one completes. */
    fun aggregatedModifiers(): AggregatedTechModifiers =
        cachedModifiers ?: TechModifierPipeline.aggregateModifiers(completed, tree.nodes, repeatLevels).also { cachedModifiers = it }

    val highestTier: TechTier get() = aggregatedModifiers().highestTier

    fun repeatableLevel(discipline: Discipline): Int = repeatLevels[discipline] ?: 0

    /** The node a repeatable track would research next (its current level + 1). */
    fun nextRepeatableNode(discipline: Discipline): TechNode =
        RepeatableResearch.nodeFor(discipline, repeatableLevel(discipline) + 1, tree.nodes)

    fun isRepeatableUnlocked(discipline: Discipline, turn: Int): Boolean =
        RepeatableResearch.isUnlocked(discipline, completed, turn, tree.nodes)

    /** Catalog node, or the next-level node of a repeatable track for its synthetic id. */
    fun projectNode(techId: String): TechNode? =
        tree.getNode(techId) ?: RepeatableResearch.disciplineOf(techId)?.let { nextRepeatableNode(it) }

    /**
     * Attempts to start researching a technology node.
     *
     * @return true if research started successfully; false if blocked by prerequisites, slots, era gate, or state.
     */
    fun startResearch(
        techId: String,
        turn: Int,
        globalGdpRank: Int = 1,
        isAccelerated: Boolean = false
    ): Boolean {
        if (projects.containsKey(techId)) return false
        val repeatable = RepeatableResearch.disciplineOf(techId)
        if (repeatable != null) {
            if (!isRepeatableUnlocked(repeatable, turn)) return false
        } else {
            val node = tree.nodes[techId] ?: return false
            if (turn < node.tier.turnsRange.first) return false
            if (completed.contains(techId)) return false
            if (!tree.canResearch(techId, completed)) return false
        }

        val maxSlots = getMaxSlots(turn, globalGdpRank)
        if (projects.size >= maxSlots) return false

        projects[techId] = ActiveResearchProject(
            techId = techId,
            progressMonths = 0.0,
            isAccelerated = isAccelerated,
            consecutiveAcceleratedMonths = 0
        )
        return true
    }

    /**
     * Cancels an ongoing research project without refunding past expenses.
     */
    fun cancelResearch(techId: String): Boolean {
        return projects.remove(techId) != null
    }

    /**
     * Sets or unsets Crash Program acceleration on an active research project.
     */
    fun setAccelerated(techId: String, accelerated: Boolean): Boolean {
        val project = projects[techId] ?: return false
        if (project.isAccelerated != accelerated) {
            project.isAccelerated = accelerated
            if (!accelerated) {
                project.consecutiveAcceleratedMonths = 0
            }
        }
        return true
    }

    fun getMaxSlots(turn: Int, globalGdpRank: Int = 1): Int {
        return ResearchSlotGate.calculateUnlockedSlots(turn, completed, globalGdpRank, tree.nodes)
    }

    fun getProject(techId: String): ActiveResearchProject? = projects[techId]

    fun getProgressPercent(techId: String): Double {
        val p = projects[techId] ?: return 0.0
        val node = projectNode(techId) ?: return 0.0
        return (p.progressMonths / node.baseDurationMonths * 100.0).coerceIn(0.0, 100.0)
    }

    /** Independent deep copy (completed set, repeatable levels, in-flight projects), e.g. for save/load round-trips. */
    fun deepCopy(): ResearchManager {
        val copy = ResearchManager(tree, completed)
        copy.repeatLevels.putAll(repeatLevels)
        for ((id, p) in projects) {
            copy.projects[id] = ActiveResearchProject(id, p.progressMonths, p.isAccelerated, p.consecutiveAcceleratedMonths)
        }
        return copy
    }

    /**
     * Advances research simulation by 1 monthly tick.
     *
     * @param turn Current game turn (1..120)
     * @param treasuryMoney Current national treasury money balance (USD)
     * @param globalGdpRank Current global GDP ranking (1..10)
     * @param rngRolls Optional map of techId to deterministic burnout roll in [0.0, 1.0) for unit tests
     * @param random Burnout RNG; defaults to a stream seeded from [turn] so ticks are reproducible
     * @param speedMultiplier Progress multiplier (e.g. rare-earth shortage penalty), applied after bonuses
     */
    fun tickMonth(
        turn: Int,
        treasuryMoney: Double,
        globalGdpRank: Int = 1,
        rngRolls: Map<String, Double>? = null,
        random: Random = Random(DEFAULT_BURNOUT_SEED + turn),
        speedMultiplier: Double = 1.0
    ): ResearchTickResult {
        val maxSlots = getMaxSlots(turn, globalGdpRank)

        // 1. Calculate accelerated monthly cost and check emergency circuit breaker
        var totalAcceleratedMonthlyCost = 0.0
        for (project in projects.values) {
            if (project.isAccelerated) {
                val node = projectNode(project.techId)
                if (node != null) {
                    val baseCost = node.costMoneyUsd.toDouble() / node.baseDurationMonths
                    totalAcceleratedMonthlyCost += baseCost * CrashProgram.TREASURY_COST_SURGE_MULTIPLIER
                }
            }
        }

        var circuitBreakerFired = false
        if (CrashProgram.shouldTriggerCircuitBreaker(treasuryMoney, totalAcceleratedMonthlyCost)) {
            circuitBreakerFired = true
            // Immediately force-cancel acceleration across all active projects and revert to 1x normal speed
            for (project in projects.values) {
                project.isAccelerated = false
                project.consecutiveAcceleratedMonths = 0
            }
        }

        // 2. Compute expenses and penalties
        var moneySpent = 0.0
        var elecSpent = 0.0
        var rareSpent = 0.0
        var steelSpent = 0.0

        for (project in projects.values) {
            val node = projectNode(project.techId) ?: continue
            val moneyMult = if (project.isAccelerated) CrashProgram.TREASURY_COST_SURGE_MULTIPLIER else 1.0
            val resMult = if (project.isAccelerated) CrashProgram.RESOURCE_COST_SURGE_MULTIPLIER else 1.0

            moneySpent += (node.costMoneyUsd.toDouble() / node.baseDurationMonths) * moneyMult
            elecSpent += (node.costElectronics.toDouble() / node.baseDurationMonths) * resMult
            rareSpent += (node.costRareEarth.toDouble() / node.baseDurationMonths) * resMult
            steelSpent += (node.costSteel.toDouble() / node.baseDurationMonths) * resMult
        }

        val acceleratedProjects = projects.values.filter { it.isAccelerated }
        val stabilityPenalty = acceleratedProjects.size * CrashProgram.STABILITY_DECAY_PER_PROJECT
        val maxConsecutiveMonths = acceleratedProjects.maxOfOrNull { it.consecutiveAcceleratedMonths + 1 } ?: 0
        val crowdingOutDrag = CrashProgram.calculateCrowdingOutDrag(acceleratedProjects.size, maxConsecutiveMonths)

        // 3. Advance progress and handle burnout failure
        val completedThisMonth = mutableListOf<String>()
        val repeatablesThisMonth = mutableListOf<Discipline>()
        val burnoutFailures = mutableListOf<String>()

        val generalSpeedBonus = aggregatedModifiers().techResearchSpeedBonus

        val iterator = projects.values.iterator()
        while (iterator.hasNext()) {
            val project = iterator.next()
            val node = projectNode(project.techId) ?: continue

            var speedBonus = 0.0
            if (project.isAccelerated) {
                project.consecutiveAcceleratedMonths += 1
                val m = project.consecutiveAcceleratedMonths

                // Burnout failure check at month >= 3
                if (m >= 3) {
                    val roll = rngRolls?.get(project.techId) ?: random.nextDouble()
                    if (CrashProgram.isBurnoutFailure(m, roll)) {
                        project.progressMonths = CrashProgram.applyBurnoutProgressLoss(project.progressMonths)
                        burnoutFailures.add(project.techId)
                    }
                }

                speedBonus = CrashProgram.calculateSpeedBonus(m)
            } else {
                project.consecutiveAcceleratedMonths = 0
            }

            val progressDelta = 1.0 * (1.0 + speedBonus + generalSpeedBonus) * speedMultiplier
            project.progressMonths += progressDelta

            if (project.progressMonths >= node.baseDurationMonths) {
                val repeatable = RepeatableResearch.disciplineOf(project.techId)
                if (repeatable != null) {
                    repeatLevels[repeatable] = repeatableLevel(repeatable) + 1
                    repeatablesThisMonth.add(repeatable)
                } else {
                    completedThisMonth.add(project.techId)
                    completed.add(project.techId)
                }
                cachedModifiers = null
                iterator.remove()
            }
        }

        return ResearchTickResult(
            completedTechIds = completedThisMonth,
            moneyCostSpent = moneySpent,
            electronicsSpent = elecSpent,
            rareEarthSpent = rareSpent,
            steelSpent = steelSpent,
            stabilityPenalty = stabilityPenalty,
            crowdingOutDrag = crowdingOutDrag,
            circuitBreakerTriggered = circuitBreakerFired,
            burnoutFailures = burnoutFailures,
            activeSlotsCount = projects.size,
            maxSlotsAvailable = maxSlots,
            completedRepeatables = repeatablesThisMonth
        )
    }

    companion object {
        const val DEFAULT_BURNOUT_SEED = 0x7EC4L

        /** Rebuilds a manager from persisted state (save/load); in-flight projects are adopted as given. */
        fun restore(
            completedTechs: Set<String>,
            activeProjects: List<ActiveResearchProject>,
            tree: TechTree = TechTree(),
            repeatableLevels: Map<Discipline, Int> = emptyMap()
        ): ResearchManager = ResearchManager(tree, completedTechs).also { manager ->
            activeProjects.forEach { manager.projects[it.techId] = it }
            repeatableLevels.filterValues { it > 0 }.forEach { (d, level) -> manager.repeatLevels[d] = level }
        }
    }
}
