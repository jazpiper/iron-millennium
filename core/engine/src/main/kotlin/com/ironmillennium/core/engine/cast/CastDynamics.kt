package com.ironmillennium.core.engine.cast

import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderSuccession
import com.ironmillennium.core.engine.world.agent.SuccessionRule
import com.ironmillennium.core.engine.world.math.DeterministicRng
import kotlin.math.abs
import kotlin.math.roundToLong

/** What one completed turn did, as the cast rules read it. */
data class CastTurnInput(
    val turn: Int,
    /** Side of the crisis choice taken this turn (null: no crisis). */
    val choice: Leaning? = null,
    val crisisCategory: String? = null,
    val crisisTitle: String? = null,
    val warStarted: Boolean = false,
    val warEnded: Boolean = false,
    val opinionDelta: Double = 0.0,
    val opposition: Double = 0.0,
    /** The player's relation with the rival member's nation (-100..100). */
    val rivalRelation: Double = 0.0,
    val governmentLeaning: Leaning = Leaning.CENTRIST,
    /** Names a new member may not take (the ruling leaders). */
    val reserved: Set<String> = emptySet(),
    /** Member id → whether the player took the choice that member advised on this turn's crisis (N4). */
    val advice: Map<Int, Boolean> = emptyMap()
)

data class CastTurnResult(val cast: Cast, val events: List<CastEvent>)

/**
 * Deterministic cast engine (NARRATIVE_PLAN §3.1): the draw, loyalty/influence updates, threshold events and replacements.
 * Every random value comes from (game seed, [CAST_STREAM_KEY], stream, …), apart from all other game streams.
 */
object CastDynamics {

    private const val CAST_STREAM_KEY = 0x43415354L
    private const val STREAM_NAMES = 1L
    private const val STREAM_MEMBER = 2L
    private const val STREAM_TURN = 3L
    private const val STREAM_SCIENCE = 4L

    /** The session-start cast of [nation] from [gameSeed] alone; null without rules or with a pool too small for six members. */
    fun draw(
        nation: NationId,
        gameSeed: Long,
        rules: CastRules? = CastRules.CURRENT,
        pools: Map<NationId, SuccessionRule> = LeaderSuccession.RULES
    ): Cast? {
        rules ?: return null
        val pool = pools[nation]?.castNames.orEmpty()
        if (pool.size < CastRole.entries.size - 1) return null
        var cast = Cast(nation, emptyList(), emptyList(), nextId = 0, drawn = 0)
        for (role in CastRole.entries.filter { it != CastRole.RIVAL }) {
            cast = add(cast, requireNotNull(newMember(cast, role, turn = 1, gameSeed, rules, pools, bias = null, reserved = emptySet())))
        }
        val rival = rules.rivals[nation]
        val rivalName = rival?.let { pools[it]?.castNames }?.takeIf { it.isNotEmpty() }?.let { permutation(it, gameSeed, rival)[0] }
        if (rival != null && rivalName != null) {
            val member = attributes(cast.nextId, CastRole.RIVAL, rivalName, rival, turn = 1, gameSeed, rules, bias = null)
            cast = cast.copy(members = cast.members + member, nextId = cast.nextId + 1)
        }
        return redrawScience(cast, gameSeed, pools, emptySet())
    }

    /** The opposition leader carries the leaning they would govern with ([LeaderSuccession.challengerIdeology]). */
    fun alignOpposition(cast: Cast, leaning: Leaning): Cast =
        cast.copy(members = cast.members.map { if (it.role == CastRole.OPPOSITION) it.copy(leaning = leaning) else it })

