package com.ironmillennium.core.engine.e2e

import com.ironmillennium.core.engine.world.*
import com.ironmillennium.core.engine.world.agent.*
import com.ironmillennium.core.engine.world.diplomacy.*
import com.ironmillennium.core.engine.world.digest.WorldDigestAssembler
import com.ironmillennium.core.engine.world.gravity.DivergenceTracker
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchor
import com.ironmillennium.core.engine.world.gravity.HistoricalAnchorRegistry
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity
import com.ironmillennium.core.engine.world.institution.*
import com.ironmillennium.core.engine.world.intel.*
import com.ironmillennium.core.engine.world.math.DeterministicRng
import com.ironmillennium.core.engine.world.script.MinorActionCandidate
import com.ironmillennium.core.engine.world.script.MinorActorScript
import com.ironmillennium.core.engine.world.script.MinorActorState
import com.ironmillennium.core.engine.world.script.NuclearStage
import com.ironmillennium.core.engine.world.state.WorldState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("World AI & Phase 6 Engine Pipeline E2E Test Suite (Features 1-11)")
class WorldAiE2ETest {

    // -------------------------------------------------------------------------
    // Feature 1: 9-Nation MajorNationAgent & Utility Decision Engine
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F1.1 — 9 NPC Major Nations Autonomous Agent Instantiation & Threat Bounding")
    fun testMajorNationAgentThreatCalculation() {
        val npcMajors = listOf(
            NationId.USA, NationId.CHN, NationId.RUS, NationId.JPN,
            NationId.DEU, NationId.GBR, NationId.FRA, NationId.IND, NationId.BRA
        )
        assertEquals(9, npcMajors.size, "Must evaluate exactly 9 NPC major nations")

        for (nation in npcMajors) {
            val agent = MajorNationAgent(nation)
            assertEquals(nation, agent.nationId)

            // Threat calculation with various parameters
            val threatPeace = agent.calculateThreat(
                target = NationId.PRK,
                msSelf = 1000.0,
                msTarget = 300.0,
                relation = 20.0,
                infamyTarget = 0.0,
                sameRegion = true,
                hasDefensePact = false
            )
            assertTrue(threatPeace in 0.0..100.0, "Threat score must be bounded in [0, 100]")

            // Hostile relations increase threat
            val threatHostile = agent.calculateThreat(
                target = NationId.PRK,
                msSelf = 1000.0,
                msTarget = 300.0,
                relation = -80.0,
                infamyTarget = 50.0,
                sameRegion = true,
                hasDefensePact = false
            )
            assertTrue(threatHostile > threatPeace, "Hostile relation and infamy must increase threat")

            // Defense pact reduces threat
            val threatWithPact = agent.calculateThreat(
                target = NationId.PRK,
                msSelf = 1000.0,
                msTarget = 300.0,
                relation = 20.0,
                infamyTarget = 0.0,
                sameRegion = true,
                hasDefensePact = true
            )
            assertTrue(threatWithPact <= threatPeace, "Defense pact must reduce threat")
        }
    }

    @Test
    @DisplayName("F1.2 — MajorNationAgent Aggression Scoring & War Gate Suppression for Nuclear States")
    fun testMajorNationAgentAggressionAndWarGate() {
        val usaAgent = MajorNationAgent(NationId.USA)
        val profile = LeaderProfileCatalog.getProfile(NationId.USA, 15) // Bush Jr.
        assertTrue(profile.personality.aggression > 0.6, "Bush Jr must have high aggression")

        val aggressionLowThreat = usaAgent.calculateAggression(
            target = NationId.RUS,
            aggressionA = profile.personality.aggression,
            msSelf = 1500.0,
            msTarget = 800.0,
            relation = 30.0,
            grievance = 0.0,
            hasGoalConflict = false,
            peaceHazard = 0.0
        )
        val aggressionHighGrievance = usaAgent.calculateAggression(
            target = NationId.RUS,
            aggressionA = profile.personality.aggression,
            msSelf = 1500.0,
            msTarget = 800.0,
            relation = -70.0,
            grievance = 60.0,
            hasGoalConflict = true,
            peaceHazard = 15.0
        )
        assertTrue(aggressionHighGrievance > aggressionLowThreat, "Grievances and goal conflict must surge aggression")

        // War Gate Evaluation: Nuclear power penalty (-2.5) strictly suppresses direct major-power war
        val rng = DeterministicRng(12345L)
        val warDecisionOnRussia = usaAgent.evaluateWarGate(
            target = NationId.RUS,
            turn = 15,
            profile = profile,
            relation = -75.0,
            consecutiveCrisisTurns = 3,
            isTargetNuclearArmed = true, // Russia is nuclear armed
            aggression = 0.85,
            rng = rng
        )
        assertFalse(warDecisionOnRussia, "War Gate must reject declaration of war against nuclear-armed Russia")

        // Against non-nuclear minor actor with extreme aggression and active anchor, war can be declared
        val warDecisionOnNonNuke = usaAgent.evaluateWarGate(
            target = NationId.IRQ,
            turn = 38, // Historical Iraq invasion window
            profile = profile,
            relation = -85.0,
            consecutiveCrisisTurns = 4,
            isTargetNuclearArmed = false,
            aggression = 0.95,
            rng = rng
        )
        assertTrue(warDecisionOnNonNuke, "War Gate permits action against non-nuclear state with extreme aggression")
    }

