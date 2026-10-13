package com.ironmillennium.core.engine.tech

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.pow

class RepeatableResearchTest {

    private val allNodes = TechCatalog.ALL_NODES.keys
    private val firstExtendedTurn = TechTier.TIER_4.turnsRange.last + 1

    private fun tier4(d: Discipline) = TechCatalog.ALL_NODES.values.filter { it.discipline == d && it.tier == TechTier.TIER_4 }

    /** Runs the next level of [d] to completion. */
    private fun finishLevel(manager: ResearchManager, d: Discipline, turn: Int = firstExtendedTurn) {
        assertTrue(manager.startResearch(RepeatableResearch.idOf(d), turn))
        var t = turn
        while (manager.activeProjects.isNotEmpty()) manager.tickMonth(t++, treasuryMoney = 1e15)
    }

    @Test
    fun `level N costs the Tier 4 average times 1_25 to the N-1 over a constant duration`() {
        val mil = tier4(Discipline.MIL)
        val baseMoney = mil.map { it.costMoneyUsd.toDouble() }.average()
        for (level in 1..6) {
            val node = RepeatableResearch.nodeFor(Discipline.MIL, level, TechCatalog.ALL_NODES)
            assertEquals(baseMoney * 1.25.pow(level - 1), node.costMoneyUsd.toDouble(), 1.0)
            assertEquals(21, node.baseDurationMonths)
            assertEquals("MIL 연구 반복 Lv.$level", node.nameKo)
        }
        val lv1 = RepeatableResearch.nodeFor(Discipline.MAT, 1, TechCatalog.ALL_NODES)
        val lv2 = RepeatableResearch.nodeFor(Discipline.MAT, 2, TechCatalog.ALL_NODES)
        assertEquals(lv1.costRareEarth * 1.25, lv2.costRareEarth.toDouble(), 1.0)
    }

    @Test
    fun `each level adds less than the one before and the total stays under the geometric ceiling`() {
        val gains = (1..30).map { RepeatableResearch.cumulativeFactor(it) - RepeatableResearch.cumulativeFactor(it - 1) }
        assertEquals(1.0, gains.first(), 1e-12)
        gains.zipWithNext().forEach { (a, b) -> assertTrue(b < a) }

        val ceiling = 1.0 / (1.0 - RepeatableResearch.EFFECT_DECAY)
        val maxed = Discipline.values().associateWith { 500 }
        val gdp = TechModifierPipeline.aggregateModifiers(emptySet(), repeatLevels = maxed).gdpGrowthBonus
        val levelOneGdp = RepeatableResearch.LEVEL_ONE_EFFECT.values.sumOf { it.gdpGrowthBonus }
        assertTrue(gdp <= levelOneGdp * ceiling + 1e-12)
        assertEquals(0.010, levelOneGdp * ceiling, 1e-12)
    }

    @Test
    fun `repeatable GDP bonus never lifts monthly growth past the 0_008 cap`() {
        val maxed = Discipline.values().associateWith { 500 }
        val mods = TechModifierPipeline.aggregateModifiers(allNodes, repeatLevels = maxed)
        assertEquals(0.008, TechModifierPipeline.calculateEffectiveGdpGrowth(0.0075, mods), 1e-12)
        val base = TechModifierPipeline.aggregateModifiers(allNodes)
        assertEquals(base.highestTier, mods.highestTier)
        assertEquals(base.completedCount, mods.completedCount)
        assertEquals(TechModifierPipeline.calculateTechScorecardPoints(base), TechModifierPipeline.calculateTechScorecardPoints(mods))
    }

    @Test
    fun `a track opens only after the campaign and once its discipline's Tier 4 nodes are done`() {
        val withoutRailgun = allNodes - "tech_mil_t4_railgun_proto"
        assertFalse(RepeatableResearch.isUnlocked(Discipline.MIL, allNodes, TechTier.TIER_4.turnsRange.last, TechCatalog.ALL_NODES))
        assertFalse(RepeatableResearch.isUnlocked(Discipline.MIL, withoutRailgun, firstExtendedTurn, TechCatalog.ALL_NODES))
        assertTrue(RepeatableResearch.isUnlocked(Discipline.IT, withoutRailgun, firstExtendedTurn, TechCatalog.ALL_NODES))

        val manager = ResearchManager(initialCompletedTechs = withoutRailgun)
        assertFalse(manager.startResearch(RepeatableResearch.idOf(Discipline.MIL), firstExtendedTurn))
        assertFalse(manager.startResearch(RepeatableResearch.idOf(Discipline.IT), firstExtendedTurn - 1))
        assertTrue(manager.startResearch(RepeatableResearch.idOf(Discipline.IT), firstExtendedTurn))
    }

