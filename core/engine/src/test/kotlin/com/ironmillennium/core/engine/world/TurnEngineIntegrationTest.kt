package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.TestPolicies
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TurnEngineIntegrationTest {

    @Test
    fun testTurnEngineStepAndPhaseSixExecution() {
        val engine = TurnEngine(gameSeed = 42L)
        val defaultPolicy = TestPolicies.WAR_FOOTING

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
}
