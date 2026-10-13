package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.nation.NationMacroeconomicTable
import com.ironmillennium.core.engine.rules.ExtendedMacroShocks
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import com.ironmillennium.core.engine.tech.AutoResearchPolicy
import com.ironmillennium.core.engine.tech.InitialTechMatrix
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechModifierPipeline
import com.ironmillennium.core.engine.tech.TechTier
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.math.DeterministicRng
import java.util.Random
import kotlin.math.*

class IronMillenniumEngine(
    val state: SimulationState = SimulationState(),
    val research: ResearchManager = ResearchManager(initialCompletedTechs = initialTechsFor(state.nationIso)),
    val difficulty: Difficulty = Difficulty.NORMAL
) {
    val initialGdp: Double = state.gdp
    val initialMoney: Double = state.money

    /** The most recent [HISTORY_WINDOW] snapshots; within the campaign this is the full history. */
    val history: MutableList<TurnSnapshot> = mutableListOf()

    /** Per-term diagnostics of the last [step]; read-only, never persisted. */
    var lastStepBreakdown: StepBreakdown? = null
        private set
    private val startingTechs: Set<String> = initialTechsFor(state.nationIso)
    private val startingTechGrowthBonus: Double =
        TechModifierPipeline.aggregateModifiers(startingTechs).gdpGrowthBonus

    init {
        if (state.rivalThreatBase <= 0.0) {
            state.rivalThreatBase = SimulationConstants.RIVAL_THREAT_START_RATIO * calculateCombatPower(TacticalDoctrine.MANEUVER)
        }
    }

    fun getCurrentAct(): Act {
        val t = state.turn
        return when {
            t <= 36 -> Act.ACT_1_FRAGILE_DAWN
            t <= 72 -> Act.ACT_2_IMPERIAL_OVERSTRETCH
            t <= 104 -> Act.ACT_3_GREAT_UNRAVELING
            t <= 120 -> Act.ACT_4_CRUCIBLE_OF_HEGEMONY
            else -> Act.EXTENDED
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

    /** Force strength × tech bonus + project bonus, without the supply sigmoid (combat exchange applies it once). */
    fun calculateRawCombatPower(): Double {
        val elecFactor = 1.0 - SimulationConstants.ELEC_SHORTAGE_AIR_NAVAL_PENALTY * state.electronicsShortage
        var rawPower = 0.0
        for ((code, count) in state.forces) {
            val u = UnitRegistry.REGISTRY[code]
            if (u != null) {
                val shortageFactor = if (UnitRegistry.isAirOrNaval(u)) elecFactor else 1.0
                rawPower += u.baseStr * count * shortageFactor
            }
        }
        val techBonus = 1.0 + 0.15 * state.techTier
        return rawPower * techBonus + state.bonusCombatPower
    }

    fun calculateCombatPower(doctrine: TacticalDoctrine): Double {
        return calculateRawCombatPower() * supplySigmoid(state.supplyLevel)
    }

    /**
     * [gameSeed]: sessions pass their game seed so coercion dice, the business cycle and shock magnitudes differ per
     * campaign; engine-only runs (null) roll coercion on the fixed seed and have no cycle or shock jitter.
     * [newGovernment]: an extended election or succession seated a new government this month (honeymoon, POLITICS_PLAN P3).
     */
    fun step(
        policy: PolicyControls,
        activeWarTarget: WarTarget? = null,
        gameSeed: Long? = null,
        newGovernment: Boolean = false
    ): TurnSnapshot {
        val turn = state.turn
        val year = 2000 + (turn - 1) / 12
        val month = ((turn - 1) % 12) + 1
        val currentAct = getCurrentAct()
        val openingOpinion = state.publicOpinion

        // ----------------------------------------------------------------------
        // Step A: 4-Act Geopolitical Events & External Shocks
        // ----------------------------------------------------------------------
        var crisisShock = 0.0
        var oilShockFactor = 0.0
        val openingMonthlyGdp = state.gdp / 12.0
        var tradeBalance = state.baseTradeBalanceMonthly + state.bonusTradeMonthly
        // Global shocks (GDP drag and trade loss) hit open economies harder; oil shocks act through imports instead.
        // Shock size = trade exposure × difficulty shockMul × per-campaign jitter (scale; the GFC skips the jitter).
        val exposure = state.tradeExposure * difficulty.shockMul
        fun scale(shockId: Long): Double = if (gameSeed == null) 1.0 else shockScale(gameSeed, shockId)

        // Act 1 Shocks (dates are historical anchors; each shock's size varies per campaign by shockScale)
        if (turn in 6..14) {
            val dotcom = scale(SHOCK_DOTCOM)
            crisisShock += 0.002 * exposure * dotcom
            tradeBalance -= SimulationConstants.SHOCK_DOTCOM_GDP_FRACTION * exposure * dotcom * openingMonthlyGdp
        }
        if (turn == 6 && state.nationIso == "KOR") {
            // Inter-Korean summit
            state.stability = min(100.0, state.stability + 4.0)
            state.publicOpinion = min(100.0, state.publicOpinion + 5.0)
            state.opposition += SimulationConstants.OPPOSITION_KOR_SUMMIT
        }
        if (turn == 21) {
            oilShockFactor = 0.25
            crisisShock += 0.003 * exposure * scale(SHOCK_SEPT11)
        }

        // Act 2 Shocks
        if (turn in 38..55) {
            oilShockFactor = 0.35
            if (state.isAtWar) {
                state.publicOpinion = max(0.0, state.publicOpinion - 0.4)
            }
        }
        val rivalWeight = SimulationFormulas.rivalEconomicWeight(
            turn, state.rivalNationIso?.let { NationMacroeconomicTable.getBaseline(it).baseGrowth }, state.baseGrowth, state.gdp, state.potentialGdp
        )
        val rivalThreat = SimulationFormulas.calculateRivalThreatIndex(turn, state.rivalThreatBase, state.regionalWar, rivalWeight)
        if (turn in 36..48) {
            if (calculateCombatPower(policy.targetDoctrine) < rivalThreat) {
                state.stability = max(0.0, state.stability - 0.5)
            }
        }

        // Act 3 Shocks
        if (turn in 75..85) {
            oilShockFactor = 0.50
            tradeBalance -= SimulationConstants.SHOCK_COMMODITY_GDP_FRACTION * exposure *
                scale(SHOCK_COMMODITY) * openingMonthlyGdp
        }
        if (turn in 85..95) {
            val subprime = scale(SHOCK_SUBPRIME)
            crisisShock += 0.002 * exposure * subprime
            tradeBalance -= SimulationConstants.SHOCK_SUBPRIME_GDP_FRACTION * exposure * subprime * openingMonthlyGdp
        }
        if (turn == 104) {
            oilShockFactor = max(oilShockFactor, 0.20)
        }

        // Act 4 Shocks
        // The GFC keeps its calibrated size: it is the campaign's stability trough, where extra depth means collapse.
        // So HARD does not deepen it (EASY still softens it); HARD's bite comes from the earlier shocks and crisis choices.
        if (turn in GFC_TURNS) {
            val gfcExposure = state.tradeExposure * min(1.15, difficulty.shockMul)
            crisisShock += SimulationConstants.SHOCK_GFC_MONTHLY * gfcExposure
            tradeBalance -= SimulationConstants.SHOCK_GFC_GDP_FRACTION * gfcExposure * openingMonthlyGdp
        }
        if (turn in 112..113) {
            crisisShock -= SimulationConstants.SHOCK_G20_RELIEF_MONTHLY * exposure
        }

        // Extended phase: seeded recessions and commodity shocks replace the act calendar (engine-only runs use the fixed seed).
        val extended = turn >= SimulationConstants.EXTENDED_START_TURN
        if (extended) {
            val macro = ExtendedMacroShocks.at(gameSeed ?: SimulationConstants.EXTERNAL_PRESSURE_SEED, state.nationIso, turn)
            crisisShock += macro.globalDrag * exposure + macro.nationalDrag * difficulty.shockMul
            oilShockFactor = max(oilShockFactor, macro.oilShockFactor)
            tradeBalance -= macro.tradeLossFraction * exposure * openingMonthlyGdp
        }
        // Scheduled shock months (before coercion) also tighten the world market for rare earth and electronics.
        val worldMarketShare = if (crisisShock > 0.0 || oilShockFactor > 0.0) {
            SimulationConstants.SHOCK_WORLD_MARKET_PURCHASE_SHARE
        } else {
            1.0
        }

        // ----------------------------------------------------------------------
        // Step B: Adjust Force Inventory
        // ----------------------------------------------------------------------
        for ((code, addCount) in policy.recruitUnits) {
            if (UnitRegistry.REGISTRY.containsKey(code) && code in state.unlockedUnitCodes && addCount > 0) {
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
        val deterrenceRatio = SimulationFormulas.calculateDeterrenceRatio(
            combatPower = calculateCombatPower(policy.targetDoctrine),
            alliesCount = state.alliesCount,
            bilateralRelations = state.bilateralRelations,
            rivalThreat = rivalThreat
        ) + state.bonusDeterrence
        // §9.7 anti-dogpile: pressure eases toward half as the player's stability falls (WORLD_AI_DIPLOMACY_INTEL.md).
        val pCoercion = SimulationFormulas.calculateCoercionProbability(deterrenceRatio) *
            SimulationFormulas.coercionDamping(state.stability)
        state.deterrenceRatio = deterrenceRatio

        if (deterrenceRatio < 1.0) {
            state.deterrenceGapMonths += 1
        } else {
            state.deterrenceGapMonths = 0
        }
        if (deterrenceRatio < 0.5) {
            state.severeGapMonths += 1
        }

        // Exactly two draws per turn from a (seed, turn) stream: identical after save/load.
        val dice = pressureRng(gameSeed ?: SimulationConstants.EXTERNAL_PRESSURE_SEED, turn)
        val rollEvent = dice.nextDouble()
        val rollType = dice.nextDouble()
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
                tradeBalance -= SimulationConstants.SHOCK_EXTORTION_GDP_FRACTION * openingMonthlyGdp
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

        // War status must be known before wartime upkeep (Step C) and supply decay (Step D) are billed.
        state.isAtWar = activeWarTarget != null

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

        // Oil-shock months cut deliverable imports; only what arrives is paid for.
        val oilImport = policy.oilImportTarget * (1.0 - SimulationConstants.OIL_SHOCK_IMPORT_CUT * oilShockFactor)
        val oilDeficitRatio = settleResource(
            "oil", state.baseProduction.getOrDefault("oil", 0.0) + oilImport, civOil + milOil
        )
        val steelDeficitRatio = settleResource(
            "steel", state.baseProduction.getOrDefault("steel", 0.0) + policy.steelImportTarget, civSteel + milSteel
        )
        // Rare earth / electronics have no import policy: the shortfall is bought on the world market each month
        // (only part of it in shock months, so the stockpile drains and the shortage penalties can fire).
        val rareProd = state.baseProduction.getOrDefault("rare_earth", 0.0)
        val elecProd = state.baseProduction.getOrDefault("electronics", 0.0)
        val rareImport = worldMarketShare * max(0.0, civRare + milRare - rareProd)
        val elecImport = worldMarketShare * max(0.0, civElec + milElec - elecProd)
        val rareDeficitRatio = settleResource("rare_earth", rareProd + rareImport, civRare + milRare)
        val elecDeficitRatio = settleResource("electronics", elecProd + elecImport, civElec + milElec)
        state.electronicsShortage = elecDeficitRatio

        val unitCost = SimulationConstants.RESOURCE_UNIT_COST
        val importExpense = oilImport * unitCost.getValue("oil") +
            policy.steelImportTarget * unitCost.getValue("steel") +
            rareImport * unitCost.getValue("rare_earth") +
            elecImport * unitCost.getValue("electronics")

        // ----------------------------------------------------------------------
        // Step C2: Technology Research (DAG, slots, crash programs)
        // ----------------------------------------------------------------------
        val gdpRank = estimateGlobalGdpRank()
        // Keeps the legacy rule that tech only advances under a >=15% R&D budget share, one project at a time in the campaign;
        // the extended era fills every free slot, and repeatables must fit this month's estimated R&D budget line.
        if (policy.rdShare >= AutoResearchPolicy.MIN_RD_SHARE) {
            val extended = turn > TechTier.TIER_4.turnsRange.last
            val autoSlots = if (extended) research.getMaxSlots(turn, gdpRank) else 1
            val rdBudget = if (extended) {
                SimulationFormulas.calculateTaxRevenue(monthlyGdp, state.taxRate, state.stability, state.corruptionTier).first * policy.rdShare
            } else {
                Double.POSITIVE_INFINITY
            }
            while (research.activeProjects.size < autoSlots) {
                val next = AutoResearchPolicy.pickNext(research, turn, rdBudget) ?: break
                if (!research.startResearch(next.id, turn, gdpRank)) break
            }
        }
        val researchTick = research.tickMonth(
            turn = turn,
            treasuryMoney = state.money,
            globalGdpRank = gdpRank,
            random = Random(DeterministicRng.fromSeed(SimulationConstants.EXTERNAL_PRESSURE_SEED, turn.toLong(), RESEARCH_STREAM_KEY).nextLong()),
            speedMultiplier = 1.0 - SimulationConstants.RARE_SHORTAGE_RESEARCH_PENALTY * rareDeficitRatio
        )
        // Research draws on stockpiles first; any shortfall is bought at world-market unit cost, like the upkeep auto-import
        // (same shock-month share for rare earth / electronics; the unbought rest never arrives).
        val researchImportExpense =
            worldMarketShare * consumeStockpile("electronics", researchTick.electronicsSpent) * unitCost.getValue("electronics") +
                worldMarketShare * consumeStockpile("rare_earth", researchTick.rareEarthSpent) * unitCost.getValue("rare_earth") +
                consumeStockpile("steel", researchTick.steelSpent) * unitCost.getValue("steel")
        state.stability = max(0.0, state.stability - researchTick.stabilityPenalty)
        state.unlockedTechs += researchTick.completedTechIds.size
        // Non-decreasing: UI project completions and save restores may already have raised the tier.
        state.techTier = max(state.techTier, research.highestTier.level)
        val techMods = research.aggregatedModifiers()

        val storageExpense = state.stockpiles.entries.sumOf { (key, stock) ->
            SimulationConstants.STORAGE_COST_RATE_MONTHLY * stock * (unitCost[key] ?: 0.0)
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
            state.warMonths += 1

            val affinity = SimulationFormulas.DOCTRINE_AFFINITY
                .getValue(policy.targetDoctrine).getValue(activeWarTarget.enemyDoctrine)
            val ownCp = calculateRawCombatPower() * (1.0 - 0.60 * oilDeficitRatio) * affinity

            val combatRes = SimulationFormulas.calculateCombatExchange(
                cpAttacker = ownCp,
                cpDefender = activeWarTarget.enemyCp,
                supplyAtt = state.supplyLevel,
                supplyDef = activeWarTarget.enemySupply
            )

            casThisTurn = combatRes.casualtiesAttacker
            state.totalCasualties += combatRes.casualtiesAttacker

            val vetoMultiplier = if (isUnP5(activeWarTarget.targetNationId)) {
                SimulationConstants.P5_VETO_APS_MULTIPLIER
            } else {
                1.0
            }
            val (newAps, dAps) = SimulationFormulas.updateArmisticePressure(
                currentAps = state.armisticePressure,
                casualtiesTurn = combatRes.casualtiesAttacker + combatRes.casualtiesDefender,
                warDurationMonths = state.warMonths,
                stability = state.stability,
                isAtWar = true,
                vetoMultiplier = vetoMultiplier
            )
            state.armisticePressure = newAps
            deltaAps = dAps

            // A regime near collapse gets a UN-imposed ceasefire (§9.7 "brutal but recoverable").
            val collapsing = state.stability < SimulationConstants.FORCED_ARMISTICE_STABILITY
            if (state.armisticePressure >= 100.0 || activeWarTarget.forcePeace || collapsing) {
                state.isAtWar = false
                state.warMonths = 0
                // The truce settles the pressure; carrying ~100 into peace would re-trigger it in the next war's first month.
                state.armisticePressure = 0.0
                if (combatRes.damageDefender >= combatRes.damageAttacker) {
                    state.victories += 1
                } else {
                    state.defeats += 1
                }
            }
        } else {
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
        // Annual-rate terms (docs: "economy.gdp_growth +0.4%"); starting techs are already priced into baseGrowth.
        val researchedTechGrowth = techMods.gdpGrowthBonus - startingTechGrowthBonus
        val regimeDrag = if (state.regimeGrowthDragTurns > 0) SimulationConstants.REGIME_GROWTH_DRAG_ANNUAL else 0.0
        if (state.regimeGrowthDragTurns > 0) state.regimeGrowthDragTurns--
        val growthBonusMonthly = (state.bonusGrowthAnnual + researchedTechGrowth + researchTick.crowdingOutDrag - regimeDrag) / 12.0
        val techTiersGained = state.techTier - state.startTechTier
        // The business cycle is a surprise like the shocks (actual growth, not the trend); the synchronized GFC masks it.
        val cycleMonthly = if (gameSeed == null || turn in GFC_TURNS) 0.0 else businessCycleAnnual(gameSeed, state.nationIso, turn) / 12.0
        // Extended phase: potential restarts at T120's output, its trend converges, and the output gap is pulled shut.
        if (turn == SimulationConstants.EXTENDED_START_TURN) state.potentialGdp = state.gdp
        val trendAnnual = if (extended) SimulationFormulas.extendedTrendGrowth(state.baseGrowth, turn) else state.baseGrowth
        val gapPull = if (extended) SimulationConstants.EXT_GAP_CORRECTION_ANNUAL / 12.0 * ln(state.gdp / state.potentialGdp) else 0.0
        val gMonthly = SimulationFormulas.calculateMonthlyGdpGrowth(
            basePotentialAnnual = trendAnnual,
            techTiersGained = techTiersGained,
            stability = state.stability,
            tradeBalanceRatio = tradeRatio,
            currentGdp = state.gdp,
            potentialGdp = state.potentialGdp,
            crisisShock = crisisShock - cycleMonthly + gapPull,
            manpower = totalManpower,
            oilDeficitRatio = oilDeficitRatio,
            growthBonusMonthly = growthBonusMonthly
        )
        // Campaign trend = the same growth without shocks/oil/shocked trade. Extended trend = potential growth, so surprises sum to
        // the bounded output gap and a lasting loss (e.g. an oil shortfall) lowers the level instead of surprising forever.
        val gTrendMonthly = if (extended) trendAnnual / 12.0 else SimulationFormulas.calculateMonthlyGdpGrowth(
            basePotentialAnnual = trendAnnual,
            techTiersGained = techTiersGained,
            stability = state.stability,
            tradeBalanceRatio = (state.baseTradeBalanceMonthly + state.bonusTradeMonthly) / max(1.0, monthlyGdp),
            currentGdp = state.gdp,
            potentialGdp = state.potentialGdp,
            manpower = totalManpower,
            growthBonusMonthly = growthBonusMonthly
        )
        val growthSurpriseAnnual = (gMonthly - gTrendMonthly) * 12.0

        val newGdp = state.gdp * (1.0 + gMonthly)
        state.gdp = newGdp
        // Potential grows at the structural rate only, so growth bonuses above it raise capacityRatio and damp base growth.
        state.potentialGdp *= 1.0 + trendAnnual / 12.0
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

        // Tech projects are funded from the R&D budget line; only cost beyond it (e.g. crash programs) is extra.
        val researchOverflow = max(0.0, researchTick.moneyCostSpent - rdExpense)
        val totalExpenses = militaryExpense + interestExpense + infraExpense + rdExpense + socialExpense + adminExpense +
            researchOverflow + storageExpense + importExpense + researchImportExpense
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
            growthSurpriseAnnual = growthSurpriseAnnual,
            naturalUnemployment = state.naturalUnemployment
        )

        state.inflation = SimulationFormulas.calculateInflation(
            currentUnemployment = state.unemployment,
            naturalUnemployment = state.naturalUnemployment,
            deficitRatio = deficitRatio,
            oilDeficitRatio = oilDeficitRatio,
            oilShockFactor = oilShockFactor
        )

        // ----------------------------------------------------------------------
        // Step G: Domestic Stability & Public Opinion
        // ----------------------------------------------------------------------
        // Every term is zero in a calm month at default policy, so opinion and stability rest at OPINION_NEUTRAL.
        val growthTerm = SimulationConstants.OPINION_GROWTH_SURPRISE_COEF * (growthSurpriseAnnual * 100.0)
        val inflationTerm = -SimulationConstants.OPINION_INFLATION_COEF * (state.inflation * 100.0 - 2.5)
        val unemploymentTerm = -SimulationConstants.OPINION_UNEMPLOYMENT_COEF * (state.unemployment - state.naturalUnemployment)
        val econDelta = growthTerm + inflationTerm + unemploymentTerm

        val warWeariness = if (state.isAtWar) min(SimulationConstants.WAR_WEARINESS_CAP, 0.5 * state.warMonths) else 0.0
        val poMeanReversion = SimulationConstants.OPINION_MEAN_REVERSION * (state.publicOpinion - SimulationConstants.OPINION_NEUTRAL)
        val socialRatio = policy.socialShare / SimulationConstants.DEFAULT_SOCIAL_SHARE - 1.0
        val socialCohesion = SimulationConstants.OPINION_SOCIAL_COEF * socialRatio

        val opinionShock = state.publicOpinion - openingOpinion
        val newOpinion = state.publicOpinion + econDelta + socialCohesion - warWeariness - poMeanReversion
        state.publicOpinion = max(0.0, min(100.0, newOpinion))

        state.opposition = state.opposition * (1.0 - state.government.oppositionDecay) +
            (if (state.isAtWar) SimulationConstants.OPPOSITION_WAR_INFLOW else 0.0)
        // POLITICS_PLAN §3.2: a scheduled campaign or extended change of government opens with a one-time honeymoon.
        val changed = newGovernment || NationId.fromString(state.nationIso)?.let { LeaderSuccession.scheduledChange(it, turn) } != null
        val honeymoon = if (changed) -min(state.opposition, SimulationConstants.OPPOSITION_HONEYMOON) else 0.0
        state.opposition += honeymoon
        val oppositionDrag = SimulationConstants.OPPOSITION_STABILITY_COEF * state.opposition
        val stabilitySocial = SimulationConstants.STABILITY_SOCIAL_COEF * socialRatio
        lastStepBreakdown = StepBreakdown(
            terms = linkedMapOf(
                "po_growth" to growthTerm,
                "po_inflation" to inflationTerm,
                "po_unemployment" to unemploymentTerm,
                "po_social" to socialCohesion,
                "po_meanReversion" to -poMeanReversion,
                "po_war" to -warWeariness,
                "po_shock" to opinionShock,
                "growthSurprise" to growthSurpriseAnnual * 100.0,
                "businessCycle" to cycleMonthly * 1200.0,
                "fiscalPush" to SimulationFormulas.fiscalPush(deficitRatio),
                "rareShortage" to rareDeficitRatio,
                "oilStock" to state.stockpiles.getOrDefault("oil", 0.0),
                "opposition" to state.opposition,
                "op_honeymoon" to honeymoon,
                "st_opposition" to -oppositionDrag,
                "st_social" to stabilitySocial
            ),
            opinionUnclamped = newOpinion
        )

        // DEMOCRACY's pull multiplier is 1.0, so its stability path is unchanged.
        val stabDelta = 0.25 * state.government.opinionPull * (state.publicOpinion - state.stability) - oppositionDrag + stabilitySocial
        val newStability = state.stability + stabDelta
        state.stability = max(0.0, min(100.0, newStability))

        if (state.stability < 25.0) {
            state.riotsCount += 1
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
            coercionEvent = coercionEvent,
            potentialGdp = state.potentialGdp,
            victories = state.victories,
            defeats = state.defeats,
            techTier = state.techTier,
            techsResearched = (research.completedTechs - startingTechs).size,
            repeatableLevels = research.repeatableLevels.values.sum()
        )
        history.add(snapshot)
        if (history.size > HISTORY_WINDOW) history.removeAt(0)
        state.turn += 1
        return snapshot
    }

    /**
     * Depreciates the stockpile, adds this month's net flow, clamps to [0, STOCKPILE_CAP] and
     * returns the shortage ratio θ ∈ [0, 1] (SIMULATION_FORMULAS.md §3.2–3.3).
     */
    private fun settleResource(key: String, supply: Double, demand: Double): Double {
        val carried = state.stockpiles.getOrDefault(key, 0.0) * (1.0 - SimulationConstants.STOCKPILE_DEPRECIATION_MONTHLY)
        val stock = carried + (supply - demand)
        return if (stock < 0.0) {
            state.stockpiles[key] = 0.0
            min(1.0, abs(stock) / max(1.0, demand))
        } else {
            state.stockpiles[key] = min(SimulationConstants.STOCKPILE_CAP, stock)
            0.0
        }
    }

    /** Draws [amount] from the stockpile and returns the part the stock could not cover. */
    private fun consumeStockpile(key: String, amount: Double): Double {
        if (amount <= 0.0) return 0.0
        val stock = state.stockpiles.getOrDefault(key, 0.0)
        state.stockpiles[key] = max(0.0, stock - amount)
        return max(0.0, amount - stock)
    }

    /** Rank of the current GDP against the other playable nations' 2000 baselines (1 = largest). */
    private fun estimateGlobalGdpRank(): Int =
        1 + NationMacroeconomicTable.getAllBaselines().count { (iso, baseline) ->
            iso != state.nationIso && baseline.gdp > state.gdp
        }

    /**
     * Within the campaign: the whole run against the start state. Past T120 ("최근 10년 통치 평가"): averages over
     * [history] and changes since its first snapshot. The official T120 card is frozen by the session.
     */
    fun getEndingScorecard(): ScorecardResult {
        val avgSupply = if (history.isEmpty()) state.supplyLevel else history.map { it.supplyLevel }.average()
        val deterredShare = if (history.isEmpty()) 1.0 else history.count { it.deterrenceRatio >= 1.0 }.toDouble() / history.size
        val stabilityHistory = if (history.isEmpty()) listOf(state.stability) else history.map { it.stability }

        val base = windowBaseline()
        if (base != null) {
            return SimulationFormulas.calculateEndingScorecard(
                finalGdp = state.gdp,
                finalPotentialGdp = state.potentialGdp,
                finalMoney = state.money,
                initialDebtRatio = base.debt / max(1.0, base.gdp),
                finalDebtRatio = state.debt / state.gdp,
                victories = state.victories - base.victories,
                defeats = state.defeats - base.defeats,
                avgSupply = avgSupply,
                deterredShare = deterredShare,
                stabilityHistory = stabilityHistory,
                alliesCount = state.alliesCount,
                avgRelations = state.bilateralRelations,
                tiersGained = state.techTier - base.techTier,
                techsResearched = (research.completedTechs - startingTechs).size - base.techsResearched,
                // T121 resets potential to GDP, so a pre-reset baseline compares against the post-reset start ratio 1.
                startTrendRatio = if (base.turn < SimulationConstants.EXTENDED_START_TURN) 1.0
                else SimulationFormulas.trendRatio(base.gdp, base.potentialGdp),
                repeatableLevels = research.repeatableLevels.values.sum() - base.repeatableLevels
            )
        }
        return SimulationFormulas.calculateEndingScorecard(
            finalGdp = state.gdp,
            finalPotentialGdp = state.potentialGdp,
            finalMoney = state.money,
            initialDebtRatio = state.initialDebtRatio,
            finalDebtRatio = state.debt / state.gdp,
            victories = state.victories,
            defeats = state.defeats,
            avgSupply = avgSupply,
            deterredShare = deterredShare,
            stabilityHistory = stabilityHistory,
            alliesCount = state.alliesCount,
            avgRelations = state.bilateralRelations,
            tiersGained = state.techTier - state.startTechTier,
            techsResearched = (research.completedTechs - initialTechsFor(state.nationIso)).size
        )
    }

    /**
     * The recent-window start past the campaign (null within it): the oldest snapshot carrying baselines, so a
     * pre-A6 save scores only the turns played since it was loaded until its old snapshots roll out.
     */
    private fun windowBaseline(): TurnSnapshot? =
        if (state.turn - 1 <= HISTORY_WINDOW) null else history.firstOrNull { it.hasWindowBaseline }

    companion object {
        /** Snapshots kept in [history] and in saves; equals the campaign length, so T1–120 aggregates are unchanged. */
        const val HISTORY_WINDOW = 120

        // Outside the world phase's salts (1-3), which fork the same (gameSeed, turn) stream.
        private const val PRESSURE_STREAM_KEY = 0x50524553L
        private const val RESEARCH_STREAM_KEY = 2L
        private const val CYCLE_STREAM_KEY = 0x4359434CL
        private const val SHOCK_STREAM_KEY = 0x53484F4BL
        private const val SHOCK_DOTCOM = 1L
        private const val SHOCK_SEPT11 = 2L
        private const val SHOCK_COMMODITY = 3L
        private const val SHOCK_SUBPRIME = 4L
        private val GFC_TURNS = 105..113

        /** The turn's coercion dice (exactly two draws). */
        fun pressureRng(seed: Long, turn: Int): DeterministicRng =
            DeterministicRng.fromSeed(seed, turn.toLong(), PRESSURE_STREAM_KEY)

        /**
         * The nation's AR(1) business cycle (annualized growth deviation) at [turn], summed from (seed, turn, nation)
         * innovations over the last BUSINESS_CYCLE_WINDOW months, so it needs no saved state and survives save/load.
         */
        fun businessCycleAnnual(seed: Long, nationIso: String, turn: Int): Double {
            val phi = SimulationConstants.BUSINESS_CYCLE_PERSISTENCE
            val innovationSd = SimulationConstants.BUSINESS_CYCLE_SD_ANNUAL * sqrt(1.0 - phi * phi)
            val nationKey = nationIso.uppercase().hashCode().toLong()
            var cycle = 0.0
            var weight = 1.0
            for (t in turn downTo max(1, turn - SimulationConstants.BUSINESS_CYCLE_WINDOW + 1)) {
                // Turn last: (seed xor turn) first would make small seeds share innovations (1 xor 2 == 3 xor 0).
                cycle += weight * innovationSd * gaussian(DeterministicRng.fromSeed(seed, CYCLE_STREAM_KEY, nationKey, t.toLong()))
                weight *= phi
            }
            return cycle
        }

        /** Per-campaign size multiplier of scheduled shock [shockId], uniform in 1 ± SHOCK_MAGNITUDE_JITTER. */
        fun shockScale(seed: Long, shockId: Long): Double =
            1.0 + SimulationConstants.SHOCK_MAGNITUDE_JITTER *
                (2.0 * DeterministicRng.fromSeed(seed, SHOCK_STREAM_KEY, shockId).nextDouble() - 1.0)

        // Box-Muller; 1 − u keeps the log argument in (0, 1].
        private fun gaussian(rng: DeterministicRng): Double =
            sqrt(-2.0 * ln(1.0 - rng.nextDouble())) * cos(2.0 * PI * rng.nextDouble())

        fun initialTechsFor(nationIso: String): Set<String> =
            if (InitialTechMatrix.INITIAL_UNLOCKS.containsKey(nationIso.uppercase())) {
                InitialTechMatrix.getInitialTechs(nationIso)
            } else {
                emptySet()
            }

        fun isUnP5(nationId: String?): Boolean =
            nationId != null && nationId.uppercase() in SimulationConstants.UN_P5_MEMBERS

        private fun supplySigmoid(supplyLevel: Double): Double = 1.0 / (1.0 + exp(-0.08 * (supplyLevel - 45.0)))
    }
}
