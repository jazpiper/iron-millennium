package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.agent.LeaderProfile
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.MajorNationAgent
import com.ironmillennium.core.engine.world.agent.PersonalityVector
import com.ironmillennium.core.engine.world.agent.StrategicGoal
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchorRegistry
import com.ironmillennium.core.engine.world.math.DeterministicRng
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class MajorNationAgentTest {

    @Test
    fun testPersonalityVectorValidationAndUtilityWeights() {
        val pv = PersonalityVector(
            aggression = 0.75,
            riskTolerance = 0.65,
            multilateralism = 0.30,
            econPriority = 0.45,
            treatyFidelity = 0.55,
            opportunism = 0.40,
            prestige = 0.90
        )

        val weightsDemocracy = pv.toUtilityWeights(isDemocracy = true)
        assertEquals(0.60 + 0.40 * 0.75, weightsDemocracy.wSec, 1e-6)
        assertEquals(0.40 + 0.80 * 0.45, weightsDemocracy.wEcon, 1e-6)
        assertEquals(0.20 + 0.80 * 0.90, weightsDemocracy.wPres, 1e-6)
        assertEquals(0.30 + 0.70 * 0.30, weightsDemocracy.wRel, 1e-6)
        assertEquals(1.20 * (1.0 - 0.65), weightsDemocracy.wRisk, 1e-6)
        assertEquals(2.00 * 0.55, weightsDemocracy.wFid, 1e-6)
        assertEquals(0.40, weightsDemocracy.wOpp, 1e-6)
        assertEquals(0.80, weightsDemocracy.wDom, 1e-6)

        val weightsAuth = pv.toUtilityWeights(isDemocracy = false)
        assertEquals(0.40, weightsAuth.wDom, 1e-6)
    }

    @Test
    fun testPersonalityVectorRejectsOutOfRangeNaNAndInfinity() {
        val invalidValues = listOf(
            -1.0, -0.0001, 1.0001, 2.0, 100.0,
            Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
        )
        for (invalid in invalidValues) {
            for (dimension in 0 until 7) {
                val values = DoubleArray(7) { 0.5 }.also { it[dimension] = invalid }
                assertThrows(IllegalArgumentException::class.java, {
                    PersonalityVector(values[0], values[1], values[2], values[3], values[4], values[5], values[6])
                }, "Expected failure for dimension $dimension = $invalid")
            }
        }
    }

    @Test
    fun testAllOnesPersonalityGivesExtremeWeightsAndFinitePositiveWarUtility() {
        val maxPv = PersonalityVector(1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0)
        val weightsDem = maxPv.toUtilityWeights(isDemocracy = true)
        assertEquals(1.00, weightsDem.wSec, 1e-6)
        assertEquals(1.20, weightsDem.wEcon, 1e-6)
        assertEquals(1.00, weightsDem.wPres, 1e-6)
        assertEquals(1.00, weightsDem.wRel, 1e-6)
        assertEquals(0.00, weightsDem.wRisk, 1e-6)
        assertEquals(2.00, weightsDem.wFid, 1e-6)
        assertEquals(1.00, weightsDem.wOpp, 1e-6)
        assertEquals(0.80, weightsDem.wDom, 1e-6)

        val profile = LeaderProfile(
            nation = NationId.USA,
            name = "HyperHawk Leader",
            turnRange = 1..120,
            personaSeed = "[SEED:P2_HAWK]",
            personality = maxPv,
            goals = listOf(StrategicGoal.COUNTER_TERROR, StrategicGoal.REGIME_CHANGE_IRQ)
        )
        val scored = MajorNationAgent(NationId.USA).scoreAction(
            action = CandidateAction(slot = DecisionSlot.DIPLOMACY, key = ActionKey.DECLARE_WAR, target = NationId.IRQ, ppCost = 20, moneyCost = 15.0),
            turn = 40,
            profile = profile,
            relationWithTarget = -80.0,
            threatFromTarget = 90.0,
            regionalGravity = 0.50,
            activeAnchors = emptyList(),
            rng = DeterministicRng(12345L)
        )
        assertTrue(scored.utility.isFinite(), "Utility must never be NaN or infinite")
        assertTrue(scored.utility > 0.0, "Hyper-hawk against high-threat target should evaluate positive utility")
    }

    @Test
    fun testAllZerosPersonalityGivesBaseWeightsAndSeverelyPenalisesWar() {
        val zeroPv = PersonalityVector(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        val weightsAuth = zeroPv.toUtilityWeights(isDemocracy = false)
        assertEquals(0.60, weightsAuth.wSec, 1e-6)
        assertEquals(0.40, weightsAuth.wEcon, 1e-6)
        assertEquals(0.20, weightsAuth.wPres, 1e-6)
        assertEquals(0.30, weightsAuth.wRel, 1e-6)
        assertEquals(1.20, weightsAuth.wRisk, 1e-6)
        assertEquals(0.00, weightsAuth.wFid, 1e-6)
        assertEquals(0.00, weightsAuth.wOpp, 1e-6)
        assertEquals(0.40, weightsAuth.wDom, 1e-6)

        val profile = LeaderProfile(
            nation = NationId.DEU,
            name = "UltraPassive Leader",
            turnRange = 1..120,
            personaSeed = "[SEED:P3_DOVE]",
            personality = zeroPv,
            goals = listOf(StrategicGoal.FREE_TRADE)
        )
        val scoredWar = MajorNationAgent(NationId.DEU).scoreAction(
            action = CandidateAction(slot = DecisionSlot.DIPLOMACY, key = ActionKey.DECLARE_WAR, target = NationId.RUS, ppCost = 30, moneyCost = 20.0),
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
    fun testLeaderProfileCatalogCompleteness() {
        // Verify all 10 major nations have leader profiles covering turn 1 to 120
        for (nation in NationId.MAJOR_NATIONS) {
            for (turn in listOf(1, 15, 35, 75, 105, 120)) {
                val profile = LeaderProfileCatalog.getProfile(nation, turn)
                assertNotNull(profile)
                assertEquals(nation, profile.nation)
                assertTrue(profile.name.isNotBlank())
                assertTrue(profile.goals.isNotEmpty())
                assertTrue(profile.personaSeed.startsWith("[SEED:"))
            }
        }

        // Specific historical leader assertions
        val bush = LeaderProfileCatalog.getProfile(NationId.USA, 35)
        assertTrue(bush.name.contains("부시") || bush.name.contains("Bush"))
        assertEquals(0.75, bush.personality.aggression, 1e-6)
        assertTrue(bush.goals.contains(StrategicGoal.COUNTER_TERROR))

        val putin = LeaderProfileCatalog.getProfile(NationId.RUS, 50)
        assertTrue(putin.name.contains("푸틴") || putin.name.contains("Putin"))
        assertEquals(0.70, putin.personality.aggression, 1e-6)
        assertTrue(putin.goals.contains(StrategicGoal.NEAR_ABROAD))

        val hu = LeaderProfileCatalog.getProfile(NationId.CHN, 50)
        assertTrue(hu.name.contains("후진타오") || hu.name.contains("Hu"))
        assertEquals(0.90, hu.personality.econPriority, 1e-6)
    }

    @Test
    fun testLeaderTimelineFollowsHistoryAndClampsOutsideTheCampaign() {
        val expected = listOf(
            Triple(NationId.USA, 1, "클린턴"), Triple(NationId.USA, 20, "부시"), Triple(NationId.USA, 110, "오바마"),
            Triple(NationId.CHN, 10, "장쩌민"), Triple(NationId.CHN, 40, "후진타오"),
            Triple(NationId.RUS, 50, "푸틴"), Triple(NationId.RUS, 110, "메드베데프"),
            Triple(NationId.KOR, 10, "김대중"), Triple(NationId.KOR, 50, "노무현"), Triple(NationId.KOR, 105, "이명박")
        )
        for ((nation, turn, name) in expected) {
            assertTrue(LeaderProfileCatalog.getProfile(nation, turn).name.contains(name), "$nation T$turn must be $name")
        }
        for (nation in listOf(NationId.USA, NationId.KOR, NationId.JPN, NationId.RUS, NationId.CHN)) {
            assertEquals(LeaderProfileCatalog.getProfile(nation, 1).name, LeaderProfileCatalog.getProfile(nation, 0).name, "$nation T0 clamps to T1")
            assertEquals(LeaderProfileCatalog.getProfile(nation, 120).name, LeaderProfileCatalog.getProfile(nation, 125).name, "$nation T125 keeps the T120 leader")
        }
    }

    @Test
    fun testThreatAndAggressionCalculations() {
        val usaAgent = MajorNationAgent(NationId.USA)

        // Base Threat calculation
        val threat1 = usaAgent.calculateThreat(
            target = NationId.RUS,
            msSelf = 5000.0,
            msTarget = 3000.0,
            relation = -40.0,
            infamyTarget = 10.0,
            sameRegion = false,
            hasDefensePact = false
        )
        assertTrue(threat1 in 0.0..100.0)

        // Defense pact reduces threat
        val threatWithPact = usaAgent.calculateThreat(
            target = NationId.RUS,
            msSelf = 5000.0,
            msTarget = 3000.0,
            relation = -40.0,
            infamyTarget = 10.0,
            sameRegion = false,
            hasDefensePact = true
        )
        assertEquals(threat1 - 20.0, threatWithPact, 1e-6)

        // Same region increases threat
        val threatSameRegion = usaAgent.calculateThreat(
            target = NationId.RUS,
            msSelf = 5000.0,
            msTarget = 3000.0,
            relation = -40.0,
            infamyTarget = 10.0,
            sameRegion = true,
            hasDefensePact = false
        )
        assertEquals(threat1 + 15.0, threatSameRegion, 1e-6)

        // Worse relations and infamy raise threat
        val threatHostile = usaAgent.calculateThreat(
            target = NationId.RUS,
            msSelf = 5000.0,
            msTarget = 3000.0,
            relation = -80.0,
            infamyTarget = 50.0,
            sameRegion = false,
            hasDefensePact = false
        )
        assertTrue(threatHostile > threat1, "Hostile relation and infamy must increase threat")

        // Aggression calculation
        val agg = usaAgent.calculateAggression(
            target = NationId.IRQ,
            aggressionA = 0.75,
            msSelf = 5000.0,
            msTarget = 700.0,
            relation = -70.0,
            grievance = 50.0,
            hasGoalConflict = true,
            peaceHazard = 10.0
        )
        assertTrue(agg >= 80.0) // Strong aggression against Iraq
        val calm = usaAgent.calculateAggression(
            target = NationId.IRQ,
            aggressionA = 0.75,
            msSelf = 5000.0,
            msTarget = 700.0,
            relation = 30.0,
            grievance = 0.0,
            hasGoalConflict = false,
            peaceHazard = 0.0
        )
        assertTrue(agg > calm, "Grievance, hostility and goal conflict must raise aggression: $agg vs $calm")
    }

    @Test
    fun testThreatAndAggressionStayBoundedUnderExtremeInputs() {
        val agent = MajorNationAgent(NationId.USA)

        // Zero military strength on both sides must not divide by zero
        val threatZeroMs = agent.calculateThreat(target = NationId.RUS, msSelf = 0.0, msTarget = 0.0, relation = 0.0)
        assertFalse(threatZeroMs.isNaN())
        assertTrue(threatZeroMs in 0.0..100.0)

        assertEquals(0.0, agent.calculateThreat(target = NationId.GEO, msSelf = 1_000_000.0, msTarget = 1.0, relation = 50.0), 1.0)
        assertEquals(100.0, agent.calculateThreat(target = NationId.CHN, msSelf = 0.0, msTarget = 1_000_000.0, relation = -100.0, infamyTarget = 100.0), 1e-6)
        assertEquals(100.0, agent.calculateThreat(target = NationId.PRK, msSelf = 100.0, msTarget = 100.0, relation = -1000.0), 1e-6)
        assertEquals(
            100.0,
            agent.calculateAggression(target = NationId.PRK, aggressionA = 1.0, msSelf = 500.0, msTarget = 10.0, relation = -500.0, grievance = 500.0),
            1e-6
        )
    }

    @Test
    fun testBlendedDefenseShareSmoothsTowardTargetWithinBounds() {
        val agent = MajorNationAgent(NationId.USA)
        val blended = agent.calculateBlendedDefenseShare(historicalTarget = 0.35, modelTarget = 0.45, gravity = 0.80, previousShare = 0.32)
        assertTrue(blended in 0.05..0.65)
        assertTrue(blended > 0.32, "A target above the previous share must smooth upwards")

        val shareHigh = agent.calculateBlendedDefenseShare(historicalTarget = 2.0, modelTarget = 5.0, gravity = 10.0, previousShare = 0.50)
        assertTrue(shareHigh in 0.05..0.65, "Blended defense share must strictly remain in [0.05, 0.65]")
        val shareLow = agent.calculateBlendedDefenseShare(historicalTarget = -1.0, modelTarget = -2.0, gravity = -5.0, previousShare = 0.20)
        assertTrue(shareLow in 0.05..0.65, "Blended defense share must strictly remain in [0.05, 0.65]")
    }

    @Test
    fun testTheaterPostureFollowsThreatThresholdsAndWar() {
        val agent = MajorNationAgent(NationId.USA)
        assertEquals(ActionKey.POSTURE_PEACE, agent.determineTheaterPosture(threat = 30.0, isAtWar = false))
        assertEquals(ActionKey.POSTURE_ALERT, agent.determineTheaterPosture(threat = 65.0, isAtWar = false))
        assertEquals(ActionKey.POSTURE_MOBILIZED, agent.determineTheaterPosture(threat = 85.0, isAtWar = false))
        assertEquals(ActionKey.POSTURE_WAR, agent.determineTheaterPosture(threat = 50.0, isAtWar = true))
    }

    @Test
    fun testActionUtilityScoring() {
        val usaAgent = MajorNationAgent(NationId.USA)
        val profile = LeaderProfileCatalog.getProfile(NationId.USA, 35) // Bush
        val anchors = HistoricalAnchorRegistry.createAnchors()
        val rng = DeterministicRng(12345L)

        val candidate = CandidateAction(
            key = ActionKey.SUSPEND_AID,
            target = NationId.PRK,
            slot = DecisionSlot.DIPLOMACY,
            ppCost = 10
        )

        val scored = usaAgent.scoreAction(
            action = candidate,
            turn = 34,
            profile = profile,
            relationWithTarget = -58.0,
            threatFromTarget = 65.0,
            regionalGravity = 0.80,
            activeAnchors = anchors,
            rng = rng
        )

        assertTrue(scored.utility > 0.50, "Bush 대북 원조 중단 효용은 양수여야 함: ${scored.utility}")
        assertTrue(scored.rationale.isNotEmpty())
    }

    @Test
    fun testWarGateMechanics() {
        val usaAgent = MajorNationAgent(NationId.USA)
        val bush = LeaderProfileCatalog.getProfile(NationId.USA, 38) // Bush at Iraq war turn

        // 1. KOR-PRK Armistice exception: KOR does not declare war on PRK even with R = -75
        val korAgent = MajorNationAgent(NationId.KOR)
        val dj = LeaderProfileCatalog.getProfile(NationId.KOR, 10)
        val korWarOnPrk = korAgent.evaluateWarGate(
            target = NationId.PRK,
            turn = 10,
            profile = dj,
            relation = -75.0,
            consecutiveCrisisTurns = 5,
            activeWarAnchor = false,
            isAllianceObligation = false,
            aggression = 0.50
        )
        assertFalse(korWarOnPrk, "한반도 정전협정 상비 상태는 자동 개전에서 제외되어야 함")

        // 2. Direct US-Russia nuclear war is suppressed by NukePenalty = 2.50
        val usWarOnRussia = usaAgent.evaluateWarGate(
            target = NationId.RUS,
            turn = 40,
            profile = bush,
            relation = -75.0,
            consecutiveCrisisTurns = 3,
            activeWarAnchor = false,
            isAllianceObligation = false,
            aggression = 0.70,
            predictedCombatGain = 0.60
        )
        assertFalse(usWarOnRussia, "핵보유국 간 직접 전쟁은 NukePenalty로 인해 억제되어야 함")

        // 3. Historical Iraq War Anchor triggers war declaration
        val usWarOnIraq = usaAgent.evaluateWarGate(
            target = NationId.IRQ,
            turn = 39,
            profile = bush,
            relation = -75.0,
            consecutiveCrisisTurns = 3,
            activeWarAnchor = true, // ANC_2003_03_IRAQ_INVASION active
            isAllianceObligation = false,
            aggression = 0.85,
            predictedCombatGain = 0.80,
            regionalGravity = 0.90
        )
        assertTrue(usWarOnIraq, "역사 앵커와 위기 요건을 갖춘 이라크 개전은 승인되어야 함")
    }

    @Test
    fun testWarGateHoldsAgainstAMaximallyHawkishLeader() {
        val hawkProfile = LeaderProfile(
            nation = NationId.USA,
            name = "SuperHawk",
            turnRange = 1..120,
            personaSeed = "[SEED:P2_HAWK]",
            personality = PersonalityVector(1.0, 1.0, 0.0, 0.0, 0.0, 1.0, 1.0),
            goals = listOf(StrategicGoal.COUNTER_TERROR)
        )
        val korPrkWar = MajorNationAgent(NationId.KOR).evaluateWarGate(
            target = NationId.PRK, turn = 50, profile = hawkProfile, relation = -100.0, consecutiveCrisisTurns = 10, aggression = 1.0
        )
        assertFalse(korPrkWar, "KOR must never trigger war declaration on PRK via War Gate")

        val warOnNuclearState = MajorNationAgent(NationId.USA).evaluateWarGate(
            target = NationId.RUS, turn = 50, profile = hawkProfile, relation = -90.0, consecutiveCrisisTurns = 5,
            predictedCombatGain = 0.50, defensePactCountOfDefender = 3, p5InterventionRisk = 0.80
        )
        assertFalse(warOnNuclearState, "Nuclear state deterrence penalty + alliance defense must block war")
    }
}
