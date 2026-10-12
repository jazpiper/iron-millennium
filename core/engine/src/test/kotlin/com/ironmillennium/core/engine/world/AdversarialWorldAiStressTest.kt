package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.agent.*
import com.ironmillennium.core.engine.world.gravity.DivergenceTracker
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchor
import com.ironmillennium.core.engine.world.gravity.HistoricalBaselines
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity
import com.ironmillennium.core.engine.world.intel.*
import com.ironmillennium.core.engine.world.math.DeterministicRng
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Empirical Adversarial Stress Test Suite for World AI Subsystems (Phase 3 Challenger):
 * 1. MajorNationAgent with pathological personality vectors (all 1.0, all 0.0, NaN, inf, negatives).
 * 2. HistoricalGravity & DivergenceTracker under extreme divergence (D > 10.0, D < -5.0, clamping, recovery).
 * 3. CovertOpsEngine detection, blowback escalation, and counter-intel under extreme deficits.
 */
class AdversarialWorldAiStressTest {

    // =========================================================================
    // 1. MAJOR NATION AGENT PATHOLOGICAL PERSONALITY & DECISION STRESS
    // =========================================================================

    @Test
    @DisplayName("Pathological Personality Vector: All 1.0 (hyper-aggressive, maximal risk/prestige)")
    fun testPathologicalPersonalityAllOnes() {
        val maxPv = PersonalityVector(
            aggression = 1.0,
            riskTolerance = 1.0,
            multilateralism = 1.0,
            econPriority = 1.0,
            treatyFidelity = 1.0,
            opportunism = 1.0,
            prestige = 1.0
        )

        val weightsDem = maxPv.toUtilityWeights(isDemocracy = true)
        assertEquals(1.00, weightsDem.wSec, 1e-6, "wSec should be 0.60 + 0.40 * 1.0 = 1.00")
        assertEquals(1.20, weightsDem.wEcon, 1e-6, "wEcon should be 0.40 + 0.80 * 1.0 = 1.20")
        assertEquals(1.00, weightsDem.wPres, 1e-6, "wPres should be 0.20 + 0.80 * 1.0 = 1.00")
        assertEquals(1.00, weightsDem.wRel, 1e-6, "wRel should be 0.30 + 0.70 * 1.0 = 1.00")
        assertEquals(0.00, weightsDem.wRisk, 1e-6, "wRisk should be 1.20 * (1.0 - 1.0) = 0.00")
        assertEquals(2.00, weightsDem.wFid, 1e-6, "wFid should be 2.00 * 1.0 = 2.00")
        assertEquals(1.00, weightsDem.wOpp, 1e-6, "wOpp should be 1.00 * 1.0 = 1.00")
        assertEquals(0.80, weightsDem.wDom, 1e-6, "wDom should be 0.80 for democracy")

        val agent = MajorNationAgent(NationId.USA)
        val profile = LeaderProfile(
            nation = NationId.USA,
            name = "HyperHawk Leader",
            turnRange = 1..120,
            personaSeed = "[SEED:P2_HAWK]",
            personality = maxPv,
            goals = listOf(StrategicGoal.COUNTER_TERROR, StrategicGoal.REGIME_CHANGE_IRQ)
        )

        val scored = agent.scoreAction(
            action = CandidateAction(
                slot = DecisionSlot.DIPLOMACY,
                key = ActionKey.DECLARE_WAR,
                target = NationId.IRQ,
                ppCost = 20,
                moneyCost = 15.0
            ),
            turn = 40,
            profile = profile,
            relationWithTarget = -80.0,
            threatFromTarget = 90.0,
            regionalGravity = 0.50,
            activeAnchors = emptyList(),
            rng = DeterministicRng(12345L)
        )

        assertFalse(scored.utility.isNaN(), "Utility must never evaluate to NaN")
        assertFalse(scored.utility.isInfinite(), "Utility must never be infinite")
        assertTrue(scored.utility > 0.0, "Hyper-hawk against high-threat target should evaluate positive utility")
    }

