package com.ironmillennium.core.engine.tech

import java.util.Random

/**
 * State of an active technology research project in progress.
 */
data class ActiveResearchProject(
    val techId: String,
    var progressMonths: Double = 0.0,
    var isAccelerated: Boolean = false,
    var consecutiveAcceleratedMonths: Int = 0
)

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
    val maxSlotsAvailable: Int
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

    val completedTechs: MutableSet<String> = initialCompletedTechs.toMutableSet()
    val activeProjects: MutableMap<String, ActiveResearchProject> = mutableMapOf()

    /**
     * Attempts to start researching a technology node.
     *
     * @return true if research started successfully; false if blocked by prerequisites, slots, or state.
     */
    fun startResearch(
        techId: String,
        turn: Int,
        globalGdpRank: Int = 1,
        isAccelerated: Boolean = false
    ): Boolean {
        if (!tree.nodes.containsKey(techId)) return false
        if (completedTechs.contains(techId)) return false
        if (activeProjects.containsKey(techId)) return false
        if (!tree.canResearch(techId, completedTechs)) return false

        val maxSlots = getMaxSlots(turn, globalGdpRank)
        if (activeProjects.size >= maxSlots) return false

        activeProjects[techId] = ActiveResearchProject(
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
        return activeProjects.remove(techId) != null
    }

    /**
     * Sets or unsets Crash Program acceleration on an active research project.
     */
    fun setAccelerated(techId: String, accelerated: Boolean): Boolean {
        val project = activeProjects[techId] ?: return false
        if (project.isAccelerated != accelerated) {
            project.isAccelerated = accelerated
            if (!accelerated) {
                project.consecutiveAcceleratedMonths = 0
            }
        }
        return true
    }

    fun getMaxSlots(turn: Int, globalGdpRank: Int = 1): Int {
        return ResearchSlotGate.calculateUnlockedSlots(turn, completedTechs, globalGdpRank, tree.nodes)
    }

    fun getProject(techId: String): ActiveResearchProject? = activeProjects[techId]

    fun getProgressPercent(techId: String): Double {
        val p = activeProjects[techId] ?: return 0.0
        val node = tree.getNode(techId) ?: return 0.0
        return (p.progressMonths / node.baseDurationMonths * 100.0).coerceIn(0.0, 100.0)
    }

    /**
     * Advances research simulation by 1 monthly tick.
     *
     * @param turn Current game turn (1..120)
     * @param treasuryMoney Current national treasury money balance (USD)
     * @param globalGdpRank Current global GDP ranking (1..10)
     * @param rngRolls Optional map of techId to deterministic burnout roll in [0.0, 1.0) for unit tests
     * @param random Random generator used if rngRolls does not contain the techId
     */
    fun tickMonth(
        turn: Int,
        treasuryMoney: Double,
        globalGdpRank: Int = 1,
        rngRolls: Map<String, Double>? = null,
        random: Random = Random()
    ): ResearchTickResult {
        val maxSlots = getMaxSlots(turn, globalGdpRank)

        // 1. Calculate accelerated monthly cost and check emergency circuit breaker
        var totalAcceleratedMonthlyCost = 0.0
        for (project in activeProjects.values) {
            if (project.isAccelerated) {
                val node = tree.getNode(project.techId)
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
            for (project in activeProjects.values) {
                project.isAccelerated = false
                project.consecutiveAcceleratedMonths = 0
            }
        }

        // 2. Compute expenses and penalties
        var moneySpent = 0.0
        var elecSpent = 0.0
        var rareSpent = 0.0
        var steelSpent = 0.0

        for (project in activeProjects.values) {
            val node = tree.getNode(project.techId) ?: continue
            val moneyMult = if (project.isAccelerated) CrashProgram.TREASURY_COST_SURGE_MULTIPLIER else 1.0
            val resMult = if (project.isAccelerated) CrashProgram.RESOURCE_COST_SURGE_MULTIPLIER else 1.0

            moneySpent += (node.costMoneyUsd.toDouble() / node.baseDurationMonths) * moneyMult
            elecSpent += (node.costElectronics.toDouble() / node.baseDurationMonths) * resMult
            rareSpent += (node.costRareEarth.toDouble() / node.baseDurationMonths) * resMult
            steelSpent += (node.costSteel.toDouble() / node.baseDurationMonths) * resMult
        }

        val acceleratedProjects = activeProjects.values.filter { it.isAccelerated }
        val stabilityPenalty = acceleratedProjects.size * CrashProgram.STABILITY_DECAY_PER_PROJECT
        val maxConsecutiveMonths = acceleratedProjects.maxOfOrNull { it.consecutiveAcceleratedMonths + 1 } ?: 0
        val crowdingOutDrag = CrashProgram.calculateCrowdingOutDrag(acceleratedProjects.size, maxConsecutiveMonths)

        // 3. Advance progress and handle burnout failure
        val completedThisMonth = mutableListOf<String>()
        val burnoutFailures = mutableListOf<String>()

        val aggregatedModifiers = TechModifierPipeline.aggregateModifiers(completedTechs, tree.nodes)
        val generalSpeedBonus = aggregatedModifiers.techResearchSpeedBonus

        val iterator = activeProjects.values.iterator()
        while (iterator.hasNext()) {
            val project = iterator.next()
            val node = tree.getNode(project.techId) ?: continue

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

            val progressDelta = 1.0 * (1.0 + speedBonus + generalSpeedBonus)
            project.progressMonths += progressDelta

            if (project.progressMonths >= node.baseDurationMonths) {
                completedThisMonth.add(project.techId)
                completedTechs.add(project.techId)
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
            activeSlotsCount = activeProjects.size,
            maxSlotsAvailable = maxSlots
        )
    }
}