    // -------------------------------------------------------------------------
    // Feature 2: Leader Profile Matrix (2000–2009 Historical Timeline)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F2.1 — 10 Nations Historical Leader Transitions & Timeline Validation")
    fun testLeaderProfileMatrixCompleteness() {
        // USA: Clinton (T1-12) -> Bush (T13-108) -> Obama (T109-120)
        val usaT1 = LeaderProfileCatalog.getProfile(NationId.USA, 1)
        val usaT20 = LeaderProfileCatalog.getProfile(NationId.USA, 20)
        val usaT110 = LeaderProfileCatalog.getProfile(NationId.USA, 110)
        assertTrue(usaT1.name.contains("클린턴"), "USA T1 must be Bill Clinton")
        assertTrue(usaT20.name.contains("부시"), "USA T20 must be George W. Bush")
        assertTrue(usaT110.name.contains("오바마"), "USA T110 must be Barack Obama")

        // CHN: Jiang Zemin (T1-34) -> Hu Jintao (T35-120)
        val chnT10 = LeaderProfileCatalog.getProfile(NationId.CHN, 10)
        val chnT40 = LeaderProfileCatalog.getProfile(NationId.CHN, 40)
        assertTrue(chnT10.name.contains("장쩌민"), "CHN T10 must be Jiang Zemin")
        assertTrue(chnT40.name.contains("후진타오"), "CHN T40 must be Hu Jintao")

        // RUS: Putin (T1-100) -> Medvedev (T101-120)
        val rusT50 = LeaderProfileCatalog.getProfile(NationId.RUS, 50)
        val rusT110 = LeaderProfileCatalog.getProfile(NationId.RUS, 110)
        assertTrue(rusT50.name.contains("푸틴"), "RUS T50 must be Vladimir Putin")
        assertTrue(rusT110.name.contains("메드베데프"), "RUS T110 must be Dmitry Medvedev")

        // KOR: Kim Dae-jung (T1-37) -> Roh Moo-hyun (T38-97) -> Lee Myung-bak (T98-120)
        val korT10 = LeaderProfileCatalog.getProfile(NationId.KOR, 10)
        val korT50 = LeaderProfileCatalog.getProfile(NationId.KOR, 50)
        val korT105 = LeaderProfileCatalog.getProfile(NationId.KOR, 105)
        assertTrue(korT10.name.contains("김대중"), "KOR T10 must be Kim Dae-jung")
        assertTrue(korT50.name.contains("노무현"), "KOR T50 must be Roh Moo-hyun")
        assertTrue(korT105.name.contains("이명박"), "KOR T105 must be Lee Myung-bak")

        // 7D personality vector normalized properties across all profiles
        for (p in LeaderProfileCatalog.PROFILES) {
            val v = p.personality
            assertTrue(v.aggression in 0.0..1.0, "${p.name} aggression must be in [0, 1]")
            assertTrue(v.riskTolerance in 0.0..1.0, "${p.name} riskTolerance must be in [0, 1]")
            assertTrue(v.multilateralism in 0.0..1.0, "${p.name} multilateralism must be in [0, 1]")
            assertTrue(v.econPriority in 0.0..1.0, "${p.name} econPriority must be in [0, 1]")
            assertTrue(v.treatyFidelity in 0.0..1.0, "${p.name} treatyFidelity must be in [0, 1]")
            assertTrue(v.opportunism in 0.0..1.0, "${p.name} opportunism must be in [0, 1]")
            assertTrue(v.prestige in 0.0..1.0, "${p.name} prestige must be in [0, 1]")
            assertTrue(p.goals.isNotEmpty(), "${p.name} must possess strategic goals")
            assertTrue(p.personaSeed.startsWith("[SEED:"), "${p.name} must have a valid persona seed")
        }
    }

