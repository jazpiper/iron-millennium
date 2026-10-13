package com.ironmillennium.app.e2e

import com.ironmillennium.app.*
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.model.TurnNarrativeReport
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.persona.PersonaOrchestrator
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.PromptParts
import com.ironmillennium.core.ai.engine.TokenCounter
import com.ironmillennium.core.ai.pregen.Briefing
import com.ironmillennium.core.ai.pregen.Candidate
import com.ironmillennium.core.ai.pregen.MissReason
import com.ironmillennium.core.ai.prompt.WorldDigestMapper
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.engine.world.GravityBand
import com.ironmillennium.core.engine.world.NpcActionRecord
import com.ironmillennium.core.engine.world.WorldDigest
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.database.model.StateSerialization
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.CandidateAction
import com.ironmillennium.core.engine.world.DecisionSlot
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.agent.MajorNationAgent
import com.ironmillennium.core.engine.world.digest.WorldDigestAssembler
import com.ironmillennium.core.engine.world.gravity.DivergenceTracker
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchorRegistry
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity
import com.ironmillennium.core.engine.world.institution.InstitutionVoting
import com.ironmillennium.core.engine.world.institution.UnResolution
import com.ironmillennium.core.engine.world.intel.CovertOpsEngine
import com.ironmillennium.core.engine.world.intel.FogOfWarEngine
import com.ironmillennium.core.engine.world.intel.IntelField
import com.ironmillennium.core.engine.world.intel.KnowledgeLevel
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.script.MinorActorScript
import com.ironmillennium.core.ui.model.ActiveCovertOpItem
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Phase 3 E2E — Tier 1: Comprehensive Feature Coverage (Features 1..36)")
class Tier1Phase3FeatureCoverageTest {

    // =========================================================================
    // Domain 1: World AI & MajorNationAgent (Features 1, 2, 3)
    // =========================================================================
    @Test
    @DisplayName("F1 — 9 NPC Major Nations MajorNationAgent Instantiation & Threat Bounding")
    fun testMajorNationAgentsCompleteness() {
        val npcMajors = listOf(
            NationId.USA, NationId.CHN, NationId.RUS, NationId.JPN,
            NationId.DEU, NationId.GBR, NationId.FRA, NationId.IND, NationId.BRA
        )
        assertEquals(9, npcMajors.size, "Exactly 9 NPC major nations must be configured")

        for (nation in npcMajors) {
            val agent = MajorNationAgent(nation)
            assertEquals(nation, agent.nationId)
            val threat = agent.calculateThreat(
                target = NationId.PRK,
                msSelf = 1200.0,
                msTarget = 400.0,
                relation = 0.0,
                infamyTarget = 10.0,
                sameRegion = true,
                hasDefensePact = false
            )
            assertTrue(threat in 0.0..100.0, "Threat score must be bounded in [0, 100] for $nation")
        }
    }

    @Test
    @DisplayName("F2 — Leader Profile Matrix Completeness (2000-2009 Timeline Transitions)")
    fun testLeaderProfileMatrixCoverage() {
        val nations = listOf(NationId.USA, NationId.CHN, NationId.RUS, NationId.JPN, NationId.KOR)
        for (nation in nations) {
            val pStart = LeaderProfileCatalog.getProfile(nation, 1)
            val pMid = LeaderProfileCatalog.getProfile(nation, 60)
            val pEnd = LeaderProfileCatalog.getProfile(nation, 120)
            assertNotNull(pStart, "Profile for $nation at Turn 1 must exist")
            assertNotNull(pMid, "Profile for $nation at Turn 60 must exist")
            assertNotNull(pEnd, "Profile for $nation at Turn 120 must exist")
            assertTrue(pStart.personality.aggression in 0.0..1.0)
            assertTrue(pStart.personality.riskTolerance in 0.0..1.0)
        }
        val usaClinton = LeaderProfileCatalog.getProfile(NationId.USA, 5)
        val usaBush = LeaderProfileCatalog.getProfile(NationId.USA, 30)
        assertTrue(usaClinton.name.contains("클린턴"), "USA early turn must be Clinton")
        assertTrue(usaBush.name.contains("부시"), "USA mid turn must be Bush")
    }

