package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.intel.*
import com.ironmillennium.core.engine.world.math.DeterministicRng
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CovertOpsEngineTest {

    @Test
    fun testIntelligenceTierGatingAndCaps() {
        assertEquals(1, CovertOpsEngine.getConcurrentOpsCap(1))
        assertEquals(3, CovertOpsEngine.getConcurrentOpsCap(3))
        assertEquals(5, CovertOpsEngine.getConcurrentOpsCap(5))

        assertEquals(40, CovertOpsEngine.getNetworkCap(1))
        assertEquals(60, CovertOpsEngine.getNetworkCap(2))
        assertEquals(75, CovertOpsEngine.getNetworkCap(3))
        assertEquals(90, CovertOpsEngine.getNetworkCap(4))
        assertEquals(100, CovertOpsEngine.getNetworkCap(5))

        // Operation tier unlocks
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.HUMINT_RECRUIT, 1))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.SIGINT_INTERCEPT, 1))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.SIGINT_INTERCEPT, 2))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.CYBER_INTRUSION, 2))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.CYBER_INTRUSION, 3))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.DECEPTION, 3))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.DECEPTION, 4))
    }

    @Test
    fun testCounterIntelligenceCalculation() {
        // Democratic target without sweep or adapt
        val ciDem = CovertOpsEngine.calculateTargetCi(
            targetTier = 2,
            isAuthoritarian = false,
            isClosedState = false,
            isSweepActive = false,
            adaptScore = 0.0
        )
        assertEquals(2.0, ciDem, 1e-6)

        // Authoritarian (+0.5) with sweep (+1.0) and adapt (+0.5)
        val ciAuth = CovertOpsEngine.calculateTargetCi(
            targetTier = 3,
            isAuthoritarian = true,
            isClosedState = false,
            isSweepActive = true,
            adaptScore = 0.50
        )
        assertEquals(3.0 + 0.5 + 1.0 + 0.5, ciAuth, 1e-6)

        // Closed state PRK (+1.0) with adapt capped at 1.50
        val ciPrk = CovertOpsEngine.calculateTargetCi(
            targetTier = 2,
            isAuthoritarian = true,
            isClosedState = true,
            isSweepActive = false,
            adaptScore = 2.50 // Should be clamped to 1.50
        )
        assertEquals(2.0 + 1.0 + 1.50, ciPrk, 1e-6)
    }

    @Test
    fun testDeterministicOperationResolution() {
        val op = IntelligenceOperation(
            id = "OP_KOR_HUMINT_PRK",
            type = ActionKey.HUMINT_RECRUIT,
            instigator = NationId.KOR,
            target = NationId.PRK,
            startTurn = 34,
            duration = 1
        )

        // Deterministic resolution: Same seed produces exact same result
        val seed = 9999L
        val res1 = CovertOpsEngine.resolveOperation(
            op = op,
            actorTier = 1,
            targetCi = 3.0,
            networkPoints = 35,
            rng = DeterministicRng(seed)
        )
        val res2 = CovertOpsEngine.resolveOperation(
            op = op,
            actorTier = 1,
            targetCi = 3.0,
            networkPoints = 35,
            rng = DeterministicRng(seed)
        )

        assertEquals(res1.success, res2.success)
        assertEquals(res1.detected, res2.detected)
        assertEquals(res1.attributed, res2.attributed)
    }

    @Test
    fun testFogOfWarKnowledgeScoringAndDisplay() {
        // High knowledge score -> Level K4
        val scoreK4 = FogOfWarEngine.calculateKnowledgeScore(
            observerTier = 5,
            networkPoints = 90,
            hasEmbassy = true,
            allianceSharedBonus = 10.0,
            opBonus = 0.0,
            field = IntelField.MACRO_ECONOMY // diff 0
        )
        assertTrue(scoreK4 >= 80.0)
        assertEquals(KnowledgeLevel.K4, FogOfWarEngine.getKnowledgeLevel(scoreK4))

        val obsK4 = FogOfWarEngine.observeValue(
            trueValue = 120.0,
            level = KnowledgeLevel.K4,
            observer = NationId.USA,
            target = NationId.RUS,
            field = IntelField.MILITARY_DIVISIONS,
            turn = 10,
            seed = 42L
        )
        assertEquals(120.0, obsK4.exactValue)
        assertEquals(Confidence.A, obsK4.confidence)

        // Low knowledge score -> Level K0 (???)
        val scoreK0 = FogOfWarEngine.calculateKnowledgeScore(
            observerTier = 1,
            networkPoints = 0,
            hasEmbassy = false,
            field = IntelField.NUCLEAR_STAGE // diff 30
        )
        assertEquals(KnowledgeLevel.K0, FogOfWarEngine.getKnowledgeLevel(scoreK0))

        val obsK0 = FogOfWarEngine.observeValue(
            trueValue = 120.0,
            level = KnowledgeLevel.K0,
            observer = NationId.KOR,
            target = NationId.PRK,
            field = IntelField.NUCLEAR_STAGE,
            turn = 10,
            seed = 42L
        )
        assertTrue(obsK0.qualitativeText!!.contains("???"))

        // Level K2: Bounded range and strategic deception
        val obsK2 = FogOfWarEngine.observeValue(
            trueValue = 100.0,
            level = KnowledgeLevel.K2,
            observer = NationId.KOR,
            target = NationId.PRK,
            field = IntelField.MILITARY_DIVISIONS,
            turn = 12,
            seed = 42L,
            isTargetDeceiving = true // Deception active!
        )
        assertTrue(obsK2.deceptionDetected)
        assertEquals(Confidence.C, obsK2.confidence)
        assertTrue(obsK2.low < obsK2.high)
    }
}
