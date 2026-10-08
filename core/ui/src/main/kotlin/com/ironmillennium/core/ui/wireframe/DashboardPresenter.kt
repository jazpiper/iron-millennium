package com.ironmillennium.core.ui.wireframe

import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.ui.model.ActiveCrisisDisplay
import com.ironmillennium.core.ui.model.DashboardHeaderState
import com.ironmillennium.core.ui.model.DashboardUiState
import com.ironmillennium.core.ui.model.MinistrySummary
import com.ironmillennium.core.ui.model.ResourceGaugeState
import java.util.Locale

/**
 * Presenter that transforms pure engine SimulationState into Bunker UI State.
 * Strictly adheres to docs/UI_UX_SPEC.md §4.
 */
object DashboardPresenter {

    fun present(
        state: SimulationState,
        activeCrisis: ActiveCrisisDisplay? = null,
        reducedFlashMode: Boolean = false
    ): DashboardUiState {
        val year = 2000 + (state.turn - 1) / 12
        val month = ((state.turn - 1) % 12) + 1
        val dateFormatted = String.format(Locale.US, "%04d.%02d", year, month)

        val defcon = when {
            state.isAtWar -> 1
            state.stability < 35.0 -> 2
            state.stability < 55.0 -> 3
            state.stability < 75.0 -> 4
            else -> 5
        }

        val treasuryFormatted = formatCurrency(state.money)

        val header = DashboardHeaderState(
            year = year,
            month = month,
            turn = state.turn,
            maxTurns = 120,
            dateFormatted = dateFormatted,
            defcon = defcon,
            treasuryDisplay = treasuryFormatted,
            stability = state.stability,
            publicOpinion = state.publicOpinion,
            politicalPower = state.stability * 0.8 + state.publicOpinion * 0.2
        )

        val resources = listOf(
            createResourceGauge("oil", "CRUDE OIL", state.stockpiles["oil"] ?: 0.0, 50.0),
            createResourceGauge("steel", "STEEL", state.stockpiles["steel"] ?: 0.0, 20.0),
            createResourceGauge("rare_earth", "RARE EARTH", state.stockpiles["rare_earth"] ?: 0.0, 2.0),
            createResourceGauge("electronics", "MICROCHIPS", state.stockpiles["electronics"] ?: 0.0, 15.0)
        )

        val ministries = listOf(
            MinistrySummary(
                ministryName = "DEFENSE MINISTRY",
                keyMetric = "DEFCON $defcon",
                statusText = if (state.isAtWar) "WARTIME MOBILIZATION" else "STANDBY READINESS",
                alertLevel = if (defcon <= 2) "CRITICAL" else if (defcon <= 3) "WARNING" else "NORMAL"
            ),
            MinistrySummary(
                ministryName = "FOREIGN MINISTRY",
                keyMetric = "${state.alliesCount} ALLIES",
                statusText = String.format(Locale.US, "RELATIONS: %.1f", state.bilateralRelations),
                alertLevel = if (state.bilateralRelations < 20.0) "WARNING" else "NORMAL"
            ),
            MinistrySummary(
                ministryName = "FINANCE MINISTRY",
                keyMetric = treasuryFormatted,
                statusText = String.format(Locale.US, "INFLATION: %.1f%%", state.inflation * 100),
                alertLevel = if (state.money < 0.0 || state.inflation > 0.08) "CRITICAL" else "NORMAL"
            ),
            MinistrySummary(
                ministryName = "INTEL BUREAU",
                keyMetric = "TIER ${state.techTier}",
                statusText = if (state.coercionEvents > 0) "${state.coercionEvents} INCIDENTS" else "AIRSPACE SECURE",
                alertLevel = if (state.coercionEvents > 0) "WARNING" else "NORMAL"
            )
        )

        val screenAlertMode = when {
            defcon <= 2 -> if (reducedFlashMode) "RED_ALERT_STEADY" else "DEFCON_RED"
            defcon <= 3 || state.stability < 50.0 -> "AMBER_WARNING"
            else -> "NORMAL"
        }

        return DashboardUiState(
            header = header,
            resources = resources,
            activeCrisis = activeCrisis,
            ministries = ministries,
            screenAlertMode = screenAlertMode
        )
    }

    private fun createResourceGauge(id: String, name: String, stockpile: Double, threshold: Double): ResourceGaugeState {
        val isDeficit = stockpile < threshold
        val label = when {
            stockpile <= 0.0 -> "CRITICAL DEPLETION"
            isDeficit -> "RESERVES LOW"
            else -> "STABLE"
        }
        return ResourceGaugeState(
            id = id,
            name = name,
            stockpile = stockpile,
            monthlyDelta = 0.0,
            isDeficit = isDeficit,
            statusLabel = label
        )
    }

    private fun formatCurrency(amount: Double): String {
        return when {
            Math.abs(amount) >= 1_000_000_000_000.0 -> String.format(Locale.US, "$%.1fT", amount / 1_000_000_000_000.0)
            Math.abs(amount) >= 1_000_000_000.0 -> String.format(Locale.US, "$%.1fB", amount / 1_000_000_000.0)
            Math.abs(amount) >= 1_000_000.0 -> String.format(Locale.US, "$%.1fM", amount / 1_000_000.0)
            else -> String.format(Locale.US, "$%.0f", amount)
        }
    }
}