    @Test
    @DisplayName("F3 — 5 Decision Slots Allocation & Utility Scoring")
    fun testDecisionSlotsScoring() {
        val usaAgent = MajorNationAgent(NationId.USA)
        val candidateActions = listOf(
            CandidateAction(ActionKey.SANCTIONS_TARGETED, NationId.PRK, DecisionSlot.DIPLOMACY),
            CandidateAction(ActionKey.ECONOMIC_AID, NationId.KOR, DecisionSlot.BUDGET),
            CandidateAction(ActionKey.DEFENSE_PACT, NationId.GBR, DecisionSlot.POSTURE),
            CandidateAction(ActionKey.SIGINT_INTERCEPT, NationId.RUS, DecisionSlot.COVERT),
            CandidateAction(ActionKey.JOINT_STATEMENT, NationId.JPN, DecisionSlot.REACTION)
        )
        val profile = LeaderProfileCatalog.getProfile(NationId.USA, 20)
        val rng = DeterministicRng(100L)
        for (action in candidateActions) {
            val scored = usaAgent.scoreAction(
                action = action,
                turn = 20,
                profile = profile,
                relationWithTarget = 50.0,
                threatFromTarget = 30.0,
                regionalGravity = 0.85,
                activeAnchors = emptyList(),
                rng = rng
            )
            assertNotNull(scored)
            assertEquals(action, scored.action)
            assertTrue(scored.utility.isFinite(), "Utility score must be finite")
        }
    }

    // =========================================================================
    // Domain 2: Minor Actors, Divergence & Gravity (Features 4, 5, 6)
    // =========================================================================
    @Test
    @DisplayName("F4 — 6 Scripted Minor Flashpoints State Machines")
    fun testMinorActorsStateMachines() {
        val initialStates = MinorActorScript.createInitialStates()
        assertEquals(6, initialStates.size, "Exactly 6 minor actors must exist")

        val prkState = initialStates[NationId.PRK]
        assertNotNull(prkState)
        assertEquals("ENGAGEMENT", prkState?.currentState)

        val candidateActions = MinorActorScript.getCandidateActions(prkState!!, turn = 1)
        assertTrue(candidateActions.isNotEmpty(), "Candidate actions must not be empty")

        val transitioned = MinorActorScript.evaluateTransition(
            actorState = prkState,
            turn = 37,
            bilateralRelations = mapOf((NationId.USA to NationId.PRK) to -75.0),
            hasAidSuspended = true,
            sanctionsActive = true
        )
        assertEquals("BRINKMANSHIP", transitioned.currentState, "PRK must transition to BRINKMANSHIP when aid is suspended")
    }

    @Test
    @DisplayName("F5 & F6 — Divergence Tracker & Historical Gravity G Calculation")
    fun testDivergenceTrackerAndGravity() {
        val anchors = HistoricalAnchorRegistry.CANONICAL_ANCHORS
        assertTrue(anchors.isNotEmpty(), "Historical anchors must exist")

        val currentRelations = mapOf((NationId.USA to NationId.RUS) to 45.0)
        val currentGdp = mapOf(NationId.USA to 10_250_000_000_000.0)
        val activeLeaders = mapOf(NationId.USA to "빌 클린턴")

        val div = DivergenceTracker.calculateGlobalDivergence(
            turn = 1,
            currentRelations = currentRelations,
            currentGdp = currentGdp,
            anchors = anchors,
            activeLeaders = activeLeaders
        )
        assertTrue(div in 0.0..1.0, "Global divergence must be in [0.0, 1.0]")

        val rawGravity = HistoricalGravity.computeRawGravity(div)
        assertTrue(rawGravity in 0.10..1.00, "Historical gravity must be in [0.10, 1.00]")

        val dampedGravity = HistoricalGravity.applyMonotonicDamping(rawGravity, previousGravity = 0.95)
        assertTrue(dampedGravity in 0.10..1.00, "Damped gravity must remain in [0.10, 1.00]")
    }

