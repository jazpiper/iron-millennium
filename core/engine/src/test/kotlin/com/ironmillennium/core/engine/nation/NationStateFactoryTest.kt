package com.ironmillennium.core.engine.nation

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.rules.SimulationConstants
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlin.math.abs

class NationStateFactoryTest {

    private val allNationCodes = listOf(
        "USA", "CHN", "RUS", "JPN", "DEU",
        "GBR", "FRA", "IND", "BRA", "KOR"
    )

    @Test
    fun testAllTenNationsInstantiateSuccessfully() {
        for (iso in allNationCodes) {
            val state = NationStateFactory.createSimulationState(iso)

            assertNotNull(state, "State for $iso should not be null")
            assertTrue(state.gdp > 0.0, "$iso GDP must be positive: ${state.gdp}")
            assertTrue(state.debt >= 0.0, "$iso debt must be non-negative: ${state.debt}")
            assertEquals(state.gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER, state.potentialGdp, 1.0, "$iso potentialGdp must start at the multiplier")
            assertTrue(state.money > 0.0, "$iso money must be positive: ${state.money}")
            assertTrue(state.stability in 0.0..100.0, "$iso stability must be in 0..100: ${state.stability}")
            assertTrue(state.publicOpinion in 0.0..100.0, "$iso publicOpinion must be in 0..100: ${state.publicOpinion}")
            assertTrue(state.supplyLevel in 0.0..100.0, "$iso supplyLevel must be in 0..100: ${state.supplyLevel}")
            assertTrue(state.forces.isNotEmpty(), "$iso forces must not be empty")

            val engine = IronMillenniumEngine(state)
            val manpower = engine.calculateTotalManpower()
            val combatPower = engine.calculateCombatPower(TacticalDoctrine.MANEUVER)

            assertTrue(manpower > 0, "$iso manpower must be > 0: $manpower")
            assertTrue(combatPower > 0.0, "$iso combat power must be > 0.0: $combatPower")

            // Test executing a simulation step
            val policy = PolicyControls(
                defenseShare = 0.25,
                infraShare = 0.25,
                rdShare = 0.25,
                socialShare = 0.25,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 50.0,
                steelImportTarget = 20.0
            )
            val snapshot = engine.step(policy)
            assertNotNull(snapshot)
            assertTrue(snapshot.gdp > 0.0, "$iso GDP after tick must be positive")
            assertFalse(snapshot.gdp.isNaN(), "$iso GDP must not be NaN")
            assertFalse(snapshot.stability.isNaN(), "$iso stability must not be NaN")
        }
    }

    @Test
    fun testMacroeconomicReconciliationAgainstSimFormulas() {
        // Authoritative reconciliation per SIMULATION_FORMULAS.md §8.2
        val expectedMacro = mapOf(
            "USA" to Pair(10_250_000_000_000.0, 5_637_500_000_000.0),
            "JPN" to Pair(4_880_000_000_000.0, 6_588_000_000_000.0),
            "DEU" to Pair(1_950_000_000_000.0, 1_150_500_000_000.0),
            "GBR" to Pair(1_660_000_000_000.0, 680_600_000_000.0),
            "FRA" to Pair(1_370_000_000_000.0, 794_600_000_000.0),
            "CHN" to Pair(1_210_000_000_000.0, 266_200_000_000.0),
            "BRA" to Pair(655_000_000_000.0, 425_750_000_000.0),
            "KOR" to Pair(570_000_000_000.0, 105_450_000_000.0),
            "IND" to Pair(470_000_000_000.0, 319_600_000_000.0),
            "RUS" to Pair(260_000_000_000.0, 247_000_000_000.0)
        )

        for ((iso, pair) in expectedMacro) {
            val state = NationStateFactory.createSimulationState(iso)
            val (expectedGdp, expectedDebt) = pair

            assertEquals(expectedGdp, state.gdp, 100.0, "Mismatch in GDP for $iso")
            assertEquals(expectedDebt, state.debt, 100.0, "Mismatch in Debt for $iso")

            val expectedDebtRatio = expectedDebt / expectedGdp
            val actualDebtRatio = state.debt / state.gdp
            assertTrue(abs(expectedDebtRatio - actualDebtRatio) < 0.001, "Mismatch in Debt/GDP ratio for $iso")
        }
    }

