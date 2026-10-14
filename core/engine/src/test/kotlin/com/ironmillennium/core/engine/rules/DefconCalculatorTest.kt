package com.ironmillennium.core.engine.rules

import com.ironmillennium.core.engine.model.SimulationState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DefconCalculatorTest {

    @Test
    fun stabilityBoundariesFollowSpec() {
        val cases = listOf(
            100.0 to 5, 70.0 to 5, 69.9 to 4, 50.0 to 4, 49.9 to 3,
            35.0 to 3, 34.9 to 2, 20.0 to 2, 19.9 to 1, 0.0 to 1, -5.0 to 1
        )
        for ((stability, expected) in cases) {
            assertEquals(expected, DefconCalculator.of(stability, isAtWar = false), "stability=$stability")
        }
    }

    @Test
    fun warForcesDefconOne() {
        assertEquals(1, DefconCalculator.of(100.0, isAtWar = true))
        assertEquals(1, DefconCalculator.of(55.0, isAtWar = true))
    }

    @Test
    fun simulationStateOverloadReadsStabilityAndWar() {
        assertEquals(5, DefconCalculator.of(SimulationState(stability = 75.0)))
        assertEquals(3, DefconCalculator.of(SimulationState(stability = 40.0)))
        assertEquals(1, DefconCalculator.of(SimulationState(stability = 80.0, isAtWar = true)))
    }

    @Test
    fun threatBandCapsTheStabilityBand() {
        assertEquals(5, DefconCalculator.of(80.0, isAtWar = false, deterrenceRatio = 1.0))
        assertEquals(4, DefconCalculator.of(80.0, isAtWar = false, deterrenceRatio = 0.99))
        assertEquals(3, DefconCalculator.of(80.0, isAtWar = false, deterrenceRatio = 0.69))
        assertEquals(2, DefconCalculator.of(80.0, isAtWar = false, rivalRelation = -70.0))
        assertEquals(2, DefconCalculator.of(80.0, isAtWar = false, regionalWar = true))
        assertEquals(1, DefconCalculator.of(15.0, isAtWar = false, deterrenceRatio = 0.5))
        assertEquals(3, DefconCalculator.of(SimulationState(stability = 75.0, deterrenceRatio = 0.6)))
    }
}
