package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.project.CanonicalNationalProject
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.ui.model.NationalProjectState
import kotlin.math.max
import kotlin.math.min

enum class ProjectStartResult { STARTED, UNKNOWN_PROJECT, CAP_REACHED, TIER_TOO_LOW, INSUFFICIENT_FUNDS, ALREADY_ACTIVE, ALREADY_COMPLETED }

/**
 * Multi-year national projects: catalog projects and free-command conversions share one concurrency cap and
 * funds check. Holds no reference to the engine; every call receives the live [SimulationState].
 */
class NationalProjectManager {

    private val active = mutableListOf<NationalProjectState>()
    private val completed = mutableSetOf<String>()

    /** Next free-command project sequence number (ids `cmd_<turn>_<seq>`); persisted with the session. */
    var commandSequence: Int = 0
        private set

    val activeProjects: List<NationalProjectState> get() = active.toList()
    val completedProjectIds: Set<String> get() = completed.toSet()

    fun available(state: SimulationState): List<CanonicalNationalProject> =
        NationalProjectCatalog.getAll().filter { proj ->
            proj.requiredTier <= state.techTier &&
                active.none { it.projectId.equals(proj.id, ignoreCase = true) } &&
                proj.id !in completed
        }

    fun start(projectId: String, state: SimulationState): ProjectStartResult {
        val project = NationalProjectCatalog.getById(projectId) ?: return ProjectStartResult.UNKNOWN_PROJECT
        capacityCheck(project.monthlyCost, state)?.let { return it }
        if (state.techTier < project.requiredTier) return ProjectStartResult.TIER_TOO_LOW
        if (active.any { it.projectId.equals(project.id, ignoreCase = true) }) return ProjectStartResult.ALREADY_ACTIVE
        if (project.id in completed) return ProjectStartResult.ALREADY_COMPLETED

        active.add(
            NationalProjectState(
                projectId = project.id,
                projectName = project.name,
                durationMonths = project.durationMonths,
                remainingMonths = project.durationMonths,
                monthlyCost = project.monthlyCost,
                requiredTechTier = project.requiredTier,
                progressPercent = 0
            )
        )
        return ProjectStartResult.STARTED
    }

    /** Id the next free-command conversion would receive in [turn]; [startConverted] consumes it. */
    fun nextCommandProjectId(turn: Int): String = "cmd_${turn}_$commandSequence"

    /** Starts a free-command conversion (already carrying its [nextCommandProjectId]) under the same cap/funds rules. */
    fun startConverted(project: NationalProjectState, state: SimulationState): ProjectStartResult {
        capacityCheck(project.monthlyCost, state)?.let { return it }
        active.add(project)
        commandSequence++
        return ProjectStartResult.STARTED
    }

    /** Cancels the project with exactly [projectId]; refunds per the catalog's refund rates. */
    fun cancel(projectId: String, state: SimulationState): Boolean {
        val index = active.indexOfFirst { it.projectId == projectId }
        if (index == -1) return false
        val project = active[index]
        val canonical = NationalProjectCatalog.getById(project.projectId)

        val spentMoney = (project.durationMonths - project.remainingMonths) * project.monthlyCost
        val treasuryRefund = spentMoney * (canonical?.treasuryRefundRate ?: 0.0)
        if (treasuryRefund > 0.0) state.money += treasuryRefund
        val ppRefund = (canonical?.politicalPowerRefundRate ?: 0.50) * 10.0
        state.publicOpinion = min(100.0, state.publicOpinion + ppRefund)

        active.removeAt(index)
        return true
    }

    /** Bills one month of every project and completes due ones; returns the event flags their rewards raised. */
    fun advanceMonth(state: SimulationState): List<String> {
        val earnedFlags = mutableListOf<String>()
        for (i in active.indices.reversed()) {
            val proj = active[i]
            val newRemaining = proj.remainingMonths - 1
            state.money = max(0.0, state.money - proj.monthlyCost)
            if (newRemaining <= 0) {
                active.removeAt(i)
                completed.add(proj.projectId)
                val canonical = NationalProjectCatalog.getById(proj.projectId)
                if (canonical != null) {
                    NationalProjectCatalog.applyRewards(canonical, state, earnedFlags)
                } else {
                    state.techTier = max(state.techTier, proj.requiredTechTier)
                    state.unlockedTechs += 1
                    state.stability = min(100.0, state.stability + 3.0)
                }
            } else {
                active[i] = proj.copy(
                    remainingMonths = newRemaining,
                    progressPercent = ((proj.durationMonths - newRemaining) * 100) / proj.durationMonths
                )
            }
        }
        return earnedFlags
    }

    fun restore(activeProjects: List<NationalProjectState>, completedIds: Set<String>, commandSequence: Int) {
        active.clear()
        active.addAll(activeProjects)
        completed.clear()
        completed.addAll(completedIds)
        this.commandSequence = commandSequence
    }

    fun clear() = restore(emptyList(), emptySet(), 0)

    private fun capacityCheck(monthlyCost: Double, state: SimulationState): ProjectStartResult? = when {
        active.size >= MAX_CONCURRENT_PROJECTS -> ProjectStartResult.CAP_REACHED
        state.money < monthlyCost -> ProjectStartResult.INSUFFICIENT_FUNDS
        else -> null
    }

    companion object {
        const val MAX_CONCURRENT_PROJECTS = 3
    }
}
