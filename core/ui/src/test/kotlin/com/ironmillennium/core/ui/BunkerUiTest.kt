package com.ironmillennium.core.ui

import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.theme.BunkerColors
import com.ironmillennium.core.ui.wireframe.DashboardPresenter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BunkerUiTest {

    @Test
    fun testWcagContrastRatios() {
        val contrastAgainstVoid = BunkerColors.calculateContrastRatio(BunkerColors.TextPrimary, BunkerColors.VoidSlate)
        println("WCAG Contrast (TextPrimary vs VoidSlate): String.format('%.2f:1', contrastAgainstVoid) -> $contrastAgainstVoid")
        assertTrue(contrastAgainstVoid >= 7.0, "TextPrimary on VoidSlate must meet WCAG AAA (>= 7.0:1)")

        val contrastAgainstNavy = BunkerColors.calculateContrastRatio(BunkerColors.TextPrimary, BunkerColors.DeepBunkerNavy)
        println("WCAG Contrast (TextPrimary vs DeepBunkerNavy): $contrastAgainstNavy")
        assertTrue(contrastAgainstNavy >= 7.0, "TextPrimary on DeepBunkerNavy must meet WCAG AAA (>= 7.0:1)")

        val contrastAgainstPanel = BunkerColors.calculateContrastRatio(BunkerColors.TextPrimary, BunkerColors.PanelCharcoal)
        println("WCAG Contrast (TextPrimary vs PanelCharcoal): $contrastAgainstPanel")
        assertTrue(contrastAgainstPanel >= 4.5, "TextPrimary on PanelCharcoal must meet WCAG AA (>= 4.5:1)")
    }

    @Test
    fun testDefconColorResolution() {
        assertEquals(BunkerColors.DefconRed, BunkerColors.resolveDefconColor(1))
        assertEquals(BunkerColors.DefconRed, BunkerColors.resolveDefconColor(2))
        assertEquals(BunkerColors.WarningAmber, BunkerColors.resolveDefconColor(3))
        assertEquals(BunkerColors.WarningAmber, BunkerColors.resolveDefconColor(4))
        assertEquals(BunkerColors.RadarPhosphor, BunkerColors.resolveDefconColor(5))
    }

    @Test
    fun testDashboardPresenterTurnAndDateMapping() {
        val state = SimulationState(turn = 1, stability = 80.0, isAtWar = false, money = 85_000_000_000.0)
        val uiState = DashboardPresenter.present(state)

        assertEquals(2000, uiState.header.year)
        assertEquals(1, uiState.header.month)
        assertEquals("2000.01", uiState.header.dateFormatted)
        assertEquals(5, uiState.header.defcon)
        assertEquals("$85.0B", uiState.header.treasuryDisplay)
        assertEquals("NORMAL", uiState.screenAlertMode)
    }

    @Test
    fun testDashboardPresenterWartimeAlertAndReducedFlash() {
        val warState = SimulationState(turn = 42, isAtWar = true, stability = 40.0)

        // Normal strobe mode
        val normalWarUi = DashboardPresenter.present(warState, reducedFlashMode = false)
        assertEquals(1, normalWarUi.header.defcon)
        assertEquals("DEFCON_RED", normalWarUi.screenAlertMode)

        // Reduced flash mode (accessibility)
        val accessibleWarUi = DashboardPresenter.present(warState, reducedFlashMode = true)
        assertEquals("RED_ALERT_STEADY", accessibleWarUi.screenAlertMode)
    }

    @Test
    fun testResourceDeficitGauges() {
        val state = SimulationState()
        state.stockpiles["oil"] = 10.0 // below threshold 50.0

        val uiState = DashboardPresenter.present(state)
        val oilGauge = uiState.resources.first { it.id == "oil" }
        assertTrue(oilGauge.isDeficit, "Oil stockpile of 10.0 should be flagged as deficit")
        assertEquals("RESERVES LOW", oilGauge.statusLabel)

        state.stockpiles["oil"] = 0.0
        val depletedUi = DashboardPresenter.present(state)
        val depletedOil = depletedUi.resources.first { it.id == "oil" }
        assertEquals("CRITICAL DEPLETION", depletedOil.statusLabel)
    }
}
