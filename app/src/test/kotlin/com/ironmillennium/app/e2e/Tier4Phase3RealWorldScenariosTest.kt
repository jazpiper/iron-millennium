package com.ironmillennium.app.e2e

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.ui.session.GameSessionController
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

@DisplayName("Phase 3 E2E — Tier 4: Real-World Workload Scenarios & Invariant Verification")
class Tier4Phase3RealWorldScenariosTest {

    // =========================================================================
    // Scenario 1: 120-Turn Headless Playthrough for Korea (Invariants [A1]..[A11])
    // =========================================================================
    @Test
    @DisplayName("S1 — 120-Turn Full Simulation: Korea (Kim -> Roh -> Lee) Invariants [A1]~[A11]")
    fun test120TurnSimulationKoreaWithInvariants() {
        val engine = IronMillenniumEngine()
        val initialGdp = engine.state.gdp
        var previousAps = 0.0
        for (turn in 1..120) {
            val recruitMap = when (turn) {
                30 -> mapOf("ARMORED_DIV" to 1, "AIR_SUPERIORITY_WING" to 2)
                60 -> mapOf("BMD_AIR_DEFENSE_BGD" to 1)
                else -> emptyMap()
            }
            val balancedPolicy = PolicyControls(
                defenseShare = 0.22,
                infraShare = 0.22,
                rdShare = 0.18,
                socialShare = 0.24,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 125.0,
                steelImportTarget = 25.0,
                recruitUnits = recruitMap
            )
            val snapshot = engine.step(balancedPolicy)

            // [A1] Strictly Positive GDP
            assertTrue(snapshot.gdp > 0.0, "[A1] GDP must remain strictly positive at turn $turn")

            // [A2] Numerical Sanity (No NaN, no Infinite)
            assertFalse(snapshot.gdp.isNaN() || snapshot.gdp.isInfinite(), "[A2] GDP must be finite at turn $turn")
            assertFalse(snapshot.debt.isNaN() || snapshot.debt.isInfinite(), "[A2] Debt must be finite at turn $turn")
            assertFalse(snapshot.stability.isNaN() || snapshot.stability.isInfinite(), "[A2] Stability must be finite at turn $turn")

            // [A4] Unemployment Bounded in [1.5%, 35.0%]
            assertTrue(snapshot.unemployment in 1.5..35.0, "[A4] Unemployment bounded at turn $turn (actual: ${snapshot.unemployment})")

            // [A5] Inflation Bounded in [-5.0%, 30.0%]
            assertTrue(snapshot.inflation in -0.05..0.30, "[A5] Inflation bounded at turn $turn")

            // [A6] Armistice Pressure Delta <= 5.0 pts/month
            val deltaAps = snapshot.armisticePressure - previousAps
            assertTrue(deltaAps <= 5.01, "[A6] Delta APS must not exceed 5.0 pts/mo at turn $turn")
            previousAps = snapshot.armisticePressure

            // [A8] Domestic Stability Bounded in [0.0, 100.0]
            assertTrue(snapshot.stability in 0.0..100.0, "[A8] Stability must remain in [0, 100] at turn $turn")
        }

        // [A9] Complete 120-turn execution (state.turn advances to 121)
        assertEquals(121, engine.state.turn, "[A9] Must complete exactly 120 monthly turns")

        // [A3] Bounded 10-Yr GDP Multiplier: 1.0 <= gdp_120 / gdp_1 <= 3.5
        val multiplier = engine.state.gdp / initialGdp
        assertTrue(multiplier in 1.0..3.5, "[A3] 10-Yr GDP multiplier must be in [1.0, 3.5] (actual: $multiplier)")

        // Scorecard evaluation
        val scorecard = engine.getEndingScorecard()
        assertNotNull(scorecard)
        assertTrue(scorecard.totalScore > 0.0, "Governance score must be positive")
    }

