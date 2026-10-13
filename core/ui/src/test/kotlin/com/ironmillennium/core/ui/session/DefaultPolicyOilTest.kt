package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.UnitRegistry
import com.ironmillennium.core.engine.nation.NationStateFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** BALANCE_PLAN.md B4-7: the default oil import covers 1.0× the T1 net demand, with no 150-unit floor. */
class DefaultPolicyOilTest {

    @Test
    fun `default oil import equals net starting demand`() {
        for (iso in listOf("KOR", "RUS", "USA")) {
            val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso))
            val s = engine.state
            val milOil = s.forces.entries.sumOf { (code, n) -> (UnitRegistry.REGISTRY[code]?.oilUpkeep ?: 0.0) * n }
            val net = 0.12 * s.gdp / 12.0 / 1e9 + milOil - s.baseProduction.getValue("oil")
            assertEquals(maxOf(0.0, net), DefaultPolicy.forEngine(engine).oilImportTarget, 1e-9, iso)
        }
    }
}
