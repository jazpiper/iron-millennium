package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechCatalog
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ResearchCoordinatorRepeatableTest {

    private fun engineAt(turn: Int, completed: Set<String> = TechCatalog.ALL_NODES.keys) =
        IronMillenniumEngine(SimulationState(turn = turn), ResearchManager(initialCompletedTechs = completed))

    @Test
    fun `research repeat_it starts the IT track from 2010 once its Tier 4 nodes are done`() {
        val coordinator = ResearchCoordinator()

        val campaign = coordinator.startResearch(engineAt(120), "repeat_it")
        assertFalse(campaign.success)
        assertTrue(campaign.message.contains("121턴"))

        val missing = coordinator.startResearch(engineAt(121, TechCatalog.ALL_NODES.keys - "tech_it_t4_quantum_crypto"), "tech_repeat_it")
        assertFalse(missing.success)

        val engine = engineAt(121)
        val started = coordinator.startResearch(engine, "REPEAT_IT")
        assertTrue(started.success, started.message)
        assertTrue(started.message.contains("IT 연구 반복 Lv.1"))
        assertEquals(setOf("tech_repeat_it"), engine.research.activeProjects.keys)
        assertFalse(coordinator.startResearch(engine, "repeat_it").success)
    }
}
