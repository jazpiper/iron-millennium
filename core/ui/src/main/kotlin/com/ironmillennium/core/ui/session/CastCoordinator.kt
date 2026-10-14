package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.narrative.NarrativeKind
import com.ironmillennium.core.ai.narrative.NarrativePolicy
import com.ironmillennium.core.ai.narrative.NarrativePrompts
import com.ironmillennium.core.engine.cast.Cast
import com.ironmillennium.core.engine.cast.CastDynamics
import com.ironmillennium.core.engine.cast.CastEvent
import com.ironmillennium.core.engine.cast.CastEventKind
import com.ironmillennium.core.engine.cast.CastMember
import com.ironmillennium.core.engine.cast.CastRole
import com.ironmillennium.core.engine.cast.CastRules
import com.ironmillennium.core.engine.cast.CastTurnInput
import com.ironmillennium.core.engine.model.Leaning
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.ui.model.CastMemberView
import com.ironmillennium.core.ui.model.CastRosterState
import com.ironmillennium.core.ui.model.ChronicleRecord
import com.ironmillennium.core.ui.model.ChronicleType
import com.ironmillennium.core.ui.model.MinisterProfileState
import com.ironmillennium.core.ui.model.TurnClock
import kotlin.math.roundToInt

/**
 * The session's cast (NARRATIVE_PLAN §3.1) and chronicle records (§3.2): owns both, turns cast events and government
 * changes into records, and builds the [CAST]/[MEMORY] prompt lines, the cabinet overlay and the narration items.
 * Without cast data ([CastRules.CURRENT] null) the cast stays empty and only records are kept. Every new record is also
 * handed to [onRecord] (the era digests, N6), which outlive the record cap.
 */
class CastCoordinator(private val onRecord: (ChronicleRecord) -> Unit = {}) {

    var cast: Cast? = null
        private set

    /** The newest [NarrativePolicy.CHRONICLE_MAX_ENTRIES] records, oldest first (the store keeps as many lines). */
    var records: List<ChronicleRecord> = emptyList()
        private set

    private val rules: CastRules? get() = CastRules.CURRENT

    fun start(nation: NationId, gameSeed: Long) {
        cast = CastDynamics.draw(nation, gameSeed)
        records = emptyList()
    }

    /**
     * A save without a cast (before N2) gets the cast its seed draws at session start; earlier changes are not replayed.
     * A cast saved before the science slot gets its science minister ([reserved]: names in office).
     */
    fun restore(saved: Cast?, savedRecords: List<ChronicleRecord>, nation: NationId, gameSeed: Long, reserved: Set<String> = emptySet()) {
        cast = (saved ?: CastDynamics.draw(nation, gameSeed))?.let { CastDynamics.withScience(it, gameSeed, reserved) }
        records = savedRecords.takeLast(NarrativePolicy.CHRONICLE_MAX_ENTRIES)
    }

    /** The cast and records as of now, for [rollBack] when a turn fails after changing them. */
    data class Checkpoint(val cast: Cast?, val records: List<ChronicleRecord>)

    fun checkpoint(): Checkpoint = Checkpoint(cast, records)

    fun rollBack(to: Checkpoint) {
        cast = to.cast
        records = to.records
    }

    /** Gives the opposition leader the leaning they would govern with; null (no election ahead) keeps the drawn one. */
    fun alignOpposition(leaning: Leaning?) {
        val current = cast ?: return
        if (leaning != null && current.member(CastRole.OPPOSITION)?.leaning != leaning) cast = CastDynamics.alignOpposition(current, leaning)
    }

    val oppositionLeaderName: String? get() = cast?.member(CastRole.OPPOSITION)?.name

    fun record(
        turn: Int,
        type: ChronicleType,
        body: String,
        memo: String,
        category: String? = null,
        roles: Set<CastRole> = emptySet(),
        importance: Int = type.importance,
        effect: String = ""
    ) {
        val seq = (records.maxOfOrNull { it.seq } ?: -1) + 1
        val record = ChronicleRecord(seq, turn, type, importance, body, memo, category, roles, effect)
        records = (records + record).takeLast(NarrativePolicy.CHRONICLE_MAX_ENTRIES)
        onRecord(record)
    }