    // -------------------------------------------------------------------------
    // Feature 3: 5 Decision Slots Pipeline
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F3.1 — 5 Decision Slots Populated in Phase 6b Cycle")
    fun testFiveDecisionSlotsCycle() {
        val usaAgent = MajorNationAgent(NationId.USA)
        val profile = LeaderProfileCatalog.getProfile(NationId.USA, 20)
        val rng = DeterministicRng(9999L)

        // Slot 1: Reaction
        val reactionAction = CandidateAction(ActionKey.EXPEL_DIPLOMATS, target = NationId.PRK)
        val reactionScore = usaAgent.scoreAction(
            action = reactionAction,
            turn = 20,
            profile = profile,
            relationWithTarget = -60.0,
            threatFromTarget = 70.0,
            regionalGravity = 0.85,
            activeAnchors = emptyList(),
            grievance = 50.0,
            rng = rng
        )
        assertNotNull(reactionScore)
        assertTrue(reactionScore.score > 0.0)

        // Slot 2: Budget Smoothing (1st order lag)
        val blendedDefense = usaAgent.calculateBlendedDefenseShare(
            historicalTarget = 0.35,
            modelTarget = 0.45,
            gravity = 0.80,
            previousShare = 0.32
        )
        assertTrue(blendedDefense in 0.05..0.65, "Defense share must be bounded in [0.05, 0.65]")
        assertTrue(blendedDefense > 0.32, "Target higher than previous must smooth upwards")

        // Slot 3: Theater Posture Evaluation
        val postureLow = usaAgent.determineTheaterPosture(threat = 30.0, isAtWar = false)
        val postureAlert = usaAgent.determineTheaterPosture(threat = 65.0, isAtWar = false)
        val postureMob = usaAgent.determineTheaterPosture(threat = 85.0, isAtWar = false)
        val postureWar = usaAgent.determineTheaterPosture(threat = 50.0, isAtWar = true)

        assertEquals(ActionKey.POSTURE_PEACE, postureLow)
        assertEquals(ActionKey.POSTURE_ALERT, postureAlert)
        assertEquals(ActionKey.POSTURE_MOBILIZED, postureMob)
        assertEquals(ActionKey.POSTURE_WAR, postureWar)
    }

    // -------------------------------------------------------------------------
    // Feature 4: 6 Scripted Minor Actors & State Machines
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F4.1 — 6 Scripted Minor Actors Initial States & PRK State Machine Transitions")
    fun testScriptedMinorActorsStateMachines() {
        val initialStates = MinorActorScript.createInitialStates()
        assertEquals(6, initialStates.size, "Must have exactly 6 scripted minor actors")

        val prk = initialStates[NationId.PRK]
        assertNotNull(prk)
        assertEquals("ENGAGEMENT", prk!!.currentState)
        assertEquals(NuclearStage.SUSPECTED, prk.nuclearStatus)

        // Aid suspension & relations drop triggers transition to BRINKMANSHIP
        val rels = mapOf(
            (NationId.USA to NationId.PRK) to -60.0,
            (NationId.KOR to NationId.PRK) to -40.0
        )
        val prkBrinkmanship = MinorActorScript.evaluateTransition(
            actorState = prk,
            turn = 35,
            bilateralRelations = rels,
            hasAidSuspended = true,
            sanctionsActive = true
        )
        assertEquals("BRINKMANSHIP", prkBrinkmanship.currentState)

        // Check Action Candidates Pool
        val candidates = MinorActorScript.getCandidateActions(prkBrinkmanship, turn = 36)
        assertTrue(candidates.isNotEmpty(), "Must return action candidates for BRINKMANSHIP")
        assertTrue(candidates.any { it.actionId == "PRK_REACTOR_RESTART" })
        assertTrue(candidates.any { it.actionId == "PRK_MISSILE_TEST" })

        // Check Gravity Biasing
        val rng = DeterministicRng(4444L)
        val selected = MinorActorScript.selectAction(candidates, regionalGravity = 0.90, rng = rng)
        assertNotNull(selected)
    }

