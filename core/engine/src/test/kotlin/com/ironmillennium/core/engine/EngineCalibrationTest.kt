package com.ironmillennium.core.engine

import com.ironmillennium.core.engine.model.*
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.rules.SimulationFormulas
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.engine.tech.TechCosts
import com.ironmillennium.core.engine.tech.TechTree
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import kotlin.math.exp
import kotlin.math.min

class EngineCalibrationTest {

    private val balancedPolicy = PolicyControls(
        defenseShare = 0.22,
        infraShare = 0.22,
        rdShare = 0.18,
        socialShare = 0.24,
        targetDoctrine = TacticalDoctrine.MANEUVER,
        oilImportTarget = 125.0,
        steelImportTarget = 25.0
    )

    private fun deepCopy(s: SimulationState): SimulationState = s.copy(
        forces = s.forces.toMutableMap(),
        stockpiles = s.stockpiles.toMutableMap(),
        baseProduction = s.baseProduction.toMutableMap(),
        unlockedUnitCodes = s.unlockedUnitCodes.toMutableSet()
    )

    @Test
    fun `security dilemma drift matches python formula`() {
        // scripts/verify_game_balance.py: -min(0.5, 0.25 * (D - 1.5)) when D > 1.5 else 0
        fun python(d: Double) = if (d <= 1.5) 0.0 else -min(0.5, 0.25 * (d - 1.5))
        for (d in listOf(1.0, 2.0, 8.0)) {
            assertEquals(python(d), SimulationFormulas.calculateSecurityDilemmaDrift(d), 1e-12, "D=$d")
        }
        assertEquals(-0.125, SimulationFormulas.calculateSecurityDilemmaDrift(2.0), 1e-12)
        assertEquals(-0.5, SimulationFormulas.calculateSecurityDilemmaDrift(8.0), 1e-12)
    }

    @Test
    fun `applyRewards raises growth and combat power and unlocks gated units`() {
        val plain = IronMillenniumEngine(SimulationState())
        val rewarded = IronMillenniumEngine(SimulationState())
        NationalProjectCatalog.applyRewards(NationalProjectCatalog.PROJ_BROADBAND_GRID, rewarded.state)
        assertEquals(0.006, rewarded.state.bonusGrowthAnnual, 1e-12)

        val g0 = plain.step(balancedPolicy).gdpGrowthMonthly
        val g1 = rewarded.step(balancedPolicy).gdpGrowthMonthly
        assertEquals(0.006 / 12.0, g1 - g0, 1e-9, "Annual +0.6%p must add 0.05%p to monthly growth")

        val cpBefore = rewarded.calculateRawCombatPower()
        NationalProjectCatalog.applyRewards(NationalProjectCatalog.PROJ_KFX_STEALTH, rewarded.state)
        assertEquals(cpBefore + 1500.0, rewarded.calculateRawCombatPower(), 1e-6)
        assertTrue("STEALTH_STRIKE_WING" in rewarded.state.unlockedUnitCodes)
    }

    @Test
    fun `gated units are rejected until a project unlocks them`() {
        val engine = IronMillenniumEngine(SimulationState())
        val recruit = balancedPolicy.copy(recruitUnits = mapOf("STEALTH_STRIKE_WING" to 2, "CARRIER_STRIKE_GROUP" to 1))
        engine.step(recruit)
        assertEquals(0, engine.state.forces.getOrDefault("STEALTH_STRIKE_WING", 0))
        assertEquals(0, engine.state.forces.getOrDefault("CARRIER_STRIKE_GROUP", 0))

        NationalProjectCatalog.applyRewards(NationalProjectCatalog.PROJ_KFX_STEALTH, engine.state)
        engine.step(recruit)
        assertEquals(2, engine.state.forces["STEALTH_STRIKE_WING"])
        assertEquals(0, engine.state.forces.getOrDefault("CARRIER_STRIKE_GROUP", 0))

        // Nations that already field carriers keep recruiting them
        val usa = NationStateFactory.createSimulationState("USA")
        assertTrue("CARRIER_STRIKE_GROUP" in usa.unlockedUnitCodes)
    }

