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
import com.ironmillennium.core.ai.prompt.PromptStateSnapshot
import com.ironmillennium.core.ai.prompt.SystemPromptBuilder
import com.ironmillennium.core.ai.prompt.WorldDigestMapper
import com.ironmillennium.core.ai.service.AiGameMaster
import com.ironmillennium.core.engine.world.Confidence
import com.ironmillennium.core.engine.world.DiplomaticDossier
import com.ironmillennium.core.engine.world.GravityBand
import com.ironmillennium.core.engine.world.NpcActionRecord
import com.ironmillennium.core.engine.world.WorldDigest
import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.agent.LeaderProfileCatalog
import com.ironmillennium.core.engine.world.gravity.HistoricalGravity
import com.ironmillennium.core.engine.world.institution.InstitutionVoting
import com.ironmillennium.core.engine.world.institution.ResolutionType
import com.ironmillennium.core.engine.world.institution.UnResolution
import com.ironmillennium.core.engine.world.intel.CovertOpsEngine
import com.ironmillennium.core.engine.world.intel.FogOfWarEngine
import com.ironmillennium.core.engine.world.intel.IntelField
import com.ironmillennium.core.engine.world.intel.KnowledgeLevel
import com.ironmillennium.core.ui.session.GameSessionController
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Phase 3 E2E — Tier 2: Boundary & Corner Cases (Features 1..36)")
class Tier2Phase3BoundaryTest {

    // =========================================================================
    // Boundary 1: Save Slot Bounds (Slots -1, 0, 1..10, 11, 999)
    // =========================================================================
    @Test
    @DisplayName("BVA 1 — Save Slot Bounds: Rejection of <1 and >10 for Manual Saves")
    fun testSaveSlotBounds() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // Lower out-of-bounds: Slot -1
        assertFalse(controller.saveSession(slotId = -1, saveName = "InvalidLower"), "Slot -1 must be rejected")
        assertFalse(handleSaveCommand(controller, "-1 TestSave"), "CLI must reject Slot -1")

        // Exact boundary: Slot 0 (Autosave only — manual save must be rejected)
        assertFalse(controller.saveSession(slotId = 0, saveName = "ManualSlot0"), "Manual save to Slot 0 must be rejected")
        assertFalse(handleSaveCommand(controller, "0 TestSave"), "CLI must reject manual save to Slot 0")

        // Valid boundary: Slot 1 (Minimum valid manual slot)
        assertTrue(controller.saveSession(slotId = 1, saveName = "MinValidSlot1"), "Slot 1 must be accepted")

        // Valid boundary: Slot 10 (Maximum valid manual slot)
        assertTrue(controller.saveSession(slotId = 10, saveName = "MaxValidSlot10"), "Slot 10 must be accepted")

        // Upper out-of-bounds: Slot 11
        assertFalse(controller.saveSession(slotId = 11, saveName = "InvalidUpper"), "Slot 11 must be rejected")
        assertFalse(handleSaveCommand(controller, "11 TestSave"), "CLI must reject Slot 11")

        // Extreme out-of-bounds: Slot 999
        assertFalse(controller.saveSession(slotId = 999, saveName = "ExtremeUpper"), "Slot 999 must be rejected")
        assertFalse(handleSaveCommand(controller, "999 TestSave"), "CLI must reject Slot 999")