    // -------------------------------------------------------------------------
    // Feature 5: Divergence Tracker & Regional Clustered Indices
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F5.1 — Global & Regional Divergence Index Clamping and Anchor Tracking")
    fun testDivergenceTracker() {
        val anchors = HistoricalAnchorRegistry.CANONICAL_ANCHORS
        assertTrue(anchors.size >= 11, "Must contain at least 11 canonical historical anchors")

        // Low divergence at turn 1 with canonical relations
        val relationsTurn1 = mapOf(
            (NationId.USA to NationId.RUS) to 45.0,
            (NationId.USA to NationId.CHN) to 30.0,
            (NationId.USA to NationId.GBR) to 85.0
        )
        val gdpTurn1 = mapOf(
            NationId.USA to 10_250_000_000_000.0,
            NationId.JPN to 4_880_000_000_000.0
        )
        val activeLeadersTurn1 = mapOf(
            NationId.USA to "빌 클린턴 (Bill Clinton)",
            NationId.CHN to "장쩌민 (Jiang Zemin)"
        )

        val divGlobal = DivergenceTracker.calculateGlobalDivergence(
            turn = 1,
            currentRelations = relationsTurn1,
            currentGdp = gdpTurn1,
            anchors = anchors,
            activeLeaders = activeLeadersTurn1
        )
        assertTrue(divGlobal in 0.0..1.0, "Global divergence must be clamped in [0, 1]")
        assertTrue(divGlobal < 0.25, "Turn 1 divergence should be minimal (~0.05..0.20)")

        // Regional divergence clustered for East Asia
        val divEastAsia = DivergenceTracker.calculateRegionalDivergence(
            region = Region.EAST_ASIA,
            globalDivergence = divGlobal,
            turn = 1,
            currentRelations = relationsTurn1,
            anchors = anchors
        )
        assertTrue(divEastAsia in 0.0..1.0, "Regional divergence must be in [0, 1]")
    }

    // -------------------------------------------------------------------------
    // Feature 6: Historical Gravity Coefficient G & Damping
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F6.1 — Historical Gravity Coefficient Exponential Decay & Monotonic Damping")
    fun testHistoricalGravityCalculation() {
        // At D = 0.0, G should approach G_MAX (1.00)
        val gZero = HistoricalGravity.computeRawGravity(0.0)
        assertEquals(1.00, gZero, 0.001)

        // At D = 1.0, G should approach G_FLOOR (0.10)
        val gOne = HistoricalGravity.computeRawGravity(1.0)
        assertEquals(0.10 + 0.90 * kotlin.math.exp(-3.0), gOne, 0.01)
        assertTrue(gOne >= HistoricalGravity.G_FLOOR, "G must never drop below G_FLOOR (0.10)")

        // Monotonic damping: drops are immediate, recovery is capped at +0.02 per month
        val dropped = HistoricalGravity.applyMonotonicDamping(rawGravity = 0.30, previousGravity = 0.90)
        assertEquals(0.30, dropped, 0.001, "Gravity drop must take effect immediately")

        val recovered = HistoricalGravity.applyMonotonicDamping(rawGravity = 0.80, previousGravity = 0.30)
        assertEquals(0.32, recovered, 0.001, "Gravity recovery must be capped at +0.02 per month")

        // Gravity Bands
        assertEquals(GravityBand.HISTORICAL, HistoricalGravity.getGravityBand(0.75))
        assertEquals(GravityBand.DRIFTING, HistoricalGravity.getGravityBand(0.45))
        assertEquals(GravityBand.DIVERGED, HistoricalGravity.getGravityBand(0.20))
    }