    /** Applies the turn's decisions to loyalty and influence, then rolls the ministers' threshold events. */
    fun applyTurn(cast: Cast, input: CastTurnInput, gameSeed: Long, rules: CastRules, pools: Map<NationId, SuccessionRule> = LeaderSuccession.RULES): CastTurnResult {
        var current = cast.copy(members = cast.members.map { update(it, input, rules) })
        val events = mutableListOf<CastEvent>()
        val t = rules.thresholds
        for (minister in current.ministers.sortedBy { it.role.ordinal }) {
            if (minister.loyalty >= t.unrest) continue
            val rng = DeterministicRng.fromSeed(gameSeed, CAST_STREAM_KEY, STREAM_TURN, input.turn.toLong(), minister.id.toLong())
            if (rng.nextDouble() >= t.chance) continue
            val kind = when {
                minister.loyalty < t.betrayalLoyalty && minister.influence >= t.betrayalInfluence -> CastEventKind.BETRAYAL
                minister.influence >= t.resignInfluence -> CastEventKind.RESIGNATION
                else -> CastEventKind.DISMISSAL
            }
            val vacated = retire(current, minister, input.turn, kind, rules)
            val returnee = returnee(vacated, minister.role, input, rng, rules)
            current = if (returnee != null) {
                vacated.copy(members = vacated.members + returnee, former = vacated.former.filter { it.member.id != returnee.id })
            } else {
                // No pool to draw a successor from (data missing for the saved nation): the minister stays.
                val drawn = newMember(vacated, minister.role, input.turn, gameSeed, rules, pools, input.governmentLeaning, input.reserved) ?: continue
                keepScienceApart(add(vacated, drawn), gameSeed, pools, input.reserved)
            }
            val successor = current.member(minister.role)
            events += CastEvent(kind, input.turn, minister, successor, rules.events.getValue(kind).modifiers)
            if (returnee != null) events += CastEvent(CastEventKind.RETURN, input.turn, returnee, null, rules.events.getValue(CastEventKind.RETURN).modifiers)
        }
        return CastTurnResult(current, events)
    }

    /** A new government (POLITICS_PLAN P2-P4) appoints four new ministers, leaning toward [governmentLeaning]. */
    fun replaceCabinet(
        cast: Cast,
        turn: Int,
        gameSeed: Long,
        governmentLeaning: Leaning,
        reserved: Set<String>,
        rules: CastRules,
        pools: Map<NationId, SuccessionRule> = LeaderSuccession.RULES
    ): CastTurnResult {
        // Without a pool for the nation (missing data in a saved session) the cabinet stays as it is.
        if (pools[cast.nation]?.castNames.isNullOrEmpty()) return CastTurnResult(cast, emptyList())
        var current = cast
        val events = mutableListOf<CastEvent>()
        for (old in cast.ministers.sortedBy { it.role.ordinal }) {
            current = retire(current, old, turn, CastEventKind.CABINET_CHANGE, rules)
            val drawn = requireNotNull(newMember(current, old.role, turn, gameSeed, rules, pools, governmentLeaning, reserved))
            current = add(current, drawn)
            events += CastEvent(CastEventKind.CABINET_CHANGE, turn, old, drawn.member)
        }
        return CastTurnResult(redrawScience(current, gameSeed, pools, reserved), events)
    }

    /** The opposition leader won power (P3): they leave the cast and a new opposition leader, opposed to [governmentLeaning], is drawn. */
    fun oppositionTookPower(
        cast: Cast,
        turn: Int,
        gameSeed: Long,
        governmentLeaning: Leaning,
        reserved: Set<String>,
        rules: CastRules,
        pools: Map<NationId, SuccessionRule> = LeaderSuccession.RULES
    ): CastTurnResult {
        val leader = cast.member(CastRole.OPPOSITION) ?: return CastTurnResult(cast, emptyList())
        val vacated = retire(cast, leader, turn, CastEventKind.TOOK_POWER, rules)
        val opposed = when (governmentLeaning) {
            Leaning.HAWKISH -> Leaning.DOVISH
            Leaning.DOVISH -> Leaning.HAWKISH
            Leaning.CENTRIST -> null
        }
        // No pool for a successor (missing data in a saved session): keep the cast as it is.
        val drawn = newMember(vacated, CastRole.OPPOSITION, turn, gameSeed, rules, pools, opposed, reserved + leader.name)
            ?: return CastTurnResult(cast, emptyList())
        val seated = keepScienceApart(add(vacated, drawn), gameSeed, pools, reserved)
        return CastTurnResult(seated, listOf(CastEvent(CastEventKind.TOOK_POWER, turn, leader, drawn.member)))
    }

    /** Every name the validator treats as the fictional pool: both halves of each cast pool name. */
    fun poolNameForms(pools: Map<NationId, SuccessionRule> = LeaderSuccession.RULES): Set<String> =
        pools.values.flatMap { it.castNames }.flatMap(::nameForms).toSet()

