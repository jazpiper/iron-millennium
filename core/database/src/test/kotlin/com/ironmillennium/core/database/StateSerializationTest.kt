package com.ironmillennium.core.database

import com.ironmillennium.core.database.model.NationStateRecord
import com.ironmillennium.core.database.model.StateSerialization
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.tech.ActiveResearchProject
import com.ironmillennium.core.engine.tech.Discipline
import com.ironmillennium.core.engine.tech.RepeatableResearch
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechCatalog
import org.junit.jupiter.api.Assertions.*
import org.json.JSONObject
import org.junit.jupiter.api.Test

class StateSerializationTest {

    @Test
    fun testLosslessRoundtripSerialization() {
        val original = SimulationState(
            turn = 12,
            gdp = 600_000_000_000.0,
            potentialGdp = 1_600_000_000_000.0,
            debt = 120_000_000_000.0,
            money = 90_000_000_000.0,
            taxRate = 0.25,
            unemployment = 4.2,
            inflation = 0.028,
            stability = 80.0,
            publicOpinion = 75.0,
            supplyLevel = 92.0,
            techTier = 2,
            corruptionTier = 1,
            industrialTier = 3,
            isAtWar = true,
            warMonths = 2,
            armisticePressure = 15.0,
            totalCasualties = 300,
            victories = 2,
            defeats = 0,
            alliesCount = 3,
            bilateralRelations = 70.0,
            riotsCount = 1,
            unlockedTechs = 5,
            coercionEvents = 1,
            borderProvocations = 2,
            tradeExtortions = 0,
            alliesLost = 0,
            tributePaid = 100_000_000.0,
            deterrenceGapMonths = 1,
            severeGapMonths = 0
        )
        original.forces["INFANTRY_DIV"] = 22
        original.stockpiles["oil"] = 1500.0
        original.baseProduction["oil"] = 1.2

        val record = StateSerialization.serializeSimulationState(
            slotId = 1,
            state = original,
            nationId = "KOR",
            nationName = "대한민국",
            leaderName = "김대중",
            ideology = "민주주의",
            defconLevel = 3,
            isPlayer = true
        )

        assertEquals(1, record.slotId)
        assertEquals("KOR", record.nationId)
        assertEquals(3, record.defconLevel)
        assertTrue(record.isPlayer)

        val restored = SimulationState()
        StateSerialization.deserializeSimulationState(record, restored)

        assertEquals(original.money, restored.money, 0.001)
        assertEquals(original.debt, restored.debt, 0.001)
        assertEquals(original.gdp, restored.gdp, 0.001)
        assertEquals(original.potentialGdp, restored.potentialGdp, 0.001)
        assertEquals(original.taxRate, restored.taxRate, 0.001)
        assertEquals(original.unemployment, restored.unemployment, 0.001)
        assertEquals(original.inflation, restored.inflation, 0.001)
        assertEquals(original.stability, restored.stability, 0.001)
        assertEquals(original.publicOpinion, restored.publicOpinion, 0.001)
        assertEquals(original.supplyLevel, restored.supplyLevel, 0.001)
        assertEquals(original.techTier, restored.techTier)
        assertEquals(original.corruptionTier, restored.corruptionTier)
        assertEquals(original.industrialTier, restored.industrialTier)
        assertEquals(original.isAtWar, restored.isAtWar)
        assertEquals(original.warMonths, restored.warMonths)
        assertEquals(original.armisticePressure, restored.armisticePressure, 0.001)
        assertEquals(original.totalCasualties, restored.totalCasualties)
        assertEquals(original.victories, restored.victories)
        assertEquals(original.defeats, restored.defeats)
        assertEquals(original.alliesCount, restored.alliesCount)
        assertEquals(original.bilateralRelations, restored.bilateralRelations, 0.001)
        assertEquals(original.riotsCount, restored.riotsCount)
        assertEquals(original.unlockedTechs, restored.unlockedTechs)
        assertEquals(original.coercionEvents, restored.coercionEvents)
        assertEquals(original.borderProvocations, restored.borderProvocations)
        assertEquals(original.tradeExtortions, restored.tradeExtortions)
        assertEquals(original.alliesLost, restored.alliesLost)
        assertEquals(original.tributePaid, restored.tributePaid, 0.001)
        assertEquals(original.deterrenceGapMonths, restored.deterrenceGapMonths)
        assertEquals(original.severeGapMonths, restored.severeGapMonths)

        assertEquals(22, restored.forces["INFANTRY_DIV"])
        assertEquals(1500.0, restored.stockpiles["oil"] ?: 0.0, 0.001)
        assertEquals(1.2, restored.baseProduction["oil"] ?: 0.0, 0.001)

        val (treasury, stability) = StateSerialization.extractTreasuryAndStability(record)
        assertEquals(90_000_000_000.0, treasury, 0.001)
        assertEquals(80.0, stability, 0.001)
    }

