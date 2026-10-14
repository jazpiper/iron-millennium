package com.ironmillennium.core.ui.wireframe

import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.rules.DefconCalculator
import com.ironmillennium.core.engine.rules.SimulationFormulas
import com.ironmillennium.core.ui.model.*
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp

/**
 * Presenter that transforms pure engine SimulationState into Bunker UI State.
 * Strictly adheres to docs/UI_UX_SPEC.md §4 & §5.1.
 */
object DashboardPresenter {

    /** Dashboard card for a still-pending crisis modal. */
    fun crisisDisplay(cm: CrisisModalState): ActiveCrisisDisplay = ActiveCrisisDisplay(
        id = cm.eventId,
        title = cm.title,
        category = cm.category,
        description = cm.description,
        choices = cm.choices.map { c ->
            CrisisChoiceItem(
                choiceId = c.choiceId,
                label = c.label,
                expectedImpact = c.expectedImpact,
                isAffordable = c.isAffordable,
                costSummary = c.costSummary,
                stateModifiers = c.rawModifiers
            )
        },
        imageAssetPath = cm.imageAssetPath ?: "",
        fallbackKey = cm.imageFallbackKey ?: "fallback_general",
        sfxCue = cm.sfxCue ?: "alarm_siren"
    )

    fun present(
        state: SimulationState,
        activeCrisis: ActiveCrisisDisplay? = null,
        reducedFlashMode: Boolean = false,
        nationId: String = "KOR",
        nationName: String = "대한민국",
        leaderName: String = "김대중",
        leaderLeaning: Leaning? = null,
        theaterLabel: String = "동아시아",
        difficulty: Difficulty = Difficulty.NORMAL
    ): DashboardUiState {
        val (year, month) = TurnClock.yearMonth(state.turn)
        val dateFormatted = TurnClock.dotted(state.turn)

        val defcon = DefconCalculator.of(state)

        val treasuryFormatted = formatCurrency(state.money)
        val politicalPower = state.politicalPower

        val header = DashboardHeaderState(
            year = year,
            month = month,
            turn = state.turn,
            dateFormatted = dateFormatted,
            defcon = defcon,
            treasuryDisplay = treasuryFormatted,
            stability = state.stability,
            publicOpinion = state.publicOpinion,
            politicalPower = politicalPower,
            nationId = nationId,
            nationName = nationName,
            leaderName = leaderName,
            governmentLabel = state.government.labelKo,
            leaderLeaning = leaderLeaning?.labelKo,
            theaterLabel = theaterLabel,
            difficulty = difficulty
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
                statusText = String.format(Locale.US, "RELATIONS: %+.1f", state.bilateralRelations),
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
            ),
            MinistrySummary(
                ministryName = "SCIENCE & TECH",
                keyMetric = "TIER ${state.industrialTier}",
                statusText = "${state.unlockedTechs} TECHS UNLOCKED",
                alertLevel = "NORMAL"
            )
        )

        val debtToGdp = if (state.gdp > 0) state.debt / state.gdp else 0.0
        val macro = MacroIndicatorsState(
            gdpDisplay = formatCurrency(state.gdp),
            monthlyGrowthFormatted = String.format(Locale.US, "%+.2f%%", 0.45),
            annualizedGrowthFormatted = String.format(Locale.US, "%+.1f%%", 5.4),
            inflationFormatted = String.format(Locale.US, "%.1f%%", state.inflation * 100),
            unemploymentFormatted = String.format(Locale.US, "%.1f%%", state.unemployment),
            nationalDebtDisplay = formatCurrency(state.debt),
            debtToGdpRatioFormatted = String.format(Locale.US, "%.1f%%", debtToGdp * 100)
        )

        // Compute military stats
        var rawCp = 0.0
        var totalMp = 0
        for ((code, count) in state.forces) {
            val u = com.ironmillennium.core.engine.model.UnitRegistry.REGISTRY[code]
            if (u != null && count > 0) {
                rawCp += u.baseStr * count
                totalMp += u.manpower * count
            }
        }
        val techBonus = 1.0 + 0.15 * state.techTier
        val fSupply = 1.0 / (1.0 + exp(-0.08 * (state.supplyLevel - 45.0)))
        val combatPower = rawCp * techBonus * fSupply

        val military = MilitaryPostureState(
            combatPowerFormatted = String.format(Locale.US, "%,.0f CP", combatPower),
            supplyLevelFormatted = String.format(Locale.US, "%.0f%%", state.supplyLevel),
            totalManpowerFormatted = String.format(Locale.US, "%,d", totalMp),
            isAtWar = state.isAtWar,
            warMonths = state.warMonths,
            casualtiesTurn = 0,
            totalCasualties = state.totalCasualties,
            armisticePressureFormatted = String.format(Locale.US, "%.1f / 100", state.armisticePressure),
            activeDoctrine = "MANEUVER"
        )

        val rivalThreat = SimulationFormulas.calculateRivalThreatIndex(state.turn, state.rivalThreatBase, state.regionalWar)
        val deterrenceRatio = SimulationFormulas.calculateDeterrenceRatio(
            combatPower = combatPower,
            alliesCount = state.alliesCount,
            bilateralRelations = state.bilateralRelations,
            rivalThreat = rivalThreat
        )
        val pCoercion = SimulationFormulas.calculateCoercionProbability(deterrenceRatio)

        val diplomacy = DiplomaticPostureState(
            alliesCount = state.alliesCount,
            bilateralRelationsFormatted = String.format(Locale.US, "%+.1f", state.bilateralRelations),
            rivalThreatFormatted = String.format(Locale.US, "%,.0f RTI", rivalThreat),
            deterrenceRatioFormatted = String.format(Locale.US, "%.2fx", deterrenceRatio),
            coercionRiskFormatted = String.format(Locale.US, "%.1f%%", pCoercion * 100),
            lastCoercionEvent = if (state.coercionEvents > 0) "${state.coercionEvents} Incidents" else "None"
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
            screenAlertMode = screenAlertMode,
            macro = macro,
            military = military,
            diplomacy = diplomacy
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

    fun formatCurrency(amount: Double): String {
        return when {
            abs(amount) >= 1_000_000_000_000.0 -> String.format(Locale.US, "$%.1fT", amount / 1_000_000_000_000.0)
            abs(amount) >= 1_000_000_000.0 -> String.format(Locale.US, "$%.1fB", amount / 1_000_000_000.0)
            abs(amount) >= 1_000_000.0 -> String.format(Locale.US, "$%.1fM", amount / 1_000_000.0)
            else -> String.format(Locale.US, "$%.0f", amount)
        }
    }
}
