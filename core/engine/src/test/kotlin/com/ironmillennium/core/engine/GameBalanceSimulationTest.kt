package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.*

class GameBalanceSimulationTest {

    data class RunResult(
        val name: String,
        val engine: IronMillenniumEngine,
        val finalScore: Double,
        val grade: HistoryGrade,
        val title: String,
        val finalGdpRatio: Double,
        val minDeterrence: Double,
        val avgDeterrence: Double,
        val vulnerabilities: List<String>
    )

    @Test
    fun debugMilitaristTurns() {
        val engine = IronMillenniumEngine()
        for (t in 1..40) {
            val recruitMap = mutableMapOf<String, Int>()
            if (t == 5) {
                recruitMap["ARMORED_DIV"] = 2
                recruitMap["MECHANIZED_DIV"] = 2
            } else if (t == 25) {
                recruitMap["AIR_SUPERIORITY_WING"] = 4
                recruitMap["SURFACE_ACTION_GROUP"] = 2
            }

            val policy = PolicyControls(
                defenseShare = 0.40,
                infraShare = 0.12,
                rdShare = 0.10,
                socialShare = 0.18,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 150.0,
                steelImportTarget = 35.0,
                recruitUnits = recruitMap
            )

            val activeWar = if (t in 38..52) {
                WarTarget(enemyCp = 4200.0, enemySupply = 75.0, forcePeace = (t == 52))
            } else null

            val snap = engine.step(policy, activeWar)
            if (t % 5 == 0 || snap.coercionEvent.isNotEmpty()) {
                println("T$t: GDP=${(snap.gdp / 1e9).toInt()}B, Money=${(snap.money / 1e9).toInt()}B, Debt=${(snap.debt / 1e9).toInt()}B, Supply=${snap.supplyLevel.toInt()}, CP=${snap.combatPower.toInt()}, Det=${snap.deterrenceRatio}, Event=${snap.coercionEvent}")
            }
        }
    }

    private fun runMilitarist(): RunResult {
        val engine = IronMillenniumEngine()
        for (t in 1..120) {
            val recruitMap = mutableMapOf<String, Int>()
            if (t == 5) {
                recruitMap["ARMORED_DIV"] = 2
                recruitMap["MECHANIZED_DIV"] = 2
            } else if (t == 25) {
                recruitMap["AIR_SUPERIORITY_WING"] = 4
                recruitMap["SURFACE_ACTION_GROUP"] = 2
            } else if (t == 72) {
                recruitMap["BMD_AIR_DEFENSE_BGD"] = 2
            }

            val policy = PolicyControls(
                defenseShare = 0.40,
                infraShare = 0.12,
                rdShare = 0.10,
                socialShare = 0.18,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 150.0,
                steelImportTarget = 35.0,
                recruitUnits = recruitMap
            )

            val activeWar = when (t) {
                in 38..52 -> WarTarget(enemyCp = 4200.0, enemySupply = 75.0, forcePeace = (t == 52))
                in 92..96 -> WarTarget(enemyCp = 3800.0, enemySupply = 70.0, forcePeace = (t == 96))
                else -> null
            }

            engine.step(policy, activeWar)
        }

        val scorecard = engine.getEndingScorecard()
        val hist = engine.history
        val minDet = hist.minOf { it.deterrenceRatio }
        val avgDet = hist.map { it.deterrenceRatio }.average()
        val minStab = hist.minOf { it.stability }
        val vulns = mutableListOf<String>()

        if (engine.state.coercionEvents >= 6) vulns.add("COERCED x${engine.state.coercionEvents}")
        if (engine.state.alliesLost >= 1) vulns.add("ALLIES_LOST x${engine.state.alliesLost}")
        if (engine.state.severeGapMonths >= 24) vulns.add("D<0.5 ${engine.state.severeGapMonths}mo")
        if (minStab < 25.0 || engine.state.riotsCount > 0) vulns.add("RIOTS x${engine.state.riotsCount}")
        if (hist.last().debtToGdp > 1.0) vulns.add("DEBT ${(hist.last().debtToGdp * 100).toInt()}%")

        return RunResult(
            name = "Militarist",
            engine = engine,
            finalScore = scorecard.totalScore,
            grade = scorecard.grade,
            title = scorecard.title,
            finalGdpRatio = hist.last().gdp / engine.initialGdp,
            minDeterrence = minDet,
            avgDeterrence = avgDet,
            vulnerabilities = vulns
        )
    }

