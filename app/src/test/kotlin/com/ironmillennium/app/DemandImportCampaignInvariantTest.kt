package com.ironmillennium.app

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.policy.DefaultPolicy
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** 120 turns with imports re-planned from demand each month (the game default) keep the campaign invariants A1-A9. */
class DemandImportCampaignInvariantTest {

    private val balanced = PolicyControls(0.22, 0.22, 0.18, 0.24, TacticalDoctrine.MANEUVER, 0.0, 0.0)

    @ParameterizedTest
    @ValueSource(strings = ["KOR", "USA", "JPN"])
    fun `campaign stays inside the invariant bands`(iso: String) {
        val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso))
        val initialGdp = engine.state.gdp
        var lastAps = 0.0
        for (turn in 1..120) {
            val snapshot = engine.step(DefaultPolicy.withDemandImports(balanced, engine.state))
            val at = "$iso T$turn"
            assertTrue(snapshot.gdp > 0.0 && snapshot.gdp.isFinite(), "$at GDP ${snapshot.gdp}")
            assertTrue(snapshot.publicOpinion.isFinite() && snapshot.combatPower.isFinite(), "$at opinion/combat power must be finite")
            assertTrue(snapshot.unemployment in 1.5..35.0, "$at unemployment ${snapshot.unemployment}")
            assertTrue(snapshot.inflation in -0.05..0.30, "$at inflation ${snapshot.inflation}")
            assertTrue(snapshot.armisticePressure - lastAps <= 5.0001, "$at APS delta ${snapshot.armisticePressure - lastAps}")
            lastAps = snapshot.armisticePressure
            assertTrue(snapshot.stability in 0.0..100.0, "$at stability ${snapshot.stability}")
        }
        assertEquals(120, engine.history.size)
        val multiplier = engine.history.last().gdp / initialGdp
        assertTrue(multiplier in 1.0..3.5, "$iso 10-year GDP multiplier $multiplier")
    }
}