    // -------------------------------------------------------------------------
    // Feature 7: 5-Tier Covert Operations Engine
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F7.1 — Covert Operations 5 Tiers, Network Caps, Success & Blowback Resolution")
    fun testCovertOpsEngineResolution() {
        // Initial Tiers check
        assertEquals(5, CovertOpsEngine.INITIAL_TIERS[NationId.USA])
        assertEquals(4, CovertOpsEngine.INITIAL_TIERS[NationId.RUS])
        assertEquals(1, CovertOpsEngine.INITIAL_TIERS[NationId.KOR])

        // Network Caps
        assertEquals(40, CovertOpsEngine.getNetworkCap(1))
        assertEquals(60, CovertOpsEngine.getNetworkCap(2))
        assertEquals(75, CovertOpsEngine.getNetworkCap(3))
        assertEquals(90, CovertOpsEngine.getNetworkCap(4))
        assertEquals(100, CovertOpsEngine.getNetworkCap(5))

        // Operation Unlocks per Tier
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.HUMINT_RECRUIT, 1))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.CYBER_INTRUSION, 2))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.CYBER_INTRUSION, 3))
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.DECEPTION, 4))

        // Target CI Calculation
        val targetCi = CovertOpsEngine.calculateTargetCi(
            targetTier = 3,
            isAuthoritarian = true,
            isClosedState = false,
            isSweepActive = true,
            adaptScore = 0.50
        )
        // 3 + 0.50 (authoritarian) + 1.0 (sweep) + 0.50 (adapt) = 5.0
        assertEquals(5.0, targetCi, 0.001)

        // Resolve operation
        val op = IntelligenceOperation(
            id = "OP_TEST_01",
            type = ActionKey.SIGINT_INTERCEPT,
            instigator = NationId.USA,
            target = NationId.PRK,
            startTurn = 1,
            duration = 1
        )
        val rng = DeterministicRng(777L)
        val result = CovertOpsEngine.resolveOperation(
            op = op,
            actorTier = 5,
            targetCi = 3.0,
            networkPoints = 50,
            rng = rng
        )
        assertNotNull(result)
        assertEquals("OP_TEST_01", result.opId)
        assertTrue(result.message.isNotBlank())
    }

    // -------------------------------------------------------------------------
    // Feature 8: Counter-Intelligence & Fog of War Engine
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F8.1 — Fog of War Knowledge Score, Levels K0..K4, and Range Obfuscation")
    fun testFogOfWarKnowledgeLevels() {
        // Knowledge Score calculation
        val kScoreLow = FogOfWarEngine.calculateKnowledgeScore(
            observerTier = 1,
            networkPoints = 10,
            hasEmbassy = false,
            field = IntelField.NUCLEAR_STAGE // difficulty = 30
        )
        // 12*1 + 0.4*10 + 0 - 30 = -14 -> clamped to 0.0
        assertEquals(0.0, kScoreLow, 0.001)
        assertEquals(KnowledgeLevel.K0, FogOfWarEngine.getKnowledgeLevel(kScoreLow))

        val kScoreHigh = FogOfWarEngine.calculateKnowledgeScore(
            observerTier = 5,
            networkPoints = 90,
            hasEmbassy = true,
            field = IntelField.MACRO_ECONOMY // difficulty = 0
        )
        // 12*5 + 0.4*90 + 10 = 60 + 36 + 10 = 106 -> clamped to 100.0
        assertEquals(100.0, kScoreHigh, 0.001)
        assertEquals(KnowledgeLevel.K4, FogOfWarEngine.getKnowledgeLevel(kScoreHigh))

        // Range generation
        val observedK0 = FogOfWarEngine.observeValue(
            trueValue = 500.0,
            level = KnowledgeLevel.K0,
            observer = NationId.KOR,
            target = NationId.PRK,
            field = IntelField.MILITARY_DIVISIONS,
            turn = 10,
            seed = 42L
        )
        assertEquals("알 수 없음 (???)", observedK0.qualitativeText)

        val observedK4 = FogOfWarEngine.observeValue(
            trueValue = 500.0,
            level = KnowledgeLevel.K4,
            observer = NationId.KOR,
            target = NationId.PRK,
            field = IntelField.MILITARY_DIVISIONS,
            turn = 10,
            seed = 42L
        )
        assertEquals(500.0, observedK4.exactValue)
        assertEquals(500.0, observedK4.low)
        assertEquals(500.0, observedK4.high)
    }

    // -------------------------------------------------------------------------
    // Feature 9: UNSC & GA Institution Voting
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F9.1 — UNSC 15-Seat Sanctions Voting with P5 Veto and E10 Bloc Dynamics")
    fun testUnscVotingWithP5Veto() {
        val resolution = UnResolution(
            id = "RES_SANCTIONS_PRK",
            title = "대북 안보리 경제제재 결의안",
            type = ResolutionType.SANCTIONS_RESOLUTION,
            sponsor = NationId.USA,
            target = NationId.PRK
        )

        val relations = mapOf(
            (NationId.USA to NationId.IND) to 60.0,
            (NationId.USA to NationId.BRA) to 50.0,
            (NationId.USA to NationId.GBR) to 85.0,
            (NationId.USA to NationId.FRA) to 65.0,
            (NationId.USA to NationId.CHN) to 30.0,
            (NationId.USA to NationId.RUS) to -20.0,
            (NationId.CHN to NationId.PRK) to 60.0 // China allied with PRK -> will veto!
        )

        val outcome = InstitutionVoting.voteUnsc(resolution, turn = 40, relations = relations)
        assertNotNull(outcome)
        // Because CHN relations with PRK is 60 (>= 50), China casts a permanent member veto
        assertTrue(outcome.vetoedBy.contains(NationId.CHN), "China must veto sanctions on ally PRK")
        assertFalse(outcome.passed, "Resolution must be defeated due to China's veto")

        // Sanctions economic shock calculation
        val gdpPenaltyPassed = InstitutionVoting.calculateSanctionsImpact(
            target = NationId.PRK,
            sanctioners = setOf(NationId.USA, NationId.GBR, NationId.JPN),
            unscResolutionPassed = true,
            isComprehensive = true
        )
        assertTrue(gdpPenaltyPenalty(gdpPenaltyPassed), "Sanctions penalty must be negative growth shock")
    }

    private fun gdpPenaltyPenalty(shock: Double): Boolean = shock < 0.0

    // -------------------------------------------------------------------------
    // Feature 10: WorldDigest Assembler (SLM Information Firewall)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F10.1 — WorldDigest Assembly Enforcing Secrecy Filtering and Token Headroom")
    fun testWorldDigestAssembler() {
        val records = listOf(
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.USA,
                actionKey = ActionKey.ECONOMIC_AID,
                target = NationId.PRK,
                isSuccess = true,
                visibility = Visibility.PUBLIC,
                rationale = listOf(RationaleTag.NONPROLIF, RationaleTag.REGIONAL_STABILITY),
                leaderName = "빌 클린턴",
                magnitude = 2
            ),
            WorldDigestAssembler.CandidateDigestRecord(
                actor = NationId.CHN,
                actionKey = ActionKey.SECRET_BARGAIN,
                target = NationId.RUS,
                isSuccess = true,
                visibility = Visibility.SECRET, // Unintercepted secret!
                rationale = listOf(RationaleTag.TRADE),
                leaderName = "장쩌민",
                magnitude = 3
            )
        )

        val digest = WorldDigestAssembler.assemble(
            turn = 10,
            observerNation = NationId.KOR,
            candidateRecords = records,
            globalGravity = 0.85
        )

        assertEquals(10, digest.turn)
        assertEquals(GravityBand.HISTORICAL, digest.gravityBand)
        // Information firewall: SECRET records must NEVER enter the digest
        assertEquals(1, digest.records.size, "Unintercepted secret actions must be strictly omitted")
        assertEquals("USA", digest.records[0].actor)

        // Compact Token Formatter
        val formatted = WorldDigestAssembler.formatCompactPrompt(digest)
        assertTrue(formatted.startsWith("[WORLD]"), "Formatted output must have [WORLD] header")
        assertTrue(formatted.contains("USA"), "Must contain public actor")
        assertFalse(formatted.contains("SECRET_BARGAIN"), "Must NOT reveal secret actions")
    }

    // -------------------------------------------------------------------------
    // Feature 11: Phase 6 Engine Pipeline Integration
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("F11.1 — Integrated TurnEngine Executing Domestic & Multilateral Phase 6")
    fun testIntegratedTurnEngineExecution() {
        val engine = TurnEngine(gameSeed = 42L, playerNation = NationId.KOR)
        assertEquals(1, engine.turn)

        val policy = com.ironmillennium.core.engine.model.PolicyControls(
            defenseShare = 0.25,
            infraShare = 0.25,
            rdShare = 0.25,
            socialShare = 0.25,
            targetDoctrine = com.ironmillennium.core.engine.model.TacticalDoctrine.MANEUVER,
            oilImportTarget = 0.0,
            steelImportTarget = 0.0
        )

        val result = engine.step(policy)
        assertNotNull(result)
        assertEquals(1, result.snapshot.turn)
        assertTrue(result.snapshot.gdp > 0.0)

        // World phase results
        assertNotNull(result.worldPhaseResult)
        assertNotNull(result.worldPhaseResult.worldDigest)
        assertEquals(1, result.worldPhaseResult.worldDigest.turn)
    }
}
