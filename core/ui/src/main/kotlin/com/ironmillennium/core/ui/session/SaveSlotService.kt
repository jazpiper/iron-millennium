package com.ironmillennium.core.ui.session

import com.ironmillennium.core.ai.command.DirectiveUse
import com.ironmillennium.core.ai.narrative.NarrativeStore
import com.ironmillennium.core.ai.narrative.NarrativeStoreCodec
import com.ironmillennium.core.database.model.CabinetMinisterRecord
import com.ironmillennium.core.database.model.NationStateRecord
import com.ironmillennium.core.database.model.SaveGameRecord
import com.ironmillennium.core.database.model.StateSerialization
import com.ironmillennium.core.database.model.TechProgressRecord
import com.ironmillennium.core.database.model.TurnHistoryRecord
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.cast.Cast
import com.ironmillennium.core.ui.model.ChronicleRecord
import com.ironmillennium.core.engine.model.Difficulty
import com.ironmillennium.core.engine.model.Government
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.model.TurnSnapshot
import com.ironmillennium.core.engine.model.WarTarget
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.policy.DefaultPolicy
import com.ironmillennium.core.engine.rules.DefconCalculator
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.PlayerOrders
import com.ironmillennium.core.engine.world.WorldPhaseResult
import com.ironmillennium.core.engine.world.institution.VoteOutcome
import com.ironmillennium.core.engine.world.state.WorldState
import com.ironmillennium.core.engine.world.state.WorldStateCodec
import com.ironmillennium.core.ui.model.ActiveCovertOpItem
import com.ironmillennium.core.ui.model.EraState
import com.ironmillennium.core.ui.model.GovernmentChange
import com.ironmillennium.core.ui.model.GovernmentChangeCause
import com.ironmillennium.core.ui.model.MinisterProfileState
import com.ironmillennium.core.ui.model.NationalProjectState
import com.ironmillennium.core.ui.model.ReignRecords
import com.ironmillennium.core.ui.model.SessionPhase
import com.ironmillennium.core.ui.model.TurnClock
import org.json.JSONArray
import org.json.JSONObject

data class SessionStats(
    val directivesIssued: Int = 0,
    val crisesResolved: Int = 0,
    val blackSwansEncountered: Int = 0,
    val turnsCompleted: Int = 0
)

/** [DiplomacyDirector]'s persisted state: the message window (category = target nation) and the answer due next turn. */
data class DiplomacyLog(val uses: List<DirectiveUse> = emptyList(), val pendingReply: LetterFact? = null) {
    val isEmpty: Boolean get() = uses.isEmpty() && pendingReply == null
}

