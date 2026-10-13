package com.ironmillennium.core.engine.world.state

import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.DiplomaticDossier
import com.ironmillennium.core.engine.world.GravityBand
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.NpcActionRecord
import com.ironmillennium.core.engine.world.RationaleTag
import com.ironmillennium.core.engine.world.Region
import com.ironmillennium.core.engine.world.Visibility
import com.ironmillennium.core.engine.world.WorldDigest
import com.ironmillennium.core.engine.world.agent.LeaderTerm
import com.ironmillennium.core.engine.world.diplomacy.Treaty
import com.ironmillennium.core.engine.world.diplomacy.TreatyType
import com.ironmillennium.core.engine.world.diplomacy.WarState
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchor
import com.ironmillennium.core.engine.world.script.MinorActorState
import com.ironmillennium.core.engine.world.script.NuclearStage

/**
 * Converts [WorldState] to and from a JSON-friendly tree made only of Map<String, Any?>, List, String,
 * Number, Boolean and null. Pair-keyed maps become lists of [a, b, value] triples; enums become names.
 * Decoding accepts any Number type so the tree survives a JSON parser round trip.
 */
object WorldStateCodec {

    const val FORMAT_VERSION: Int = 1

    fun encode(state: WorldState): Map<String, Any?> = linkedMapOf(
        "version" to FORMAT_VERSION,
        "turn" to state.turn,
        "relations" to encodePairMap(state.relations),
        "equilibriumRelations" to encodePairMap(state.equilibriumRelations),
        "militaryStrengths" to encodeNationMap(state.militaryStrengths),
        "gdp" to encodeNationMap(state.gdp),
        "treasury" to encodeNationMap(state.treasury),
        "politicalPower" to encodeNationMap(state.politicalPower),
        "stability" to encodeNationMap(state.stability),
        "activeTreaties" to state.activeTreaties.map(::encodeTreaty),
        "minorActors" to state.minorActors.values.map(::encodeMinor),
        "intelTiers" to encodeNationMap(state.intelTiers),
        "intelNetworks" to encodePairMap(state.intelNetworks),
        "ciAdaptation" to encodeNationMap(state.ciAdaptation),
        "infamy" to encodeNationMap(state.infamy),
        "credibility" to encodeNationMap(state.credibility),
        "memories" to state.memories.entries.associate { (n, m) -> n.name to encodeMemory(m) },
        "activeAnchors" to state.activeAnchors.map(::encodeAnchor),
        "activeWars" to state.activeWars.map(::encodeWar),
        "flags" to state.flags.toList(),
        "globalGravity" to state.globalGravity,
        "regionalGravity" to state.regionalGravity.entries.associate { (r, g) -> r.name to g },
        "lastDigest" to state.lastDigest?.let(::encodeDigest),
        "leaders" to encodeNationMap(state.leaders),
        "leaderTerms" to state.leaderTerms.entries.associate { (n, t) -> n.name to encodeLeaderTerm(t) },
        "playerWarCrisisTurns" to state.playerWarCrisisTurns,
        "npcWarCrisisTurns" to encodePairMap(state.npcWarCrisisTurns)
    )