    /** Loyalty, influence and threshold events of one completed turn; returns the events whose modifiers the caller applies. */
    fun applyTurn(input: CastTurnInput, gameSeed: Long): List<CastEvent> {
        val current = cast ?: return emptyList()
        val r = rules ?: return emptyList()
        val result = CastDynamics.applyTurn(current, input, gameSeed, r)
        cast = result.cast
        val returnees = result.events.filter { it.kind == CastEventKind.RETURN }.map { it.member.id }.toSet()
        result.events.forEach { recordCastEvent(it, r, namesSuccessor = it.successor?.id !in returnees) }
        return result.events
    }

    /** A new government appoints four ministers leaning toward [leaning] (POLITICS_PLAN P2 succession, P3, P4). */
    fun replaceCabinet(turn: Int, gameSeed: Long, leaning: Leaning, reserved: Set<String>) {
        val current = cast ?: return
        val r = rules ?: return
        val result = CastDynamics.replaceCabinet(current, turn, gameSeed, leaning, reserved, r)
        cast = result.cast
        val names = result.events.mapNotNull { e -> e.successor?.let { "${r.role(it.role).short} ${it.displayName}" } }
        record(turn, ChronicleType.CABINET, "내각 교체: ${names.joinToString("·")}", "내각 교체", roles = CastRole.MINISTERS.toSet())
    }

    /** The cast's opposition leader won the election (P3) and leaves the cast; a new opposition leader is drawn. */
    fun oppositionTookPower(turn: Int, gameSeed: Long, governmentLeaning: Leaning, reserved: Set<String>) {
        val current = cast ?: return
        val r = rules ?: return
        val result = CastDynamics.oppositionTookPower(current, turn, gameSeed, governmentLeaning, reserved, r)
        cast = result.cast
        result.events.firstOrNull()?.successor?.let {
            record(turn, ChronicleType.CABINET, "새 야당 대표 ${it.displayName} 선출", "새 야당 대표", roles = setOf(CastRole.OPPOSITION))
        }
    }

    /** Briefing lines for the cast and cabinet changes of the previous turn (derived from records, so a load repeats them). */
    fun notices(turn: Int): List<String> =
        records.filter { it.turn == turn - 1 && (it.type == ChronicleType.CAST || it.type == ChronicleType.CABINET) }
            .map { "- ${it.body}${it.effect}" }

    /** The cabinet with the cast's four ministers in their ministries (names, loyalty, stance from the cast) and the science minister's name. */
    fun ministers(base: Map<String, MinisterProfileState>): Map<String, MinisterProfileState> {
        val current = cast ?: return base
        val r = rules ?: return base
        val science = current.science?.let { name -> base[SCIENCE_KEY]?.let { SCIENCE_KEY to it.copy(ministerName = name.substringBefore(" (").trim()) } }
        return base + listOfNotNull(science) + current.ministers.associate { m ->
            val key = requireNotNull(m.role.ministryKey)
            val old = base[key]
            key to MinisterProfileState(
                ministryKey = key,
                ministryTitle = old?.ministryTitle ?: r.role(m.role).title,
                ministerName = m.displayName,
                quote = r.role(m.role).quotes[m.leaning] ?: old?.quote.orEmpty(),
                loyalty = m.loyalty.roundToInt(),
                stance = "${m.leaning.labelKo} 노선",
                personaSeed = when (m.leaning) {
                    Leaning.HAWKISH -> "[SEED:P2_HAWK]"
                    Leaning.DOVISH -> "[SEED:P3_DIPLOMAT]"
                    Leaning.CENTRIST -> old?.personaSeed ?: "[SEED:P5_TECHNOCRAT]"
                }
            )
        }
    }

