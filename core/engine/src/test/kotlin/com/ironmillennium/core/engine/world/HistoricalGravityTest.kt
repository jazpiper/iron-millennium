package com.ironmillennium.core.engine.world

import com.ironmillennium.core.engine.world.gravity.DivergenceTracker
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchorRegistry
import com.ironmillennium.core.engine.world.gravity.HistoricalBaselines
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class HistoricalGravityTest {

    @Test
    fun testElevenCanonicalHistoricalAnchorsExist() {
        val anchors = HistoricalAnchorRegistry.createAnchors()
        assertEquals(11, anchors.size, "11개의 표준 역사 앵커가 정확히 등록되어야 함")

        val ids = anchors.map { it.id }.toSet()
        assertTrue(ids.contains("ANC_2001_10_AFGHAN_OP"))
        assertTrue(ids.contains("ANC_2002_10_HEU_CONFRONT"))
        assertTrue(ids.contains("ANC_2003_02_UN_IRAQ_OPPOSE"))
        assertTrue(ids.contains("ANC_2003_03_IRAQ_INVASION"))
        assertTrue(ids.contains("ANC_2003_08_SIX_PARTY"))
        assertTrue(ids.contains("ANC_2005_04_JPN_UNSC_BID"))
        assertTrue(ids.contains("ANC_2006_01_GAS_CUTOFF"))
        assertTrue(ids.contains("ANC_2006_10_PRK_TEST_SANCTION"))
        assertTrue(ids.contains("ANC_2008_08_GEORGIA_WAR"))
        assertTrue(ids.contains("ANC_2008_10_US_IND_NUCLEAR"))
        assertTrue(ids.contains("ANC_2008_11_G20_SWAP"))
    }

    @Test
    fun testTemporalRampFunction() {
        val anchors = HistoricalAnchorRegistry.createAnchors()
        val iraqInvasion = anchors.first { it.id == "ANC_2003_03_IRAQ_INVASION" } // window: 38..41

        // t < start - 4 (t < 34): ramp = 0.0
        assertEquals(0.0, iraqInvasion.ramp(33), 1e-6)

        // start - 4 <= t < start: linear ramp 0.20 * (t - (38 - 4)) = 0.20 * (t - 34)
        assertEquals(0.20, iraqInvasion.ramp(35), 1e-6)
        assertEquals(0.60, iraqInvasion.ramp(37), 1e-6)

        // within window 38..41: ramp = 1.00
        assertEquals(1.00, iraqInvasion.ramp(38), 1e-6)
        assertEquals(1.00, iraqInvasion.ramp(40), 1e-6)
        assertEquals(1.00, iraqInvasion.ramp(41), 1e-6)

        // after window t > 41: ramp = 0.00
        assertEquals(0.0, iraqInvasion.ramp(42), 1e-6)
    }

    @Test
    fun testHistoricalGravityCalculationAndMonotonicDamping() {
        // Zero divergence -> G_max = 1.00
        val gZero = HistoricalGravity.computeRawGravity(0.0)
        assertEquals(1.00, gZero, 1e-6)

        // Divergence 0.50 -> ~0.30
        val gHalf = HistoricalGravity.computeRawGravity(0.50)
        assertTrue(gHalf in 0.29..0.31, "D=0.50에서 G는 약 0.30이어야 함: $gHalf")

        // Complete divergence 1.00 -> G_floor + (1 - 0.1)*exp(-3) ~ 0.14
        val gFull = HistoricalGravity.computeRawGravity(1.0)
        assertTrue(gFull in 0.10..0.16)

        // Monotonic damping rule:
        // A single turn collapse is allowed immediately:
        val dropped = HistoricalGravity.applyMonotonicDamping(rawGravity = 0.30, previousGravity = 0.90)
        assertEquals(0.30, dropped, 1e-6, "하락은 즉시 반영되어야 함")

        // Recovery is capped at +0.02 / month:
        val recovered = HistoricalGravity.applyMonotonicDamping(rawGravity = 0.80, previousGravity = 0.30)
        assertEquals(0.32, recovered, 1e-6, "회복은 월 최대 +0.02로 제한되어야 함")
    }

    @Test
    fun testDivergenceTrackerComponents() {
        // Base state matching history perfectly
        val rels = mutableMapOf<Pair<NationId, NationId>, Double>()
        for (pair in HistoricalBaselines.CORE_BILATERAL_PAIRS) {
            val r = HistoricalBaselines.getHistoricalRelation(pair, 1)
            rels[pair] = r
            rels[pair.second to pair.first] = r
        }

        val dRelZero = DivergenceTracker.calculateRelationsDivergence(1, rels)
        assertEquals(0.0, dRelZero, 1e-6)

        // Introduce relation deviation
        val deviatedRels = rels.toMutableMap()
        deviatedRels[NationId.USA to NationId.RUS] = -50.0 // deviated from +45 by 95 points
        val dRelDev = DivergenceTracker.calculateRelationsDivergence(1, deviatedRels)
        assertTrue(dRelDev > 0.0, "관계도 편차 발생 시 D_rel > 0 이어야 함: $dRelDev")

        // Power divergence with identical GDP -> 0.0
        val dPowZero = DivergenceTracker.calculatePowerDivergence(1, HistoricalBaselines.BASE_GDP_2000)
        assertEquals(0.0, dPowZero, 1e-6)

        // Global divergence clamp check
        val gDiv = DivergenceTracker.calculateGlobalDivergence(
            turn = 1,
            currentRelations = deviatedRels,
            currentGdp = HistoricalBaselines.BASE_GDP_2000,
            anchors = HistoricalAnchorRegistry.createAnchors(),
            activeLeaders = emptyMap()
        )
        assertTrue(gDiv in 0.0..1.0)
    }
}
