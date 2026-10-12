package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TurnEngineIntegrationTest {

    @Test
    fun testTurnEngineStepAndPhaseSixExecution() {
        val engine = TurnEngine(gameSeed = 42L)
        val defaultPolicy = PolicyControls(
            defenseShare = 0.28,
            infraShare = 0.15,
            rdShare = 0.12,
            socialShare = 0.25,
            targetDoctrine = TacticalDoctrine.MANEUVER,
            oilImportTarget = 100.0,
            steelImportTarget = 20.0
        )

        // Turn 1 step
        val result1 = engine.step(defaultPolicy)
        assertEquals(1, result1.snapshot.turn)
        assertEquals(2, engine.worldState.turn)
        assertNotNull(result1.worldPhaseResult)
        assertNotNull(result1.worldPhaseResult.worldDigest)
        assertTrue(result1.worldPhaseResult.worldDigest.records.isNotEmpty(), "Turn 1에서 NPC 및 소국 액션 레코드가 생성되어야 함")

        // Turn 2 step with player orders (Diplomacy proposal: Summit to USA)
        val orders = PlayerOrders(
            diplomaticProposals = listOf(
                CandidateAction(
                    key = ActionKey.SUMMIT,
                    target = NationId.USA,
                    slot = DecisionSlot.DIPLOMACY,
                    ppCost = 25,
                    moneyCost = 0.05
                )
            ),
            covertOperations = listOf(
                CandidateAction(
                    key = ActionKey.HUMINT_RECRUIT,
                    target = NationId.PRK,
                    slot = DecisionSlot.COVERT,
                    ppCost = 10,
                    moneyCost = 0.05
                )
            )
        )

        val result2 = engine.step(defaultPolicy, orders)
        assertEquals(2, result2.snapshot.turn)
        assertEquals(3, engine.worldState.turn)
        assertTrue(result2.worldPhaseResult.executedActions.any { it.actionKey == ActionKey.SUMMIT })
        assertTrue(result2.worldPhaseResult.covertOpResults.any { it.type == ActionKey.HUMINT_RECRUIT })
    }

    @Test
    fun testDeterministicReproducibilityAcrossRuns() {
        val policy = PolicyControls(
            defenseShare = 0.30,
            infraShare = 0.15,
            rdShare = 0.10,
            socialShare = 0.20,
            targetDoctrine = TacticalDoctrine.FIREPOWER,
            oilImportTarget = 120.0,
            steelImportTarget = 25.0
        )

        val engine1 = TurnEngine(gameSeed = 9999L)
        val engine2 = TurnEngine(gameSeed = 9999L)

        for (t in 1..10) {
            val res1 = engine1.step(policy)
            val res2 = engine2.step(policy)

            assertEquals(res1.snapshot.gdp, res2.snapshot.gdp, 1e-6)
            assertEquals(res1.snapshot.debt, res2.snapshot.debt, 1e-6)
            assertEquals(res1.worldPhaseResult.worldDigest.gravityBand, res2.worldPhaseResult.worldDigest.gravityBand)
            assertEquals(res1.worldPhaseResult.executedActions.size, res2.worldPhaseResult.executedActions.size)
            for (i in res1.worldPhaseResult.executedActions.indices) {
                val a1 = res1.worldPhaseResult.executedActions[i]
                val a2 = res2.worldPhaseResult.executedActions[i]
                assertEquals(a1.actor, a2.actor)
                assertEquals(a1.actionKey, a2.actionKey)
                assertEquals(a1.isSuccess, a2.isSuccess)
            }
        }
    }
}