    @Test
    @DisplayName("Pathological Personality Vector: All 0.0 (ultra-passive, maximal risk aversion)")
    fun testPathologicalPersonalityAllZeros() {
        val zeroPv = PersonalityVector(
            aggression = 0.0,
            riskTolerance = 0.0,
            multilateralism = 0.0,
            econPriority = 0.0,
            treatyFidelity = 0.0,
            opportunism = 0.0,
            prestige = 0.0
        )

        val weightsAuth = zeroPv.toUtilityWeights(isDemocracy = false)
        assertEquals(0.60, weightsAuth.wSec, 1e-6, "wSec should be 0.60")
        assertEquals(0.40, weightsAuth.wEcon, 1e-6, "wEcon should be 0.40")
        assertEquals(0.20, weightsAuth.wPres, 1e-6, "wPres should be 0.20")
        assertEquals(0.30, weightsAuth.wRel, 1e-6, "wRel should be 0.30")
        assertEquals(1.20, weightsAuth.wRisk, 1e-6, "wRisk should be 1.20 * (1.0 - 0.0) = 1.20")
        assertEquals(0.00, weightsAuth.wFid, 1e-6, "wFid should be 0.00")
        assertEquals(0.00, weightsAuth.wOpp, 1e-6, "wOpp should be 0.00")
        assertEquals(0.40, weightsAuth.wDom, 1e-6, "wDom should be 0.40 for autocracy")

        val agent = MajorNationAgent(NationId.DEU)
        val profile = LeaderProfile(
            nation = NationId.DEU,
            name = "UltraPassive Leader",
            turnRange = 1..120,
            personaSeed = "[SEED:P3_DOVE]",
            personality = zeroPv,
            goals = listOf(StrategicGoal.FREE_TRADE)
        )

        val warAction = CandidateAction(
            slot = DecisionSlot.DIPLOMACY,
            key = ActionKey.DECLARE_WAR,
            target = NationId.RUS,
            ppCost = 30,
            moneyCost = 20.0
        )

        val scoredWar = agent.scoreAction(
            action = warAction,
            turn = 50,
            profile = profile,
            relationWithTarget = 0.0,
            threatFromTarget = 30.0,
            regionalGravity = 0.80,
            activeAnchors = emptyList(),
            rng = DeterministicRng(999L)
        )

        assertFalse(scoredWar.utility.isNaN())
        assertTrue(scoredWar.utility < -1.0, "Zero aggression + max risk aversion must severely penalize war")
    }

    @Test
    @DisplayName("Pathological Personality Vectors: Validation strictly rejects negative, >1.0, NaN, and Infinity")
    fun testPersonalityVectorValidationStrictness() {
        val invalidValues = listOf(
            -1.0, -0.0001, 1.0001, 2.0, 100.0,
            Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
        )

        for (invalid in invalidValues) {
            assertThrows(IllegalArgumentException::class.java, {
                PersonalityVector(invalid, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5)
            }, "Expected failure for aggression=$invalid")

            assertThrows(IllegalArgumentException::class.java, {
                PersonalityVector(0.5, invalid, 0.5, 0.5, 0.5, 0.5, 0.5)
            }, "Expected failure for riskTolerance=$invalid")

            assertThrows(IllegalArgumentException::class.java, {
                PersonalityVector(0.5, 0.5, invalid, 0.5, 0.5, 0.5, 0.5)
            }, "Expected failure for multilateralism=$invalid")

            assertThrows(IllegalArgumentException::class.java, {
                PersonalityVector(0.5, 0.5, 0.5, invalid, 0.5, 0.5, 0.5)
            }, "Expected failure for econPriority=$invalid")

            assertThrows(IllegalArgumentException::class.java, {
                PersonalityVector(0.5, 0.5, 0.5, 0.5, invalid, 0.5, 0.5)
            }, "Expected failure for treatyFidelity=$invalid")

            assertThrows(IllegalArgumentException::class.java, {
                PersonalityVector(0.5, 0.5, 0.5, 0.5, 0.5, invalid, 0.5)
            }, "Expected failure for opportunism=$invalid")

            assertThrows(IllegalArgumentException::class.java, {
                PersonalityVector(0.5, 0.5, 0.5, 0.5, 0.5, 0.5, invalid)
            }, "Expected failure for prestige=$invalid")
        }
    }