    @Test
    fun everySimulationStateFieldRoundTrips() {
        val original = SimulationState(
            turn = 47,
            gdp = 4_100_000_000_000.0,
            debt = 5_000_000_000_000.0,
            money = 12_345_678.9,
            stability = 41.5,
            publicOpinion = 37.25,
            techTier = 3,
            startTechTier = 2,
            isAtWar = true,
            warMonths = 4,
            nationIso = "JPN",
            baseGrowth = 0.012,
            baseTradeBalanceMonthly = -350_000_000.0,
            tradeExposure = 0.76,
            bonusGrowthAnnual = 0.004,
            bonusCombatPower = 120.0,
            bonusDeterrence = 0.15,
            bonusTradeMonthly = 75_000_000.0,
            electronicsShortage = 0.35,
            politicalPowerOffset = -12.5,
            opposition = 17.25,
            government = Government.MILITARY
        )
        original.forces["CARRIER_STRIKE_GROUP"] = 1
        original.unlockedUnitCodes.add("CARRIER_STRIKE_GROUP")
        original.unlockedUnitCodes.remove("INFANTRY_DIV")
        original.stockpiles["electronics"] = 3.5

        val record = StateSerialization.serializeSimulationState(
            slotId = 4, state = original, nationId = "JPN", nationName = "일본",
            leaderName = "오부치 게이조", ideology = "민주주의", defconLevel = 3
        )
        val restored = StateSerialization.toSimulationState(record)

        // Data-class equality covers every constructor field, so a newly added field that is not persisted fails here.
        assertEquals(original, restored)
        assertEquals(original.politicalPower, restored.politicalPower, 1e-9)
    }

    @Test
    fun saveWithoutGovernmentKeepsTheNationDefault() {
        val record = StateSerialization.serializeSimulationState(
            slotId = 2, state = NationStateFactory.createSimulationState("CHN"), nationId = "CHN", nationName = "중국",
            leaderName = "장쩌민", ideology = "일당제", defconLevel = 4
        )
        assertEquals(Government.ONE_PARTY, StateSerialization.toSimulationState(record).government)
        // Restores go into the factory-built state, so a pre-P1 save keeps the nation's starting government.
        val legacyDomestic = JSONObject(record.domesticJson).apply { remove("government") }.toString()
        val target = NationStateFactory.createSimulationState("CHN")
        StateSerialization.deserializeSimulationState(record.copy(domesticJson = legacyDomestic), target)
        assertEquals(Government.ONE_PARTY, target.government)
        assertEquals(Government.DEMOCRACY, StateSerialization.toSimulationState(record.copy(domesticJson = legacyDomestic)).government)
    }

    @Test
    fun saveWithoutOppositionStockLoadsWithZeroOpposition() {
        val record = StateSerialization.serializeSimulationState(
            slotId = 2, state = SimulationState(opposition = 9.0), nationId = "KOR", nationName = "대한민국",
            leaderName = "김대중", ideology = "민주주의", defconLevel = 4
        )
        val legacyDomestic = JSONObject(record.domesticJson).apply { remove("opposition") }.toString()
        val restored = StateSerialization.toSimulationState(record.copy(domesticJson = legacyDomestic))
        assertEquals(0.0, restored.opposition, 0.0)
        assertEquals(StateSerialization.toSimulationState(record).opposition, 9.0, 0.0)
    }

    @Test
    fun saveWithoutB3FieldsKeepsTheTargetStateValues() {
        val record = StateSerialization.serializeSimulationState(
            slotId = 2, state = SimulationState(startTechTier = 2, tradeExposure = 1.3), nationId = "KOR", nationName = "대한민국",
            leaderName = "김대중", ideology = "민주주의", defconLevel = 4
        )
        val legacyEconomy = JSONObject(record.economyJson).apply { remove("tradeExposure") }.toString()
        val legacyIntel = JSONObject(record.intelligenceJson).apply { remove("startTechTier") }.toString()
        // Restores go into a factory-built state, so a legacy save keeps the nation's own start tier and exposure.
        val target = SimulationState(startTechTier = 3, tradeExposure = 0.71)
        StateSerialization.deserializeSimulationState(record.copy(economyJson = legacyEconomy, intelligenceJson = legacyIntel), target)
        assertEquals(3, target.startTechTier)
        assertEquals(0.71, target.tradeExposure, 0.0)
        val current = StateSerialization.toSimulationState(record)
        assertEquals(2, current.startTechTier)
        assertEquals(1.3, current.tradeExposure, 0.0)
    }

