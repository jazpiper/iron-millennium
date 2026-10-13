package com.ironmillennium.core.database.model

import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.tech.ActiveResearchProject
import com.ironmillennium.core.engine.tech.Discipline
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.tech.TechTree
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow

/**
 * Lossless bi-directional serializer between domain [SimulationState] and SQLite [NationStateRecord].
 * Maps economy, resources, military, domestic, intelligence, and diplomacy domain models
 * to embedded JSON columns with atomic persistence integrity.
 */
object StateSerialization {

    /** Economy-model revision stamped into saves; older saves get their model-derived fields re-derived on load. */
    const val MODEL_REVISION = 2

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
            putOrdered(this, "stockpiles", state.stockpiles)
            put("baseProduction", JSONObject(state.baseProduction as Map<*, *>))
            put("politicalPower", state.politicalPower)
        }.toString()

        val econJson = JSONObject().apply {
            put("modelRevision", MODEL_REVISION)
            put("nationIso", state.nationIso)
            put("turn", state.turn)
            put("gdp", state.gdp)
            put("potentialGdp", state.potentialGdp)
            put("debt", state.debt)
            put("initialDebtRatio", state.initialDebtRatio)
            put("taxRate", state.taxRate)
            put("unemployment", state.unemployment)
            put("inflation", state.inflation)
            put("baseGrowth", state.baseGrowth)
            put("naturalUnemployment", state.naturalUnemployment)
            put("baseTradeBalanceMonthly", state.baseTradeBalanceMonthly)
            put("tradeExposure", state.tradeExposure)
            put("bonusGrowthAnnual", state.bonusGrowthAnnual)
            put("bonusTradeMonthly", state.bonusTradeMonthly)
        }.toString()

        val milJson = JSONObject().apply {
            putOrdered(this, "forces", state.forces)
            put("unlockedUnitCodes", JSONArray(state.unlockedUnitCodes.sorted()))
            put("supplyLevel", state.supplyLevel)
            put("isAtWar", state.isAtWar)
            put("warMonths", state.warMonths)
            put("armisticePressure", state.armisticePressure)
            put("totalCasualties", state.totalCasualties)
            put("victories", state.victories)
            put("defeats", state.defeats)
            put("bonusCombatPower", state.bonusCombatPower)
            put("bonusDeterrence", state.bonusDeterrence)
            put("electronicsShortage", state.electronicsShortage)
            put("rivalThreatBase", state.rivalThreatBase)
            put("deterrenceRatio", state.deterrenceRatio)
        }.toString()

        val domJson = JSONObject().apply {
            put("stability", state.stability)
            put("publicOpinion", state.publicOpinion)
            put("politicalPowerOffset", state.politicalPowerOffset)
            put("opposition", state.opposition)
            put("government", state.government.name)
            put("powerStruggleTurns", state.powerStruggleTurns)
            if (state.regimeGrowthDragTurns > 0) put("regimeGrowthDragTurns", state.regimeGrowthDragTurns)
            put("riotsCount", state.riotsCount)
            put("corruptionTier", state.corruptionTier)
            put("industrialTier", state.industrialTier)
        }.toString()

        val intelJson = JSONObject().apply {
            put("techTier", state.techTier)
            put("startTechTier", state.startTechTier)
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
        val storedIso = storedNationIso(record)
        require(storedIso == null || storedIso.equals(target.nationIso, ignoreCase = true)) {
            "Nation record for $storedIso cannot be restored into a ${target.nationIso} state"
        }

        // 1. Resources
        runCatching {
            val resObj = JSONObject(record.resourcesJson)
            if (resObj.has("money")) target.money = resObj.getDouble("money")
            if (resObj.has("stockpiles")) {
                val stockObj = resObj.getJSONObject("stockpiles")
                target.stockpiles.clear()
                for (k in orderedKeys(resObj, "stockpiles")) target.stockpiles[k] = stockObj.getDouble(k)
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
            val startTurn = target.turn
            val startPotentialGdp = target.potentialGdp
            if (econObj.has("turn")) target.turn = econObj.getInt("turn")
            if (econObj.has("gdp")) target.gdp = econObj.getDouble("gdp")
            if (econObj.has("debt")) target.debt = econObj.getDouble("debt")
            if (econObj.has("taxRate")) target.taxRate = econObj.getDouble("taxRate")
            if (econObj.has("unemployment")) target.unemployment = econObj.getDouble("unemployment")
            if (econObj.has("inflation")) target.inflation = econObj.getDouble("inflation")
            if (econObj.has("baseGrowth")) target.baseGrowth = econObj.getDouble("baseGrowth")
            if (econObj.optInt("modelRevision", 1) >= MODEL_REVISION) {
                if (econObj.has("potentialGdp")) target.potentialGdp = econObj.getDouble("potentialGdp")
                if (econObj.has("initialDebtRatio")) target.initialDebtRatio = econObj.getDouble("initialDebtRatio")
                if (econObj.has("naturalUnemployment")) target.naturalUnemployment = econObj.getDouble("naturalUnemployment")
            } else {
                // Pre-B2/B3 save: keep the factory-built target's natural rate and start debt ratio, and replay its
                // potential GDP to the saved turn (potential only compounds at baseGrowth/12 per step).
                target.potentialGdp = startPotentialGdp * (1.0 + target.baseGrowth / 12.0).pow(target.turn - startTurn)
            }
            if (econObj.has("baseTradeBalanceMonthly")) target.baseTradeBalanceMonthly = econObj.getDouble("baseTradeBalanceMonthly")
            if (econObj.has("tradeExposure")) target.tradeExposure = econObj.getDouble("tradeExposure")
            if (econObj.has("bonusGrowthAnnual")) target.bonusGrowthAnnual = econObj.getDouble("bonusGrowthAnnual")
            if (econObj.has("bonusTradeMonthly")) target.bonusTradeMonthly = econObj.getDouble("bonusTradeMonthly")
        }

        // 3. Military
        runCatching {
            val milObj = JSONObject(record.militaryJson)
            if (milObj.has("forces")) {
                val forcesObj = milObj.getJSONObject("forces")
                target.forces.clear()
                for (k in orderedKeys(milObj, "forces")) target.forces[k] = forcesObj.getInt(k)
            }
            if (milObj.has("unlockedUnitCodes")) {
                val codes = milObj.getJSONArray("unlockedUnitCodes")
                target.unlockedUnitCodes.clear()
                for (i in 0 until codes.length()) target.unlockedUnitCodes.add(codes.getString(i))
            }
            if (milObj.has("supplyLevel")) target.supplyLevel = milObj.getDouble("supplyLevel")
            if (milObj.has("isAtWar")) target.isAtWar = milObj.getBoolean("isAtWar")
            if (milObj.has("warMonths")) target.warMonths = milObj.getInt("warMonths")
            if (milObj.has("armisticePressure")) target.armisticePressure = milObj.getDouble("armisticePressure")
            if (milObj.has("totalCasualties")) target.totalCasualties = milObj.getInt("totalCasualties")
            if (milObj.has("victories")) target.victories = milObj.getInt("victories")
            if (milObj.has("defeats")) target.defeats = milObj.getInt("defeats")
            if (milObj.has("bonusCombatPower")) target.bonusCombatPower = milObj.getDouble("bonusCombatPower")
            if (milObj.has("bonusDeterrence")) target.bonusDeterrence = milObj.getDouble("bonusDeterrence")
            if (milObj.has("electronicsShortage")) target.electronicsShortage = milObj.getDouble("electronicsShortage")
            if (milObj.has("rivalThreatBase")) target.rivalThreatBase = milObj.getDouble("rivalThreatBase")
            if (milObj.has("deterrenceRatio")) target.deterrenceRatio = milObj.getDouble("deterrenceRatio")
        }

        // 4. Domestic
        runCatching {
            val domObj = JSONObject(record.domesticJson)
            if (domObj.has("stability")) target.stability = domObj.getDouble("stability")
            if (domObj.has("publicOpinion")) target.publicOpinion = domObj.getDouble("publicOpinion")
            if (domObj.has("politicalPowerOffset")) target.politicalPowerOffset = domObj.getDouble("politicalPowerOffset")
            if (domObj.has("opposition")) target.opposition = domObj.getDouble("opposition")
            // Pre-P1 saves have none and keep the target's nation default.
            Government.parse(domObj.optString("government"))?.let { target.government = it }
            target.powerStruggleTurns = domObj.optInt("powerStruggleTurns", 0)
            target.regimeGrowthDragTurns = domObj.optInt("regimeGrowthDragTurns", 0)
            if (domObj.has("riotsCount")) target.riotsCount = domObj.getInt("riotsCount")
            if (domObj.has("corruptionTier")) target.corruptionTier = domObj.getInt("corruptionTier")
            if (domObj.has("industrialTier")) target.industrialTier = domObj.getInt("industrialTier")
        }

        // 5. Intelligence
        runCatching {
            val intelObj = JSONObject(record.intelligenceJson)
            if (intelObj.has("techTier")) target.techTier = intelObj.getInt("techTier")
            if (intelObj.has("startTechTier")) target.startTechTier = intelObj.getInt("startTechTier")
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

    /** Fresh [SimulationState] for the record's nation (`nationIso` is immutable), restored from the record. */
    fun toSimulationState(record: NationStateRecord): SimulationState =
        SimulationState(nationIso = (storedNationIso(record) ?: record.nationId).uppercase())
            .also { deserializeSimulationState(record, it) }

    private fun storedNationIso(record: NationStateRecord): String? =
        runCatching { JSONObject(record.economyJson).optString("nationIso", "") }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Completed techs plus in-flight projects (progress, crash acceleration) of [manager] as a JSON object string. */
    fun serializeResearch(manager: ResearchManager): String {
        val active = JSONArray()
        // Insertion order is kept: burnout rolls and modifier sums iterate in it, so a reload must replay identically.
        for (p in manager.activeProjects.values) {
            active.put(
                JSONObject()
                    .put("techId", p.techId)
                    .put("progressMonths", p.progressMonths)
                    .put("isAccelerated", p.isAccelerated)
                    .put("consecutiveAcceleratedMonths", p.consecutiveAcceleratedMonths)
            )
        }
        return JSONObject()
            .put("completed", JSONArray(manager.completedTechs.toList()))
            .put("active", active)
            .apply {
                if (manager.repeatableLevels.isNotEmpty()) {
                    put("repeatLevels", JSONObject(manager.repeatableLevels.mapKeys { it.key.name }))
                }
            }
            .toString()
    }

    /** Inverse of [serializeResearch]; null when [json] is absent or malformed (caller keeps its own manager). */
    fun deserializeResearch(json: String?, tree: TechTree = TechTree()): ResearchManager? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            val completedArr = obj.getJSONArray("completed")
            val completed = (0 until completedArr.length()).map { completedArr.getString(it) }.toSet()
            val activeArr = obj.getJSONArray("active")
            val active = (0 until activeArr.length()).map { i ->
                val p = activeArr.getJSONObject(i)
                ActiveResearchProject(
                    techId = p.getString("techId"),
                    progressMonths = p.getDouble("progressMonths"),
                    isAccelerated = p.optBoolean("isAccelerated", false),
                    consecutiveAcceleratedMonths = p.optInt("consecutiveAcceleratedMonths", 0)
                )
            }
            // Saves from before repeatable research (A5) carry no levels: every track starts at 0.
            val levelsObj = obj.optJSONObject("repeatLevels")
            val levels = Discipline.values().associateWith { levelsObj?.optInt(it.name, 0) ?: 0 }
            ResearchManager.restore(completed, active, tree, levels)
        }.getOrNull()
    }

    /** org.json objects are hash-ordered, so the map's key order is stored beside it as "<key>Order". */
    private fun putOrdered(json: JSONObject, key: String, map: Map<String, Any>) {
        json.put(key, JSONObject(map))
        json.put("${key}Order", JSONArray(map.keys.toList()))
    }

    /** Keys of [json]'s [key] object in saved order; saves without an order array fall back to hash order. */
    private fun orderedKeys(json: JSONObject, key: String): List<String> {
        val obj = json.getJSONObject(key)
        val order = json.optJSONArray("${key}Order")
            ?.let { arr -> List(arr.length()) { arr.getString(it) } }.orEmpty().filter(obj::has).distinct()
        return order + (obj.keySet() - order.toSet())
    }

    /**
     * Extracts treasury (in dollars) and domestic stability from [NationStateRecord].
     */
    fun extractTreasuryAndStability(record: NationStateRecord): Pair<Double, Double> {
        val (treasury, stability) = extractTreasuryAndStability(record.resourcesJson, record.domesticJson)
        return Pair(treasury ?: 0.0, stability ?: 0.0)
    }

    /**
     * Raw-JSON variant used by slot summaries; a component is null when its JSON is absent, malformed or lacks the key.
     */
    fun extractTreasuryAndStability(resourcesJson: String?, domesticJson: String?): Pair<Double?, Double?> {
        val treasury = resourcesJson?.let { json ->
            runCatching { JSONObject(json).takeIf { it.has("money") }?.getDouble("money") }.getOrNull()
        }
        val stability = domesticJson?.let { json ->
            runCatching { JSONObject(json).takeIf { it.has("stability") }?.getDouble("stability") }.getOrNull()
        }
        return Pair(treasury, stability)
    }
}