    private fun runPacifist(): RunResult {
        val engine = IronMillenniumEngine()
        val disarmFirstTurn = mapOf(
            "INFANTRY_DIV" to 16,
            "MECHANIZED_DIV" to 6,
            "ARMORED_DIV" to 2,
            "MARINE_BGD" to 2,
            "SURFACE_ACTION_GROUP" to 3,
            "SUBMARINE_SQUADRON" to 4,
            "AIR_SUPERIORITY_WING" to 10,
            "MARITIME_PATROL_WING" to 2,
            "SPECIAL_FORCES_BGD" to 3
        )

        for (t in 1..120) {
            val disarmMap = if (t == 1) disarmFirstTurn else emptyMap()

            val policy = PolicyControls(
                defenseShare = 0.03,
                infraShare = 0.36,
                rdShare = 0.30,
                socialShare = 0.20,
                targetDoctrine = TacticalDoctrine.DEEP_DEFENSE,
                oilImportTarget = 25.0,
                steelImportTarget = 15.0,
                disarmUnits = disarmMap
            )

            engine.step(policy, null)
        }

        val scorecard = engine.getEndingScorecard()
        val hist = engine.history
        val minDet = hist.minOf { it.deterrenceRatio }
        val avgDet = hist.map { it.deterrenceRatio }.average()
        val minStab = hist.minOf { it.stability }
        val vulns = mutableListOf<String>()

        if (engine.state.coercionEvents >= 6) vulns.add("COERCED x${engine.state.coercionEvents}")
        if (engine.state.alliesLost >= 1) vulns.add("ALLIES_LOST x${engine.state.alliesLost}")
        if (engine.state.severeGapMonths >= 24) vulns.add("D<0.5 ${engine.state.severeGapMonths}mo")
        if (minStab < 25.0 || engine.state.riotsCount > 0) vulns.add("RIOTS x${engine.state.riotsCount}")
        if (hist.last().debtToGdp > 1.0) vulns.add("DEBT ${(hist.last().debtToGdp * 100).toInt()}%")

        return RunResult(
            name = "Capitalist/Pacifist",
            engine = engine,
            finalScore = scorecard.totalScore,
            grade = scorecard.grade,
            title = scorecard.title,
            finalGdpRatio = hist.last().gdp / engine.initialGdp,
            minDeterrence = minDet,
            avgDeterrence = avgDet,
            vulnerabilities = vulns
        )
    }

    private fun runBalanced(): RunResult {
        val engine = IronMillenniumEngine()
        for (t in 1..120) {
            val recruitMap = mutableMapOf<String, Int>()
            if (t == 30) {
                recruitMap["ARMORED_DIV"] = 1
                recruitMap["AIR_SUPERIORITY_WING"] = 2
            } else if (t == 60) {
                recruitMap["BMD_AIR_DEFENSE_BGD"] = 1
            }

            val policy = PolicyControls(
                defenseShare = 0.22,
                infraShare = 0.22,
                rdShare = 0.18,
                socialShare = 0.24,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 125.0,
                steelImportTarget = 25.0,
                recruitUnits = recruitMap
            )

            val activeWar = if (t in 45..48) {
                WarTarget(enemyCp = 2800.0, enemySupply = 70.0, forcePeace = (t == 48))
            } else {
                null
            }

            engine.step(policy, activeWar)
        }

        val scorecard = engine.getEndingScorecard()
        val hist = engine.history
        val minDet = hist.minOf { it.deterrenceRatio }
        val avgDet = hist.map { it.deterrenceRatio }.average()
        val minStab = hist.minOf { it.stability }
        val vulns = mutableListOf<String>()

        if (engine.state.coercionEvents >= 6) vulns.add("COERCED x${engine.state.coercionEvents}")
        if (engine.state.alliesLost >= 1) vulns.add("ALLIES_LOST x${engine.state.alliesLost}")
        if (engine.state.severeGapMonths >= 24) vulns.add("D<0.5 ${engine.state.severeGapMonths}mo")
        if (minStab < 25.0 || engine.state.riotsCount > 0) vulns.add("RIOTS x${engine.state.riotsCount}")
        if (hist.last().debtToGdp > 1.0) vulns.add("DEBT ${(hist.last().debtToGdp * 100).toInt()}%")

        return RunResult(
            name = "Balanced",
            engine = engine,
            finalScore = scorecard.totalScore,
            grade = scorecard.grade,
            title = scorecard.title,
            finalGdpRatio = hist.last().gdp / engine.initialGdp,
            minDeterrence = minDet,
            avgDeterrence = avgDet,
            vulnerabilities = vulns
        )
    }