    fun decode(tree: Map<String, Any?>): WorldState {
        val version = tree.int("version")
        require(version == FORMAT_VERSION) { "Unsupported WorldState format version: $version" }
        return WorldState(
            turn = tree.int("turn"),
            relations = decodePairMap(tree["relations"]) { it.asDouble() },
            equilibriumRelations = decodePairMap(tree["equilibriumRelations"]) { it.asDouble() },
            militaryStrengths = decodeNationMap(tree["militaryStrengths"]) { it.asDouble() },
            gdp = decodeNationMap(tree["gdp"]) { it.asDouble() },
            treasury = decodeNationMap(tree["treasury"]) { it.asDouble() },
            politicalPower = decodeNationMap(tree["politicalPower"]) { it.asInt() },
            stability = decodeNationMap(tree["stability"]) { it.asDouble() },
            activeTreaties = tree["activeTreaties"].asList().map { decodeTreaty(it.asMap()) },
            minorActors = tree["minorActors"].asList().map { decodeMinor(it.asMap()) }.associateBy { it.id },
            intelTiers = decodeNationMap(tree["intelTiers"]) { it.asInt() },
            intelNetworks = decodePairMap(tree["intelNetworks"]) { it.asInt() },
            ciAdaptation = decodeNationMap(tree["ciAdaptation"]) { it.asDouble() },
            infamy = decodeNationMap(tree["infamy"]) { it.asDouble() },
            credibility = decodeNationMap(tree["credibility"]) { it.asDouble() },
            memories = decodeNationMap(tree["memories"]) { decodeMemory(it.asMap()) },
            activeAnchors = tree["activeAnchors"].asList().map { decodeAnchor(it.asMap()) },
            activeWars = tree["activeWars"].asList().map { decodeWar(it.asMap()) },
            flags = tree["flags"].asList().map { it.asString() }.toSet(),
            globalGravity = tree["globalGravity"].asDouble(),
            regionalGravity = tree["regionalGravity"].asMap().entries
                .associate { (k, v) -> Region.valueOf(k.asString()) to v.asDouble() },
            lastDigest = tree["lastDigest"]?.let { decodeDigest(it.asMap()) },
            leaders = decodeNationMap(tree["leaders"]) { it.asString() },
            // Absent in pre-A3 saves; the next extended world phase derives terms from [leaders].
            leaderTerms = tree["leaderTerms"]?.let { raw -> decodeNationMap(raw) { decodeLeaderTerm(it.asMap()) } } ?: emptyMap(),
            // Absent in pre-B4 saves.
            playerWarCrisisTurns = tree["playerWarCrisisTurns"]?.asInt() ?: 0,
            // Absent in pre-T2 saves.
            npcWarCrisisTurns = tree["npcWarCrisisTurns"]?.let { raw -> decodePairMap(raw) { it.asInt() } } ?: emptyMap()
        )
    }

    // ---------------------------------------------------------------- collections

    private fun <V> encodePairMap(map: Map<Pair<NationId, NationId>, V>): List<List<Any?>> =
        map.entries.map { (pair, v) -> listOf(pair.first.name, pair.second.name, v) }

    private fun <V> decodePairMap(raw: Any?, value: (Any?) -> V): Map<Pair<NationId, NationId>, V> =
        raw.asList().associate { entry ->
            val triple = entry.asList()
            require(triple.size == 3) { "Pair entry must be [a, b, value]: $triple" }
            (nation(triple[0]) to nation(triple[1])) to value(triple[2])
        }

    private fun <V> encodeNationMap(map: Map<NationId, V>): Map<String, V> =
        map.entries.associate { (n, v) -> n.name to v }

    private fun <V> decodeNationMap(raw: Any?, value: (Any?) -> V): Map<NationId, V> =
        raw.asMap().entries.associate { (k, v) -> nation(k) to value(v) }

    // ---------------------------------------------------------------- records

    private fun encodeLeaderTerm(t: LeaderTerm): Map<String, Any?> = linkedMapOf(
        "name" to t.name,
        "ideology" to t.ideology,
        "generation" to t.generation,
        "termsServed" to t.termsServed,
        "nextElectionTurn" to t.nextElectionTurn
    )

    private fun decodeLeaderTerm(m: Map<*, *>): LeaderTerm = LeaderTerm(
        name = m.string("name"),
        ideology = m["ideology"].asDouble(),
        generation = m.int("generation"),
        termsServed = m.int("termsServed"),
        nextElectionTurn = m.int("nextElectionTurn")
    )

    private fun encodeTreaty(t: Treaty): Map<String, Any?> = linkedMapOf(
        "id" to t.id,
        "type" to t.type.name,
        "parties" to t.parties.map { it.name },
        "signedTurn" to t.signedTurn,
        "expiresTurn" to t.expiresTurn,
        "terms" to t.terms,
        "isHistoricalBaseline" to t.isHistoricalBaseline
    )