    // =========================================================================
    // Domain 3: Covert Ops & Counter-Intel (Features 7, 8)
    // =========================================================================
    @Test
    @DisplayName("F7 & F8 — 5-Tier Covert Ops Engine & Fog of War Knowledge Levels")
    fun testCovertOpsAndFogOfWar() {
        for (tier in 1..5) {
            val netCap = CovertOpsEngine.getNetworkCap(tier)
            val opsCap = CovertOpsEngine.getConcurrentOpsCap(tier)
            assertTrue(netCap in 40..100, "Network cap must be between 40 and 100")
            assertTrue(opsCap in 1..5, "Concurrent ops cap must be between 1 and 5")
        }

        val ci = CovertOpsEngine.calculateTargetCi(
            targetTier = 3,
            isAuthoritarian = true,
            isClosedState = false,
            isSweepActive = true,
            adaptScore = 0.50
        )
        assertEquals(5.0, ci, 0.001, "Target CI must incorporate regime and sweep bonuses")

        val scoreLow = FogOfWarEngine.calculateKnowledgeScore(
            observerTier = 1,
            networkPoints = 10,
            hasEmbassy = false,
            field = IntelField.NUCLEAR_STAGE
        )
        val levelLow = FogOfWarEngine.getKnowledgeLevel(scoreLow)
        assertTrue(levelLow == KnowledgeLevel.K0 || levelLow == KnowledgeLevel.K1)

        val scoreHigh = FogOfWarEngine.calculateKnowledgeScore(
            observerTier = 5,
            networkPoints = 90,
            hasEmbassy = true,
            field = IntelField.MILITARY_DIVISIONS
        )
        val levelHigh = FogOfWarEngine.getKnowledgeLevel(scoreHigh)
        assertTrue(levelHigh == KnowledgeLevel.K3 || levelHigh == KnowledgeLevel.K4)
    }