    @Test
    fun `CHN grows faster than JPN under identical policy over 24 turns`() {
        val chn = IronMillenniumEngine(NationStateFactory.createSimulationState("CHN"))
        val jpn = IronMillenniumEngine(NationStateFactory.createSimulationState("JPN"))
        repeat(24) {
            chn.step(balancedPolicy)
            jpn.step(balancedPolicy)
        }
        val chnRatio = chn.state.gdp / chn.initialGdp
        val jpnRatio = jpn.state.gdp / jpn.initialGdp
        assertTrue(chnRatio > jpnRatio, "CHN x$chnRatio must outgrow JPN x$jpnRatio")
    }

    @Test
    fun `factory calibrates per-nation growth and trade while keeping KOR legacy numbers`() {
        val kor = NationStateFactory.createSimulationState("KOR")
        assertEquals("KOR", kor.nationIso)
        assertEquals(1_200_000_000.0, kor.baseTradeBalanceMonthly, 1e-3)
        assertEquals(0.052, kor.baseGrowth, 1e-12)
        val usa = NationStateFactory.createSimulationState("USA")
        assertEquals(-3_000_000_000.0, usa.baseTradeBalanceMonthly, 1e-3)
        assertEquals(0.032, usa.baseGrowth, 1e-12)
    }

    @Test
    fun `inflation JSON is always parsed as percent`() {
        assertEquals(0.004, NationStateFactory.createSimulationState("CHN").inflation, 1e-12)
        assertEquals(-0.007, NationStateFactory.createSimulationState("JPN").inflation, 1e-12)
        assertEquals(0.028, NationStateFactory.createSimulationState("KOR").inflation, 1e-12)
    }

    @Test
    fun `ending scorecard on a fresh engine is finite`() {
        val card = IronMillenniumEngine().getEndingScorecard()
        assertTrue(card.totalScore.isFinite(), "score=${card.totalScore}")
        card.subScores.forEach { (k, v) -> assertTrue(v.isFinite(), "$k=$v") }
    }

    @Test
    fun `auto research climbs tech tiers in a 120-turn headless run`() {
        val engine = IronMillenniumEngine()
        val startCompleted = engine.research.completedTechs.size
        val startUnlocked = engine.state.unlockedTechs
        repeat(120) { engine.step(balancedPolicy) }
        assertTrue(engine.state.techTier >= 2, "tier=${engine.state.techTier}")
        assertEquals(engine.state.techTier, engine.research.highestTier.level)
        val gained = engine.research.completedTechs.size - startCompleted
        assertTrue(gained >= 3, "completed $gained techs")
        assertEquals(startUnlocked + gained, engine.state.unlockedTechs)
    }

    @Test
    fun `auto research is idle below the 15 percent R&D share`() {
        val engine = IronMillenniumEngine()
        val start = engine.research.completedTechs
        repeat(24) { engine.step(balancedPolicy.copy(rdShare = 0.10)) }
        assertEquals(start, engine.research.completedTechs)
        assertTrue(engine.research.activeProjects.isEmpty())
    }

    @Test
    fun `supply sigmoid is applied exactly once in combat`() {
        val engine = IronMillenniumEngine(SimulationState(supplyLevel = 30.0))
        val enemy = WarTarget(enemyCp = 4000.0, enemySupply = 80.0)
        val snap = engine.step(balancedPolicy.copy(oilImportTarget = 500.0), enemy)
        assertEquals(0.0, snap.oilDeficitRatio)

        val raw = engine.calculateRawCombatPower()
        val once = SimulationFormulas.calculateCombatExchange(raw, enemy.enemyCp, snap.supplyLevel, enemy.enemySupply)
        assertEquals(once.casualtiesAttacker, snap.casualtiesThisTurn)

        val sigmoid = 1.0 / (1.0 + exp(-0.08 * (snap.supplyLevel - 45.0)))
        val twice = SimulationFormulas.calculateCombatExchange(raw * sigmoid, enemy.enemyCp, snap.supplyLevel, enemy.enemySupply)
        assertNotEquals(twice.casualtiesAttacker, snap.casualtiesThisTurn)
    }

    @Test
    fun `first war month is billed at the wartime rate`() {
        val engine = IronMillenniumEngine()
        val rawCost = engine.state.forces.entries.sumOf { (code, n) -> UnitRegistry.REGISTRY.getValue(code).monthlyCost * n }
        val snap = engine.step(balancedPolicy, WarTarget(enemyCp = 3000.0, enemySupply = 80.0))
        val expected = rawCost * (0.7 + 0.3 * snap.supplyLevel / 100.0) * 1.8
        assertEquals(expected, snap.militaryExpense, 1.0)
    }