    private fun decodeTreaty(m: Map<*, *>): Treaty = Treaty(
        id = m.string("id"),
        type = TreatyType.valueOf(m.string("type")),
        parties = m["parties"].asList().map(::nation).toSet(),
        signedTurn = m.int("signedTurn"),
        expiresTurn = m["expiresTurn"]?.asInt(),
        terms = m["terms"].asMap().entries.associate { (k, v) -> k.asString() to v.asDouble() },
        isHistoricalBaseline = m.bool("isHistoricalBaseline")
    )

    private fun encodeMinor(s: MinorActorState): Map<String, Any?> = linkedMapOf(
        "id" to s.id.name,
        "stateName" to s.stateName,
        "currentState" to s.currentState,
        "militaryStrength" to s.militaryStrength,
        "stability" to s.stability,
        "nuclearStatus" to s.nuclearStatus.name,
        "eventFlags" to s.eventFlags.toList(),
        "turnsInCurrentState" to s.turnsInCurrentState,
        "quoteSeed" to s.quoteSeed
    )

    private fun decodeMinor(m: Map<*, *>): MinorActorState = MinorActorState(
        id = nation(m["id"]),
        stateName = m.string("stateName"),
        currentState = m.string("currentState"),
        militaryStrength = m["militaryStrength"].asDouble(),
        stability = m["stability"].asDouble(),
        nuclearStatus = NuclearStage.valueOf(m.string("nuclearStatus")),
        eventFlags = m["eventFlags"].asList().map { it.asString() }.toSet(),
        turnsInCurrentState = m.int("turnsInCurrentState"),
        quoteSeed = m.string("quoteSeed")
    )

    private fun encodeMemory(mem: NpcMemory): Map<String, Any?> = linkedMapOf(
        "grievance" to encodeNationMap(mem.grievance),
        "goodwill" to encodeNationMap(mem.goodwill),
        "observed" to mem.observed.map {
            linkedMapOf(
                "turn" to it.turn,
                "actor" to it.actor.name,
                "actionKey" to it.actionKey.name,
                "target" to it.target?.name,
                "isHostile" to it.isHostile,
                "detected" to it.detected
            )
        }
    )

    private fun decodeMemory(m: Map<*, *>): NpcMemory = NpcMemory(
        grievance = decodeNationMap(m["grievance"]) { it.asDouble() },
        goodwill = decodeNationMap(m["goodwill"]) { it.asDouble() },
        observed = m["observed"].asList().map {
            val o = it.asMap()
            ObservedAction(
                turn = o.int("turn"),
                actor = nation(o["actor"]),
                actionKey = ActionKey.valueOf(o.string("actionKey")),
                target = o["target"]?.let(::nation),
                isHostile = o.bool("isHostile"),
                detected = o.bool("detected")
            )
        }
    )

    private fun encodeAnchor(a: HistoricalAnchor): Map<String, Any?> = linkedMapOf(
        "id" to a.id,
        "description" to a.description,
        "actors" to a.actors.map { it.name },
        "target" to a.target?.name,
        "action" to a.action.name,
        "windowStart" to a.window.first,
        "windowEnd" to a.window.last,
        "strength" to a.strength,
        "region" to a.region.name,
        "isAlternative" to a.isAlternative,
        "isDerailed" to a.isDerailed,
        "isExecuted" to a.isExecuted
    )

    private fun decodeAnchor(m: Map<*, *>): HistoricalAnchor = HistoricalAnchor(
        id = m.string("id"),
        description = m.string("description"),
        actors = m["actors"].asList().map(::nation).toSet(),
        target = m["target"]?.let(::nation),
        action = ActionKey.valueOf(m.string("action")),
        window = m.int("windowStart")..m.int("windowEnd"),
        strength = m["strength"].asDouble(),
        region = Region.valueOf(m.string("region")),
        isAlternative = m.bool("isAlternative"),
        isDerailed = m.bool("isDerailed"),
        isExecuted = m.bool("isExecuted")
    )