    @Test
    fun legacySaveWithoutModelRevisionReDerivesModelFields() {
        val policy = PolicyControls(
            defenseShare = 0.22, infraShare = 0.22, rdShare = 0.18, socialShare = 0.24,
            targetDoctrine = TacticalDoctrine.MANEUVER, oilImportTarget = 125.0, steelImportTarget = 25.0
        )
        val played = IronMillenniumEngine(NationStateFactory.createSimulationState("KOR"))
        repeat(24) { played.step(policy) }
        val record = StateSerialization.serializeSimulationState(
            slotId = 1, state = played.state, nationId = "KOR", nationName = "대한민국",
            leaderName = "김대중", ideology = "민주주의", defconLevel = 4
        )
        // Pre-B2/B3 fixture: no marker, no initialDebtRatio, old 2.5x potential and 3.5-anchored natural rate.
        val legacyEconomy = JSONObject(record.economyJson).apply {
            remove("modelRevision")
            remove("initialDebtRatio")
            put("potentialGdp", played.state.gdp * 2.5)
            put("naturalUnemployment", 3.5)
            put("debt", played.state.debt * 3.0)
        }.toString()

        val fresh = NationStateFactory.createSimulationState("KOR")
        val target = NationStateFactory.createSimulationState("KOR")
        StateSerialization.deserializeSimulationState(record.copy(economyJson = legacyEconomy), target)

        assertEquals(played.state.turn, target.turn)
        assertEquals(played.state.potentialGdp, target.potentialGdp, played.state.potentialGdp * 1e-12)
        assertEquals(fresh.naturalUnemployment, target.naturalUnemployment, 0.0)
        assertEquals(fresh.debt / fresh.gdp, target.initialDebtRatio, 0.0)
        assertEquals(played.state.debt * 3.0, target.debt, 0.0)
    }

    @Test
    fun currentSaveKeepsItsModelFieldsEvenWhenTheyDifferFromTheFactory() {
        val state = NationStateFactory.createSimulationState("KOR").apply {
            turn = 40
            potentialGdp = 1.23e12
            naturalUnemployment = 5.5
            initialDebtRatio = 0.42
        }
        val record = StateSerialization.serializeSimulationState(
            slotId = 1, state = state, nationId = "KOR", nationName = "대한민국",
            leaderName = "김대중", ideology = "민주주의", defconLevel = 4
        )
        assertEquals(StateSerialization.MODEL_REVISION, JSONObject(record.economyJson).getInt("modelRevision"))
        val target = NationStateFactory.createSimulationState("KOR")
        StateSerialization.deserializeSimulationState(record, target)
        assertEquals(state, target)
    }

    @Test
    fun restoringIntoAnotherNationIsRejected() {
        val record = StateSerialization.serializeSimulationState(
            slotId = 1, state = SimulationState(nationIso = "USA"), nationId = "USA",
            nationName = "미국", leaderName = "빌 클린턴", ideology = "민주주의", defconLevel = 5
        )
        assertThrows(IllegalArgumentException::class.java) {
            StateSerialization.deserializeSimulationState(record, SimulationState(nationIso = "KOR"))
        }
    }

    @Test
    fun researchManagerRoundTrips() {
        val manager = ResearchManager(initialCompletedTechs = setOf("tech_it_t1_gigabit_fiber"))
        assertTrue(manager.startResearch("tech_mil_t1_jdam", turn = 1))
        manager.setAccelerated("tech_mil_t1_jdam", true)
        manager.tickMonth(turn = 1, treasuryMoney = 1e12)
        manager.tickMonth(turn = 2, treasuryMoney = 1e12)
        val project = manager.activeProjects.getValue("tech_mil_t1_jdam")

        val restored = StateSerialization.deserializeResearch(StateSerialization.serializeResearch(manager))!!

        assertEquals(manager.completedTechs, restored.completedTechs)
        val restoredProject = restored.activeProjects.getValue("tech_mil_t1_jdam")
        assertEquals(project.progressMonths, restoredProject.progressMonths, 1e-9)
        assertTrue(restoredProject.isAccelerated)
        assertEquals(project.consecutiveAcceleratedMonths, restoredProject.consecutiveAcceleratedMonths)
        assertNull(StateSerialization.deserializeResearch("{broken"))
        assertNull(StateSerialization.deserializeResearch(null))
    }