/** Session state outside the simulation tables, stored as save_games.session_extras_json. */
data class SessionExtras(
    val gameSeed: Long,
    val policy: PolicyControls,
    val warTarget: WarTarget?,
    /** Null only when a loaded save's stats were unreadable; the session then derives them from the saved turn. */
    val stats: SessionStats?,
    val covertOps: List<ActiveCovertOpItem>,
    val crashProgramActive: Boolean,
    val commandProjectSequence: Int,
    /** [StateSerialization.serializeResearch] output; research lives here rather than in tech_progress rows. */
    val researchJson: String?,
    /** A halted phase (CAMPAIGN_COMPLETE / ENDED) opens the scorecard on load instead of replaying. */
    val phase: SessionPhase = SessionPhase.CAMPAIGN,
    /** Official scorecard frozen at campaign completion or collapse; never recomputed afterwards. */
    val officialScorecard: ScorecardResult? = null,
    /** Engine turn snapshots (scorecard averages, last-step metrics). */
    val engineHistory: List<TurnSnapshot> = emptyList(),
    val turnCrisis: TurnCrisis? = null,
    val pendingOrders: PlayerOrders = PlayerOrders(),
    /** Player feedback of the last world phase; null before the session's first turn. */
    val worldFeedback: List<String>? = null,
    val unOutcomes: List<VoteOutcome> = emptyList(),
    /** War declared/ended notice of the saved turn's briefing (it always belongs to the saved engine turn). */
    val warNotice: String? = null,
    /** The player's extended election/succession notice of the saved turn's briefing (POLITICS_PLAN P3). */
    val leaderNotice: String? = null,
    /** Fixed at campaign start; saves written before difficulty existed load as NORMAL. */
    val difficulty: Difficulty = Difficulty.NORMAL,
    /** Default-plan imports are re-planned each step; saves without the key predate player-set imports, so true. */
    val importsFollowDemand: Boolean = true,
    /** Extended-reign treasury targeting of the default budget; written only once the player sets a share. */
    val budgetFollowsTarget: Boolean = true,
    /** Event id → turn it was last resolved (extended-reign recurrence cooldowns); empty in saves before A4. */
    val eventLastResolved: Map<String, Int> = emptyMap(),
    /** Null in saves written before the records existed; the session rebuilds them from [engineHistory]. */
    val reignRecords: ReignRecords? = null,
    /** Directive budget and diminishing-returns window ([DirectiveLimiter]); empty in older saves. */
    val directiveUses: List<DirectiveUse> = emptyList(),
    /** The regime-transition crisis awaits its choice (POLITICS_PLAN P4); written only while true. */
    val regimeCrisisPending: Boolean = false,
    /** Displayed AI text and budget miss counters (NARRATIVE_PLAN N1); written only when non-empty, absent → empty. */
    val narrative: NarrativeStore = NarrativeStore.EMPTY,
    /** The fictional cast (N2); null in older saves, which draw it from [gameSeed] on load. */
    val cast: Cast? = null,
    /** Structured chronicle records (N2), bounded like their store lines; empty in older saves. */
    val chronicle: List<ChronicleRecord> = emptyList(),
    /** Scheduled decision follow-ups and the latest firing (N3); empty in older saves. */
    val aftermath: AftermathState = AftermathState(),
    /** The last turn's facts for the press lead and letters (N4); null in older saves (the press then leads with the economy). */
    val desk: DeskFacts? = null,
    /** The facts the saved month's press and letters were built from (a finished save shows that month again). */
    val deskShown: DeskFacts? = null,
    /** Free diplomacy (N5): messages inside the window and this turn's pending answer; empty in older saves. */
    val diplomacy: DiplomacyLog = DiplomacyLog(),
    /** Era chronicle digests (N6); null in older saves, which rebuild them from the records still kept. */
    val era: EraState? = null,
    /** Fields of a loaded save that were unreadable and fell back to their defaults (never written). */
    val damagedFields: List<String> = emptyList()
)

/**
 * The crisis shown on [turn] and the choice taken (null = still pending); restored only on that same turn. [advisable] and
 * [excused] keep the advisor debate's choices across a load (N4); null [advisable] in older saves recomputes it.
 */
data class TurnCrisis(
    val turn: Int,
    val eventId: String?,
    val resolvedChoiceId: String?,
    val advisable: Set<String>? = null,
    val excused: Set<String> = emptySet()
)

/** Everything one save slot persists, captured from the live session. */
data class SessionSnapshot(
    val state: SimulationState,
    val research: ResearchManager,
    val nationId: String,
    val nationName: String,
    val leaderName: String,
    val ideology: String,
    val eventFlags: Set<String>,
    val resolvedEventIds: Set<String>,
    val activeProjects: List<NationalProjectState>,
    val completedProjectIds: Set<String>,
    val worldState: WorldState,
    val extras: SessionExtras,
    /** Null when the nation has no own cabinet data (the KOR fallback cabinet is never persisted for others). */
    val cabinet: Collection<MinisterProfileState>?
)

/** A decoded save slot; null members were absent or unreadable in the stored row. */
data class LoadedSession(
    val save: SaveGameRecord,
    val nationRecord: NationStateRecord?,
    val techTier: Int?,
    val activeProjects: List<NationalProjectState>,
    val completedProjectIds: Set<String>,
    val resolvedEventIds: Set<String>,
    val worldState: WorldState?,
    val extras: SessionExtras?,
    /** Rebuilt from the world's last digest plus the persisted feedback / UN outcomes; null when none was saved. */
    val lastWorldPhase: WorldPhaseResult? = null
)

/** Slot 0..13 persistence: record building, the per-turn autosave commit, slot listing and the session codecs. */
class SaveSlotService(private val repository: GameStateRepository) {

    fun save(slotId: Int, saveName: String, snapshot: SessionSnapshot): Boolean = runCatching {
        val records = buildRecords(slotId, saveName, snapshot)
        repository.saveGame(records.save, records.nations, records.cabinet, records.tech)
    }.isSuccess