    private fun encodeWar(w: WarState): Map<String, Any?> = linkedMapOf(
        "warId" to w.warId,
        "aggressors" to w.aggressors.map { it.name },
        "defenders" to w.defenders.map { it.name },
        "startTurn" to w.startTurn,
        "theater" to w.theater.name,
        "intensity" to w.intensity,
        "armisticePressure" to w.armisticePressure
    )

    // Pre-T2 saves never held a war, so theater and armisticePressure are always present when a war is.
    private fun decodeWar(m: Map<*, *>): WarState = WarState(
        warId = m.string("warId"),
        aggressors = m["aggressors"].asList().map(::nation).toSet(),
        defenders = m["defenders"].asList().map(::nation).toSet(),
        startTurn = m.int("startTurn"),
        theater = Region.valueOf(m.string("theater")),
        intensity = m["intensity"].asDouble(),
        armisticePressure = m["armisticePressure"].asDouble()
    )

    private fun encodeDigest(d: WorldDigest): Map<String, Any?> = linkedMapOf(
        "turn" to d.turn,
        "records" to d.records.map {
            linkedMapOf(
                "actor" to it.actor,
                "actionType" to it.actionType,
                "target" to it.target,
                "justification" to it.justification,
                "isHistorical" to it.isHistorical,
                "visibility" to it.visibility.name,
                "magnitude" to it.magnitude,
                "rationale" to it.rationale.map { tag -> tag.name },
                "leader" to it.leader,
                "quoteSeed" to it.quoteSeed
            )
        },
        "dossier" to d.dossier?.let {
            linkedMapOf(
                "actor" to it.actor,
                "counterpart" to it.counterpart,
                "formalRelation" to it.formalRelation,
                "bhi" to it.bhi,
                "confidence" to it.confidence
            )
        },
        "gravityBand" to d.gravityBand.name
    )

    private fun decodeDigest(m: Map<*, *>): WorldDigest = WorldDigest(
        turn = m.int("turn"),
        records = m["records"].asList().map {
            val r = it.asMap()
            NpcActionRecord(
                actor = r.string("actor"),
                actionType = r.string("actionType"),
                target = r["target"]?.asString(),
                justification = r.string("justification"),
                isHistorical = r.bool("isHistorical"),
                visibility = Visibility.valueOf(r.string("visibility")),
                magnitude = r.int("magnitude"),
                rationale = r["rationale"].asList().map { tag -> RationaleTag.valueOf(tag.asString()) },
                leader = r.string("leader"),
                quoteSeed = r.string("quoteSeed")
            )
        },
        dossier = m["dossier"]?.asMap()?.let {
            DiplomaticDossier(
                actor = it.string("actor"),
                counterpart = it.string("counterpart"),
                formalRelation = it.int("formalRelation"),
                bhi = it["bhi"].asDouble(),
                confidence = it.string("confidence")
            )
        },
        gravityBand = GravityBand.valueOf(m.string("gravityBand"))
    )

    // ---------------------------------------------------------------- untyped tree access

    private fun nation(raw: Any?): NationId = NationId.valueOf(raw.asString())

    private fun Any?.asMap(): Map<*, *> = this as? Map<*, *> ?: error("Expected object, got $this")
    private fun Any?.asList(): List<*> = this as? List<*> ?: error("Expected array, got $this")
    private fun Any?.asString(): String = this as? String ?: error("Expected string, got $this")
    private fun Any?.asDouble(): Double = (this as? Number ?: error("Expected number, got $this")).toDouble()
    private fun Any?.asInt(): Int = (this as? Number ?: error("Expected number, got $this")).toInt()
    private fun Any?.asBool(): Boolean = this as? Boolean ?: error("Expected boolean, got $this")

    private fun Map<*, *>.string(key: String): String = this[key].asString()
    private fun Map<*, *>.int(key: String): Int = this[key].asInt()
    private fun Map<*, *>.bool(key: String): Boolean = this[key].asBool()
}
