package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.tech.Discipline
import com.ironmillennium.core.engine.tech.RepeatableResearch
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.ui.model.TechTreeUiState
import com.ironmillennium.core.ui.wireframe.WorldScreensPresenter

/**
 * Player-facing research controls over the engine-owned ResearchManager (costs are billed inside the engine
 * step): slot assignment with refusal reasons, and the crash program applied to current and future research.
 */
class ResearchCoordinator {

    var crashProgramActive: Boolean = false
        private set

    fun restore(crashProgram: Boolean) {
        crashProgramActive = crashProgram
    }

    /** Starts research on [techId] (exact id, or id without the `tech_` prefix, case-insensitive). */
    fun startResearch(engine: IronMillenniumEngine, techId: String): ActionResult {
        val research = engine.research
        val requested = techId.trim()
        if (requested.isEmpty()) return ActionResult(false, "연구 대상 기술 ID가 비어 있습니다.")
        Discipline.values().firstOrNull {
            RepeatableResearch.idOf(it).removePrefix("tech_").equals(requested.removePrefix("tech_"), ignoreCase = true)
        }?.let { return startRepeatable(engine, it) }
        val node = TechCatalog.ALL_NODES.values.firstOrNull {
            it.id.equals(requested, ignoreCase = true) ||
                it.id.removePrefix("tech_").equals(requested.removePrefix("tech_"), ignoreCase = true)
        } ?: return ActionResult(false, "알 수 없는 기술 노드: $requested")
        if (node.id in research.completedTechs) return ActionResult(false, "${node.id} (${node.nameKo}) 는 이미 연구 완료되었습니다.")
        if (research.activeProjects.containsKey(node.id)) return ActionResult(false, "${node.id} 는 이미 연구 중입니다.")
        val maxSlots = research.getMaxSlots(engine.state.turn, 1)
        if (research.activeProjects.size >= maxSlots) return ActionResult(false, "연구 슬롯이 모두 사용 중입니다 ($maxSlots/$maxSlots).")
        if (!research.tree.canResearch(node.id, research.completedTechs)) {
            val missing = node.prerequisites.filter { it !in research.completedTechs }
            return ActionResult(false, "선행 기술 미충족: ${missing.joinToString()}")
        }
        if (!research.startResearch(node.id, engine.state.turn, 1, isAccelerated = crashProgramActive)) {
            return ActionResult(false, "${node.id} 연구를 시작할 수 없습니다 (시대 제한).")
        }
        return ActionResult(true, "연구 슬롯 배정: ${node.id} (${node.nameKo})")
    }

    private fun startRepeatable(engine: IronMillenniumEngine, discipline: Discipline): ActionResult {
        val research = engine.research
        val turn = engine.state.turn
        val next = research.nextRepeatableNode(discipline)
        if (research.activeProjects.containsKey(next.id)) return ActionResult(false, "${next.id} 는 이미 연구 중입니다.")
        if (!research.isRepeatableUnlocked(discipline, turn)) {
            return ActionResult(false, "${discipline.code} 연구 반복은 2010년(121턴) 이후, 해당 분야 Tier 4 기술을 모두 완료해야 열립니다.")
        }
        val maxSlots = research.getMaxSlots(turn, 1)
        if (research.activeProjects.size >= maxSlots) return ActionResult(false, "연구 슬롯이 모두 사용 중입니다 ($maxSlots/$maxSlots).")
        if (!research.startResearch(next.id, turn, 1, isAccelerated = crashProgramActive)) {
            return ActionResult(false, "${next.id} 연구를 시작할 수 없습니다.")
        }
        return ActionResult(true, "연구 슬롯 배정: ${next.id} (${next.nameKo})")
    }

    fun setCrashProgram(engine: IronMillenniumEngine, active: Boolean) {
        crashProgramActive = active
        sync(engine)
    }

    /** Aligns every active project's acceleration with the crash-program toggle. */
    fun sync(engine: IronMillenniumEngine) {
        val research = engine.research
        for (id in research.activeProjects.keys.toList()) {
            if (research.activeProjects.getValue(id).isAccelerated != crashProgramActive) research.setAccelerated(id, crashProgramActive)
        }
    }

    /** After an engine step: the treasury circuit breaker may have cancelled every crash program. */
    fun afterStep(engine: IronMillenniumEngine) {
        val active = engine.research.activeProjects.values
        if (crashProgramActive && active.isNotEmpty() && active.none { it.isAccelerated }) crashProgramActive = false
    }

    fun techTreeState(engine: IronMillenniumEngine): TechTreeUiState =
        WorldScreensPresenter.presentTechTree(engine.research, engine.state.turn, engine.state.techTier, crashProgramActive)
}