    /** One transaction: snapshot into [slotId] and its histories replaced by [historiesFrom]'s (null clears them). */
    fun saveWithHistories(slotId: Int, saveName: String, snapshot: SessionSnapshot, historiesFrom: Int?): Boolean = runCatching {
        val records = buildRecords(slotId, saveName, snapshot)
        repository.saveGameWithHistories(records.save, records.nations, records.cabinet, records.tech, historiesFrom)
    }.isSuccess

    /**
     * One transaction: autosave snapshot + the history row of the turn just completed. Failure rolls back both.
     * The repository truncates histories from that turn on, so a new campaign's turn-1 commit drops the old ones.
     */
    fun commitTurn(saveName: String, snapshot: SessionSnapshot, history: TurnHistoryRecord): Result<Unit> = runCatching {
        val records = buildRecords(SaveGameRecord.AUTOSAVE_SLOT, saveName, snapshot)
        repository.commitTurn(records.save, records.nations, records.cabinet, records.tech, history)
        Unit
    }

    fun load(slotId: Int): LoadedSession? {
        val full = repository.loadSaveGame(slotId) ?: return null
        return decode(full.saveGame, full.nations, full.techProgress)
    }

    /** In-memory encode/decode round trip of [snapshot] (a deep copy for rollback); null if it cannot be encoded. */
    fun capture(snapshot: SessionSnapshot): LoadedSession? = runCatching {
        val records = buildRecords(SaveGameRecord.AUTOSAVE_SLOT, "rollback", snapshot)
        decode(records.save, records.nations, records.tech)
    }.getOrNull()

    /**
     * A freshly built engine (correct scorecard baselines) carrying [loaded]'s state, research and turn history;
     * null if corrupt. A halted session keeps its stored engine turn (v3 saves clamped save_games.current_turn to 120).
     */
    fun restoreEngine(loaded: LoadedSession): IronMillenniumEngine? = runCatching {
        val research = StateSerialization.deserializeResearch(loaded.extras?.researchJson)
        val base = NationStateFactory.createSimulationState(loaded.save.playerNationId.uppercase())
        val difficulty = loaded.extras?.difficulty ?: Difficulty.NORMAL
        val engine = if (research != null) {
            IronMillenniumEngine(base, research, difficulty)
        } else {
            IronMillenniumEngine(base, difficulty = difficulty)
        }
        loaded.nationRecord?.let { StateSerialization.deserializeSimulationState(it, engine.state) }
        engine.state.turn = if (loaded.extras?.phase?.acceptsTurns == false) {
            engine.state.turn.coerceAtLeast(loaded.save.currentTurn)
        } else {
            loaded.save.currentTurn
        }
        loaded.techTier?.let { engine.state.techTier = it }
        // Pre-A2 saves past T120 carry the full history; keep only the window.
        engine.history.addAll(loaded.extras?.engineHistory.orEmpty().takeLast(IronMillenniumEngine.HISTORY_WINDOW))
        engine
    }.getOrNull()

    private fun decode(save: SaveGameRecord, nations: List<NationStateRecord>, techRows: List<TechProgressRecord>): LoadedSession {
        val nation = nations.firstOrNull { it.isPlayer }
            ?: nations.firstOrNull { it.nationId.equals(save.playerNationId, ignoreCase = true) }
            ?: nations.firstOrNull()
        val tech = techRows.firstOrNull { it.nationId.equals(save.playerNationId, ignoreCase = true) }
            ?: techRows.firstOrNull()
        val world = decodeWorld(save.worldStateJson)
        val extras = decodeExtras(save.sessionExtrasJson)
        val digest = world?.lastDigest
        val feedback = extras?.worldFeedback
        val phase = if (world != null && digest != null && feedback != null) {
            // Only the displayed parts were saved; executed actions / covert results are not re-shown after a load.
            WorldPhaseResult(world, emptyList(), emptyList(), extras.unOutcomes, digest, feedback)
        } else {
            null
        }
        return LoadedSession(
            save = save,
            nationRecord = nation,
            techTier = tech?.techTier,
            activeProjects = decodeProjects(tech?.activeProjectsJson),
            completedProjectIds = decodeStrings(tech?.unlockedTechsJson).toSet(),
            resolvedEventIds = decodeStrings(save.resolvedEventIdsJson).toSet(),
            worldState = world,
            extras = extras,
            lastWorldPhase = phase
        )
    }