    @Test
    @DisplayName("MajorNationAgent calculation stability under extreme asymmetric inputs")
    fun testCalculationStabilityUnderExtremeInputs() {
        val agent = MajorNationAgent(NationId.USA)

        // Case A: Zero military strength (both sides 0.0) -> avoid divide by zero
        val threatZeroMs = agent.calculateThreat(
            target = NationId.RUS,
            msSelf = 0.0,
            msTarget = 0.0,
            relation = 0.0
        )
        assertFalse(threatZeroMs.isNaN())
        assertTrue(threatZeroMs in 0.0..100.0)

        // Case B: Infinite/Astronomical asymmetry (self=1e9, target=0.0) and vice versa
        val threatDominant = agent.calculateThreat(
            target = NationId.GEO,
            msSelf = 1_000_000.0,
            msTarget = 1.0,
            relation = 50.0
        )
        assertEquals(0.0, threatDominant, 1.0)

        val threatOverwhelmed = agent.calculateThreat(
            target = NationId.CHN,
            msSelf = 0.0,
            msTarget = 1_000_000.0,
            relation = -100.0,
            infamyTarget = 100.0
        )
        assertEquals(100.0, threatOverwhelmed, 1e-6)

        // Case C: Extreme relations out of typical bounds
        val threatSuperNegativeRel = agent.calculateThreat(
            target = NationId.PRK,
            msSelf = 100.0,
            msTarget = 100.0,
            relation = -1000.0
        )
        assertEquals(100.0, threatSuperNegativeRel, 1e-6)

        val aggressionSuperRel = agent.calculateAggression(
            target = NationId.PRK,
            aggressionA = 1.0,
            msSelf = 500.0,
            msTarget = 10.0,
            relation = -500.0,
            grievance = 500.0
        )
        assertEquals(100.0, aggressionSuperRel, 1e-6)
    }

    @Test
    @DisplayName("War Decision Gate Invariants under adversarial pressure")
    fun testWarDecisionGateAdversarialInvariants() {
        val agent = MajorNationAgent(NationId.USA)
        val hawkProfile = LeaderProfile(
            nation = NationId.USA,
            name = "SuperHawk",
            turnRange = 1..120,
            personaSeed = "[SEED:P2_HAWK]",
            personality = PersonalityVector(1.0, 1.0, 0.0, 0.0, 0.0, 1.0, 1.0),
            goals = listOf(StrategicGoal.COUNTER_TERROR)
        )

        // Invariant 1: KOR-PRK Armistice immunity (neither KOR nor PRK triggers automatic war declaration via gate)
        val korAgent = MajorNationAgent(NationId.KOR)
        val korPrkWar = korAgent.evaluateWarGate(
            target = NationId.PRK,
            turn = 50,
            profile = hawkProfile,
            relation = -100.0,
            consecutiveTurnsCrisis = 10,
            aggression = 100.0
        )
        assertFalse(korPrkWar, "KOR must never trigger war declaration on PRK via War Gate")

        // Invariant 2: Nuclear armed state deterrence penalty (2.50) blocks war under high escalation risk
        val warOnNuclearState = agent.evaluateWarGate(
            target = NationId.RUS,
            turn = 50,
            profile = hawkProfile,
            relation = -90.0,
            consecutiveTurnsCrisis = 5,
            predictedCombatGain = 0.50,
            defensePactCountOfDefender = 3,
            p5InterventionRisk = 0.80
        )
        assertFalse(warOnNuclearState, "Nuclear state deterrence penalty + alliance defense must block war")
    }

