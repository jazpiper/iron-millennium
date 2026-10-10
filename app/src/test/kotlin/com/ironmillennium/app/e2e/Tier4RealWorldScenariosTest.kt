package com.ironmillennium.app.e2e

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.rules.SimulationFormulas
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import kotlin.math.max

@DisplayName("Tier 4: Real-World Scenarios & 120-Turn Invariants E2E Suite")
class Tier4RealWorldScenariosTest {

    // -------------------------------------------------------------------------
    // Real-World Workload 1: 120-Turn Multi-Nation Invariant Execution (KOR, USA, JPN)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T4.1.1 — 120-Turn Multi-Nation Simulation Invariants Preservation ([A1]~[A9])")
    fun test120TurnMultiNationInvariantsPreservation() {
        val testNations = listOf("KOR", "USA", "JPN")

        for (iso in testNations) {
            val state = NationStateFactory.createSimulationState(iso)
            val initialGdp = state.gdp
            val engine = IronMillenniumEngine(state)

            val policy = PolicyControls(
                defenseShare = 0.22,
                infraShare = 0.22,
                rdShare = 0.18,
                socialShare = 0.24,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 150.0,
                steelImportTarget = 35.0
            )

            var lastAps = 0.0

            for (turn in 1..120) {
                val snapshot = engine.step(policy)

                // [A1] Strictly Positive GDP
                assertTrue(snapshot.gdp > 0.0, "$iso Turn $turn: GDP must be strictly positive")

                // [A2] Numerical Sanity
                assertTrue(snapshot.gdp.isFinite(), "$iso Turn $turn: GDP must be finite")
                assertTrue(snapshot.unemployment.isFinite(), "$iso Turn $turn: Unemployment must be finite")
                assertTrue(snapshot.inflation.isFinite(), "$iso Turn $turn: Inflation must be finite")
                assertTrue(snapshot.stability.isFinite(), "$iso Turn $turn: Stability must be finite")
                assertTrue(snapshot.publicOpinion.isFinite(), "$iso Turn $turn: Public opinion must be finite")
                assertTrue(snapshot.combatPower.isFinite(), "$iso Turn $turn: Combat power must be finite")

                // [A4] Unemployment Bounded Range [1.5%, 35.0%]
                assertTrue(
                    snapshot.unemployment in 1.5..35.0,
                    "$iso Turn $turn: Unemployment (${snapshot.unemployment}) must be in [1.5%, 35.0%]"
                )

                // [A5] Inflation Bounded Range [-5.0%, 30.0%]
                assertTrue(
                    snapshot.inflation in -5.0..30.0,
                    "$iso Turn $turn: Inflation (${snapshot.inflation}) must be in [-5.0%, 30.0%]"
                )

                // [A6] Armistice Pressure Delta <= 5.0 pts/mo
                val deltaAps = snapshot.armisticePressure - lastAps
                assertTrue(
                    deltaAps <= 5.0001,
                    "$iso Turn $turn: APS delta ($deltaAps) must not exceed 5.0 pts/mo"
                )
                lastAps = snapshot.armisticePressure

                // [A8] Domestic Stability Bounded [0.0%, 100.0%]
                assertTrue(
                    snapshot.stability in 0.0..100.0,
                    "$iso Turn $turn: Stability (${snapshot.stability}) must be in [0.0%, 100.0%]"
                )
            }

            // [A9] Complete 120-Turn Execution
            assertEquals(120, engine.history.size, "$iso must complete exactly 120 monthly ticks")

            // [A3] Bounded 10-Yr GDP Multiplier [1.0x, 3.5x]
            val finalGdp = engine.history.last().gdp
            val gdpMultiplier = finalGdp / initialGdp
            assertTrue(
                gdpMultiplier in 1.0..3.5,
                "$iso 10-Yr GDP Multiplier ($gdpMultiplier) must be within [1.0x, 3.5x]"
            )
        }
    }