    fun listSlots(): List<SaveSlotMetadata> =
        repository.listSaveSlotSummaries().map { s ->
            SaveSlotMetadata(
                slotId = s.slotId,
                saveName = s.saveName,
                savedAtTimestamp = s.updatedAt,
                nationCode = s.playerNationId,
                turnNumber = s.currentTurn,
                defconLevel = s.defconLevel ?: 4,
                treasuryBillions = (s.treasury ?: 0.0) / 1_000_000_000.0,
                domesticStability = s.stability ?: 0.0
            )
        }.sortedBy { it.slotId }

    fun slot(slotId: Int): SaveSlotMetadata? {
        val full = repository.loadSaveGame(slotId) ?: return null
        val save = full.saveGame
        val nation = full.nations.firstOrNull { it.isPlayer } ?: full.nations.firstOrNull()
        val (money, stability) = nation?.let { StateSerialization.extractTreasuryAndStability(it) } ?: Pair(0.0, 0.0)
        return SaveSlotMetadata(
            slotId = save.slotId,
            saveName = save.saveName,
            savedAtTimestamp = save.updatedAt,
            nationCode = save.playerNationId,
            turnNumber = save.currentTurn,
            defconLevel = nation?.defconLevel ?: 4,
            treasuryBillions = money / 1_000_000_000.0,
            domesticStability = stability,
            phase = decodeExtras(save.sessionExtrasJson)?.phase ?: SessionPhase.CAMPAIGN
        )
    }

    fun hasSave(slotId: Int): Boolean = repository.hasSave(slotId)

    fun delete(slotId: Int) = repository.deleteSaveGame(slotId)

    private class Records(
        val save: SaveGameRecord,
        val nations: List<NationStateRecord>,
        val cabinet: List<CabinetMinisterRecord>,
        val tech: List<TechProgressRecord>
    )

    private fun buildRecords(slotId: Int, saveName: String, s: SessionSnapshot): Records {
        val now = System.currentTimeMillis()
        val turn = s.state.turn
        val save = SaveGameRecord(
            slotId = slotId,
            saveName = saveName,
            currentYear = TurnClock.year(turn),
            currentMonth = TurnClock.month(turn),
            currentTurn = turn,
            playerNationId = s.nationId,
            playerNationName = s.nationName,
            playerLeader = s.leaderName,
            ideology = s.ideology,
            eventFlags = s.eventFlags.sorted(),
            updatedAt = now,
            worldStateJson = JSONObject(WorldStateCodec.encode(s.worldState)).toString(),
            resolvedEventIdsJson = JSONArray(s.resolvedEventIds.sorted()).toString(),
            sessionExtrasJson = encodeExtras(s.extras)
        )
        val nation = StateSerialization.serializeSimulationState(
            slotId = slotId,
            state = s.state,
            nationId = s.nationId,
            nationName = s.nationName,
            leaderName = s.leaderName,
            ideology = s.ideology,
            defconLevel = DefconCalculator.of(s.state),
            isPlayer = true
        )
        val tech = TechProgressRecord(
            slotId = slotId,
            nationId = s.nationId,
            techTier = s.state.techTier,
            researchSlotsUnlocked = s.research.getMaxSlots(turn),
            activeProjectsJson = encodeProjects(s.activeProjects),
            unlockedTechsJson = JSONArray(s.completedProjectIds.sorted()).toString(),
            updatedAt = now
        )
        val cabinet = s.cabinet.orEmpty().map { m ->
            CabinetMinisterRecord(
                slotId = slotId,
                nationId = s.nationId,
                ministerId = m.ministryKey,
                name = m.ministerName,
                role = m.ministryTitle,
                loyalty = m.loyalty,
                personaSeed = m.personaSeed,
                updatedAt = now
            )
        }
        return Records(save, listOf(nation), cabinet, listOf(tech))
    }

