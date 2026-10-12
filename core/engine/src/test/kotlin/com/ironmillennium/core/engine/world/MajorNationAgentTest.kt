package com.ironmillennium.core.engine.world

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

        // Invalid boundaries check
        assertThrows(IllegalArgumentException::class.java) {
            PersonalityVector(1.5, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PersonalityVector(-0.1, 0.5, 0.5, 0.5, 0.5, 0.5, 0.5)
        }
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
            consecutiveTurnsCrisis = 5,
            activeWarAnchor = false,
            isAllianceObligation = false,
            aggressionScore = 50.0
        )
        assertFalse(korWarOnPrk, "한반도 정전협정 상비 상태는 자동 개전에서 제외되어야 함")

        // 2. Direct US-Russia nuclear war is suppressed by NukePenalty = 2.50
        val usWarOnRussia = usaAgent.evaluateWarGate(
            target = NationId.RUS,
            turn = 40,
            profile = bush,
            relation = -75.0,
            consecutiveTurnsCrisis = 3,
            activeWarAnchor = false,
            isAllianceObligation = false,
            aggressionScore = 70.0,
            predictedCombatGain = 0.60
        )
        assertFalse(usWarOnRussia, "핵보유국 간 직접 전쟁은 NukePenalty로 인해 억제되어야 함")

        // 3. Historical Iraq War Anchor triggers war declaration
        val usWarOnIraq = usaAgent.evaluateWarGate(
            target = NationId.IRQ,
            turn = 39,
            profile = bush,
            relation = -75.0,
            consecutiveTurnsCrisis = 3,
            activeWarAnchor = true, // ANC_2003_03_IRAQ_INVASION active
            isAllianceObligation = false,
            aggressionScore = 85.0,
            predictedCombatGain = 0.80,
            regionalGravity = 0.90
        )
        assertTrue(usWarOnIraq, "역사 앵커와 위기 요건을 갖춘 이라크 개전은 승인되어야 함")
    }
}