    /** "한글 (Latin)" → both halves; a name without parentheses is its own single form. */
    fun nameForms(name: String): List<String> {
        val open = name.indexOf('(')
        if (open < 0) return listOf(name.trim()).filter { it.isNotEmpty() }
        return listOf(name.substring(0, open), name.substring(open + 1).substringBefore(')')).map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun update(m: CastMember, input: CastTurnInput, rules: CastRules): CastMember {
        val l = rules.loyalty
        val role = rules.role(m.role)
        val domain = input.crisisCategory?.let { category -> role.categories.any { category.contains(it) } } ?: false
        var loyalty = m.loyalty
        var influence = m.influence
        when (m.role) {
            CastRole.RIVAL -> loyalty += l.followRate * ((input.rivalRelation + 100.0) / 2.0 - loyalty)
            CastRole.REPORTER -> {
                if (abs(input.opinionDelta) >= 1.0) loyalty += l.reporterOpinion * Math.signum(input.opinionDelta)
                loyalty += l.reversion * (m.loyaltyAnchor - loyalty)
            }
            else -> {
                loyalty += choiceDelta(m.leaning, input.choice, l) * if (domain) l.domainMultiplier else 1.0
                input.advice[m.id]?.let { loyalty += if (it) l.adviceFollowed else l.adviceIgnored }
                if (input.warStarted) loyalty += l.warStart[m.leaning] ?: 0.0
                if (input.warEnded) loyalty += l.warEnd[m.leaning] ?: 0.0
                loyalty += l.reversion * (m.loyaltyAnchor - loyalty)
            }
        }
        val scandal = input.crisisTitle?.let { title -> l.scandalKeywords.any { title.contains(it) } } ?: false
        when {
            m.role == CastRole.OPPOSITION -> {
                if (scandal) influence += l.scandalOppositionInfluence
                influence += l.followRate * ((OPPOSITION_INFLUENCE_BASE + input.opposition).coerceIn(0.0, 100.0) - influence)
            }
            m.role.isMinister -> {
                if (scandal) influence += l.scandalInfluence
                influence += l.reversion * (m.influenceAnchor - influence)
            }
        }
        return m.copy(
            loyalty = round2(loyalty.coerceIn(0.0, 100.0)),
            influence = round2(influence.coerceIn(0.0, 100.0)),
            lastAdvice = input.advice[m.id]?.let { AdviceRecord(input.turn, it) } ?: m.lastAdvice
        )
    }

    private fun choiceDelta(member: Leaning, choice: Leaning?, l: CastLoyaltyRule): Double = when {
        choice == null || choice == Leaning.CENTRIST || member == Leaning.CENTRIST -> 0.0
        member == choice -> l.alignedChoice
        else -> l.opposedChoice
    }

    /** A former minister of [role] who left on good terms long enough ago comes back with [CastRules.thresholds]' chance. */
    private fun returnee(cast: Cast, role: CastRole, input: CastTurnInput, rng: DeterministicRng, rules: CastRules): CastMember? {
        val t = rules.thresholds
        val inUse = cast.members.map { it.name }.toSet() + input.reserved
        val candidate = cast.former.firstOrNull { f ->
            f.member.role == role && f.member.name !in inUse && input.turn - f.leftTurn >= t.returnAfterTurns &&
                (f.reason == CastEventKind.RESIGNATION || f.reason == CastEventKind.CABINET_CHANGE)
        } ?: return null
        if (rng.nextDouble() >= t.returnChance) return null
        return candidate.member.copy(
            loyalty = t.returnLoyalty,
            loyaltyAnchor = maxOf(candidate.member.loyaltyAnchor, t.returnLoyalty),
            joinedTurn = input.turn
        )
    }

    private fun retire(cast: Cast, member: CastMember, turn: Int, reason: CastEventKind, rules: CastRules): Cast =
        cast.copy(
            members = cast.members.filter { it.id != member.id },
            former = (cast.former + FormerMember(member, turn, reason)).takeLast(rules.thresholds.formerKept),
            pastNames = cast.pastNames + member.name
        )

    private fun add(cast: Cast, drawn: Drawn): Cast =
        cast.copy(members = cast.members + drawn.member, nextId = cast.nextId + 1, drawn = drawn.cursor)

    /**
     * The next name of the pool's seeded permutation from [Cast.drawn] not held by a member, a kept former one or [reserved]
     * (not the science minister: see [keepScienceApart]), with the slot's attributes biased to [bias]; null without a pool.
     */
    private fun newMember(
        cast: Cast,
        role: CastRole,
        turn: Int,
        gameSeed: Long,
        rules: CastRules,
        pools: Map<NationId, SuccessionRule>,
        bias: Leaning?,
        reserved: Set<String>
    ): Drawn? {
        val names = pools[cast.nation]?.castNames?.takeIf { it.isNotEmpty() } ?: return null
        val order = permutation(names, gameSeed, cast.nation)
        val taken = cast.members.map { it.name }.toSet() + cast.former.map { it.member.name } + reserved
        val skip = order.indices.firstOrNull { order[(cast.drawn + it) % order.size] !in taken } ?: 0
        val member = attributes(cast.nextId, role, order[(cast.drawn + skip) % order.size], cast.nation, turn, gameSeed, rules, bias)
        return Drawn(member, cast.drawn + skip + 1)
    }

    /** A new science minister: the next free name after the current one in a separate seeded order (the old name is kept as past). */
    private fun redrawScience(cast: Cast, gameSeed: Long, pools: Map<NationId, SuccessionRule>, reserved: Set<String>): Cast {
        val names = pools[cast.nation]?.castNames?.takeIf { it.isNotEmpty() } ?: return cast
        val order = permutation(names, gameSeed, cast.nation, STREAM_SCIENCE)
        val taken = cast.members.map { it.name }.toSet() + cast.former.map { it.member.name } + reserved + listOfNotNull(cast.science)
        val start = cast.science?.let { order.indexOf(it) + 1 } ?: 0
        val candidates = order.indices.map { order[(start + it) % order.size] }.filter { it !in taken }
        // Prefer someone new to the stage; a long session that used every name reuses a past one.
        val next = candidates.firstOrNull { it !in cast.pastNames } ?: candidates.firstOrNull() ?: return cast
        return cast.copy(science = next, pastNames = cast.pastNames + listOfNotNull(cast.science))
    }

    /** A cast saved before the science slot existed gets its science minister (the members are left alone). */
    fun withScience(cast: Cast, gameSeed: Long, reserved: Set<String>, pools: Map<NationId, SuccessionRule> = LeaderSuccession.RULES): Cast =
        if (cast.science != null) cast else redrawScience(cast, gameSeed, pools, reserved)

    /** A member drawn onto the science minister's name takes it; the ministry gets a new minister. */
    private fun keepScienceApart(cast: Cast, gameSeed: Long, pools: Map<NationId, SuccessionRule>, reserved: Set<String>): Cast =
        if (cast.science != null && cast.members.any { it.name == cast.science }) redrawScience(cast, gameSeed, pools, reserved) else cast

    /** A freshly drawn member and the pool cursor after it. */
    private data class Drawn(val member: CastMember, val cursor: Int)

    private fun attributes(id: Int, role: CastRole, name: String, nation: NationId, turn: Int, gameSeed: Long, rules: CastRules, bias: Leaning?): CastMember {
        val rng = DeterministicRng.fromSeed(gameSeed, CAST_STREAM_KEY, STREAM_MEMBER, id.toLong())
        val r = rules.role(role)
        val weights = Leaning.entries.associateWith { (r.leaningWeights[it] ?: 0) + if (it == bias) rules.loyalty.governmentBias else 0 }
        var roll = rng.nextInt(weights.values.sum())
        val leaning = Leaning.entries.first { roll -= weights.getValue(it); roll < 0 }
        val speech = r.speech[rng.nextInt(r.speech.size)]
        val career = r.careers[rng.nextInt(r.careers.size)]
        val loyalty = round2(uniform(rng, rules.loyalty.start))
        val influence = round2(uniform(rng, rules.loyalty.influence))
        return CastMember(id, role, name, nation, leaning, speech, career, loyalty, influence, loyalty, influence, turn)
    }

    private fun permutation(names: List<String>, gameSeed: Long, nation: NationId, stream: Long = STREAM_NAMES): List<String> {
        val rng = DeterministicRng.fromSeed(gameSeed, CAST_STREAM_KEY, stream, nation.ordinal.toLong())
        val order = names.toMutableList()
        for (i in order.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            order[i] = order[j].also { order[j] = order[i] }
        }
        return order
    }

    private fun uniform(rng: DeterministicRng, range: ClosedFloatingPointRange<Double>): Double =
        range.start + rng.nextDouble() * (range.endInclusive - range.start)

    /** Two decimals keep saves compact and their JSON round trip exact. */
    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    /** Opposition influence follows 30 + the opposition pressure. */
    private const val OPPOSITION_INFLUENCE_BASE = 30.0
}