    @Test
    fun testAllThreeArchetypesPassBalanceAssertions() {
        val mResult = runMilitarist()
        val cResult = runPacifist()
        val bResult = runBalanced()

        println("Militarist GDP Ratio: ${mResult.finalGdpRatio}, Score: ${mResult.finalScore}, Vulns: ${mResult.vulnerabilities}")
        println("Pacifist GDP Ratio: ${cResult.finalGdpRatio}, Score: ${cResult.finalScore}, Vulns: ${cResult.vulnerabilities}")
        println("Balanced GDP Ratio: ${bResult.finalGdpRatio}, Score: ${bResult.finalScore}, Vulns: ${bResult.vulnerabilities}")

        val allRuns = listOf(mResult, cResult, bResult)

        for (run in allRuns) {
            val hist = run.engine.history

            // [A9] Complete 120-Turn Execution
            assertEquals(120, hist.size, "[A9] Must execute exactly 120 turns")

            for (snap in hist) {
                // [A1] Strictly Positive GDP
                assertTrue(snap.gdp > 0.0, "[A1] GDP must be positive at turn ${snap.turn}: ${snap.gdp}")

                // [A2] Numerical Sanity (No NaN / Inf)
                assertFalse(snap.gdp.isNaN() || snap.gdp.isInfinite(), "[A2] GDP NaN/Inf")
                assertFalse(snap.debt.isNaN() || snap.debt.isInfinite(), "[A2] Debt NaN/Inf")
                assertFalse(snap.money.isNaN() || snap.money.isInfinite(), "[A2] Money NaN/Inf")

                // [A4] Unemployment Bounded Range (1.5% <= U <= 35.0%)
                assertTrue(snap.unemployment in 1.5..35.0, "[A4] Unemployment out of bounds: ${snap.unemployment}")

                // [A5] Inflation Bounded Range (-5.0% <= Pi <= 30.0%)
                assertTrue(snap.inflation in -0.05..0.30, "[A5] Inflation out of bounds: ${snap.inflation}")

                // [A8] Domestic Stability Bounded (0.0% <= S <= 100.0%)
                assertTrue(snap.stability in 0.0..100.0, "[A8] Stability out of bounds: ${snap.stability}")

                // [A6] Armistice Pressure Delta <= 5.0 pts/mo
                if (snap.isAtWar) {
                    assertTrue(snap.deltaAps <= 5.0001, "[A6] Delta APS exceeded 5.0: ${snap.deltaAps}")
                    // [A7] Normalized Combat Casualties (1500..9000)
                    assertTrue(snap.casualtiesThisTurn in 1500..9000, "[A7] Casualties out of range: ${snap.casualtiesThisTurn}")
                }
            }

            // [A3] Bounded 10-Yr GDP Multiplier (1.0x <= Mult <= 3.5x)
            assertTrue(run.finalGdpRatio in 1.0..3.5, "[A3] GDP multiplier out of bounds: ${run.finalGdpRatio}")
        }

        // [A10] No Risk-Free Pure Strategy (Grade S requires no severe vulnerability; pure runs must not achieve S with 0 vuln)
        assertFalse(mResult.grade == HistoryGrade.S && mResult.vulnerabilities.isEmpty(),
            "[A10] Militarist run must not achieve Grade S with 0 vulnerabilities")
        assertFalse(cResult.grade == HistoryGrade.S && cResult.vulnerabilities.isEmpty(),
            "[A10] Pacifist run must not achieve Grade S with 0 vulnerabilities")
        assertTrue(mResult.vulnerabilities.isNotEmpty(), "[A10] Militarist run must exhibit severe vulnerability")
        assertTrue(cResult.vulnerabilities.isNotEmpty(), "[A10] Pacifist run must exhibit severe vulnerability")

        // [A11] Balanced Run Best-or-Tied Score
        assertTrue(bResult.finalScore >= max(mResult.finalScore, cResult.finalScore),
            "[A11] Balanced run score (${bResult.finalScore}) must be >= max(M: ${mResult.finalScore}, C: ${cResult.finalScore})")
        // BALANCE_PLAN.md A14: with stability no longer pinned at 100, S is reserved for exceptional play.
        assertTrue(bResult.grade == HistoryGrade.A || bResult.grade == HistoryGrade.B,
            "[A11] Balanced run must achieve Grade A or B, got ${bResult.grade} (${bResult.finalScore})")
        assertEquals(0, bResult.vulnerabilities.size, "[A11] Balanced run must have 0 severe vulnerabilities")

        println("==================================================================")
        println(" KOTLIN ENGINE 120-TURN BALANCE TEST VERIFICATION PASSED (A1-A11)")
        println("   - Militarist:  ${mResult.finalScore} pts (${mResult.grade}) | Vulns: ${mResult.vulnerabilities}")
        println("   - Pacifist:    ${cResult.finalScore} pts (${cResult.grade}) | Vulns: ${cResult.vulnerabilities}")
        println("   - Balanced:    ${bResult.finalScore} pts (${bResult.grade}) | Vulns: ${bResult.vulnerabilities}")
        println("==================================================================")
    }
}