    /**
     * The 2-3 members relevant to this turn, most relevant first: the minister of the crisis domain, the opposition leader
     * in an election year or a political crisis, the rival figure at war or in a foreign/military crisis, then by influence.
     */
    fun promptCast(category: String?, electionSoon: Boolean, atWar: Boolean): List<String> {
        val current = cast ?: return emptyList()
        val r = rules ?: return emptyList()
        fun owns(m: CastMember) = category != null && r.role(m.role).categories.any { category.contains(it) }
        val picked = buildList {
            addAll(current.ministers.filter(::owns))
            current.member(CastRole.OPPOSITION)?.takeIf { electionSoon || owns(it) }?.let(::add)
            current.member(CastRole.RIVAL)?.takeIf { atWar || owns(it) }?.let(::add)
            addAll(current.ministers.sortedByDescending { it.influence })
        }.distinct().take(3)
        return picked.map { "${shortLabel(it, r)} ${it.displayName} ${it.leaning.labelKo}" }
    }

    /**
     * Chronicle memos ranked by importance, match to the crisis category and the [CAST] roles, and recency. Past T120,
     * campaign crisis memos are left out: their titles can name real 2000s people (A7).
     */
    fun promptMemory(turn: Int, category: String?, castRoles: Set<CastRole>): List<String> =
        records.filterNot { turn > TurnClock.CAMPAIGN_TURNS && it.type == ChronicleType.CRISIS && it.turn <= TurnClock.CAMPAIGN_TURNS }.sortedWith(
            compareByDescending<ChronicleRecord> { rec ->
                rec.importance * 3.0 +
                    (if (category != null && rec.category == category) 3.0 else 0.0) +
                    (if (rec.roles.any { it in castRoles }) 2.0 else 0.0) -
                    (turn - rec.turn) / 12.0
            }.thenByDescending { it.seq }
        ).take(MEMORY_LINES).map { "${TurnClock.year(it.turn) % 100}년 ${it.memo}" }

    /** Roles named by [promptCast] for the same inputs (the [MEMORY] match). */
    fun promptRoles(category: String?, electionSoon: Boolean, atWar: Boolean): Set<CastRole> {
        val current = cast ?: return emptySet()
        val lines = promptCast(category, electionSoon, atWar)
        return current.members.filter { m -> lines.any { it.contains(m.displayName) } }.map { it.role }.toSet()
    }

    /** Chronicle lines and member backgrounds to be written once (the coordinator skips those already stored). */
    fun narrationItems(nationName: String): List<NarrationItem> {
        val r = rules
        val lines = records.map { rec ->
            NarrationItem(
                NarrativeKind.CHRONICLE, rec.turn, rec.key, NarrativePrompts.chronicle(rec.templateLine), rec.body,
                NarrativePrompts.CHRONICLE_MAX_TOKENS, NarrativePrompts.CHRONICLE_MAX_CHARS
            )
        }
        val backgrounds = if (r == null) emptyList() else cast?.members.orEmpty().map { m ->
            val where = if (m.role == CastRole.RIVAL) m.nation.displayName else nationName
            val profile = "${m.displayName}, $where ${r.role(m.role).title}, ${m.career} 출신, ${m.leaning.labelKo} 성향, ${speech(m, r)}"
            NarrationItem(
                NarrativeKind.CAST, m.joinedTurn, backgroundKey(m), NarrativePrompts.castBackground(profile), templateBackground(m, r),
                NarrativePrompts.CAST_MAX_TOKENS, NarrativePrompts.CAST_MAX_CHARS
            )
        }
        return lines + backgrounds
    }

    /** Store keys of the backgrounds worth keeping: current members and the kept former ones (who may return). */
    fun backgroundKeys(): Set<String> =
        cast?.let { c -> (c.members + c.former.map { it.member }).map(::backgroundKey).toSet() }.orEmpty()

    /**
     * Name forms model text may use from the pool: everyone this session's cast has named, departed members included, since
     * records and [MEMORY] still mention them (the ruling leaders are added by the caller); never-drawn names stay off.
     */
    fun castNameForms(): Set<String> = cast?.everNamed.orEmpty().flatMap(CastDynamics::nameForms).toSet()