    companion object {

        fun encodeExtras(e: SessionExtras): String {
            val policy = JSONObject()
                .put("defenseShare", e.policy.defenseShare)
                .put("infraShare", e.policy.infraShare)
                .put("rdShare", e.policy.rdShare)
                .put("socialShare", e.policy.socialShare)
                .put("targetDoctrine", e.policy.targetDoctrine.name)
                .put("oilImportTarget", e.policy.oilImportTarget)
                .put("steelImportTarget", e.policy.steelImportTarget)
                .put("recruitUnits", JSONObject(e.policy.recruitUnits))
                .put("disarmUnits", JSONObject(e.policy.disarmUnits))
            val war = e.warTarget?.let { w ->
                JSONObject()
                    .put("enemyCp", w.enemyCp)
                    .put("enemySupply", w.enemySupply)
                    .put("forcePeace", w.forcePeace)
                    .put("enemyDoctrine", w.enemyDoctrine.name)
                    .put("targetNationId", w.targetNationId ?: JSONObject.NULL)
            }
            val ops = JSONArray()
            for (op in e.covertOps) {
                ops.put(
                    JSONObject()
                        .put("opId", op.opId)
                        .put("targetCountry", op.targetCountry)
                        .put("opNameKo", op.opNameKo)
                        .put("opType", op.opType)
                        .put("tier", op.tier)
                        .put("progressPercent", op.progressPercent)
                        .put("remainingMonths", op.remainingMonths)
                        .put("monthlyCost", op.monthlyCost)
                        .put("successRate", op.successRate)
                        .put("detectionRisk", op.detectionRisk)
                        .put("blowbackSeverity", op.blowbackSeverity)
                        .put("description", op.description)
                )
            }
            val crisis = e.turnCrisis?.let { c ->
                JSONObject()
                    .put("turn", c.turn)
                    .put("eventId", c.eventId ?: JSONObject.NULL)
                    .put("resolvedChoiceId", c.resolvedChoiceId ?: JSONObject.NULL)
                    .apply { c.advisable?.let { put("advisable", JSONArray(it.sorted())) } }
                    .apply { if (c.excused.isNotEmpty()) put("excused", JSONArray(c.excused.sorted())) }
            }
            val scorecard = e.officialScorecard?.let { s ->
                JSONObject()
                    .put("totalScore", s.totalScore)
                    .put("grade", s.grade.name)
                    .put("title", s.title)
                    // Pairs keep the sub-score display order (JSONObject keys are unordered).
                    .put("subScores", JSONArray(s.subScores.map { (name, score) -> JSONArray().put(name).put(score) }))
            }
            val records = e.reignRecords?.let { r ->
                JSONObject()
                    .put("peakGdp", r.peakGdp)
                    .put("peakGdpTurn", r.peakGdpTurn)
                    .put("peaceStreak", r.peaceStreak)
                    .put("longestPeaceStreak", r.longestPeaceStreak)
                    .put("lowStabilityStreak", r.lowStabilityStreak)
                    .put("governmentChanges", JSONArray(r.governmentChanges.map { c ->
                        JSONObject().put("turn", c.turn).put("from", c.from.name).put("to", c.to.name)
                            .put("cause", c.cause.name).put("leader", c.leader)
                    }))
            }
            return JSONObject()
                .put("version", 3)
                .put("phase", e.phase.name)
                .put("officialScorecard", scorecard ?: JSONObject.NULL)
                .put("engineHistory", TurnStateCodec.encodeHistory(e.engineHistory))
                .put("turnCrisis", crisis ?: JSONObject.NULL)
                .put("pendingOrders", TurnStateCodec.encodeOrders(e.pendingOrders))
                .put("worldFeedback", e.worldFeedback?.let { JSONArray(it) } ?: JSONObject.NULL)
                .put("unOutcomes", TurnStateCodec.encodeOutcomes(e.unOutcomes))
                .put("warNotice", e.warNotice ?: JSONObject.NULL)
                .put("leaderNotice", e.leaderNotice ?: JSONObject.NULL)
                .put("difficulty", e.difficulty.name)
                .put("gameSeed", e.gameSeed)
                .put("policy", policy)
                .put("importsFollowDemand", e.importsFollowDemand)
                .apply { if (!e.budgetFollowsTarget) put("budgetFollowsTarget", false) }
                .put("warTarget", war ?: JSONObject.NULL)
                .apply {
                    e.stats?.let { st ->
                        put(
                            "stats",
                            JSONObject()
                                .put("directivesIssued", st.directivesIssued)
                                .put("crisesResolved", st.crisesResolved)
                                .put("blackSwansEncountered", st.blackSwansEncountered)
                                .put("turnsCompleted", st.turnsCompleted)
                        )
                    }
                }
                .put("covertOps", ops)
                .put("crashProgramActive", e.crashProgramActive)
                .put("commandProjectSequence", e.commandProjectSequence)
                .put("research", e.researchJson?.let { JSONObject(it) } ?: JSONObject.NULL)
                .put("eventLastResolved", JSONObject(e.eventLastResolved))
                .put("reignRecords", records ?: JSONObject.NULL)
                .put("directiveUses", JSONArray(e.directiveUses.map { JSONObject().put("turn", it.turn).put("category", it.category) }))
                .apply { if (e.regimeCrisisPending) put("regimeCrisisPending", true) }
                .apply { if (!e.narrative.isEmpty) put("narrative", NarrativeStoreCodec.encode(e.narrative)) }
                .apply { e.cast?.let { put("cast", CastCodec.encodeCast(it)) } }
                .apply { if (e.chronicle.isNotEmpty()) put("chronicle", CastCodec.encodeChronicle(e.chronicle)) }
                .apply { if (!e.aftermath.isEmpty) put("aftermath", AftermathCodec.encode(e.aftermath)) }
                .apply { e.desk?.let { put("desk", NarrativeDesk.encode(it)) } }
                .apply { e.deskShown?.let { put("deskShown", NarrativeDesk.encode(it)) } }
                .apply { if (!e.diplomacy.isEmpty) put("diplomacy", encodeDiplomacy(e.diplomacy)) }
                .apply { e.era?.let { put("era", EraChronicle.encode(it)) } }
                .toString()
        }

        private fun encodeDiplomacy(d: DiplomacyLog): JSONObject = JSONObject()
            .put("uses", JSONArray(d.uses.map { JSONObject().put("turn", it.turn).put("category", it.category) }))
            .apply {
                d.pendingReply?.let { r ->
                    put("reply", JSONObject().put("nation", r.nation.name).put("sender", r.sender).put("action", r.action).put("accepted", r.accepted == true))
                }
            }

        /** Absent → empty; a reply naming an unknown nation is dropped. */
        private fun decodeDiplomacy(o: JSONObject?): DiplomacyLog {
            if (o == null) return DiplomacyLog()
            val uses = o.optJSONArray("uses")?.let { a ->
                (0 until a.length()).map { i -> a.getJSONObject(i).let { DirectiveUse(it.getInt("turn"), it.getString("category")) } }
            }.orEmpty()
            val reply = o.optJSONObject("reply")?.let { r ->
                NationId.fromString(r.getString("nation"))?.let { LetterFact(it, r.getString("sender"), r.getString("action"), r.getBoolean("accepted")) }
            }
            return DiplomacyLog(uses, reply)
        }

        /**
         * Null when absent, not JSON or without a readable game seed: the caller falls back to fresh-campaign defaults.
         * Any other unreadable field falls back on its own and is named in [SessionExtras.damagedFields].
         */
        fun decodeExtras(json: String?): SessionExtras? {
            if (json.isNullOrBlank()) return null
            val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
            val gameSeed = runCatching { o.getLong("gameSeed") }.getOrNull() ?: return null
            val damaged = mutableListOf<String>()
            fun <T> field(name: String, default: T, decode: () -> T): T = runCatching(decode).getOrElse {
                damaged += name
                default
            }
            val stats = field<SessionStats?>("stats", null) {
                val st = o.getJSONObject("stats")
                SessionStats(
                    directivesIssued = st.getInt("directivesIssued"),
                    crisesResolved = st.getInt("crisesResolved"),
                    blackSwansEncountered = st.getInt("blackSwansEncountered"),
                    turnsCompleted = st.getInt("turnsCompleted")
                )
            }
            return SessionExtras(
                gameSeed = gameSeed,
                policy = field("policy", DefaultPolicy.BASE) { decodePolicy(o.getJSONObject("policy")) },
                warTarget = field("warTarget", null) {
                    o.optJSONObject("warTarget")?.let { w ->
                        WarTarget(
                            enemyCp = w.getDouble("enemyCp"),
                            enemySupply = w.getDouble("enemySupply"),
                            forcePeace = w.getBoolean("forcePeace"),
                            enemyDoctrine = TacticalDoctrine.valueOf(w.getString("enemyDoctrine")),
                            targetNationId = if (w.isNull("targetNationId")) null else w.getString("targetNationId")
                        )
                    }
                },
                stats = stats,
                covertOps = field("covertOps", emptyList()) { decodeCovertOps(o.getJSONArray("covertOps")) },
                crashProgramActive = field("crashProgramActive", false) { o.getBoolean("crashProgramActive") },
                commandProjectSequence = o.optInt("commandProjectSequence", 0),
                researchJson = field("research", null) { o.optJSONObject("research")?.toString() },
                phase = field("phase", SessionPhase.CAMPAIGN) { decodePhase(o, stats?.turnsCompleted ?: 0) },
                officialScorecard = field("officialScorecard", null) {
                    o.optJSONObject("officialScorecard")?.let { s ->
                        val subs = s.getJSONArray("subScores")
                        ScorecardResult(
                            totalScore = s.getDouble("totalScore"),
                            grade = HistoryGrade.valueOf(s.getString("grade")),
                            title = s.getString("title"),
                            subScores = (0 until subs.length()).associate { i ->
                                subs.getJSONArray(i).let { it.getString(0) to it.getDouble(1) }
                            }
                        )
                    }
                },
                engineHistory = field("engineHistory", emptyList()) { TurnStateCodec.decodeHistory(o.optJSONArray("engineHistory")) },
                turnCrisis = field("turnCrisis", null) {
                    o.optJSONObject("turnCrisis")?.let { c ->
                        TurnCrisis(
                            turn = c.getInt("turn"),
                            eventId = if (c.isNull("eventId")) null else c.getString("eventId"),
                            resolvedChoiceId = if (c.isNull("resolvedChoiceId")) null else c.getString("resolvedChoiceId"),
                            advisable = c.optJSONArray("advisable")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
                            excused = c.optJSONArray("excused")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }.orEmpty()
                        )
                    }
                },
                pendingOrders = field("pendingOrders", PlayerOrders()) { TurnStateCodec.decodeOrders(o.optJSONObject("pendingOrders")) },
                worldFeedback = field("worldFeedback", null) { o.optJSONArray("worldFeedback")?.let { a -> (0 until a.length()).map { a.getString(it) } } },
                unOutcomes = field("unOutcomes", emptyList()) { TurnStateCodec.decodeOutcomes(o.optJSONArray("unOutcomes")) },
                warNotice = field("warNotice", null) { if (o.isNull("warNotice")) null else o.getString("warNotice") },
                leaderNotice = field("leaderNotice", null) { if (o.isNull("leaderNotice")) null else o.getString("leaderNotice") },
                difficulty = Difficulty.parse(o.optString("difficulty")) ?: Difficulty.NORMAL,
                importsFollowDemand = o.optBoolean("importsFollowDemand", true),
                budgetFollowsTarget = o.optBoolean("budgetFollowsTarget", true),
                eventLastResolved = field("eventLastResolved", emptyMap()) { intMap(o.optJSONObject("eventLastResolved")) },
                reignRecords = field("reignRecords", null) { o.optJSONObject("reignRecords")?.let(::decodeReignRecords) },
                directiveUses = field("directiveUses", emptyList()) {
                    o.optJSONArray("directiveUses")?.let { a ->
                        (0 until a.length()).map { i -> a.getJSONObject(i).let { DirectiveUse(it.getInt("turn"), it.getString("category")) } }
                    }.orEmpty()
                },
                regimeCrisisPending = o.optBoolean("regimeCrisisPending", false),
                narrative = field("narrative", NarrativeStore.EMPTY) { NarrativeStoreCodec.decode(o.optJSONObject("narrative")) },
                cast = field("cast", null) { CastCodec.decodeCast(o.optJSONObject("cast")) },
                chronicle = field("chronicle", emptyList()) { CastCodec.decodeChronicle(o.optJSONArray("chronicle")) },
                aftermath = field("aftermath", AftermathState()) { AftermathCodec.decode(o.optJSONObject("aftermath")) },
                desk = field("desk", null) { o.optJSONObject("desk")?.let(NarrativeDesk::decode) },
                deskShown = field("deskShown", null) { o.optJSONObject("deskShown")?.let(NarrativeDesk::decode) },
                diplomacy = field("diplomacy", DiplomacyLog()) { decodeDiplomacy(o.optJSONObject("diplomacy")) },
                era = field("era", null) { o.optJSONObject("era")?.let(EraChronicle::decode) },
                damagedFields = damaged
            )
        }

