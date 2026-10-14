package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.intel.*
import com.ironmillennium.core.engine.world.math.DeterministicRng
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CovertOpsEngineTest {

    @Test
    fun testIntelligenceTierGatingAndCaps() {
        assertEquals(5, CovertOpsEngine.INITIAL_TIERS[NationId.USA])
        assertEquals(4, CovertOpsEngine.INITIAL_TIERS[NationId.RUS])
        assertEquals(1, CovertOpsEngine.INITIAL_TIERS[NationId.KOR])

        assertEquals(1, CovertOpsEngine.getConcurrentOpsCap(1))
        assertEquals(3, CovertOpsEngine.getConcurrentOpsCap(3))
        assertEquals(5, CovertOpsEngine.getConcurrentOpsCap(5))

        assertEquals(40, CovertOpsEngine.getNetworkCap(1))
        assertEquals(60, CovertOpsEngine.getNetworkCap(2))
        assertEquals(75, CovertOpsEngine.getNetworkCap(3))
        assertEquals(90, CovertOpsEngine.getNetworkCap(4))
        assertEquals(100, CovertOpsEngine.getNetworkCap(5))
        // Tiers outside 1..5 clamp
        assertEquals(40, CovertOpsEngine.getNetworkCap(0))
        assertEquals(100, CovertOpsEngine.getNetworkCap(6))

        // Operation tier unlocks
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.HUMINT_RECRUIT, 1))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.SIGINT_INTERCEPT, 1))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.SIGINT_INTERCEPT, 2))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.TECH_ACQUISITION, 2))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.CYBER_INTRUSION, 2))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.CYBER_INTRUSION, 3))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.TECH_ACQUISITION, 3))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.INDUSTRIAL_DISRUPTION, 3))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.DECEPTION, 3))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.DECEPTION, 4))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.INDUSTRIAL_DISRUPTION, 4))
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

    @Test
    fun testKnowledgeScoreClampsAndLevelThresholds() {
        // 12*1 + 0.4*10 - 30 = -14 -> 0
        val kScoreLow = FogOfWarEngine.calculateKnowledgeScore(observerTier = 1, networkPoints = 10, hasEmbassy = false, field = IntelField.NUCLEAR_STAGE)
        assertEquals(0.0, kScoreLow, 0.001)
        // 12*5 + 0.4*90 + 10 = 106 -> 100
        val kScoreHigh = FogOfWarEngine.calculateKnowledgeScore(observerTier = 5, networkPoints = 90, hasEmbassy = true, field = IntelField.MACRO_ECONOMY)
        assertEquals(100.0, kScoreHigh, 0.001)

        val thresholds = listOf(
            0.0 to KnowledgeLevel.K0, 19.9 to KnowledgeLevel.K0, 20.0 to KnowledgeLevel.K1, 39.9 to KnowledgeLevel.K1,
            40.0 to KnowledgeLevel.K2, 59.9 to KnowledgeLevel.K2, 60.0 to KnowledgeLevel.K3, 79.9 to KnowledgeLevel.K3,
            80.0 to KnowledgeLevel.K4, 100.0 to KnowledgeLevel.K4
        )
        for ((score, level) in thresholds) assertEquals(level, FogOfWarEngine.getKnowledgeLevel(score), "score $score")

        val observedK0 = FogOfWarEngine.observeValue(500.0, KnowledgeLevel.K0, NationId.KOR, NationId.PRK, IntelField.MILITARY_DIVISIONS, 10, 42L)
        assertEquals("알 수 없음 (???)", observedK0.qualitativeText)
        val observedK4 = FogOfWarEngine.observeValue(500.0, KnowledgeLevel.K4, NationId.KOR, NationId.PRK, IntelField.MILITARY_DIVISIONS, 10, 42L)
        assertEquals(500.0, observedK4.exactValue)
        assertEquals(500.0, observedK4.low)
        assertEquals(500.0, observedK4.high)
    }

    @Test
    fun testExtremeCounterIntelligenceDeficitClampsSuccessDetectionAndAttribution() {
        // Tier 5 + closed state (1.0, replaces the authoritarian bonus) + sweep (1.0) + adapt clamped to 1.5 = 8.5
        val extremeCi = CovertOpsEngine.calculateTargetCi(
            targetTier = 5,
            isAuthoritarian = true,
            isClosedState = true,
            isSweepActive = true,
            adaptScore = 10.0
        )
        assertEquals(5.0 + 1.0 + 1.0 + 1.50, extremeCi, 1e-6)

        val op = IntelligenceOperation(id = "op_stress_01", type = ActionKey.HUMINT_RECRUIT, instigator = NationId.KOR, target = NationId.PRK, startTurn = 1, duration = 1)
        val totalAttempts = 1000
        var successes = 0
        var detections = 0
        var attributions = 0
        for (seed in 1..totalAttempts) {
            val result = CovertOpsEngine.resolveOperation(op, actorTier = 1, targetCi = extremeCi, networkPoints = 0, rng = DeterministicRng(seed.toLong() * 37L))
            if (result.success) successes++
            if (result.detected && result.attributed) {
                attributions++
                assertNotNull(result.blowbackSeverity, "Detected and attributed ops must trigger blowback")
            } else {
                assertNull(result.blowbackSeverity, "Undetected or unattributed ops must not trigger blowback")
            }
            if (result.detected) detections++
        }
        val successRate = successes.toDouble() / totalAttempts
        val detectionRate = detections.toDouble() / totalAttempts
        val attributionRate = attributions.toDouble() / detections
        // Success clamps to its 0.05 floor, HUMINT detection is 0.20 * 2.125 * 1.80 = 0.765, attribution clamps to its 0.90 ceiling.
        assertTrue(successRate in 0.02..0.10, "success rate $successRate")
        assertTrue(detectionRate in 0.70..0.80, "detection rate $detectionRate")
        assertTrue(attributionRate in 0.85..0.95, "attribution rate $attributionRate")

        // POLITICAL_INFLUENCE (base detection 0.45) hits the 0.95 detection ceiling.
        val heavyOp = op.copy(id = "op_heavy_01", type = ActionKey.POLITICAL_INFLUENCE)
        val heavyDetections = (1..totalAttempts).count { seed ->
            CovertOpsEngine.resolveOperation(heavyOp, 1, extremeCi, 0, DeterministicRng(seed.toLong() * 41L)).detected
        }
        val heavyDetectRate = heavyDetections.toDouble() / totalAttempts
        assertTrue(heavyDetectRate in 0.92..0.98, "heavy op detection rate $heavyDetectRate")
    }

    @Test
    fun testBlowbackSeverityEscalatesAcrossCovertActions() {
        assertEquals(BlowbackSeverity.MINOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.HUMINT_RECRUIT))
        assertEquals(BlowbackSeverity.MINOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.SIGINT_INTERCEPT))
        assertEquals(BlowbackSeverity.MINOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.BACKCHANNEL_CONTACT))
        assertEquals(BlowbackSeverity.MODERATE, CovertOpsEngine.getBlowbackSeverity(ActionKey.DISINFORMATION))
        assertEquals(BlowbackSeverity.MODERATE, CovertOpsEngine.getBlowbackSeverity(ActionKey.CYBER_INTRUSION))
        assertEquals(BlowbackSeverity.MODERATE, CovertOpsEngine.getBlowbackSeverity(ActionKey.DECEPTION))
        assertEquals(BlowbackSeverity.MAJOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.TECH_ACQUISITION))
        assertEquals(BlowbackSeverity.MAJOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.INDUSTRIAL_DISRUPTION))
        assertEquals(BlowbackSeverity.SEVERE, CovertOpsEngine.getBlowbackSeverity(ActionKey.POLITICAL_INFLUENCE))

        val ladder = listOf(BlowbackSeverity.MINOR, BlowbackSeverity.MODERATE, BlowbackSeverity.MAJOR, BlowbackSeverity.SEVERE)
        for ((lower, higher) in ladder.zipWithNext()) {
            assertTrue(higher.relationDelta < lower.relationDelta, "relation damage $lower -> $higher")
            assertTrue(higher.credibilityDelta < lower.credibilityDelta, "credibility damage $lower -> $higher")
            assertTrue(higher.infamyDelta > lower.infamyDelta, "infamy gain $lower -> $higher")
        }
    }

    @Test
    fun testSecretNoticeRateClampsAtFloorAndCeiling() {
        fun noticeRate(observerTier: Int, actorCi: Double, network: Int): Double =
            (1..2000).count { seed -> CovertOpsEngine.evaluateSecretNotice(observerTier, actorCi, network, DeterministicRng(seed.toLong())) } / 2000.0

        // Deficit clamps to the 0.02 floor; 0.15 + 0.25 + 0.30 = 0.70 at network 100; 0.85 clamps to the 0.80 ceiling at network 150.
        assertTrue(noticeRate(1, 9.0, 0) in 0.01..0.04)
        assertTrue(noticeRate(5, 0.0, 100) in 0.67..0.73)
        assertTrue(noticeRate(5, 0.0, 150) in 0.76..0.84)
    }
}