    /** The CLI roster: [stored] gives the stored background / chronicle line by (kind, key), else the template shows. */
    fun roster(nationName: String, stored: (NarrativeKind, String) -> String?): CastRosterState {
        val r = rules
        val members = if (r == null) emptyList() else cast?.members.orEmpty().sortedBy { it.role.ordinal }.map { m ->
            CastMemberView(
                role = if (m.role == CastRole.RIVAL) "${m.nation.displayName} ${r.role(m.role).title}" else r.role(m.role).title,
                name = m.name,
                leaning = m.leaning.labelKo,
                speech = speech(m, r),
                loyalty = m.loyalty.roundToInt(),
                influence = m.influence.roundToInt(),
                background = stored(NarrativeKind.CAST, backgroundKey(m)) ?: templateBackground(m, r)
            )
        }
        val lines = records.takeLast(ROSTER_LINES).map { "${TurnClock.dotted(it.turn)} ${stored(NarrativeKind.CHRONICLE, it.key) ?: it.body}" }
        return CastRosterState(members, lines)
    }

    /** [namesSuccessor] is false when the successor's own RETURN record follows (no "후임 X" then "X 복귀"). */
    private fun recordCastEvent(e: CastEvent, r: CastRules, namesSuccessor: Boolean) {
        val role = r.role(e.member.role)
        val rule = r.events[e.kind] ?: return
        val body = rule.notice.replace("{title}", role.title).replace("{name}", e.member.displayName) +
            (e.successor?.takeIf { namesSuccessor && e.kind != CastEventKind.RETURN }?.let { " 후임 ${it.displayName}." } ?: "")
        val label = when (e.kind) {
            CastEventKind.RESIGNATION -> "사임"
            CastEventKind.DISMISSAL -> "경질"
            CastEventKind.BETRAYAL -> "이탈"
            CastEventKind.RETURN -> "복귀"
            CastEventKind.CABINET_CHANGE, CastEventKind.TOOK_POWER -> return
        }
        record(e.turn, ChronicleType.CAST, body, "${role.short} ${e.member.displayName} $label", roles = setOf(e.member.role), effect = effectText(e.modifiers))
    }

    private fun templateBackground(m: CastMember, r: CastRules): String =
        r.background.replace("{career}", m.career).replace("{leaning}", m.leaning.labelKo).replace("{speech}", speech(m, r))

    private fun speech(m: CastMember, r: CastRules): String = r.speechStyles[m.speech] ?: m.speech

    private fun shortLabel(m: CastMember, r: CastRules): String =
        if (m.role == CastRole.RIVAL) "${m.nation.displayName}${r.role(m.role).short}" else r.role(m.role).short

    companion object {
        private const val MEMORY_LINES = 4
        private const val ROSTER_LINES = 5
        private const val SCIENCE_KEY = "SCIENCE_TECH"

        /** [text] cut to whole words within [max] chars (a first word longer than [max] is cut), so memos never end mid-word. */
        fun clip(text: String, max: Int): String {
            val words = text.trim().split(Regex("\\s+"))
            var out = words.first().take(max)
            for (w in words.drop(1)) {
                if (out.length + 1 + w.length > max) break
                out += " $w"
            }
            return out
        }

        fun backgroundKey(m: CastMember): String = "m${m.id}"

        private val EFFECT_LABELS = linkedMapOf(
            "stability_delta" to "안정도",
            "opinion_delta" to "지지율",
            "political_power_delta" to "정치력",
            "opposition_delta" to "야당 압력"
        )

        /** " (지지율 -1, 정치력 -2)" for the briefing notice; empty when nothing applies. */
        fun effectText(modifiers: Map<String, Double>): String {
            val parts = EFFECT_LABELS.mapNotNull { (key, label) ->
                modifiers[key]?.takeIf { it != 0.0 }?.let { v -> "$label ${if (v > 0) "+" else ""}${if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()}" }
            }
            return if (parts.isEmpty()) "" else " (${parts.joinToString(", ")})"
        }
    }
}