        // Loading bounds: Slot -1 and 11 must be rejected; Slot 0..10 accepted if present
        assertFalse(controller.loadSession(-1), "Load Slot -1 must fail")
        assertFalse(controller.loadSession(11), "Load Slot 11 must fail")
        // startSession no longer writes the autosave: slot 0 only exists after the first turn commit
        assertFalse(controller.loadSession(0), "Load Slot 0 must fail before any turn is committed")
        controller.advanceTurn()
        assertTrue(controller.loadSession(0), "Load Slot 0 (autosave written by the first commit) must succeed")
        assertTrue(controller.loadSession(1), "Load Slot 1 (saved above) must succeed")
    }

    // =========================================================================
    // Boundary 2: Historical Gravity Clamping & Asymptote Floor
    // =========================================================================
    @Test
    @DisplayName("BVA 2 — Historical Gravity Clamping: Floor at 0.10 and Max at 1.00")
    fun testHistoricalGravityClampingAndFloor() {
        // Extreme negative divergence: clamped to 0.0 -> G = 1.00
        val gNegative = HistoricalGravity.computeRawGravity(-10.0)
        assertEquals(1.00, gNegative, 0.001, "Negative divergence must clamp to 1.00")

        val gZero = HistoricalGravity.computeRawGravity(0.0)
        assertEquals(1.00, gZero, 0.001, "Zero divergence must equal 1.00")

        // Mid-range divergence
        val gMid = HistoricalGravity.computeRawGravity(0.5)
        assertTrue(gMid in 0.10..1.00, "Mid-range gravity must be within [0.10, 1.00]")

        // Extreme positive divergence: clamped to 1.0 -> asymptotic floor G >= 0.10
        val gOne = HistoricalGravity.computeRawGravity(1.0)
        assertTrue(gOne >= 0.10, "Gravity at divergence 1.0 must not breach floor 0.10")

        val gInfinite = HistoricalGravity.computeRawGravity(999.0)
        assertTrue(gInfinite >= 0.10, "Gravity at infinite divergence must remain at floor 0.10")

        // Monotonic recovery rate limiter: recovery must not exceed +0.02
        val clampedDamped = HistoricalGravity.applyMonotonicDamping(rawGravity = 0.90, previousGravity = 0.20)
        assertEquals(0.22, clampedDamped, 0.001, "Monthly recovery must be capped at previous + 0.02")

        // Instant drop: if raw gravity drops, it applies immediately without damping
        val instantDrop = HistoricalGravity.applyMonotonicDamping(rawGravity = 0.15, previousGravity = 0.80)
        assertEquals(0.15, instantDrop, 0.001, "Gravity drop must apply immediately without limiter")
    }

    // =========================================================================
    // Boundary 3: PreGen Queue LRU Capacity Limit & Eviction
    // =========================================================================
    @Test
    @DisplayName("BVA 3 — Speculative Pre-Gen Queue LRU Eviction: Capacity Bounding")
    fun testPreGenQueueLruEviction() = runBlocking {
        // 1. Direct LRU cache capacity boundary testing
        val cache = com.ironmillennium.core.ai.pregen.LruMemoryCache<String, String>(capacity = 3)
        assertEquals(3, cache.capacity)
        for (i in 1..5) {
            cache.put("key_$i", "value_$i")
        }
        assertEquals(3, cache.size(), "Cache size must be strictly bounded at capacity = 3")
        assertNull(cache.get("key_1"), "Key 1 must be evicted (oldest)")
        assertNull(cache.get("key_2"), "Key 2 must be evicted (second oldest)")
        assertEquals("value_3", cache.get("key_3"))
        assertEquals("value_4", cache.get("key_4"))
        assertEquals("value_5", cache.get("key_5"))

        // 2. SpeculativePreGenQueue lifecycle & invalidation bounding
        val gm = AiGameMaster(MockLlmEngine())
        try {
            assertEquals(8, gm.preGenQueue.cacheCapacity)
            val task = Candidate("opt_a", PromptParts("stable", "Prompt A"))
            gm.speculate(1, listOf(task))
            var attempts = 0
            while (gm.briefing(1, task) !is Briefing.Generated && attempts < 30) {
                kotlinx.coroutines.delay(15)
                attempts++
            }
            assertTrue(gm.briefing(1, task) is Briefing.Generated, "Task must be pre-generated in cache")

            // Invalidate turn
            gm.preGenQueue.invalidate()
            assertTrue(gm.briefing(1, task) is Briefing.Fallback, "Task must be evicted upon turn invalidation")

            // A speculation round larger than the cache capacity drops the overflow instead of growing.
            val overflow = (1..12).map { Candidate("opt_$it", PromptParts("stable", "Prompt $it")) }
            val enqueued = gm.speculate(2, overflow)
            assertEquals(gm.preGenQueue.cacheCapacity, enqueued.accepted.size)
            assertTrue(enqueued.dropped.isNotEmpty(), "Overflow candidates must be dropped")
        } finally {
            gm.close()
        }
    }

    // =========================================================================
    // Boundary 4: System Prompt Token Ceiling (< 400 Tokens) Under Cascade Pruning
    // =========================================================================
    @Test
    @DisplayName("BVA 4 — System Prompt Builder 4-Stage Pruning: Strict < 400 Token Enforcement")
    fun testSystemPromptPruningUnderExtremePayload() {
        // Construct extreme payload designed to exceed 600 unpruned tokens
        // The world block is capped at 3 records / 25 tokens upstream, so the overload comes from the free-text order.
        val orderUnit = "대규모 군사력 현대화 및 전방 3개 군단 완전 기동화, 서해 방어 전단 증강 및 대미 전면 통상 재협상, 국방 개혁 2020 전면 조기 착수 및 율곡사업 감사 전면 시행"
        val longOrder = List(4) { orderUnit }.joinToString(" ")
        val giantDigest = WorldDigest(
            turn = 75,
            records = listOf(
                NpcActionRecord(actor = "USA", actionType = "EXPEDITIONARY_DEPLOYMENT", target = "IRQ", magnitude = 3, justification = "대량살상무기 확산 저지 및 자유 수호"),
                NpcActionRecord(actor = "RUS", actionType = "STRATEGIC_GAS_EMBARGO", target = "GEO", magnitude = 3, justification = "가스관 통제 및 영향력 재확립"),
                NpcActionRecord(actor = "CHN", actionType = "NAVAL_AMPHIBIOUS_EXERCISE", target = "TWN", magnitude = 2, justification = "양안 해협 현상 변경 차단"),
                NpcActionRecord(actor = "JPN", actionType = "DEFENSE_CONSTITUTION_REVISION", target = "USA", magnitude = 1, justification = "집단적 자위권 행사 법제화")
            ),
            dossier = DiplomaticDossier(
                actor = "PRK",
                counterpart = "CHN",
                formalRelation = 65,
                bhi = 85.5,
                confidence = Confidence.A.name
            ),
            gravityBand = GravityBand.DRIFTING
        )

        val extremeSnapshot = PromptStateSnapshot(
            turnNumber = 75,
            nationId = "KOR",
            leaderName = "노무현",
            lastPlayerOrder = longOrder,
            diplomaticDossier = "기밀 전보: 평양-베이징 극비 에너지 물자 지원 및 다자회담 공조 약정 문서 확인됨.",
            diplomaticRelations = mapOf(
                "USA" to 70, "JPN" to 35, "CHN" to 55, "RUS" to 40,
                "PRK" to -45, "GBR" to 65, "DEU" to 60, "FRA" to 50
            )
        )

        val builtPrompt = SystemPromptBuilder.build(
            extremeSnapshot, WorldDigestMapper.toPromptWorld(giantDigest), AiPersona.SATIRICAL_CYNIC, TokenCounter.HEURISTIC
        )
        val tokenCount = TokenCounter.HEURISTIC.count(builtPrompt.parts.stablePrefix) +
            TokenCounter.HEURISTIC.count(builtPrompt.parts.dynamicSuffix)
        assertEquals(builtPrompt.tokens, tokenCount)
        assertTrue(builtPrompt.pruned.isNotEmpty(), "Extreme payload must trigger the pruning cascade")

        // Strict assertion: output must be < 400 tokens regardless of input size
        assertTrue(
            tokenCount < 400,
            "Even under massive input overload, token count must strictly stay below 400 (actual: $tokenCount)"
        )
    }

    // =========================================================================
    // Boundary 5: UNSC P5 Veto Utility Boundary
    // =========================================================================
    @Test
    @DisplayName("BVA 5 — UNSC 15-Seat Sanctions Voting: Single P5 Veto Defeats 14 Yes Votes")
    fun testUnscP5VetoBoundary() {
        val resolution = UnResolution(
            id = "RES_SANCTIONS_BORDER",
            title = "대북 안보리 결의안",
            type = ResolutionType.SANCTIONS_COMPREHENSIVE,
            sponsor = NationId.USA,
            target = NationId.PRK
        )

        // Scenario 1: China is strongly allied with PRK (relation >= 50) -> China casts permanent member veto
        val relationsWithVeto = mapOf(
            (NationId.USA to NationId.GBR) to 90.0,
            (NationId.USA to NationId.FRA) to 80.0,
            (NationId.USA to NationId.RUS) to 50.0,
            (NationId.CHN to NationId.PRK) to 65.0 // Ally of PRK -> VETO
        )
        val outcomeWithVeto = InstitutionVoting.voteUnsc(resolution, turn = 40, relations = relationsWithVeto)
        assertNotNull(outcomeWithVeto)
        assertTrue(outcomeWithVeto.vetoedBy.contains(NationId.CHN), "China must cast veto on ally PRK")
        assertFalse(outcomeWithVeto.passed, "Resolution must be defeated by single P5 veto despite majority yes votes")

        // Scenario 2: Relations with PRK are neutral/negative for all P5 -> No veto, passes with >= 9 votes
        val relationsNoVeto = mapOf(
            (NationId.USA to NationId.GBR) to 90.0,
            (NationId.USA to NationId.FRA) to 80.0,
            (NationId.USA to NationId.RUS) to 50.0,
            (NationId.USA to NationId.IND) to 60.0, // High Global South relations -> E10 Yes votes
            (NationId.USA to NationId.BRA) to 60.0,
            (NationId.CHN to NationId.PRK) to -30.0 // Hostile with PRK -> NO VETO
        )
        val outcomePassed = InstitutionVoting.voteUnsc(resolution, turn = 40, relations = relationsNoVeto)
        assertNotNull(outcomePassed)
        assertTrue(outcomePassed.vetoedBy.isEmpty(), "No P5 member should veto when target is hostile")
        assertTrue(outcomePassed.passed, "Resolution must pass with no vetoes and >= 9 yes votes")
    }

    // =========================================================================
    // Boundary 6: Covert Ops Tiers & Network Caps (Tiers 1..5)
    // =========================================================================
    @Test
    @DisplayName("BVA 6 — Covert Ops Network Caps & Operation Unlocking Boundaries")
    fun testCovertOpsNetworkCapsAndUnlocks() {
        // Network caps by tier
        assertEquals(40, CovertOpsEngine.getNetworkCap(1))
        assertEquals(60, CovertOpsEngine.getNetworkCap(2))
        assertEquals(75, CovertOpsEngine.getNetworkCap(3))
        assertEquals(90, CovertOpsEngine.getNetworkCap(4))
        assertEquals(100, CovertOpsEngine.getNetworkCap(5))

        // Clamping on invalid tiers: tier 0 clamped to 1, tier 6 clamped to 5
        assertEquals(40, CovertOpsEngine.getNetworkCap(0))
        assertEquals(100, CovertOpsEngine.getNetworkCap(6))

        // Operation Unlocking by Tier
        // Tier 1 operations
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.HUMINT_RECRUIT, tier = 1))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.SIGINT_INTERCEPT, tier = 1))

        // Tier 2 operations
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.SIGINT_INTERCEPT, tier = 2))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.TECH_ACQUISITION, tier = 2))

        // Tier 3 operations
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.TECH_ACQUISITION, tier = 3))
        assertFalse(CovertOpsEngine.isOpUnlocked(ActionKey.INDUSTRIAL_DISRUPTION, tier = 3))

        // Tier 4 operations
        assertTrue(CovertOpsEngine.isOpUnlocked(ActionKey.INDUSTRIAL_DISRUPTION, tier = 4))
    }

    // =========================================================================
    // Boundary 7: Leader Profile Out-Of-Bounds Turn Lookups
    // =========================================================================
    @Test
    @DisplayName("BVA 7 — Leader Profile Timeline Bounds: Turn 0 Clamping & Turn 120+ Safe Fallback")
    fun testLeaderProfileTimelineBounds() {
        val nations = listOf(NationId.USA, NationId.KOR, NationId.JPN, NationId.RUS, NationId.CHN)
        for (nation in nations) {
            // Lower boundary clamp: Turn 0
            val p0 = LeaderProfileCatalog.getProfile(nation, 0)
            val p1 = LeaderProfileCatalog.getProfile(nation, 1)
            assertNotNull(p0)
            assertEquals(p1.name, p0.name, "Turn 0 profile must match Turn 1 profile")

            // Upper boundary clamp: Turn 125
            val p120 = LeaderProfileCatalog.getProfile(nation, 120)
            val p125 = LeaderProfileCatalog.getProfile(nation, 125)
            assertNotNull(p125)
            assertEquals(p120.name, p125.name, "Turn 125 profile must match Turn 120 terminal profile")
        }
    }

    // =========================================================================
    // Boundary 8: Fog of War Knowledge Score Limits
    // =========================================================================
    @Test
    @DisplayName("BVA 8 — Fog of War Knowledge Score Limits [0, 100] & Transition Thresholds")
    fun testFogOfWarScoreThresholds() {
        // Exact thresholds:
        // K0: < 20
        assertEquals(KnowledgeLevel.K0, FogOfWarEngine.getKnowledgeLevel(0.0))
        assertEquals(KnowledgeLevel.K0, FogOfWarEngine.getKnowledgeLevel(19.9))

        // K1: 20..39
        assertEquals(KnowledgeLevel.K1, FogOfWarEngine.getKnowledgeLevel(20.0))
        assertEquals(KnowledgeLevel.K1, FogOfWarEngine.getKnowledgeLevel(39.9))

        // K2: 40..59
        assertEquals(KnowledgeLevel.K2, FogOfWarEngine.getKnowledgeLevel(40.0))
        assertEquals(KnowledgeLevel.K2, FogOfWarEngine.getKnowledgeLevel(59.9))

        // K3: 60..79
        assertEquals(KnowledgeLevel.K3, FogOfWarEngine.getKnowledgeLevel(60.0))
        assertEquals(KnowledgeLevel.K3, FogOfWarEngine.getKnowledgeLevel(79.9))

        // K4: >= 80
        assertEquals(KnowledgeLevel.K4, FogOfWarEngine.getKnowledgeLevel(80.0))
        assertEquals(KnowledgeLevel.K4, FogOfWarEngine.getKnowledgeLevel(100.0))
    }
}
