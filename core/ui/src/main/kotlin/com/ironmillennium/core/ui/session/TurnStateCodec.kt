package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.CandidateAction
import com.ironmillennium.core.engine.world.DecisionSlot
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.PlayerOrders
import com.ironmillennium.core.engine.world.institution.ResolutionType
import com.ironmillennium.core.engine.world.institution.VoteChoice
import com.ironmillennium.core.engine.world.institution.VoteOutcome
import org.json.JSONArray
import org.json.JSONObject

/** JSON codecs for the per-turn session payloads kept in session_extras_json (history, orders, UN outcomes). */
internal object TurnStateCodec {

    // org.json rejects NaN/Infinity; a non-finite metric must not make every later save fail.
    private fun finite(value: Double): Double = if (value.isFinite()) value else 0.0

    fun encodeHistory(history: List<TurnSnapshot>): JSONArray = JSONArray().apply {
        for (s in history) {
            put(
                JSONObject()
                    .put("turn", s.turn).put("year", s.year).put("month", s.month).put("actName", s.actName)
                    .put("gdp", finite(s.gdp)).put("monthlyGdp", finite(s.monthlyGdp))
                    .put("gdpGrowthMonthly", finite(s.gdpGrowthMonthly)).put("annualizedGrowth", finite(s.annualizedGrowth))
                    .put("debt", finite(s.debt)).put("debtToGdp", finite(s.debtToGdp)).put("money", finite(s.money))
                    .put("taxRevenue", finite(s.taxRevenue)).put("militaryExpense", finite(s.militaryExpense))
                    .put("interestExpense", finite(s.interestExpense)).put("unemployment", finite(s.unemployment))
                    .put("inflation", finite(s.inflation)).put("stability", finite(s.stability))
                    .put("publicOpinion", finite(s.publicOpinion)).put("supplyLevel", finite(s.supplyLevel))
                    .put("combatPower", finite(s.combatPower)).put("isAtWar", s.isAtWar)
                    .put("casualtiesThisTurn", s.casualtiesThisTurn).put("totalCasualties", s.totalCasualties)
                    .put("armisticePressure", finite(s.armisticePressure)).put("deltaAps", finite(s.deltaAps))
                    .put("oilStockpile", finite(s.oilStockpile)).put("steelStockpile", finite(s.steelStockpile))
                    .put("oilDeficitRatio", finite(s.oilDeficitRatio)).put("steelDeficitRatio", finite(s.steelDeficitRatio))
                    .put("rivalThreat", finite(s.rivalThreat)).put("deterrenceRatio", finite(s.deterrenceRatio))
                    .put("coercionProbability", finite(s.coercionProbability)).put("coercionEvent", s.coercionEvent)
                    .put("potentialGdp", finite(s.potentialGdp)).put("victories", s.victories).put("defeats", s.defeats)
                    .put("techTier", s.techTier).put("techsResearched", s.techsResearched)
                    .put("repeatableLevels", s.repeatableLevels)
            )
        }
    }

