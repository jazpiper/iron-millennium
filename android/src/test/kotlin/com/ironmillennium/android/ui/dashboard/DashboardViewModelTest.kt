package com.ironmillennium.android.ui.dashboard

import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardViewModelTest {

    @Test
    fun testDefconDerivation() {
        val base = SimulationState()

        base.stability = 75.0
        base.isAtWar = false
        assertEquals(5, DashboardViewModel.calculateDefcon(base))

        base.stability = 55.0
        assertEquals(4, DashboardViewModel.calculateDefcon(base))

        base.stability = 42.0
        assertEquals(3, DashboardViewModel.calculateDefcon(base))

        base.stability = 25.0
        assertEquals(2, DashboardViewModel.calculateDefcon(base))

        base.stability = 15.0
        assertEquals(1, DashboardViewModel.calculateDefcon(base))

        // War overrides all bands to DEFCON 1
        base.stability = 90.0
        base.isAtWar = true
        assertEquals(1, DashboardViewModel.calculateDefcon(base))

        // Threat bands
        base.isAtWar = false
        base.stability = 80.0
        base.regionalWar = true
        assertEquals(2, DashboardViewModel.calculateDefcon(base))

        base.regionalWar = false
        base.deterrenceRatio = 0.65
        assertEquals(3, DashboardViewModel.calculateDefcon(base))

        base.deterrenceRatio = 0.85
        assertEquals(4, DashboardViewModel.calculateDefcon(base))
    }

    @Test
    fun testDefaultPolicyCreation() {
        val state = SimulationState(gdp = 570_000_000_000.0)
        val policy = DashboardViewModel.createDefaultPolicy(state)

        assertEquals(0.25, policy.defenseShare, 1e-9)
        assertEquals(0.20, policy.infraShare, 1e-9)
        assertEquals(0.15, policy.rdShare, 1e-9)
        assertEquals(0.20, policy.socialShare, 1e-9)
        assertEquals(TacticalDoctrine.MANEUVER, policy.targetDoctrine)
        assertTrue(policy.oilImportTarget >= 150.0)
        assertTrue(policy.steelImportTarget >= 35.0)
    }

    @Test
    fun testDashboardViewModelInitialization() {
        val vm = DashboardViewModel(nationId = "KOR", gameSeed = 100L)
        val state = vm.uiState.value

        assertEquals("KOR", state.nationId)
        assertEquals("대한민국", state.nationName)
        assertEquals(1, state.turn)
        assertEquals(2000, state.year)
        assertEquals(1, state.month)
        assertEquals("2000.01", state.dateDisplay)
        assertTrue(state.gdp > 0.0)
        assertTrue(state.treasury > 0.0)
        assertTrue(state.stability in 0.0..100.0)
        assertTrue(state.publicOpinion in 0.0..100.0)
        assertTrue(state.defcon in 1..5)
        assertNotNull(DashboardViewModel.formatBillions(state.gdp))
    }
}
