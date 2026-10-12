package com.ironmillennium.core.database.model

import com.ironmillennium.core.engine.model.SimulationState
import org.json.JSONObject

/**
 * Lossless bi-directional serializer between domain [SimulationState] and SQLite [NationStateRecord].
 * Maps economy, resources, military, domestic, intelligence, and diplomacy domain models
 * to embedded JSON columns with atomic persistence integrity.
 */
object StateSerialization {

    /**
     * Serializes [SimulationState] into a complete [NationStateRecord] with embedded JSON payloads.
     */
    fun serializeSimulationState(
        slotId: Int,
        state: SimulationState,
        nationId: String,
        nationName: String,
        leaderName: String,
        ideology: String,
        defconLevel: Int,
        isPlayer: Boolean = true
    ): NationStateRecord {
        val resJson = JSONObject().apply {
            put("money", state.money)
            put("stockpiles", JSONObject(state.stockpiles as Map<*, *>))
            put("baseProduction", JSONObject(state.baseProduction as Map<*, *>))
            put("politicalPower", state.stability * 0.8 + state.publicOpinion * 0.2)
        }.toString()

        val econJson = JSONObject().apply {
            put("gdp", state.gdp)
            put("potentialGdp", state.potentialGdp)
            put("debt", state.debt)
            put("taxRate", state.taxRate)
            put("unemployment", state.unemployment)
            put("inflation", state.inflation)
        }.toString()

        val milJson = JSONObject().apply {
            put("forces", JSONObject(state.forces as Map<*, *>))
            put("supplyLevel", state.supplyLevel)
            put("isAtWar", state.isAtWar)
            put("warMonths", state.warMonths)
            put("armisticePressure", state.armisticePressure)
            put("totalCasualties", state.totalCasualties)
            put("victories", state.victories)
            put("defeats", state.defeats)
        }.toString()

        val domJson = JSONObject().apply {
            put("stability", state.stability)
            put("publicOpinion", state.publicOpinion)
            put("riotsCount", state.riotsCount)
            put("corruptionTier", state.corruptionTier)
            put("industrialTier", state.industrialTier)
        }.toString()

        val intelJson = JSONObject().apply {
            put("techTier", state.techTier)
            put("unlockedTechs", state.unlockedTechs)
            put("coercionEvents", state.coercionEvents)
            put("borderProvocations", state.borderProvocations)
            put("tradeExtortions", state.tradeExtortions)
            put("alliesLost", state.alliesLost)
            put("tributePaid", state.tributePaid)
        }.toString()

        val dipJson = JSONObject().apply {
            put("alliesCount", state.alliesCount)
            put("bilateralRelations", state.bilateralRelations)
            put("deterrenceGapMonths", state.deterrenceGapMonths)
            put("severeGapMonths", state.severeGapMonths)
        }.toString()

        return NationStateRecord(
            slotId = slotId,
            nationId = nationId,
            nationName = nationName,
            leaderName = leaderName,
            ideology = ideology,
            defconLevel = defconLevel,
            tensionIndex = state.armisticePressure,
            militaryReadiness = state.supplyLevel.toInt(),
            resourcesJson = resJson,
            economyJson = econJson,
            militaryJson = milJson,
            domesticJson = domJson,
            intelligenceJson = intelJson,
            diplomacyJson = dipJson,
            isPlayer = isPlayer,
            updatedAt = System.currentTimeMillis()
        )
    }