    fun decodeHistory(arr: JSONArray?): List<TurnSnapshot> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            TurnSnapshot(
                turn = o.getInt("turn"), year = o.getInt("year"), month = o.getInt("month"), actName = o.getString("actName"),
                gdp = o.getDouble("gdp"), monthlyGdp = o.getDouble("monthlyGdp"),
                gdpGrowthMonthly = o.getDouble("gdpGrowthMonthly"), annualizedGrowth = o.getDouble("annualizedGrowth"),
                debt = o.getDouble("debt"), debtToGdp = o.getDouble("debtToGdp"), money = o.getDouble("money"),
                taxRevenue = o.getDouble("taxRevenue"), militaryExpense = o.getDouble("militaryExpense"),
                interestExpense = o.getDouble("interestExpense"), unemployment = o.getDouble("unemployment"),
                inflation = o.getDouble("inflation"), stability = o.getDouble("stability"),
                publicOpinion = o.getDouble("publicOpinion"), supplyLevel = o.getDouble("supplyLevel"),
                combatPower = o.getDouble("combatPower"), isAtWar = o.getBoolean("isAtWar"),
                casualtiesThisTurn = o.getInt("casualtiesThisTurn"), totalCasualties = o.getInt("totalCasualties"),
                armisticePressure = o.getDouble("armisticePressure"), deltaAps = o.getDouble("deltaAps"),
                oilStockpile = o.getDouble("oilStockpile"), steelStockpile = o.getDouble("steelStockpile"),
                oilDeficitRatio = o.getDouble("oilDeficitRatio"), steelDeficitRatio = o.getDouble("steelDeficitRatio"),
                rivalThreat = o.getDouble("rivalThreat"), deterrenceRatio = o.getDouble("deterrenceRatio"),
                coercionProbability = o.getDouble("coercionProbability"), coercionEvent = o.getString("coercionEvent"),
                // Pre-A6 snapshots have no window baselines (-1, see TurnSnapshot.hasWindowBaseline).
                potentialGdp = o.optDouble("potentialGdp", -1.0), victories = o.optInt("victories", -1),
                defeats = o.optInt("defeats", -1), techTier = o.optInt("techTier", -1),
                techsResearched = o.optInt("techsResearched", -1),
                // Snapshots written before repeatable research existed had no levels to count.
                repeatableLevels = o.optInt("repeatableLevels", 0)
            )
        }
    }

    fun encodeOrders(orders: PlayerOrders): JSONObject = JSONObject()
        .put("diplomaticProposals", JSONArray(orders.diplomaticProposals.map(::encodeAction)))
        .put("covertOperations", JSONArray(orders.covertOperations.map(::encodeAction)))
        .put("unscVotes", JSONObject(orders.unscVotes.mapValues { it.value.name }))

    fun decodeOrders(o: JSONObject?): PlayerOrders {
        if (o == null) return PlayerOrders()
        val votes = o.optJSONObject("unscVotes")
        return PlayerOrders(
            diplomaticProposals = actions(o.optJSONArray("diplomaticProposals")),
            covertOperations = actions(o.optJSONArray("covertOperations")),
            unscVotes = votes?.keySet()?.associateWith { VoteChoice.valueOf(votes.getString(it)) }.orEmpty()
        )
    }

    fun encodeOutcomes(outcomes: List<VoteOutcome>): JSONArray = JSONArray().apply {
        for (v in outcomes) {
            put(
                JSONObject()
                    .put("resolutionId", v.resolutionId)
                    .put("resolutionType", v.resolutionType.name)
                    .put("sponsor", v.sponsor.name)
                    .put("target", v.target?.name ?: JSONObject.NULL)
                    .put("passed", v.passed)
                    .put("yesVotes", v.yesVotes)
                    .put("noVotes", v.noVotes)
                    .put("abstainVotes", v.abstainVotes)
                    .put("vetoedBy", JSONArray(v.vetoedBy.map { it.name }))
                    .put("p5Votes", JSONObject(v.p5Votes.entries.associate { (n, c) -> n.name to c.name }))
                    .put("e10YesVotes", v.e10YesVotes)
                    .put("message", v.message)
            )
        }
    }

    fun decodeOutcomes(arr: JSONArray?): List<VoteOutcome> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val vetoes = o.getJSONArray("vetoedBy")
            val p5 = o.getJSONObject("p5Votes")
            VoteOutcome(
                resolutionId = o.getString("resolutionId"),
                resolutionType = ResolutionType.valueOf(o.getString("resolutionType")),
                sponsor = NationId.valueOf(o.getString("sponsor")),
                target = if (o.isNull("target")) null else NationId.valueOf(o.getString("target")),
                passed = o.getBoolean("passed"),
                yesVotes = o.getInt("yesVotes"),
                noVotes = o.getInt("noVotes"),
                abstainVotes = o.getInt("abstainVotes"),
                vetoedBy = (0 until vetoes.length()).map { NationId.valueOf(vetoes.getString(it)) },
                p5Votes = p5.keySet().associate { NationId.valueOf(it) to VoteChoice.valueOf(p5.getString(it)) },
                e10YesVotes = o.getInt("e10YesVotes"),
                message = o.getString("message")
            )
        }
    }

    private fun encodeAction(a: CandidateAction): JSONObject = JSONObject()
        .put("key", a.key.name)
        .put("target", a.target?.name ?: JSONObject.NULL)
        .put("slot", a.slot.name)
        .put("ppCost", a.ppCost)
        .put("moneyCost", finite(a.moneyCost))
        .put("duration", a.duration)
        .put("isSecret", a.isSecret)
        .put("payloadString", a.payloadString)

    private fun actions(arr: JSONArray?): List<CandidateAction> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CandidateAction(
                key = ActionKey.valueOf(o.getString("key")),
                target = if (o.isNull("target")) null else NationId.valueOf(o.getString("target")),
                slot = DecisionSlot.valueOf(o.getString("slot")),
                ppCost = o.getInt("ppCost"),
                moneyCost = o.getDouble("moneyCost"),
                duration = o.getInt("duration"),
                isSecret = o.getBoolean("isSecret"),
                payloadString = o.getString("payloadString")
            )
        }
    }
}
