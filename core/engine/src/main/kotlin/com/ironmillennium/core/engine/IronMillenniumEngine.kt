package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import java.util.Random
import kotlin.math.*

class IronMillenniumEngine(
    val state: SimulationState = SimulationState()
) {
    val initialGdp: Double = state.gdp
    val initialMoney: Double = state.money
    val initialDebtRatio: Double = state.debt / state.gdp
    val history: MutableList<TurnSnapshot> = mutableListOf()
    val rng: Random = Random(SimulationConstants.EXTERNAL_PRESSURE_SEED)

    fun getCurrentAct(): Act {
        val t = state.turn
        return when {
            t <= 36 -> Act.ACT_1_FRAGILE_DAWN
            t <= 72 -> Act.ACT_2_IMPERIAL_OVERSTRETCH
            t <= 104 -> Act.ACT_3_GREAT_UNRAVELING
            else -> Act.ACT_4_CRUCIBLE_OF_HEGEMONY
        }
    }

    fun calculateTotalManpower(): Int {
        var totalMp = 0
        for ((code, count) in state.forces) {
            val u = UnitRegistry.REGISTRY[code]
            if (u != null) {
                totalMp += u.manpower * count
            }
        }
        return totalMp
    }

    fun calculateCombatPower(doctrine: TacticalDoctrine): Double {
        var rawPower = 0.0
        for ((code, count) in state.forces) {
            val u = UnitRegistry.REGISTRY[code]
            if (u != null) {
                rawPower += u.baseStr * count
            }
        }
        val techBonus = 1.0 + 0.15 * state.techTier
        val fSupply = 1.0 / (1.0 + exp(-0.08 * (state.supplyLevel - 45.0)))
        return rawPower * techBonus * fSupply
    }

    fun step(policy: PolicyControls, activeWarTarget: WarTarget? = null): TurnSnapshot {
        val turn = state.turn
        val year = 2000 + (turn - 1) / 12
        val month = ((turn - 1) % 12) + 1
        val currentAct = getCurrentAct()

        // ----------------------------------------------------------------------
        // Step A: 4-Act Geopolitical Events & External Shocks
        // ----------------------------------------------------------------------
        var crisisShock = 0.0
        var oilShockFactor = 0.0
        var tradeBalance = 1200000000.0 // Base trade surplus $1.2B/mo

        // Act 1 Shocks
        if (turn in 6..14) {
            crisisShock += 0.002
            tradeBalance -= 400000000.0
        }
        if (turn == 6) {
            state.stability = min(100.0, state.stability + 4.0)
            state.publicOpinion = min(100.0, state.publicOpinion + 5.0)
        }
        if (turn == 21) {
            oilShockFactor = 0.25
            crisisShock += 0.003
        }

        // Act 2 Shocks
        if (turn in 38..55) {
            oilShockFactor = 0.35
            if (state.isAtWar) {
                state.publicOpinion = max(0.0, state.publicOpinion - 0.4)
            }
        }
        if (turn in 36..48) {
            if (calculateCombatPower(policy.targetDoctrine) < 1500.0) {
                state.stability = max(0.0, state.stability - 0.5)
            }
        }

        // Act 3 Shocks
        if (turn in 75..85) {
            oilShockFactor = 0.50
            tradeBalance -= 600000000.0
        }
        if (turn in 85..95) {
            crisisShock += 0.002
            tradeBalance -= 400000000.0
        }
        if (turn == 104) {
            oilShockFactor = max(oilShockFactor, 0.20)
        }

        // Act 4 Shocks
        if (turn in 105..113) {
            crisisShock += 0.006
            tradeBalance -= 1200000000.0
        }
        if (turn in 112..113) {
            crisisShock -= 0.003
        }

        // ----------------------------------------------------------------------
        // Step B: Adjust Force Inventory
        // ----------------------------------------------------------------------
        for ((code, addCount) in policy.recruitUnits) {
            if (UnitRegistry.REGISTRY.containsKey(code) && addCount > 0) {
                state.forces[code] = state.forces.getOrDefault(code, 0) + addCount
            }
        }
        for ((code, subCount) in policy.disarmUnits) {
            if (UnitRegistry.REGISTRY.containsKey(code) && subCount > 0) {
                state.forces[code] = max(0, state.forces.getOrDefault(code, 0) - subCount)
            }
        }
        val totalManpower = calculateTotalManpower()

        // ----------------------------------------------------------------------
        // Step B2: External Pressure & Deterrence
        // ----------------------------------------------------------------------
        val rivalThreat = SimulationFormulas.calculateRivalThreatIndex(turn)
        var ownCp = calculateCombatPower(policy.targetDoctrine)
        val deterrenceRatio = SimulationFormulas.calculateDeterrenceRatio(
            combatPower = ownCp,
            alliesCount = state.alliesCount,
            bilateralRelations = state.bilateralRelations,
            rivalThreat = rivalThreat
        )
        val pCoercion = SimulationFormulas.calculateCoercionProbability(deterrenceRatio)

        if (deterrenceRatio < 1.0) {
            state.deterrenceGapMonths += 1
        } else {
            state.deterrenceGapMonths = 0
        }
        if (deterrenceRatio < 0.5) {
            state.severeGapMonths += 1
        }

        val rollEvent = rng.nextDouble()
        val rollType = rng.nextDouble()
        var coercionEvent = ""

        if (rollEvent < pCoercion) {
            state.coercionEvents += 1
            val canAbandon = state.alliesCount > 0 && state.deterrenceGapMonths >= 12
            if (rollType >= 0.80 && canAbandon) {
                coercionEvent = "ALLIANCE_ABANDONMENT"
                state.alliesCount -= 1
                state.alliesLost += 1
                state.bilateralRelations = max(-100.0, state.bilateralRelations - 15.0)
                state.stability = max(0.0, state.stability - 3.0)
                state.publicOpinion = max(0.0, state.publicOpinion - 4.0)
            } else if (rollType >= 0.45) {
                coercionEvent = "TRADE_EXTORTION"
                state.tradeExtortions += 1
                tradeBalance -= 1500000000.0
                crisisShock += 0.002
                val tribute = min(max(0.0, state.money), 0.004 * state.gdp)
                state.money -= tribute
                state.tributePaid += tribute
                state.stability = max(0.0, state.stability - 1.5)
            } else {
                coercionEvent = "BORDER_PROVOCATION"
                state.borderProvocations += 1
                state.stability = max(0.0, state.stability - 5.0)
                state.publicOpinion = max(0.0, state.publicOpinion - 6.0)
            }
        }

        state.bilateralRelations = max(
            -100.0,
            state.bilateralRelations + SimulationFormulas.calculateSecurityDilemmaDrift(deterrenceRatio)
        )

        // ----------------------------------------------------------------------
        // Step C: Strategic Resource Balances
        // ----------------------------------------------------------------------
        var monthlyGdp = state.gdp / 12.0
        val gdpB = monthlyGdp / 1e9

        val civOil = 0.12 * gdpB
        val civSteel = 0.08 * state.industrialTier * gdpB
        val civRare = 0.02 * state.techTier * gdpB
        val civElec = 0.06 * state.techTier * gdpB

        var milOil = 0.0
        var milSteel = 0.0
        var milRare = 0.0
        var milElec = 0.0
        val wartimeMult = if (state.isAtWar) 1.8 else 1.0

        for ((code, count) in state.forces) {
            val u = UnitRegistry.REGISTRY[code]
            if (u != null && count > 0) {
                milOil += u.oilUpkeep * count * wartimeMult
                milSteel += u.steelUpkeep * count * wartimeMult
                milRare += u.rareUpkeep * count * wartimeMult
                milElec += u.elecUpkeep * count * wartimeMult
            }
        }

        val totalDemandOil = civOil + milOil
        val totalDemandSteel = civSteel + milSteel

        val supplyOil = state.baseProduction.getOrDefault("oil", 0.0) + policy.oilImportTarget
        val supplySteel = state.baseProduction.getOrDefault("steel", 0.0) + policy.steelImportTarget

        val netOil = supplyOil - totalDemandOil
        val currentOilStock = state.stockpiles.getOrDefault("oil", 0.0) + netOil
        val oilDeficitRatio = if (currentOilStock < 0.0) {
            val deficit = min(1.0, abs(currentOilStock) / max(1.0, totalDemandOil))
            state.stockpiles["oil"] = 0.0
            deficit
        } else {
            state.stockpiles["oil"] = min(10000000.0, currentOilStock)
            0.0
        }

        val netSteel = supplySteel - totalDemandSteel
        val currentSteelStock = state.stockpiles.getOrDefault("steel", 0.0) + netSteel
        val steelDeficitRatio = if (currentSteelStock < 0.0) {
            val deficit = min(1.0, abs(currentSteelStock) / max(1.0, totalDemandSteel))
            state.stockpiles["steel"] = 0.0
            deficit
        } else {
            state.stockpiles["steel"] = min(10000000.0, currentSteelStock)
            0.0
        }

        // ----------------------------------------------------------------------
        // Step D: Military Logistics, Combat Resolution & Armistice Pressure
        // ----------------------------------------------------------------------
        val baseDecay = if (state.isAtWar) 8.0 else 3.0
        val oilDecay = (if (state.isAtWar) 15.0 else 8.0) * oilDeficitRatio
        val totalDecay = baseDecay + oilDecay
        val replenish = 10.0 * (state.industrialTier / 5.0)
        state.supplyLevel = max(0.0, min(100.0, state.supplyLevel + replenish - totalDecay))

        var rawMilitaryCost = 0.0
        for ((code, count) in state.forces) {
            val u = UnitRegistry.REGISTRY[code]
            if (u != null && count > 0) {
                rawMilitaryCost += u.monthlyCost * count
            }
        }
        val supplyEfficiencyFactor = 0.7 + 0.3 * (state.supplyLevel / 100.0)
        val militaryExpense = rawMilitaryCost * supplyEfficiencyFactor * wartimeMult

        var casThisTurn = 0
        var deltaAps = 0.0

        if (activeWarTarget != null) {
            state.isAtWar = true
            state.warMonths += 1

            ownCp = calculateCombatPower(policy.targetDoctrine) * (1.0 - 0.60 * oilDeficitRatio)
            val enemyCp = activeWarTarget.enemyCp
            val enemySupply = activeWarTarget.enemySupply

            val combatRes = SimulationFormulas.calculateCombatExchange(
                cpAttacker = ownCp,
                cpDefender = enemyCp,
                supplyAtt = state.supplyLevel,
                supplyDef = enemySupply
            )

            casThisTurn = combatRes.casualtiesAttacker
            state.totalCasualties += combatRes.casualtiesAttacker

            val (newAps, dAps) = SimulationFormulas.updateArmisticePressure(
                currentAps = state.armisticePressure,
                casualtiesTurn = combatRes.casualtiesAttacker + combatRes.casualtiesDefender,
                warDurationMonths = state.warMonths,
                stability = state.stability,
                isAtWar = true
            )
            state.armisticePressure = newAps
            deltaAps = dAps

            if (state.armisticePressure >= 100.0 || activeWarTarget.forcePeace) {
                state.isAtWar = false
                state.warMonths = 0
                if (combatRes.damageDefender >= combatRes.damageAttacker) {
                    state.victories += 1
                } else {
                    state.defeats += 1
                }
            }
        } else {
            state.isAtWar = false
            state.warMonths = 0
            val (newAps, dAps) = SimulationFormulas.updateArmisticePressure(
                currentAps = state.armisticePressure,
                casualtiesTurn = 0,
                warDurationMonths = 0,
                stability = state.stability,
                isAtWar = false
            )
            state.armisticePressure = newAps
            deltaAps = dAps
        }

        // ----------------------------------------------------------------------
        // Step E: Macroeconomic & Fiscal Balance
        // ----------------------------------------------------------------------
        val tradeRatio = tradeBalance / max(1.0, monthlyGdp)
        val gMonthly = SimulationFormulas.calculateMonthlyGdpGrowth(
            basePotentialAnnual = 0.045,
            techTier = state.techTier,
            stability = state.stability,
            tradeBalanceRatio = tradeRatio,
            currentGdp = state.gdp,
            potentialGdp = state.potentialGdp,
            crisisShock = crisisShock,
            manpower = totalManpower,
            oilDeficitRatio = oilDeficitRatio
        )

        val newGdp = state.gdp * (1.0 + gMonthly)
        state.gdp = newGdp
        monthlyGdp = newGdp / 12.0
        val annualizedGrowth = gMonthly * 12.0

        val (taxRevenue, _) = SimulationFormulas.calculateTaxRevenue(
            monthlyGdp = monthlyGdp,
            taxRate = state.taxRate,
            stability = state.stability,
            corruptionTier = state.corruptionTier
        )

        val debtToGdp = state.debt / max(1.0, state.gdp)
        val interestSpread = SimulationFormulas.calculateCreditSpread(debtToGdp)
        val rDebt = 0.035 + interestSpread
        val interestExpense = state.debt * (rDebt / 12.0)

        val austerityFactor = if (debtToGdp > 1.20) 0.75 else 1.0
        val infraExpense = taxRevenue * policy.infraShare * austerityFactor
        val rdExpense = taxRevenue * policy.rdShare * austerityFactor
        val socialExpense = taxRevenue * policy.socialShare * austerityFactor
        val adminExpense = taxRevenue * 0.05

        val totalExpenses = militaryExpense + interestExpense + infraExpense + rdExpense + socialExpense + adminExpense
        val netFiscal = taxRevenue + tradeBalance - totalExpenses

        if (debtToGdp > 1.60 && state.money <= 0.0) {
            state.debt *= 0.65
            state.stability = max(10.0, state.stability - 15.0)
            state.publicOpinion = max(10.0, state.publicOpinion - 20.0)
        }

        val deficitRatio: Double
        if (netFiscal < 0.0) {
            val deficitAmount = abs(netFiscal)
            if (state.money >= deficitAmount) {
                state.money -= deficitAmount
                deficitRatio = 0.0
            } else {
                val remainingDeficit = deficitAmount - state.money
                state.money = 0.0
                state.debt += remainingDeficit
                deficitRatio = remainingDeficit / max(1.0, monthlyGdp)
            }
        } else {
            val surplus = netFiscal
            deficitRatio = 0.0
            val paydown = min(state.debt, surplus * 0.4)
            state.debt -= paydown
            state.money += (surplus - paydown)
        }

        // ----------------------------------------------------------------------
        // Step F: Unemployment & Inflation
        // ----------------------------------------------------------------------
        state.unemployment = SimulationFormulas.calculateUnemployment(
            currentUnemployment = state.unemployment,
            annualizedGrowth = annualizedGrowth,
            baseGrowth = 0.045,
            naturalUnemployment = 3.5
        )

        state.inflation = SimulationFormulas.calculateInflation(
            currentUnemployment = state.unemployment,
            naturalUnemployment = 3.5,
            deficitRatio = deficitRatio,
            oilDeficitRatio = oilDeficitRatio,
            oilShockFactor = oilShockFactor
        )

        // ----------------------------------------------------------------------
        // Step G: Domestic Stability & Public Opinion
        // ----------------------------------------------------------------------
        val econDelta = (1.2 * (annualizedGrowth * 100.0 - 3.0)
                - 0.8 * (state.inflation * 100.0 - 2.5)
                - 1.5 * (state.unemployment - 4.0))

        val warWeariness = if (state.isAtWar) 0.5 * state.warMonths else 0.0
        val poMeanReversion = 0.05 * (state.publicOpinion - 50.0)
        val socialCohesion = 1.0 * (policy.socialShare / 0.20)

        val newOpinion = state.publicOpinion + econDelta + socialCohesion - warWeariness - poMeanReversion
        state.publicOpinion = max(0.0, min(100.0, newOpinion))

        val oppositionVal = if (!state.isAtWar) 20.0 else 40.0
        val stabDelta = (0.25 * (state.publicOpinion - state.stability)
                - 0.15 * (oppositionVal / 10.0)
                + (0.35 * (policy.socialShare / 0.20)))
        val newStability = state.stability + stabDelta
        state.stability = max(0.0, min(100.0, newStability))

        if (state.stability < 25.0) {
            state.riotsCount += 1
        }

        if (policy.rdShare >= 0.15 && turn % 36 == 0) {
            if (state.techTier < 3 || (state.techTier == 3 && policy.rdShare >= 0.25)) {
                state.techTier += 1
                state.unlockedTechs += 2
            }
        }

        // ----------------------------------------------------------------------
        // Step H: Snapshot Generation
        // ----------------------------------------------------------------------
        val snapshot = TurnSnapshot(
            turn = turn,
            year = year,
            month = month,
            actName = currentAct.displayName,
            gdp = state.gdp,
            monthlyGdp = monthlyGdp,
            gdpGrowthMonthly = gMonthly,
            annualizedGrowth = annualizedGrowth,
            debt = state.debt,
            debtToGdp = debtToGdp,
            money = state.money,
            taxRevenue = taxRevenue,
            militaryExpense = militaryExpense,
            interestExpense = interestExpense,
            unemployment = state.unemployment,
            inflation = state.inflation,
            stability = state.stability,
            publicOpinion = state.publicOpinion,
            supplyLevel = state.supplyLevel,
            combatPower = calculateCombatPower(policy.targetDoctrine),
            isAtWar = state.isAtWar,
            casualtiesThisTurn = casThisTurn,
            totalCasualties = state.totalCasualties,
            armisticePressure = state.armisticePressure,
            deltaAps = deltaAps,
            oilStockpile = state.stockpiles.getOrDefault("oil", 0.0),
            steelStockpile = state.stockpiles.getOrDefault("steel", 0.0),
            oilDeficitRatio = oilDeficitRatio,
            steelDeficitRatio = steelDeficitRatio,
            rivalThreat = rivalThreat,
            deterrenceRatio = deterrenceRatio,
            coercionProbability = pCoercion,
            coercionEvent = coercionEvent
        )
        history.add(snapshot)
        state.turn += 1
        return snapshot
    }

    fun getEndingScorecard(): ScorecardResult {
        val avgSupply = history.map { it.supplyLevel }.average()
        val avgStability = history.map { it.stability }.average()
        val avgOpinion = history.map { it.publicOpinion }.average()
        val avgDeterrence = history.map { it.deterrenceRatio }.average()

        return SimulationFormulas.calculateEndingScorecard(
            initialGdp = initialGdp,
            finalGdp = state.gdp,
            initialMoney = initialMoney,
            finalMoney = state.money,
            initialDebtRatio = initialDebtRatio,
            finalDebtRatio = state.debt / state.gdp,
            victories = state.victories,
            defeats = state.defeats,
            avgSupply = avgSupply,
            techTier = state.techTier,
            avgStability = avgStability,
            avgOpinion = avgOpinion,
            riotsCount = state.riotsCount,
            alliesCount = state.alliesCount,
            avgRelations = state.bilateralRelations,
            unlockedTechs = state.unlockedTechs,
            avgDeterrence = avgDeterrence
        )
    }
}
