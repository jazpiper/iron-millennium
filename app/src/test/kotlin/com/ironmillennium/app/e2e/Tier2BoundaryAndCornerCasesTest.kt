package com.ironmillennium.app.e2e

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.tech.CrashProgram
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.ResearchSlotGate
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.createDefaultAudioService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Tier 2: Boundary & Corner Cases E2E Suite")
class Tier2BoundaryAndCornerCasesTest {

    // -------------------------------------------------------------------------
    // BVA 1: Act 1 Slot 2 Gate (Turn 36 vs 37 & Prerequisite Requirements)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T2.1.1 — Act 1 Hard Gate Boundary: Turn 36 vs Turn 37 Slot 2 Rejection/Acceptance")
    fun testSlot2GateActBoundary() {
        val completedTechs = setOf(
            "tech_mil_t1_jdam",
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_composite_armor",
            "tech_aero_t1_aegis_bmd",
            "tech_it_t2_cyber_command"
        )

        // Boundary Lower: Turn 36 (Act 1 Final Turn) -> Strictly Rejected
        val statusTurn36 = ResearchSlotGate.checkSlot2(turn = 36, completedTechs = completedTechs)
        assertFalse(statusTurn36.isUnlocked, "Slot 2 must be locked at Turn 36 (Act 1 hard gate)")
        assertFalse(statusTurn36.turnSatisfied)
        assertTrue(statusTurn36.techSatisfied)
        assertTrue(statusTurn36.tierCountSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(turn = 36, completedTechs = completedTechs))

        // Boundary Exact: Turn 37 (Act 2 Opening Turn) -> Unlocked
        val statusTurn37 = ResearchSlotGate.checkSlot2(turn = 37, completedTechs = completedTechs)
        assertTrue(statusTurn37.isUnlocked, "Slot 2 must unlock at Turn 37 when all requirements are met")
        assertTrue(statusTurn37.turnSatisfied)
        assertTrue(statusTurn37.techSatisfied)
        assertTrue(statusTurn37.tierCountSatisfied)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(turn = 37, completedTechs = completedTechs))
    }

    @Test
    @DisplayName("T2.1.2 — Slot 2 Gate Prerequisite Deficit Rejection at Turn 37")
    fun testSlot2PrerequisiteDeficitRejection() {
        // Only 3 Tier 1 techs completed (deficit of 1)
        val deficitTechs = setOf(
            "tech_mil_t1_jdam",
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_composite_armor",
            "tech_it_t2_cyber_command"
        )

        val status = ResearchSlotGate.checkSlot2(turn = 37, completedTechs = deficitTechs)
        assertFalse(status.isUnlocked, "Slot 2 must be locked when fewer than 4 Tier 1 techs are completed")
        assertTrue(status.turnSatisfied)
        assertTrue(status.techSatisfied)
        assertFalse(status.tierCountSatisfied)
        assertEquals(1, ResearchSlotGate.calculateUnlockedSlots(turn = 37, completedTechs = deficitTechs))
    }

    // -------------------------------------------------------------------------
    // BVA 2: Act 2 Slot 3 Gate (Turn 72 vs 73 & Top 7 GDP Ranking)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T2.1.3 — Act 2 Hard Gate Boundary: Turn 72 vs Turn 73 Slot 3 Rejection/Acceptance")
    fun testSlot3GateActBoundary() {
        val completedTechs = setOf(
            "tech_mil_t1_jdam",
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_composite_armor",
            "tech_aero_t1_aegis_bmd",
            "tech_it_t2_cyber_command",
            "tech_mil_t2_aps_armor",
            "tech_mat_t2_carbon_nanotube",
            "tech_it_t3_cloud_soc"
        )

        // Boundary Lower: Turn 72 (Act 2 Final Turn) -> Strictly Rejected
        val statusTurn72 = ResearchSlotGate.checkSlot3(turn = 72, completedTechs = completedTechs, globalGdpRank = 1)
        assertFalse(statusTurn72.isUnlocked, "Slot 3 must be locked at Turn 72 (Act 2 hard gate)")
        assertFalse(statusTurn72.turnSatisfied)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(turn = 72, completedTechs = completedTechs, globalGdpRank = 1))

        // Boundary Exact: Turn 73 (Act 3 Opening Turn, Top 7 Rank) -> Unlocked
        val statusTurn73 = ResearchSlotGate.checkSlot3(turn = 73, completedTechs = completedTechs, globalGdpRank = 7)
        assertTrue(statusTurn73.isUnlocked, "Slot 3 must unlock at Turn 73 for Top 7 GDP nations")
        assertTrue(statusTurn73.turnSatisfied)
        assertTrue(statusTurn73.gdpRankSatisfied)
        assertEquals(3, ResearchSlotGate.calculateUnlockedSlots(turn = 73, completedTechs = completedTechs, globalGdpRank = 7))
    }

    @Test
    @DisplayName("T2.1.4 — Slot 3 GDP Ranking Gate Boundary: Rank 7 vs Rank 8 Rejection")
    fun testSlot3GdpRankBoundary() {
        val completedTechs = setOf(
            "tech_mil_t1_jdam",
            "tech_it_t1_3g_mobile",
            "tech_mat_t1_composite_armor",
            "tech_aero_t1_aegis_bmd",
            "tech_it_t2_cyber_command",
            "tech_mil_t2_aps_armor",
            "tech_mat_t2_carbon_nanotube",
            "tech_it_t3_cloud_soc"
        )

        // Boundary Upper: Rank 7 (Top 7 Boundary) -> Allowed
        val statusRank7 = ResearchSlotGate.checkSlot3(turn = 73, completedTechs = completedTechs, globalGdpRank = 7)
        assertTrue(statusRank7.isUnlocked, "Slot 3 must be unlocked for GDP Rank 7")

        // Boundary Outside: Rank 8 -> Strictly Rejected
        val statusRank8 = ResearchSlotGate.checkSlot3(turn = 73, completedTechs = completedTechs, globalGdpRank = 8)
        assertFalse(statusRank8.isUnlocked, "Slot 3 must be rejected for GDP Rank 8")
        assertFalse(statusRank8.gdpRankSatisfied)
        assertEquals(2, ResearchSlotGate.calculateUnlockedSlots(turn = 73, completedTechs = completedTechs, globalGdpRank = 8))
    }

    // -------------------------------------------------------------------------
    // BVA 3: Crash Program Emergency Circuit Breaker (Cash < 1.5x Cost)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T2.2.1 — Crash Program Circuit Breaker: 1.49x vs 1.50x Cash Threshold")
    fun testCrashProgramCircuitBreakerBoundary() {
        val monthlyCost = 30_000_000.0
        val threshold = 1.5 * monthlyCost // 45,000,000.0

        // Sub-threshold: 44,999,999.0 -> Triggers circuit breaker
        val belowCash = threshold - 1.0
        assertTrue(
            CrashProgram.shouldTriggerCircuitBreaker(belowCash, monthlyCost),
            "Circuit breaker must trigger when cash < 1.5x monthly accelerated cost"
        )

        // Threshold boundary: 45,000,000.0 -> Holds
        assertFalse(
            CrashProgram.shouldTriggerCircuitBreaker(threshold, monthlyCost),
            "Circuit breaker must not trigger when cash exactly equals 1.5x cost"
        )

        // Above threshold: 45,000,001.0 -> Holds
        assertFalse(
            CrashProgram.shouldTriggerCircuitBreaker(threshold + 1.0, monthlyCost),
            "Circuit breaker must not trigger when cash > 1.5x cost"
        )
    }

    @Test
    @DisplayName("T2.2.2 — ResearchManager Automatic Circuit Breaker Execution")
    fun testResearchManagerCircuitBreakerExecution() {
        val manager = ResearchManager()
        val techId = "tech_mil_t1_jdam" // $1.5B cost over 4 months -> $375M/mo base, $1,125M/mo crash

        val started = manager.startResearch(techId, turn = 1, isAccelerated = true)
        assertTrue(started, "Should start accelerated research")
        assertTrue(manager.getProject(techId)!!.isAccelerated)

        // Tick with very low treasury ($10M < 1.5 * $1.125B)
        val result = manager.tickMonth(turn = 1, treasuryMoney = 10_000_000.0)
        assertTrue(result.circuitBreakerTriggered, "Circuit breaker must fire in tickMonth")

        // Acceleration should be force-cancelled back to 1.0x normal
        val project = manager.getProject(techId)!!
        assertFalse(project.isAccelerated, "Project must be reverted to normal speed")
        assertEquals(0, project.consecutiveAcceleratedMonths)
    }

    // -------------------------------------------------------------------------
    // BVA 4: High Debt Nation Stability Survival (JPN 135% & RUS 95%)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T2.3.1 — Japan 135% Debt-to-GDP Macroeconomic Solvency over 24 Months")
    fun testJapanHighDebtStability() {
        val jpnState = NationStateFactory.createSimulationState("JPN")
        val engine = IronMillenniumEngine(jpnState)

        val policy = PolicyControls(
            defenseShare = 0.15,
            infraShare = 0.35,
            rdShare = 0.25,
            socialShare = 0.25,
            targetDoctrine = TacticalDoctrine.DEEP_DEFENSE,
            oilImportTarget = 0.0,
            steelImportTarget = 0.0
        )

        for (m in 1..24) {
            val snapshot = engine.step(policy)
            assertTrue(snapshot.gdp > 0.0, "JPN GDP must remain strictly positive at month $m")
            assertTrue(snapshot.money > 0.0, "JPN treasury cash must remain positive at month $m")
            assertTrue(snapshot.stability > 10.0, "JPN stability must not collapse into revolution at month $m")
            assertTrue(snapshot.inflation.isFinite(), "JPN inflation must be finite")
            assertTrue(snapshot.unemployment in 1.5..15.0, "JPN unemployment must remain bounded")
        }
    }

    @Test
    @DisplayName("T2.3.2 — Russia 95% Debt-to-GDP & 45% Stability Survival over 24 Months")
    fun testRussiaHighDebtLowStabilitySurvival() {
        val rusState = NationStateFactory.createSimulationState("RUS")
        val engine = IronMillenniumEngine(rusState)

        val policy = PolicyControls(
            defenseShare = 0.20,
            infraShare = 0.20,
            rdShare = 0.20,
            socialShare = 0.35,
            targetDoctrine = TacticalDoctrine.FIREPOWER,
            oilImportTarget = 50.0,
            steelImportTarget = 20.0
        )

        for (m in 1..24) {
            val snapshot = engine.step(policy)
            assertTrue(snapshot.gdp > 0.0, "RUS GDP must remain strictly positive at month $m")
            assertTrue(snapshot.stability in 0.0..100.0, "RUS stability must survive within [0, 100] at month $m")
            assertTrue(snapshot.money >= 0.0, "RUS treasury must not be negative at month $m")
            assertFalse(snapshot.armisticePressure.isNaN(), "APS must be a valid number")
        }
    }

    // -------------------------------------------------------------------------
    // BVA 5: Headless Audio Safety (No IllegalArgumentException)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T2.4.1 — Headless Audio Safety Fallback")
    fun testHeadlessAudioSafetyFallback() {
        // createDefaultAudioService() must instantiate safely regardless of hardware mixers
        val audioService = createDefaultAudioService()
        assertNotNull(audioService, "Audio service must instantiate")

        assertDoesNotThrow {
            audioService.playSfx(AudioClipId.ALERT_KLAXON)
            audioService.playSfx("alarm_siren")
            audioService.playLoop(AudioClipId.BUNKER_AMBIENT)
            audioService.stopLoop()
            audioService.stopAll()
        }
    }
}