    @Test
    fun `completing a level raises it, bills the scaled cost, and leaves completed techs alone`() {
        val manager = ResearchManager(initialCompletedTechs = allNodes)
        val before = manager.aggregatedModifiers()
        assertTrue(manager.startResearch(RepeatableResearch.idOf(Discipline.IT), firstExtendedTurn))
        val lv1 = RepeatableResearch.nodeFor(Discipline.IT, 1, TechCatalog.ALL_NODES)
        val first = manager.tickMonth(firstExtendedTurn, treasuryMoney = 1e15)
        assertEquals(lv1.costMoneyUsd.toDouble() / lv1.baseDurationMonths, first.moneyCostSpent, 1e-3)

        var t = firstExtendedTurn + 1
        var completedRepeatables = emptyList<Discipline>()
        while (manager.activeProjects.isNotEmpty()) {
            val tick = manager.tickMonth(t++, treasuryMoney = 1e15)
            assertTrue(tick.completedTechIds.isEmpty())
            completedRepeatables = completedRepeatables + tick.completedRepeatables
        }
        assertEquals(listOf(Discipline.IT), completedRepeatables)
        assertEquals(1, manager.repeatableLevel(Discipline.IT))
        assertEquals(allNodes, manager.completedTechs)
        val after = manager.aggregatedModifiers()
        assertEquals(before.gdpGrowthBonus + 0.0008, after.gdpGrowthBonus, 1e-12)
        assertEquals(before.completedCount, after.completedCount)

        assertTrue(manager.startResearch(RepeatableResearch.idOf(Discipline.IT), t))
        val second = manager.tickMonth(t, treasuryMoney = 1e15)
        assertEquals(first.moneyCostSpent * 1.25, second.moneyCostSpent, 1.0)
        assertEquals("IT 연구 반복 Lv.2", manager.projectNode(RepeatableResearch.idOf(Discipline.IT))!!.nameKo)
    }

    @Test
    fun `levels survive deepCopy and restore`() {
        val manager = ResearchManager(initialCompletedTechs = allNodes)
        finishLevel(manager, Discipline.MAT)
        finishLevel(manager, Discipline.MAT)
        assertEquals(mapOf(Discipline.MAT to 2), manager.deepCopy().repeatableLevels)
        val restored = ResearchManager.restore(allNodes, emptyList(), repeatableLevels = mapOf(Discipline.MAT to 2, Discipline.MIL to 0))
        assertEquals(mapOf(Discipline.MAT to 2), restored.repeatableLevels)
        assertEquals(manager.aggregatedModifiers(), restored.aggregatedModifiers())
    }

    @Test
    fun `auto policy prefers catalog nodes, then the lowest repeatable level within the R&D budget`() {
        val oneLeft = ResearchManager(initialCompletedTechs = allNodes - "tech_aero_t1_recon_uav")
        assertEquals("tech_aero_t1_recon_uav", AutoResearchPolicy.pickNext(oneLeft, firstExtendedTurn)?.id)

        val done = ResearchManager(initialCompletedTechs = allNodes)
        assertNull(AutoResearchPolicy.pickNext(done, firstExtendedTurn - 1))
        val focus = AutoResearchPolicy.focusDiscipline(done)
        assertEquals(RepeatableResearch.idOf(focus), AutoResearchPolicy.pickNext(done, firstExtendedTurn)?.id)

        finishLevel(done, focus)
        val next = AutoResearchPolicy.pickNext(done, firstExtendedTurn)!!
        assertFalse(next.id == RepeatableResearch.idOf(focus))
        assertEquals(0, done.repeatableLevel(RepeatableResearch.disciplineOf(next.id)!!))

        val cheapestMonthly = Discipline.values().minOf { done.nextRepeatableNode(it).let { n -> n.costMoneyUsd.toDouble() / n.baseDurationMonths } }
        assertNull(AutoResearchPolicy.pickNext(done, firstExtendedTurn, monthlyRdBudget = cheapestMonthly * 0.99))
        assertTrue(done.startResearch(next.id, firstExtendedTurn))
        assertNull(AutoResearchPolicy.pickNext(done, firstExtendedTurn, monthlyRdBudget = cheapestMonthly * 1.5))
    }

    @Test
    fun `engine auto-research starts repeatables only in the extended era and within the R&D budget`() {
        val policy = PolicyControls(
            defenseShare = 0.22, infraShare = 0.22, rdShare = 0.18, socialShare = 0.24,
            targetDoctrine = TacticalDoctrine.MANEUVER, oilImportTarget = 125.0, steelImportTarget = 25.0
        )
        fun engineAt(turn: Int, gdp: Double) =
            IronMillenniumEngine(SimulationState(turn = turn, gdp = gdp, money = 1e13), ResearchManager(initialCompletedTechs = allNodes))

        val campaign = engineAt(firstExtendedTurn - 1, 2e13).also { it.step(policy) }
        assertTrue(campaign.research.activeProjects.isEmpty())

        val rich = engineAt(firstExtendedTurn, 2e13).also { it.step(policy) }
        assertTrue(rich.research.activeProjects.size > 1)
        assertTrue(rich.research.activeProjects.keys.all { RepeatableResearch.disciplineOf(it) != null })

        val poor = engineAt(firstExtendedTurn, 1e11).also { it.step(policy) }
        assertTrue(poor.research.activeProjects.isEmpty())
    }
}