        private fun decodePolicy(p: JSONObject): PolicyControls = PolicyControls(
            defenseShare = p.getDouble("defenseShare"),
            infraShare = p.getDouble("infraShare"),
            rdShare = p.getDouble("rdShare"),
            socialShare = p.getDouble("socialShare"),
            targetDoctrine = TacticalDoctrine.valueOf(p.getString("targetDoctrine")),
            oilImportTarget = p.getDouble("oilImportTarget"),
            steelImportTarget = p.getDouble("steelImportTarget"),
            recruitUnits = intMap(p.optJSONObject("recruitUnits")),
            disarmUnits = intMap(p.optJSONObject("disarmUnits"))
        )

        private fun decodeCovertOps(ops: JSONArray): List<ActiveCovertOpItem> = (0 until ops.length()).map { i ->
            val op = ops.getJSONObject(i)
            ActiveCovertOpItem(
                opId = op.getString("opId"),
                targetCountry = op.getString("targetCountry"),
                opNameKo = op.getString("opNameKo"),
                opType = op.getString("opType"),
                tier = op.getInt("tier"),
                progressPercent = op.getInt("progressPercent"),
                remainingMonths = op.getInt("remainingMonths"),
                monthlyCost = op.getDouble("monthlyCost"),
                successRate = op.getDouble("successRate"),
                detectionRisk = op.getDouble("detectionRisk"),
                blowbackSeverity = op.getString("blowbackSeverity"),
                description = op.getString("description")
            )
        }