    @Test
    fun repeatableResearchLevelsRoundTripAndOldSavesStartAtZero() {
        val all = TechCatalog.ALL_NODES.keys
        val manager = ResearchManager.restore(all, emptyList(), repeatableLevels = mapOf(Discipline.IT to 3, Discipline.AERO to 1))
        val repeatId = RepeatableResearch.idOf(Discipline.IT)
        assertTrue(manager.startResearch(repeatId, turn = 121))
        manager.tickMonth(turn = 121, treasuryMoney = 1e15)

        val restored = StateSerialization.deserializeResearch(StateSerialization.serializeResearch(manager))!!
        assertEquals(mapOf(Discipline.IT to 3, Discipline.AERO to 1), restored.repeatableLevels)
        assertEquals(manager.activeProjects.getValue(repeatId).progressMonths, restored.activeProjects.getValue(repeatId).progressMonths, 1e-9)
        assertEquals(manager.aggregatedModifiers(), restored.aggregatedModifiers())

        val legacy = """{"completed":["tech_it_t1_gigabit_fiber"],"active":[]}"""
        assertTrue(StateSerialization.deserializeResearch(legacy)!!.repeatableLevels.isEmpty())
        assertFalse(StateSerialization.serializeResearch(ResearchManager()).contains("repeatLevels"))
    }

    @Test
    fun saveLoadRoundTripReplaysIdenticalTurns() {
        val policy = PolicyControls(
            defenseShare = 0.22, infraShare = 0.22, rdShare = 0.18, socialShare = 0.24,
            targetDoctrine = TacticalDoctrine.MANEUVER, oilImportTarget = 125.0, steelImportTarget = 25.0
        )
        fun freshEngine(): IronMillenniumEngine {
            // Two crash programs inserted against alphabetical order, so a sorted reload would swap their burnout rolls.
            val research = ResearchManager.restore(
                IronMillenniumEngine.initialTechsFor("KOR"),
                listOf(
                    ActiveResearchProject("tech_mil_t4_railgun_proto", isAccelerated = true),
                    ActiveResearchProject("tech_aero_t4_hypersonic_glide", isAccelerated = true)
                )
            )
            return IronMillenniumEngine(SimulationState(money = 1e13), research).apply {
                state.forces["STEALTH_STRIKE_WING"] = 1 // appended after the defaults; reload must keep that order
            }
        }

        val continuous = freshEngine()
        repeat(30) { continuous.step(policy) }

        val firstHalf = freshEngine()
        repeat(10) { firstHalf.step(policy) }
        val record = StateSerialization.serializeSimulationState(
            slotId = 1, state = firstHalf.state, nationId = "KOR", nationName = "대한민국",
            leaderName = "김대중", ideology = "민주주의", defconLevel = 3
        )
        val reloaded = IronMillenniumEngine(
            StateSerialization.toSimulationState(record),
            StateSerialization.deserializeResearch(StateSerialization.serializeResearch(firstHalf.research))!!
        )
        assertEquals(firstHalf.state.forces.keys.toList(), reloaded.state.forces.keys.toList())
        assertEquals(firstHalf.state.stockpiles.keys.toList(), reloaded.state.stockpiles.keys.toList())
        assertEquals(firstHalf.research.activeProjects.keys.toList(), reloaded.research.activeProjects.keys.toList())
        assertEquals(firstHalf.research.completedTechs.toList(), reloaded.research.completedTechs.toList())
        repeat(20) { reloaded.step(policy) }

        assertEquals(continuous.history.drop(10), reloaded.history)
        assertEquals(continuous.state, reloaded.state)
        assertEquals(continuous.research.completedTechs.toList(), reloaded.research.completedTechs.toList())
        assertEquals(
            continuous.research.activeProjects.values.map { it.techId to it.progressMonths },
            reloaded.research.activeProjects.values.map { it.techId to it.progressMonths }
        )
    }

    @Test
    fun testCorruptedJsonResilience() {
        val corruptedRecord = NationStateRecord(
            slotId = 2,
            nationId = "USA",
            nationName = "미국",
            leaderName = "클린턴",
            ideology = "민주주의",
            resourcesJson = "{ corrupt_json: ]]]",
            economyJson = "not_json",
            militaryJson = "",
            domesticJson = "{}",
            intelligenceJson = "{}",
            diplomacyJson = "{}"
        )

        val target = SimulationState(money = 50.0, stability = 70.0)
        assertDoesNotThrow {
            StateSerialization.deserializeSimulationState(corruptedRecord, target)
        }
        // Baseline preserved on corrupted input
        assertEquals(50.0, target.money)
        assertEquals(70.0, target.stability)

        val (treasury, stability) = StateSerialization.extractTreasuryAndStability(corruptedRecord)
        assertEquals(0.0, treasury)
        assertEquals(0.0, stability)
    }
}