    @Test
    fun testOrderOfBattleCompliance() {
        // Test key military units matching MILITARY_AND_WARFARE.md §3
        val usa = NationStateFactory.createSimulationState("USA")
        assertEquals(11, usa.forces["CARRIER_STRIKE_GROUP"])
        assertEquals(32, usa.forces["AIR_SUPERIORITY_WING"])
        assertEquals(4, usa.forces["STEALTH_STRIKE_WING"])
        assertEquals(8, usa.forces["STRATEGIC_BOMBER_WING"])
        assertEquals(6, usa.forces["BMD_AIR_DEFENSE_BGD"])
        assertEquals(3, usa.forces["CYBER_OFFENSIVE_UNIT"])

        val chn = NationStateFactory.createSimulationState("CHN")
        assertEquals(50, chn.forces["INFANTRY_DIV"])
        assertEquals(18, chn.forces["MECHANIZED_DIV"])
        assertEquals(5, chn.forces["ARMORED_DIV"])
        assertEquals(10, chn.forces["SURFACE_ACTION_GROUP"])
        assertEquals(8, chn.forces["SUBMARINE_SQUADRON"])
        assertEquals(4, chn.forces["BMD_AIR_DEFENSE_BGD"])

        val rus = NationStateFactory.createSimulationState("RUS")
        assertEquals(20, rus.forces["INFANTRY_DIV"])
        assertEquals(12, rus.forces["MECHANIZED_DIV"])
        assertEquals(6, rus.forces["ARMORED_DIV"])
        assertEquals(1, rus.forces["CARRIER_STRIKE_GROUP"])
        assertEquals(6, rus.forces["SUBMARINE_SQUADRON"])
        assertEquals(5, rus.forces["BMD_AIR_DEFENSE_BGD"])

        val kor = NationStateFactory.createSimulationState("KOR")
        assertEquals(18, kor.forces["INFANTRY_DIV"])
        assertEquals(6, kor.forces["MECHANIZED_DIV"])
        assertEquals(2, kor.forces["ARMORED_DIV"])
        assertEquals(2, kor.forces["MARINE_BGD"])
        assertEquals(3, kor.forces["SURFACE_ACTION_GROUP"])
        assertEquals(4, kor.forces["SUBMARINE_SQUADRON"])
    }

    @Test
    fun testPlayableNationsList() {
        val summaries = NationStateFactory.listPlayableNations()
        assertEquals(10, summaries.size, "Should list all 10 playable nations")

        val foundIds = summaries.map { it.id }.toSet()
        for (iso in allNationCodes) {
            assertTrue(foundIds.contains(iso), "Nation summary list must contain $iso")
        }

        for (s in summaries) {
            assertTrue(s.name.isNotEmpty(), "Name should not be empty for ${s.id}")
            assertTrue(s.leader.isNotEmpty(), "Leader should not be empty for ${s.id}")
            assertTrue(s.difficulty.isNotEmpty(), "Difficulty should not be empty for ${s.id}")
            assertTrue(s.description.isNotEmpty(), "Description should not be empty for ${s.id}")
            assertTrue(s.treasuryUsd > 0.0, "Treasury should be positive for ${s.id}")
        }
    }

    @Test
    fun testCaseInsensitiveAndFallbackLoading() {
        val usaUpper = NationStateFactory.createSimulationState("USA")
        val usaLower = NationStateFactory.createSimulationState("usa")
        val usaMixed = NationStateFactory.createSimulationState("Usa")

        assertEquals(usaUpper.gdp, usaLower.gdp)
        assertEquals(usaUpper.debt, usaMixed.debt)
        assertEquals(usaUpper.potentialGdp, usaLower.potentialGdp)
        assertEquals(usaUpper.forces, usaMixed.forces)
    }

    @Test
    fun testMultiTurnSimulationWithoutCrash() {
        for (iso in allNationCodes) {
            val state = NationStateFactory.createSimulationState(iso)
            val engine = IronMillenniumEngine(state)

            val policy = PolicyControls(
                defenseShare = 0.28,
                infraShare = 0.24,
                rdShare = 0.24,
                socialShare = 0.24,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = 100.0,
                steelImportTarget = 30.0
            )

            // Run 12 turns (1 year) for each nation
            for (t in 1..12) {
                val snap = engine.step(policy)
                assertNotNull(snap)
                assertTrue(snap.gdp > 0.0, "$iso Turn $t: GDP must be positive")
                assertTrue(snap.debt >= 0.0, "$iso Turn $t: Debt must be non-negative")
                assertTrue(snap.stability in 0.0..100.0, "$iso Turn $t: Stability must be bounded")
                assertFalse(snap.gdp.isNaN(), "$iso Turn $t: GDP is NaN")
            }
        }
    }
}