        private fun decodeReignRecords(r: JSONObject): ReignRecords = ReignRecords(
            peakGdp = r.getDouble("peakGdp"),
            peakGdpTurn = r.getInt("peakGdpTurn"),
            peaceStreak = r.getInt("peaceStreak"),
            longestPeaceStreak = r.getInt("longestPeaceStreak"),
            governmentChanges = r.optJSONArray("governmentChanges")?.let { a ->
                (0 until a.length()).map { i ->
                    val c = a.getJSONObject(i)
                    GovernmentChange(
                        turn = c.getInt("turn"),
                        from = requireNotNull(Government.parse(c.getString("from"))),
                        to = requireNotNull(Government.parse(c.getString("to"))),
                        cause = requireNotNull(GovernmentChangeCause.parse(c.getString("cause"))),
                        leader = c.getString("leader")
                    )
                }
            }.orEmpty(),
            lowStabilityStreak = r.optInt("lowStabilityStreak", 0)
        )

        /** Pre-phase saves (extras v2) only stored `gameOver`: a finished 120th turn is CAMPAIGN_COMPLETE, earlier is ENDED. */
        private fun decodePhase(o: JSONObject, turnsCompleted: Int): SessionPhase = when {
            o.has("phase") -> SessionPhase.valueOf(o.getString("phase"))
            !o.optBoolean("gameOver", false) -> SessionPhase.CAMPAIGN
            turnsCompleted >= TurnClock.CAMPAIGN_TURNS -> SessionPhase.CAMPAIGN_COMPLETE
            else -> SessionPhase.ENDED
        }