    @Test
    @DisplayName("Defense Budget Blended Share: Clamping and smoothing under extreme gravity and targets")
    fun testCalculateBlendedDefenseShareBounds() {
        val agent = MajorNationAgent(NationId.USA)

        // High extreme targets and gravity D > 10.0 equivalent
        val shareHigh = agent.calculateBlendedDefenseShare(
            historicalTarget = 2.0,
            modelTarget = 5.0,
            gravity = 10.0,
            previousShare = 0.50
        )
        assertTrue(shareHigh in 0.05..0.65, "Blended defense share must strictly remain in [0.05, 0.65]")

        // Negative extreme targets and negative gravity D < -5.0 equivalent
        val shareLow = agent.calculateBlendedDefenseShare(
            historicalTarget = -1.0,
            modelTarget = -2.0,
            gravity = -5.0,
            previousShare = 0.20
        )
        assertTrue(shareLow in 0.05..0.65, "Blended defense share must strictly remain in [0.05, 0.65]")
    }

    // =========================================================================
    // 2. HISTORICAL GRAVITY & DIVERGENCE TRACKER EXTREME STRESS
    // =========================================================================

    @Test
    @DisplayName("HistoricalGravity: Behavior under extreme high divergence (D > 10.0) and negative divergence (D < -5.0)")
    fun testHistoricalGravityHighAndNegativeDivergence() {
        // High divergence (D > 10.0):
        // Formula: G_raw = G_floor + (G_max - G_floor) * exp(-lambda * D_tilde)
        // With D_tilde clamped to [0.0, 1.0], D=10.0 or D=100.0 clamps D_tilde=1.0
        // G_raw = 0.10 + 0.90 * exp(-3.0) ≈ 0.144808
        val highDivergenceList = listOf(1.0, 2.0, 10.0, 50.0, 100.0, 10_000.0, Double.POSITIVE_INFINITY)
        for (d in highDivergenceList) {
            val g = HistoricalGravity.computeRawGravity(d)
            assertTrue(g >= HistoricalGravity.G_FLOOR, "G must be >= G_floor (0.10) for D=$d")
            assertTrue(g <= HistoricalGravity.G_MAX, "G must be <= G_max (1.00) for D=$d")
            assertEquals(HistoricalGravity.G_FLOOR + (HistoricalGravity.G_MAX - HistoricalGravity.G_FLOOR) * Math.exp(-3.0), g, 1e-6)
            assertEquals(GravityBand.DIVERGED, HistoricalGravity.getGravityBand(g))
        }

        // Negative divergence (D < -5.0):
        // Clamps D_tilde to 0.0 -> G_raw = 0.10 + 0.90 * exp(0) = 1.00
        val negativeDivergenceList = listOf(-0.01, -1.0, -5.0, -10.0, -100.0, Double.NEGATIVE_INFINITY)
        for (d in negativeDivergenceList) {
            val g = HistoricalGravity.computeRawGravity(d)
            assertEquals(HistoricalGravity.G_MAX, g, 1e-6, "Negative divergence must clamp to G_max=1.00")
            assertEquals(GravityBand.HISTORICAL, HistoricalGravity.getGravityBand(g))
        }
    }

    @Test
    @DisplayName("HistoricalGravity: Asymptotic Recovery Rate Limiter (+0.02/month maximum)")
    fun testHistoricalGravityAsymptoticRecovery() {
        // Monotonic recovery rate limiter: G_{t} = min(G_raw, G_{t-1} + 0.02)
        // Sudden drop is immediate (e.g. from 1.00 down to 0.1448 in 1 turn)
        val initialG = 1.00
        val droppedRaw = HistoricalGravity.computeRawGravity(1.0) // 0.1448
        val turn1 = HistoricalGravity.applyMonotonicDamping(droppedRaw, initialG)
        assertEquals(droppedRaw, turn1, 1e-6, "Gravity collapse must be instantaneous without damping delay")

        // Now world rapidly returns to D=0.0 (rawGravity = 1.00).
        // Recovery must be bounded by +0.02 per month!
        var currentG = turn1 // ~0.1448
        val rawIdeal = HistoricalGravity.computeRawGravity(0.0) // 1.00

        var monthsElapsed = 0
        while (currentG < HistoricalGravity.G_MAX - 1e-6) {
            val nextG = HistoricalGravity.applyMonotonicDamping(rawIdeal, currentG)
            val delta = nextG - currentG
            assertTrue(delta <= HistoricalGravity.MAX_MONTHLY_RECOVERY + 1e-9, "Monthly recovery delta cannot exceed +0.02: got $delta")
            currentG = nextG
            monthsElapsed++
        }

        // To climb from ~0.1448 to 1.00 at +0.02/month takes ceil((1.00 - 0.1448) / 0.02) = 43 months!
        assertEquals(43, monthsElapsed, "Recovery from deep divergence to 1.00 must require exactly 43 turns")
        assertEquals(HistoricalGravity.G_MAX, currentG, 1e-6)
    }

