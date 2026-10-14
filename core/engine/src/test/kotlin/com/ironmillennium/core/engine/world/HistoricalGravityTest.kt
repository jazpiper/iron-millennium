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

        assertEquals(GravityBand.HISTORICAL, HistoricalGravity.getGravityBand(0.75))
        assertEquals(GravityBand.DRIFTING, HistoricalGravity.getGravityBand(0.45))
        assertEquals(GravityBand.DIVERGED, HistoricalGravity.getGravityBand(0.20))
    }

    @Test
    fun testGravityClampsUnderExtremeDivergence() {
        // D is clamped to [0, 1]: any D >= 1 gives G_floor + (G_max - G_floor) * exp(-3), any D <= 0 gives G_max.
        for (d in listOf(1.0, 2.0, 10.0, 50.0, 100.0, 10_000.0, Double.POSITIVE_INFINITY)) {
            val g = HistoricalGravity.computeRawGravity(d)
            assertEquals(HistoricalGravity.G_FLOOR + (HistoricalGravity.G_MAX - HistoricalGravity.G_FLOOR) * Math.exp(-3.0), g, 1e-6, "D=$d")
            assertEquals(GravityBand.DIVERGED, HistoricalGravity.getGravityBand(g))
        }
        for (d in listOf(-0.01, -1.0, -5.0, -10.0, -100.0, Double.NEGATIVE_INFINITY)) {
            val g = HistoricalGravity.computeRawGravity(d)
            assertEquals(HistoricalGravity.G_MAX, g, 1e-6, "Negative divergence must clamp to G_max: D=$d")
            assertEquals(GravityBand.HISTORICAL, HistoricalGravity.getGravityBand(g))
        }
    }

    @Test
    fun testRecoveryFromFullDivergenceTakesFortyThreeMonths() {
        val droppedRaw = HistoricalGravity.computeRawGravity(1.0)
        var currentG = HistoricalGravity.applyMonotonicDamping(droppedRaw, 1.00)
        assertEquals(droppedRaw, currentG, 1e-6, "Gravity collapse must be instantaneous")

        var monthsElapsed = 0
        while (currentG < HistoricalGravity.G_MAX - 1e-6) {
            val nextG = HistoricalGravity.applyMonotonicDamping(HistoricalGravity.computeRawGravity(0.0), currentG)
            assertTrue(nextG - currentG <= HistoricalGravity.MAX_MONTHLY_RECOVERY + 1e-9, "Monthly recovery cannot exceed +0.02: ${nextG - currentG}")
            currentG = nextG
            monthsElapsed++
        }
        // ceil((1.00 - 0.1448) / 0.02) = 43
        assertEquals(43, monthsElapsed)
        assertEquals(HistoricalGravity.G_MAX, currentG, 1e-6)
    }

    @Test
    fun testDampingClampsACorruptPreviousGravity() {
        assertEquals(HistoricalGravity.G_FLOOR, HistoricalGravity.applyMonotonicDamping(0.80, -10.0), 1e-6)
        assertEquals(HistoricalGravity.G_MAX, HistoricalGravity.applyMonotonicDamping(1.50, 2.0), 1e-6)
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

        val regional = DivergenceTracker.calculateRegionalDivergence(
            region = Region.EAST_ASIA,
            globalDivergence = gDiv,
            turn = 1,
            currentRelations = deviatedRels,
            anchors = HistoricalAnchorRegistry.createAnchors()
        )
        assertTrue(regional in 0.0..1.0, "Regional divergence must be in [0, 1]: $regional")
    }

    @Test
    fun testDivergenceClampsUnderExtremeRelationsAndGdp() {
        val extremeRelations = HistoricalBaselines.CORE_BILATERAL_PAIRS.associateWith { -500.0 }
        assertEquals(1.0, DivergenceTracker.calculateRelationsDivergence(1, extremeRelations), 1e-6)

        val astronomicalGdp = mapOf(NationId.USA to 1e18, NationId.CHN to 1.0, NationId.RUS to 1e-6)
        assertEquals(1.0, DivergenceTracker.calculatePowerDivergence(1, astronomicalGdp), 1e-6)

        val dPowZero = DivergenceTracker.calculatePowerDivergence(1, mapOf(NationId.USA to 0.0, NationId.JPN to -500.0))
        assertFalse(dPowZero.isNaN())
        assertTrue(dPowZero in 0.0..1.0, "Zero/negative GDP must stay in range: $dPowZero")

        val dGlobalMax = DivergenceTracker.calculateGlobalDivergence(
            turn = 1,
            currentRelations = extremeRelations,
            currentGdp = astronomicalGdp,
            anchors = emptyList(),
            activeLeaders = NationId.MAJOR_NATIONS.associateWith { "FakeLeader" }
        )
        assertTrue(dGlobalMax in 0.70..1.0, "Global divergence under extreme deviation: $dGlobalMax")
    }
}