        /** Null when absent, malformed or written by an unsupported codec version. */
        fun decodeWorld(json: String?): WorldState? {
            if (json.isNullOrBlank()) return null
            return runCatching { WorldStateCodec.decode(JSONObject(json).toMap()) }.getOrNull()
        }

        fun encodeProjects(projects: List<NationalProjectState>): String {
            val arr = JSONArray()
            for (p in projects) {
                arr.put(
                    JSONObject()
                        .put("projectId", p.projectId)
                        .put("projectName", p.projectName)
                        .put("durationMonths", p.durationMonths)
                        .put("remainingMonths", p.remainingMonths)
                        .put("monthlyCost", p.monthlyCost)
                        .put("requiredTechTier", p.requiredTechTier)
                        .put("progressPercent", p.progressPercent)
                )
            }
            return arr.toString()
        }

        fun decodeProjects(json: String?): List<NationalProjectState> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val obj = arr.getJSONObject(i)
                    NationalProjectState(
                        projectId = obj.getString("projectId"),
                        projectName = obj.optString("projectName", ""),
                        durationMonths = obj.optInt("durationMonths", 1),
                        remainingMonths = obj.optInt("remainingMonths", 1),
                        monthlyCost = obj.optDouble("monthlyCost", 0.0),
                        requiredTechTier = obj.optInt("requiredTechTier", 1),
                        progressPercent = obj.optInt("progressPercent", 0)
                    )
                }
            }.getOrDefault(emptyList())
        }

        private fun decodeStrings(json: String?): List<String> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { arr.getString(it) }
            }.getOrDefault(emptyList())
        }

        private fun intMap(obj: JSONObject?): Map<String, Int> =
            obj?.keySet()?.associateWith { obj.getInt(it) }.orEmpty()
    }
}