    @Test
    @DisplayName("HistoricalGravity: Bounds check with pathological previousGravity")
    fun testHistoricalGravityWithExtremePreviousGravity() {
        // If previous gravity was corrupted or outside normal bounds:
        val clampedNegative = HistoricalGravity.applyMonotonicDamping(0.80, -10.0)
        assertEquals(HistoricalGravity.G_FLOOR, clampedNegative, 1e-6, "Must be clamped to at least G_floor")

        val clampedExcess = HistoricalGravity.applyMonotonicDamping(1.50, 2.0)
        assertEquals(HistoricalGravity.G_MAX, clampedExcess, 1e-6, "Must be clamped to at most G_max")
    }

    @Test
    @DisplayName("DivergenceTracker: Extreme relations deviations and astronomical GDP power differences")
    fun testDivergenceTrackerAdversarialInputs() {
        // Extreme Relations: deviation far exceeds +/- 50.0
        val extremeRelations = HistoricalBaselines.CORE_BILATERAL_PAIRS.associateWith { -500.0 }
        val dRel = DivergenceTracker.calculateRelationsDivergence(1, extremeRelations)
        assertEquals(1.0, dRel, 1e-6, "Extreme relations deviation must clamp to 1.0")

        // Astronomical GDP disparity: one nation at 10^18, another at 10^-6
        val astronomicalGdp = mapOf(
            NationId.USA to 1e18,
            NationId.CHN to 1.0,
            NationId.RUS to 1e-6
        )
        val dPow = DivergenceTracker.calculatePowerDivergence(1, astronomicalGdp)
        assertTrue(dPow in 0.0..1.0, "Power divergence must remain strictly within [0.0, 1.0]")
        assertEquals(1.0, dPow, 1e-6, "Astronomical GDP distortion must clamp to 1.0")

        // Zero and negative GDP safety:
        val zeroGdp = mapOf(NationId.USA to 0.0, NationId.JPN to -500.0)
        val dPowZero = DivergenceTracker.calculatePowerDivergence(1, zeroGdp)
        assertTrue(dPowZero in 0.0..1.0, "Zero/negative GDP must not produce NaN")
        assertFalse(dPowZero.isNaN())

        // Global divergence under all-diverged components
        val dGlobalMax = DivergenceTracker.calculateGlobalDivergence(
            turn = 1,
            currentRelations = extremeRelations,
            currentGdp = astronomicalGdp,
            anchors = emptyList(),
            activeLeaders = NationId.MAJOR_NATIONS.associateWith { "FakeLeader" }
        )
        assertTrue(dGlobalMax in 0.0..1.0)
        assertTrue(dGlobalMax >= 0.70, "Global divergence under extreme deviation should be >= 0.70")
    }

    // =========================================================================
    // 3. COVERT OPS ENGINE DETECTION, BLOWBACK & EXTREME DEFICIT STRESS
    // =========================================================================