    // =========================================================================
    // Domain 4: UNSC Voting & SLM Digest (Features 9, 10, 11)
    // =========================================================================
    @Test
    @DisplayName("F9 & F10 & F11 — UNSC Resolution Voting & SLM WorldDigest Assembly")
    fun testUnscVotingAndWorldDigest() {
        val res = UnResolution(
            id = "RES_001",
            title = "Test Sanctions",
            sponsor = NationId.USA,
            target = NationId.PRK
        )
        val outcome = InstitutionVoting.voteUnsc(res, turn = 15, relations = emptyMap())
        assertNotNull(outcome)
        assertTrue(outcome.vetoedBy.isEmpty() || !outcome.passed)

        val records = listOf(
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.USA,
                actionKey = ActionKey.ECONOMIC_AID,
                visibility = com.ironmillennium.core.engine.world.Visibility.PUBLIC,
                magnitude = 2
            ),
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.RUS,
                actionKey = ActionKey.SECRET_BARGAIN,
                visibility = com.ironmillennium.core.engine.world.Visibility.SECRET,
                magnitude = 3
            )
        )
        val digest = WorldDigestAssembler.assemble(
            turn = 5,
            observerNation = NationId.KOR,
            candidateRecords = records,
            globalGravity = 0.90
        )
        assertEquals(1, digest.records.size, "Firewall must drop unintercepted SECRET records")
        assertEquals("USA", digest.records[0].actor)

        val summary = WorldDigestAssembler.formatCompactPrompt(digest)
        assertTrue(summary.contains("[WORLD]"), "Summary must contain [WORLD] header")
        assertFalse(summary.contains("SECRET_BARGAIN"), "Summary must NOT expose secret actions")
    }

    // =========================================================================
    // Domain 5: Speculative Pre-Gen Queue & Retrieval (Features 12, 13, 14)
    // =========================================================================
    @Test
    @DisplayName("F12 & F13 & F14 — Speculative Pre-Gen Queue Enqueue, 0ms Retrieval & Invalidation")
    fun testSpeculativePreGenQueue() {
        val gm = AiGameMaster(MockLlmEngine())
        try {
            val decisionA = Candidate("choice_a", PromptParts("stable", "Prompt for Choice A"))
            val decisionB = Candidate("choice_b", PromptParts("stable", "Prompt for Choice B"))

            val enqueued = gm.speculate(turn = 10, candidates = listOf(decisionA, decisionB))
            assertEquals(listOf("choice_a", "choice_b"), enqueued.accepted)

            // acquire never blocks: poll until the background worker has cached choice A (bounded by 2 s).
            val deadline = System.currentTimeMillis() + 2_000L
            var briefing = gm.briefing(10, decisionA)
            while (briefing !is Briefing.Generated && System.currentTimeMillis() < deadline) {
                Thread.sleep(10)
                briefing = gm.briefing(10, decisionA)
            }
            assertTrue(briefing is Briefing.Generated, "Speculated choice must be retrievable as a generated briefing")
            assertTrue(briefing.report.worldNews.isNotBlank())

            gm.preGenQueue.invalidate()
            val fallback = gm.briefing(10, decisionA)
            assertTrue(fallback is Briefing.Fallback, "Invalidated entry must return fallback")
            assertEquals(MissReason.STALE, (fallback as Briefing.Fallback).reason)
            assertTrue(fallback.report.worldNews.isNotBlank())
        } finally {
            gm.close()
        }
    }

    // =========================================================================
    // Domain 6: Dynamic Persona Orchestrator (Features 15, 16)
    // =========================================================================
    @Test
    @DisplayName("F15 & F16 — Persona Weighting & Solemn Chronicler Override")
    fun testPersonaOrchestrator() {
        val warMetrics = PersonaMetrics(tensionIndex = 95.0, isAtWar = true, defcon = 2)
        val warWeights = PersonaOrchestrator.calculateWeights(warMetrics)
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, warWeights.winningPersona)
        assertTrue(warWeights.hawk > warWeights.dove)

        val debtMetrics = PersonaMetrics(tensionIndex = 20.0, debtToGdpRatio = 1.30, isAtWar = false, defcon = 4)
        val debtWeights = PersonaOrchestrator.calculateWeights(debtMetrics)
        assertEquals(AiPersona.SATIRICAL_CYNIC, debtWeights.winningPersona)

        val disasterMetrics = PersonaMetrics(hasDisaster = true)
        val disasterWeights = PersonaOrchestrator.calculateWeights(disasterMetrics)
        assertEquals(AiPersona.SOLEMN_CHRONICLER, disasterWeights.winningPersona)
        assertEquals(0.0, disasterWeights.hawk)
        assertEquals(0.0, disasterWeights.cynic)
    }

    // =========================================================================
    // Domain 7: System Prompt Builder & Pruning (Features 17, 18)
    // =========================================================================
    @Test
    @DisplayName("F17 & F18 — System Prompt Builder Token Estimation & 4-Stage Pruning Cascade")
    fun testSystemPromptBuilderPruning() {
        val snapshot = PromptStateSnapshot(
            turnNumber = 40,
            nationId = "KOR",
            leaderName = "김대중",
            lastPlayerOrder = "남북 합의문 비준 및 대미 경제협력 강화"
        )
        val digest = WorldDigest(
            turn = 40,
            records = listOf(
                NpcActionRecord(actor = "USA", actionType = "DEFENSE_PACT", target = "JPN", magnitude = 3),
                NpcActionRecord(actor = "CHN", actionType = "JOINT_EXERCISE", target = "RUS", magnitude = 2)
            ),
            gravityBand = GravityBand.HISTORICAL
        )
        val built = SystemPromptBuilder.build(
            snapshot, WorldDigestMapper.toPromptWorld(digest), AiPersona.SATIRICAL_CYNIC, TokenCounter.HEURISTIC
        )
        assertTrue(built.parts.dynamicSuffix.contains("USA"), "World digest records must reach the prompt")
        val tokenCount = TokenCounter.HEURISTIC.count(built.parts.stablePrefix) + TokenCounter.HEURISTIC.count(built.parts.dynamicSuffix)
        assertEquals(built.tokens, tokenCount)
        assertFalse(built.overBudget)
        assertTrue(tokenCount < 400, "Final system prompt must strictly stay below 400 tokens (actual: $tokenCount)")
    }

    // =========================================================================
    // Domain 8: Multi-Slot Persistence & State Serialization (Features 19, 20, 21)
    // =========================================================================
    @Test
    @DisplayName("F19 & F20 & F21 — Multi-Slot Save/Load API (Slots 0..10) & State Serialization")
    fun testMultiSlotPersistenceAndSerialization() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        // startSession no longer writes an autosave (an existing one must stay loadable); the first commit does.
        assertTrue(controller.listSaveSlots().isEmpty(), "startSession must not write the autosave slot")
        controller.advanceTurn()
        val initialSlots = controller.listSaveSlots()
        assertEquals(1, initialSlots.size, "First turn commit must create autosave slot 0")
        assertEquals(0, initialSlots[0].slotId)

        for (slot in 1..10) {
            val ok = controller.saveSession(slotId = slot, saveName = "E2E-ManualSave$slot")
            assertTrue(ok, "Manual save to slot $slot must succeed")
        }

        val slotsAfterSave = controller.listSaveSlots()
        assertEquals(11, slotsAfterSave.size, "Must list all 11 slots (0..10)")
        val slot1 = slotsAfterSave.first { it.slotId == 1 }
        assertEquals("E2E-ManualSave1", slot1.saveName)
        assertEquals(2, slot1.turnNumber)

        val simState = controller.engine.state
        val record = StateSerialization.serializeSimulationState(
            slotId = 1,
            state = simState,
            nationId = "KOR",
            nationName = "대한민국",
            leaderName = "김대중",
            ideology = "민주주의",
            defconLevel = 4
        )
        assertNotNull(record)
        assertEquals(1, record.slotId)
        assertEquals("KOR", record.nationId)
    }

    // =========================================================================
    // Domain 9: Situation Room Terminal Views (Features 22, 23, 24, 25)
    // =========================================================================
    @Test
    @DisplayName("F22 & F23 & F24 & F25 — Terminal Views Rendering Completeness")
    fun testTerminalViewsRendering() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)

        val dipState = controller.diplomacyState()
        val dipRender = renderer.renderDiplomacyMatrix(dipState)
        assertTrue(dipRender.contains("외교") || dipRender.contains("DIPLOMACY") || dipRender.contains("USA"))

        val covertState = controller.covertOpsState()
        val covertRender = renderer.renderCovertOpsBoard(covertState)
        assertTrue(covertRender.contains("공작") || covertRender.contains("COVERT") || covertRender.contains("PRK"))

        val techState = controller.techTreeState()
        val techRender = renderer.renderTechTree(techState)
        assertTrue(techRender.contains("기술") || techRender.contains("TECH") || techRender.contains("TIER"))

        val saveSlots = controller.listSaveSlots()
        val savesRender = renderer.renderSaveSlots(saveSlots)
        assertTrue(savesRender.contains("SLOT") || savesRender.contains("AUTOSAVE") || savesRender.contains("저장"))
    }

    // =========================================================================
    // Domain 10: Interactive CLI Command Dispatch (Features 26..33)
    // =========================================================================
    @Test
    @DisplayName("F26..F33 — Interactive Situation Room CLI Command Parsers")
    fun testCliCommandsDispatch() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        val saveResult = handleSaveCommand(controller, "2 AutomatedTestSave")
        assertTrue(saveResult, "CLI save command must execute successfully")

        val loadResult = handleLoadCommand(controller, "2")
        assertTrue(loadResult, "CLI load command must reload saved slot")

        val crashOn = handleCrashCommand(controller, "on")
        assertTrue(crashOn, "crash on must activate crash program")
        val crashOff = handleCrashCommand(controller, "off")
        assertFalse(crashOff, "crash off must deactivate crash program")

        controller.navigateTo(WarRoomScreenView.DIPLOMACY)
        assertEquals(WarRoomScreenView.DIPLOMACY, controller.sessionState.value.activeView)
        controller.navigateTo(WarRoomScreenView.COVERT_OPS)
        assertEquals(WarRoomScreenView.COVERT_OPS, controller.sessionState.value.activeView)
        controller.navigateTo(WarRoomScreenView.TECH_TREE)
        assertEquals(WarRoomScreenView.TECH_TREE, controller.sessionState.value.activeView)
        controller.navigateTo(WarRoomScreenView.SAVE_SLOTS)
        assertEquals(WarRoomScreenView.SAVE_SLOTS, controller.sessionState.value.activeView)
    }

    // =========================================================================
    // Domain 11: E2E Turn Progression & Balance Verification (Features 34, 35, 36)
    // =========================================================================
    @Test
    @DisplayName("F34 & F35 & F36 — Turn Engine Progression & Macroeconomic Invariant Sanity")
    fun testTurnProgressionAndMacroeconomicSanity() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        val initialTurn = controller.engine.state.turn
        assertEquals(1, initialTurn)

        controller.advanceTurn()
        assertEquals(2, controller.engine.state.turn)
        assertTrue(controller.engine.state.gdp > 0.0, "GDP must remain positive [A1]")
        assertFalse(controller.engine.state.gdp.isNaN(), "GDP must not be NaN [A2]")

        controller.advanceTurn()
        assertEquals(3, controller.engine.state.turn)
        assertTrue(controller.engine.state.stability in 0.0..100.0, "Stability must remain bounded [A8]")
    }
}
