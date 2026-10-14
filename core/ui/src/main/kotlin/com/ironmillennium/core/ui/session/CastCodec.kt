package com.ironmillennium.core.ui.session

import com.ironmillennium.core.engine.cast.AdviceRecord
import com.ironmillennium.core.engine.cast.Cast
import com.ironmillennium.core.engine.cast.CastEventKind
import com.ironmillennium.core.engine.cast.CastMember
import com.ironmillennium.core.engine.cast.CastRole
import com.ironmillennium.core.engine.cast.FormerMember
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.ChronicleRecord
import com.ironmillennium.core.ui.model.ChronicleType
import org.json.JSONArray
import org.json.JSONObject

/** JSON of the cast (`session_extras_json.cast`) and chronicle records (`.chronicle`), NARRATIVE_PLAN N2. */
object CastCodec {

    fun encodeCast(cast: Cast): JSONObject = JSONObject()
        .put("nation", cast.nation.name)
        .put("nextId", cast.nextId)
        .put("drawn", cast.drawn)
        .put("members", JSONArray(cast.members.map(::encodeMember)))
        .put("former", JSONArray(cast.former.map { JSONObject().put("member", encodeMember(it.member)).put("left", it.leftTurn).put("reason", it.reason.name) }))
        .apply { cast.science?.let { put("science", it) } }
        .put("past", JSONArray(cast.pastNames.toList()))

    /**
     * Null when absent or unreadable: the session then draws the cast from the game seed (the pre-N2 rule). Casts saved
     * before `past` existed take their kept former members as past names; the science minister is drawn on load.
     */
    fun decodeCast(json: JSONObject?): Cast? {
        json ?: return null
        val nation = NationId.fromString(json.optString("nation")) ?: return null
        val members = json.optJSONArray("members")?.let { a -> (0 until a.length()).map { decodeMember(a.optJSONObject(it)) ?: return null } } ?: return null
        val former = json.optJSONArray("former")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val member = decodeMember(o.optJSONObject("member")) ?: return@mapNotNull null
                val reason = CastEventKind.parse(o.optString("reason")) ?: return@mapNotNull null
                FormerMember(member, o.optInt("left"), reason)
            }
        }.orEmpty()
        val past = json.optJSONArray("past")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf(String::isNotBlank) } }
            ?: former.map { it.member.name }
        val science = json.optString("science").takeIf { it.isNotBlank() }
        return Cast(nation, members, former, json.optInt("nextId", members.size), json.optInt("drawn", 0), science, past.toSet())
    }

    fun encodeChronicle(records: List<ChronicleRecord>): JSONArray = JSONArray(records.map { r ->
        JSONObject()
            .put("seq", r.seq)
            .put("turn", r.turn)
            .put("type", r.type.name)
            .put("importance", r.importance)
            .put("body", r.body)
            .put("memo", r.memo)
            .apply { r.category?.let { put("category", it) } }
            .apply { if (r.roles.isNotEmpty()) put("roles", JSONArray(r.roles.map { it.name })) }
            .apply { if (r.effect.isNotEmpty()) put("effect", r.effect) }
    })

    /** Unreadable records are skipped; absent → empty. */
    fun decodeChronicle(json: JSONArray?): List<ChronicleRecord> {
        json ?: return emptyList()
        return (0 until json.length()).mapNotNull { i ->
            val o = json.optJSONObject(i) ?: return@mapNotNull null
            val type = ChronicleType.parse(o.optString("type")) ?: return@mapNotNull null
            if (!o.has("seq") || !o.has("turn") || !o.has("body")) return@mapNotNull null
            ChronicleRecord(
                seq = o.getInt("seq"),
                turn = o.getInt("turn"),
                type = type,
                importance = o.optInt("importance", type.importance),
                body = o.getString("body"),
                memo = o.optString("memo"),
                category = if (o.has("category")) o.getString("category") else null,
                roles = o.optJSONArray("roles")?.let { a -> (0 until a.length()).mapNotNull { CastRole.parse(a.optString(it)) }.toSet() }.orEmpty(),
                effect = o.optString("effect")
            )
        }
    }

    private fun encodeMember(m: CastMember): JSONObject = JSONObject()
        .put("id", m.id)
        .put("role", m.role.name)
        .put("name", m.name)
        .put("nation", m.nation.name)
        .put("leaning", m.leaning.name)
        .put("speech", m.speech)
        .put("career", m.career)
        .put("loyalty", m.loyalty)
        .put("influence", m.influence)
        .put("loyaltyAnchor", m.loyaltyAnchor)
        .put("influenceAnchor", m.influenceAnchor)
        .put("joined", m.joinedTurn)
        .apply { m.lastAdvice?.let { put("advice", JSONObject().put("turn", it.turn).put("followed", it.followed)) } }

    private fun decodeMember(o: JSONObject?): CastMember? {
        o ?: return null
        return CastMember(
            id = o.optInt("id", -1).takeIf { it >= 0 } ?: return null,
            role = CastRole.parse(o.optString("role")) ?: return null,
            name = o.optString("name").takeIf { it.isNotBlank() } ?: return null,
            nation = NationId.fromString(o.optString("nation")) ?: return null,
            leaning = Leaning.entries.firstOrNull { it.name == o.optString("leaning") } ?: return null,
            speech = o.optString("speech"),
            career = o.optString("career"),
            loyalty = o.optDouble("loyalty"),
            influence = o.optDouble("influence"),
            loyaltyAnchor = o.optDouble("loyaltyAnchor"),
            influenceAnchor = o.optDouble("influenceAnchor"),
            joinedTurn = o.optInt("joined", 1),
            // A malformed advice record drops only the record, not the member (or the whole cast).
            lastAdvice = o.optJSONObject("advice")?.let { a ->
                val turn = a.optInt("turn", -1).takeIf { it >= 1 }
                val followed = a.opt("followed") as? Boolean
                if (turn != null && followed != null) AdviceRecord(turn, followed) else null
            }
        ).takeIf { m -> listOf(m.loyalty, m.influence, m.loyaltyAnchor, m.influenceAnchor).none { it.isNaN() } }
    }
}