    @Test
    fun `P5 targets halve the armistice pressure increment`() {
        val normal = IronMillenniumEngine().step(balancedPolicy, WarTarget(targetNationId = "PRK"))
        val vetoed = IronMillenniumEngine().step(balancedPolicy, WarTarget(targetNationId = "CHN"))
        assertEquals(normal.deltaAps * 0.5, vetoed.deltaAps, 1e-9)
    }

    @Test
    fun `coercion rolls survive a mid-run save and load`() {
        // Disarmed KOR sits under D < 1 so coercion fires regularly.
        val policy = balancedPolicy.copy(defenseShare = 0.03)
        fun disarm(t: Int) = if (t == 1) policy.copy(disarmUnits = mapOf("INFANTRY_DIV" to 16, "AIR_SUPERIORITY_WING" to 10)) else policy

        val continuous = IronMillenniumEngine()
        val firstHalf = IronMillenniumEngine()
        for (t in 1..60) {
            continuous.step(disarm(t))
            if (t <= 30) firstHalf.step(disarm(t))
        }
        val reloaded = IronMillenniumEngine(deepCopy(firstHalf.state), firstHalf.research.deepCopy())
        for (t in 31..60) reloaded.step(disarm(t))

        val expected = continuous.history.drop(30).map { it.coercionEvent }
        val actual = reloaded.history.map { it.coercionEvent }
        assertTrue(expected.any { it.isNotEmpty() }, "scenario must trigger coercion after the reload point")
        assertEquals(expected, actual)
        assertEquals(continuous.state.gdp, reloaded.state.gdp, 1e-3)
        assertEquals(continuous.state.coercionEvents, reloaded.state.coercionEvents)
    }

    @Test
    fun `research resource shortfall is bought at world unit cost`() {
        val id = "tech_mil_t1_jdam"
        val node = TechCatalog.ALL_NODES.getValue(id)
        fun engineWith(costs: TechCosts): IronMillenniumEngine {
            val tree = TechTree(TechCatalog.ALL_NODES + (id to node.copy(costs = costs)))
            // No stock, production or steel import: every research unit must come from the world market.
            val state = SimulationState().apply {
                for (key in listOf("rare_earth", "electronics", "steel")) {
                    stockpiles[key] = 0.0
                    baseProduction[key] = 0.0
                }
            }
            return IronMillenniumEngine(state, ResearchManager(tree, IronMillenniumEngine.initialTechsFor("KOR")))
                .also { assertTrue(it.research.startResearch(id, turn = 1)) }
        }
        val policy = balancedPolicy.copy(steelImportTarget = 0.0)
        val free = engineWith(TechCosts(moneyUsd = node.costMoneyUsd))
        val paying = engineWith(TechCosts(moneyUsd = node.costMoneyUsd, electronics = 100, rareEarth = 50, steel = 200))
        free.step(policy)
        paying.step(policy)

        val cost = SimulationConstants.RESOURCE_UNIT_COST
        val expected = (100 * cost.getValue("electronics") + 50 * cost.getValue("rare_earth") + 200 * cost.getValue("steel")) /
            node.baseDurationMonths
        val freeNetWorth = free.state.money - free.state.debt
        val payingNetWorth = paying.state.money - paying.state.debt
        assertEquals(expected, freeNetWorth - payingNetWorth, 1.0)
        assertEquals(0.0, paying.state.stockpiles.getValue("electronics"))
    }

    @Test
    fun `forced armistice resets pressure so the next war does not re-trigger it at once`() {
        val engine = IronMillenniumEngine(SimulationState(armisticePressure = 99.5))
        val war = WarTarget(enemyCp = 3000.0, enemySupply = 80.0)

        val truce = engine.step(balancedPolicy, war)
        assertFalse(truce.isAtWar, "minimum +0.5 APS reaches 100 and forces the truce")
        assertEquals(0.0, engine.state.armisticePressure)

        val nextWar = engine.step(balancedPolicy, war)
        assertTrue(nextWar.isAtWar, "a war started after the truce must not hit 100 APS in its first month")
        assertTrue(nextWar.armisticePressure <= 5.0)
    }
}