    @Test
    @DisplayName("CovertOpsEngine: Extreme Counter-Intelligence Deficit (Tier 1 Actor vs Tier 9 CI Target)")
    fun testCovertOpsExtremeCiDeficit() {
        // Extreme target defense:
        // Tier 5 + closed state (1.0) + auth (0.50) + sweep (1.0) + adapt (1.50) = CI 9.0!
        val extremeCi = CovertOpsEngine.calculateTargetCi(
            targetTier = 5,
            isAuthoritarian = true,
            isClosedState = true,
            isSweepActive = true,
            adaptScore = 10.0 // Clamped to 1.50
        )
        assertEquals(5.0 + 1.0 + 1.0 + 1.50, extremeCi, 1e-6, "CI target must clamp adaptScore to 1.50 -> 8.5")

        val op = IntelligenceOperation(
            id = "op_stress_01",
            type = ActionKey.HUMINT_RECRUIT,
            instigator = NationId.KOR, // Tier 1
            target = NationId.PRK,
            startTurn = 1,
            duration = 1
        )

        // Resolve operation 1000 times under extreme deficit (Tier 1 actor vs CI 8.5 target)
        var totalAttempts = 1000
        var successes = 0
        var detections = 0
        var attributions = 0

        for (seed in 1..totalAttempts) {
            val rng = DeterministicRng(seed.toLong() * 37L)
            val result = CovertOpsEngine.resolveOperation(
                op = op,
                actorTier = 1,
                targetCi = extremeCi,
                networkPoints = 0,
                rng = rng
            )

            if (result.success) successes++
            if (result.detected) {
                detections++
                if (result.attributed) {
                    attributions++
                    assertNotNull(result.blowbackSeverity, "Detected and attributed ops must trigger blowback")
                } else {
                    assertNull(result.blowbackSeverity, "Unattributed op must not trigger blowback")
                }
            } else {
                assertNull(result.blowbackSeverity, "Undetected op must not trigger blowback")
            }
        }

        val successRate = successes.toDouble() / totalAttempts
        val detectionRate = detections.toDouble() / totalAttempts
        val attributionRate = if (detections > 0) attributions.toDouble() / detections else 0.0

        // P_success is clamped to [0.05, 0.95] -> under severe deficit, success rate should be ~0.05
        assertTrue(successRate in 0.02..0.10, "Success rate under max deficit must be clamped near floor (0.05): got $successRate")
        // For HUMINT_RECRUIT (base detection = 0.20), detection rate is ~0.75 (0.20 * 2.125 * 1.80 = 0.765)
        assertTrue(detectionRate in 0.70..0.80, "Detection rate for HUMINT under max deficit should be ~0.76: got $detectionRate")
        // P_attribution is clamped to [0.20, 0.90] -> under severe deficit, attribution should be ~0.90
        assertTrue(attributionRate in 0.85..0.95, "Attribution rate under max deficit must be clamped near ceiling (0.90): got $attributionRate")

        // Now test POLITICAL_INFLUENCE (base detection = 0.45), which strictly hits the 0.95 ceiling
        val heavyOp = IntelligenceOperation(
            id = "op_heavy_01",
            type = ActionKey.POLITICAL_INFLUENCE,
            instigator = NationId.KOR,
            target = NationId.PRK,
            startTurn = 1,
            duration = 1
        )
        var heavyDetections = 0
        for (seed in 1..totalAttempts) {
            val rng = DeterministicRng(seed.toLong() * 41L)
            val result = CovertOpsEngine.resolveOperation(heavyOp, 1, extremeCi, 0, rng)
            if (result.detected) heavyDetections++
        }
        val heavyDetectRate = heavyDetections.toDouble() / totalAttempts
        assertTrue(heavyDetectRate in 0.92..0.98, "Heavy covert op detection must hit ceiling 0.95: got $heavyDetectRate")
    }

