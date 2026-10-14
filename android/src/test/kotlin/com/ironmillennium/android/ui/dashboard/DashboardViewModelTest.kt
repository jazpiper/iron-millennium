package com.ironmillennium.android.ui.dashboard

import com.ironmillennium.android.ui.settings.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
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

    @Test
    fun testFirstSessionHintVisibleWhenNotDismissed() = runTest {
        val repo = FakeSettingsRepository(initialDismissed = false)
        val vm = DashboardViewModel(nationId = "KOR", gameSeed = 100L, settingsRepository = repo)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showFirstSessionHint)
    }

    @Test
    fun testFirstSessionHintHiddenWhenDismissed() = runTest {
        val repo = FakeSettingsRepository(initialDismissed = true)
        val vm = DashboardViewModel(nationId = "KOR", gameSeed = 100L, settingsRepository = repo)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showFirstSessionHint)
    }

    @Test
    fun testDismissFirstSessionHint() = runTest {
        val repo = FakeSettingsRepository(initialDismissed = false)
        val vm = DashboardViewModel(nationId = "KOR", gameSeed = 100L, settingsRepository = repo)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.showFirstSessionHint)

        vm.dismissFirstSessionHint()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showFirstSessionHint)
    }
}
