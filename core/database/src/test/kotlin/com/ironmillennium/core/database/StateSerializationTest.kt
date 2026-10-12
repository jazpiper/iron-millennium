package com.ironmillennium.core.database

import com.ironmillennium.core.database.model.NationStateRecord
import com.ironmillennium.core.database.model.StateSerialization
import com.ironmillennium.core.engine.model.SimulationState
import org.junit.jupiter.api.Assertions.*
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