    @Test
    @DisplayName("CovertOpsEngine: Blowback Escalation Severity Classification across all covert actions")
    fun testCovertOpsBlowbackSeverityEscalation() {
        // Verify blowback severity tiers and non-zero penalties:
        assertEquals(BlowbackSeverity.MINOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.HUMINT_RECRUIT))
        assertEquals(BlowbackSeverity.MINOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.SIGINT_INTERCEPT))
        assertEquals(BlowbackSeverity.MINOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.BACKCHANNEL_CONTACT))

        assertEquals(BlowbackSeverity.MODERATE, CovertOpsEngine.getBlowbackSeverity(ActionKey.DISINFORMATION))
        assertEquals(BlowbackSeverity.MODERATE, CovertOpsEngine.getBlowbackSeverity(ActionKey.CYBER_INTRUSION))
        assertEquals(BlowbackSeverity.MODERATE, CovertOpsEngine.getBlowbackSeverity(ActionKey.DECEPTION))

        assertEquals(BlowbackSeverity.MAJOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.TECH_ACQUISITION))
        assertEquals(BlowbackSeverity.MAJOR, CovertOpsEngine.getBlowbackSeverity(ActionKey.INDUSTRIAL_DISRUPTION))

        assertEquals(BlowbackSeverity.SEVERE, CovertOpsEngine.getBlowbackSeverity(ActionKey.POLITICAL_INFLUENCE))

        // Check escalating diplomatic and stability consequences:
        val minor = BlowbackSeverity.MINOR
        val mod = BlowbackSeverity.MODERATE
        val maj = BlowbackSeverity.MAJOR
        val sev = BlowbackSeverity.SEVERE

        assertTrue(sev.relationDelta < maj.relationDelta && maj.relationDelta < mod.relationDelta && mod.relationDelta < minor.relationDelta,
            "Relation damage must strictly escalate with blowback severity")
        assertTrue(sev.credibilityDelta < maj.credibilityDelta && maj.credibilityDelta < mod.credibilityDelta && mod.credibilityDelta < minor.credibilityDelta,
            "Credibility damage must strictly escalate with blowback severity")
        assertTrue(sev.infamyDelta > maj.infamyDelta && maj.infamyDelta > mod.infamyDelta && mod.infamyDelta > minor.infamyDelta,
            "Infamy gain must strictly escalate with blowback severity")
    }

    @Test
    @DisplayName("CovertOpsEngine: Secret diplomacy notice gate clamping under adversarial tier gaps")
    fun testSecretNoticeGateClamping() {
        // High deficit: observer Tier 1 vs actor CI 9.0 -> P_notice clamped to 0.02
        var detectedCountDeficit = 0
        for (seed in 1..2000) {
            val noticed = CovertOpsEngine.evaluateSecretNotice(
                observerTier = 1,
                actorCi = 9.0,
                observerNetworkOnActor = 0,
                rng = DeterministicRng(seed.toLong())
            )
            if (noticed) detectedCountDeficit++
        }
        val rateDeficit = detectedCountDeficit.toDouble() / 2000
        assertTrue(rateDeficit in 0.01..0.04, "Notice rate under extreme deficit must clamp near floor 0.02: got $rateDeficit")

        // High advantage: observer Tier 5 vs actor CI 0.0, Network 100 -> formula: 0.15 + 0.25 + 0.30 = 0.70
        var detectedCountAdvantage = 0
        for (seed in 1..2000) {
            val noticed = CovertOpsEngine.evaluateSecretNotice(
                observerTier = 5,
                actorCi = 0.0,
                observerNetworkOnActor = 100,
                rng = DeterministicRng(seed.toLong())
            )
            if (noticed) detectedCountAdvantage++
        }
        val rateAdvantage = detectedCountAdvantage.toDouble() / 2000
        assertTrue(rateAdvantage in 0.67..0.73, "Notice rate with Network 100 should be ~0.70: got $rateAdvantage")

        // Max advantage reaching ceiling: observer Tier 5, actor CI 0.0, Network 150 -> 0.15 + 0.25 + 0.45 = 0.85 -> clamped to 0.80
        var detectedCountCeiling = 0
        for (seed in 1..2000) {
            val noticed = CovertOpsEngine.evaluateSecretNotice(
                observerTier = 5,
                actorCi = 0.0,
                observerNetworkOnActor = 150,
                rng = DeterministicRng(seed.toLong())
            )
            if (noticed) detectedCountCeiling++
        }
        val rateCeiling = detectedCountCeiling.toDouble() / 2000
        assertTrue(rateCeiling in 0.76..0.84, "Notice rate under max advantage must clamp near ceiling 0.80: got $rateCeiling")
    }
}
