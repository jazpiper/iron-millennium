package com.ironmillennium.core.engine.nation

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.TestPolicies
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/** Every playable nation, including JPN (135% debt) and RUS (95% debt, thin treasury), stays solvent and stable for four years. */
class NationSolvencyInvariantTest {

    private val heavyDefense = PolicyControls(0.45, 0.15, 0.20, 0.20, TacticalDoctrine.DEEP_DEFENSE, 150.0, 40.0)

    @ParameterizedTest
    @ValueSource(strings = ["USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA", "KOR"])
    fun `48 turns keep the economy finite, the treasury non-negative and the state far from collapse`(iso: String) {
        for ((name, policy) in listOf("balanced" to TestPolicies.BALANCED, "heavy defense" to heavyDefense)) {
            val engine = IronMillenniumEngine(NationStateFactory.createSimulationState(iso))
            for (turn in 1..48) {
                val snap = engine.step(policy)
                val at = "$iso/$name T$turn"
                assertTrue(snap.gdp > 0.0 && snap.gdp.isFinite(), "$at GDP ${snap.gdp}")
                assertTrue(snap.debt >= 0.0 && snap.debt.isFinite(), "$at debt ${snap.debt}")
                assertTrue(snap.money >= 0.0 && snap.money.isFinite(), "$at treasury ${snap.money}")
                assertTrue(snap.stability > 10.0 && snap.stability <= 100.0, "$at stability ${snap.stability}")
                assertTrue(snap.publicOpinion in 0.0..100.0, "$at opinion ${snap.publicOpinion}")
                assertTrue(snap.unemployment in 1.5..15.0, "$at unemployment ${snap.unemployment}")
                assertTrue(snap.inflation in -0.05..0.30, "$at inflation ${snap.inflation}")
            }
            assertEquals(48, engine.history.size)
        }
    }
}