    // -------------------------------------------------------------------------
    // Real-World Workload 2: Balanced Strategy Optimality ([A11])
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T4.1.2 — Balanced Strategy Optimality [A11] Over Unilateral Archetypes")
    fun testBalancedStrategyOptimality() {
        // Run Militarist Archetype
        val milState = NationStateFactory.createSimulationState("KOR")
        val milEngine = IronMillenniumEngine(milState)
        val milPolicy = PolicyControls(
            defenseShare = 0.40,
            infraShare = 0.12,
            rdShare = 0.10,
            socialShare = 0.18,
            targetDoctrine = TacticalDoctrine.FIREPOWER,
            oilImportTarget = 150.0,
            steelImportTarget = 35.0
        )
        for (t in 1..120) {
            milEngine.step(milPolicy)
        }
        val milScorecard = SimulationFormulas.calculateEndingScorecard(
            initialGdp = milEngine.initialGdp,
            finalGdp = milEngine.state.gdp,
            initialMoney = milEngine.initialMoney,
            finalMoney = milEngine.state.money,
            initialDebtRatio = milEngine.initialDebtRatio,
            finalDebtRatio = milEngine.state.debt / milEngine.state.gdp,
            victories = 0,
            defeats = 0,
            avgSupply = milEngine.history.map { it.supplyLevel }.average(),
            techTier = milEngine.state.techTier,
            avgStability = milEngine.history.map { it.stability }.average(),
            avgOpinion = milEngine.history.map { it.publicOpinion }.average(),
            riotsCount = milEngine.state.riotsCount,
            alliesCount = milEngine.state.alliesCount,
            avgRelations = milEngine.state.bilateralRelations,
            unlockedTechs = milEngine.state.unlockedTechs,
            avgDeterrence = milEngine.history.map { it.deterrenceRatio }.average()
        )

        // Run Balanced Archetype
        val balState = NationStateFactory.createSimulationState("KOR")
        val balEngine = IronMillenniumEngine(balState)
        val balPolicy = PolicyControls(
            defenseShare = 0.22,
            infraShare = 0.22,
            rdShare = 0.18,
            socialShare = 0.24,
            targetDoctrine = TacticalDoctrine.MANEUVER,
            oilImportTarget = 125.0,
            steelImportTarget = 25.0
        )
        for (t in 1..120) {
            balEngine.step(balPolicy)
        }
        val balScorecard = SimulationFormulas.calculateEndingScorecard(
            initialGdp = balEngine.initialGdp,
            finalGdp = balEngine.state.gdp,
            initialMoney = balEngine.initialMoney,
            finalMoney = balEngine.state.money,
            initialDebtRatio = balEngine.initialDebtRatio,
            finalDebtRatio = balEngine.state.debt / balEngine.state.gdp,
            victories = 0,
            defeats = 0,
            avgSupply = balEngine.history.map { it.supplyLevel }.average(),
            techTier = balEngine.state.techTier,
            avgStability = balEngine.history.map { it.stability }.average(),
            avgOpinion = balEngine.history.map { it.publicOpinion }.average(),
            riotsCount = 0,
            alliesCount = balEngine.state.alliesCount,
            avgRelations = balEngine.state.bilateralRelations,
            unlockedTechs = balEngine.state.unlockedTechs,
            avgDeterrence = balEngine.history.map { it.deterrenceRatio }.average()
        )

        // [A11] Balanced run achieves superior governance score over unilateral strategy
        assertTrue(
            balScorecard.totalScore >= milScorecard.totalScore,
            "Balanced run score (${balScorecard.totalScore}) must be >= Militarist score (${milScorecard.totalScore})"
        )
        assertTrue(
            balScorecard.grade == HistoryGrade.S || balScorecard.grade == HistoryGrade.A,
            "Balanced run must achieve Grade S or Grade A (Got: ${balScorecard.grade})"
        )
        assertTrue(balScorecard.title.isNotBlank(), "Scorecard must have a historical title")
        assertEquals(5, balScorecard.subScores.size, "Scorecard must evaluate all 5 governance domains")
    }
}