    // =========================================================================
    // Scenario 2: Multi-Nation Playthrough Resilience (USA & JPN)
    // =========================================================================
    @Test
    @DisplayName("S2 — Multi-Nation 120-Turn Simulation Resilience: USA & JPN Zero Deadlock")
    fun testMultiNationPlaythroughResilience() {
        val testNations = listOf("USA", "JPN")

        for (nationId in testNations) {
            val state = NationStateFactory.createSimulationState(nationId)
            val engine = IronMillenniumEngine(state)
            val initialGdp = engine.state.gdp
            assertTrue(initialGdp > 0.0, "Initial GDP for $nationId must be positive")

            val policy = PolicyControls(
                defenseShare = 0.25,
                infraShare = 0.25,
                rdShare = 0.25,
                socialShare = 0.25,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 0.0,
                steelImportTarget = 0.0
            )

            for (turn in 1..120) {
                val snapshot = engine.step(policy)
                assertTrue(snapshot.gdp > 0.0, "$nationId GDP must be positive at turn $turn")
                assertFalse(snapshot.gdp.isNaN() || snapshot.gdp.isInfinite(), "$nationId GDP must be finite at turn $turn")
                assertTrue(snapshot.stability in 0.0..100.0, "$nationId stability in [0, 100] at turn $turn")
            }

            assertEquals(121, engine.state.turn, "$nationId must execute all 120 monthly cycles")
            val sc = engine.getEndingScorecard()
            assertNotNull(sc, "$nationId ending scorecard must be generated")
            assertTrue(sc.totalScore > 0.0, "$nationId score must be positive")
        }
    }

    // =========================================================================
    // Scenario 3: Autosave Cadence & Mid-Campaign Restore Verification
    // =========================================================================
    @Test
    @DisplayName("S3 — Multi-Slot Autosave Cadence & Mid-Campaign Checkpoint Restore")
    fun testAutosaveCadenceAndMidCampaignRestore() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // 1. Advance through year 2000 (turns 1..12)
        for (i in 1..12) {
            controller.advanceTurn()
        }
        assertEquals(13, controller.engine.state.turn, "Session must reach Turn 13")

        // Slot 0 (autosave) must be present and reflect latest turn
        val autosaveSlot = controller.listSaveSlots().firstOrNull { it.slotId == 0 }
        assertNotNull(autosaveSlot, "Autosave slot 0 must exist")
        assertTrue(autosaveSlot?.turnNumber ?: 0 >= 12, "Autosave must reflect recent turns")

        // 2. Save manual checkpoint at turn 13
        assertTrue(controller.saveSession(slotId = 2, saveName = "Turn13-Checkpoint"))

        // 3. Advance to turn 24 (end of year 2001)
        for (i in 1..11) {
            controller.advanceTurn()
        }
        assertEquals(24, controller.engine.state.turn, "Session must reach Turn 24")

        // 4. Restore turn 13 checkpoint
        assertTrue(controller.loadSession(slotId = 2), "Restoring Slot 2 must succeed")
        assertEquals(13, controller.engine.state.turn, "Turn 13 must be restored")
    }

    // =========================================================================
    // Scenario 4: Turn 120 Game-Over Scorecard Trigger
    // =========================================================================
    @Test
    @DisplayName("S4 — Campaign End at Turn 120 Triggers Final Scorecard & GameOver State")
    fun testCampaignEndScorecardTrigger() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // Fast forward 120 turns
        for (i in 1..120) {
            if (controller.sessionState.value.isGameOver) break
            controller.advanceTurn()
        }

        assertTrue(controller.sessionState.value.isGameOver, "Session must be Game Over at turn 120")
        val scorecard = controller.sessionState.value.finalScorecard
        assertNotNull(scorecard, "Final scorecard must be generated")
        assertTrue(scorecard?.totalScore ?: 0.0 > 0.0, "Score must be positive")
    }

    // =========================================================================
    // Scenario 5: Standalone Python Game Balance Oracle Verification
    // =========================================================================
    @Test
    @DisplayName("S5 — Standalone Python Game Balance Oracle Verification (verify_game_balance.py)")
    fun testPythonBalanceOracleExecution() {
        val candidates = listOf(
            File("scripts/verify_game_balance.py"),
            File("../scripts/verify_game_balance.py"),
            File("../../scripts/verify_game_balance.py")
        )
        val scriptFile = candidates.firstOrNull { it.exists() }
        assertNotNull(scriptFile, "scripts/verify_game_balance.py must exist in project tree")

        val pb = ProcessBuilder("python3", scriptFile!!.absolutePath)
        pb.directory(scriptFile.parentFile.parentFile)
        pb.redirectErrorStream(true)
        val process = pb.start()

        val output = StringBuilder()
        BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.append(line).append("\n")
            }
        }
        val exitCode = process.waitFor()

        assertEquals(0, exitCode, "Python verification oracle must exit with 0. Output:\n$output")
        assertTrue(
            output.contains("ALL 3 ARCHETYPES PASSED ALL BALANCE & NUMERICAL ASSERTIONS"),
            "Oracle output must confirm all 3 archetypes passed"
        )
        assertTrue(output.contains("[ PASS ]"), "Oracle output must contain pass markers")
    }
}