    /**
     * Deserializes [NationStateRecord] JSON columns into mutable [SimulationState].
     * Uses defensive parsing via runCatching to maintain crash resilience against malformed keys.
     */
    fun deserializeSimulationState(
        record: NationStateRecord,
        target: SimulationState
    ) {
        // 1. Resources
        runCatching {
            val resObj = JSONObject(record.resourcesJson)
            if (resObj.has("money")) target.money = resObj.getDouble("money")
            if (resObj.has("stockpiles")) {
                val stockObj = resObj.getJSONObject("stockpiles")
                target.stockpiles.clear()
                val keys = stockObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    target.stockpiles[k] = stockObj.getDouble(k)
                }
            }
            if (resObj.has("baseProduction")) {
                val prodObj = resObj.getJSONObject("baseProduction")
                target.baseProduction.clear()
                val keys = prodObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    target.baseProduction[k] = prodObj.getDouble(k)
                }
            }
        }

        // 2. Economy
        runCatching {
            val econObj = JSONObject(record.economyJson)
            if (econObj.has("gdp")) target.gdp = econObj.getDouble("gdp")
            if (econObj.has("potentialGdp")) target.potentialGdp = econObj.getDouble("potentialGdp")
            if (econObj.has("debt")) target.debt = econObj.getDouble("debt")
            if (econObj.has("taxRate")) target.taxRate = econObj.getDouble("taxRate")
            if (econObj.has("unemployment")) target.unemployment = econObj.getDouble("unemployment")
            if (econObj.has("inflation")) target.inflation = econObj.getDouble("inflation")
        }

        // 3. Military
        runCatching {
            val milObj = JSONObject(record.militaryJson)
            if (milObj.has("forces")) {
                val forcesObj = milObj.getJSONObject("forces")
                target.forces.clear()
                val keys = forcesObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    target.forces[k] = forcesObj.getInt(k)
                }
            }
            if (milObj.has("supplyLevel")) target.supplyLevel = milObj.getDouble("supplyLevel")
            if (milObj.has("isAtWar")) target.isAtWar = milObj.getBoolean("isAtWar")
            if (milObj.has("warMonths")) target.warMonths = milObj.getInt("warMonths")
            if (milObj.has("armisticePressure")) target.armisticePressure = milObj.getDouble("armisticePressure")
            if (milObj.has("totalCasualties")) target.totalCasualties = milObj.getInt("totalCasualties")
            if (milObj.has("victories")) target.victories = milObj.getInt("victories")
            if (milObj.has("defeats")) target.defeats = milObj.getInt("defeats")
        }

        // 4. Domestic
        runCatching {
            val domObj = JSONObject(record.domesticJson)
            if (domObj.has("stability")) target.stability = domObj.getDouble("stability")
            if (domObj.has("publicOpinion")) target.publicOpinion = domObj.getDouble("publicOpinion")
            if (domObj.has("riotsCount")) target.riotsCount = domObj.getInt("riotsCount")
            if (domObj.has("corruptionTier")) target.corruptionTier = domObj.getInt("corruptionTier")
            if (domObj.has("industrialTier")) target.industrialTier = domObj.getInt("industrialTier")
        }

        // 5. Intelligence
        runCatching {
            val intelObj = JSONObject(record.intelligenceJson)
            if (intelObj.has("techTier")) target.techTier = intelObj.getInt("techTier")
            if (intelObj.has("unlockedTechs")) target.unlockedTechs = intelObj.getInt("unlockedTechs")
            if (intelObj.has("coercionEvents")) target.coercionEvents = intelObj.getInt("coercionEvents")
            if (intelObj.has("borderProvocations")) target.borderProvocations = intelObj.getInt("borderProvocations")
            if (intelObj.has("tradeExtortions")) target.tradeExtortions = intelObj.getInt("tradeExtortions")
            if (intelObj.has("alliesLost")) target.alliesLost = intelObj.getInt("alliesLost")
            if (intelObj.has("tributePaid")) target.tributePaid = intelObj.getDouble("tributePaid")
        }

        // 6. Diplomacy
        runCatching {
            val dipObj = JSONObject(record.diplomacyJson)
            if (dipObj.has("alliesCount")) target.alliesCount = dipObj.getInt("alliesCount")
            if (dipObj.has("bilateralRelations")) target.bilateralRelations = dipObj.getDouble("bilateralRelations")
            if (dipObj.has("deterrenceGapMonths")) target.deterrenceGapMonths = dipObj.getInt("deterrenceGapMonths")
            if (dipObj.has("severeGapMonths")) target.severeGapMonths = dipObj.getInt("severeGapMonths")
        }
    }

    /**
     * Extracts treasury (in dollars) and domestic stability from [NationStateRecord].
     */
    fun extractTreasuryAndStability(record: NationStateRecord): Pair<Double, Double> {
        val treasury = runCatching {
            val resObj = JSONObject(record.resourcesJson)
            if (resObj.has("money")) resObj.getDouble("money") else 0.0
        }.getOrDefault(0.0)

        val stability = runCatching {
            val domObj = JSONObject(record.domesticJson)
            if (domObj.has("stability")) domObj.getDouble("stability") else 0.0
        }.getOrDefault(0.0)

        return Pair(treasury, stability)
    }
}
