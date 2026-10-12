package com.ironmillennium.app.e2e

import com.ironmillennium.app.*
import com.ironmillennium.core.ai.model.AiPersona
import com.ironmillennium.core.ai.persona.PersonaMetrics
import com.ironmillennium.core.ai.persona.PersonaOrchestrator
import com.ironmillennium.core.ai.pregen.CandidateDecision
import com.ironmillennium.core.ai.pregen.MockLlmEngine
import com.ironmillennium.core.ai.pregen.PreGenTask
import com.ironmillennium.core.ai.pregen.SpeculativePreGenQueue
import com.ironmillennium.core.ai.prompt.*
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.tech.ResearchManager
import com.ironmillennium.core.engine.world.ActionKey
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.digest.WorldDigestAssembler
import com.ironmillennium.core.engine.world.intel.BlowbackSeverity
import com.ironmillennium.core.engine.world.intel.CovertOpsEngine
import com.ironmillennium.core.ui.model.ActiveCovertOpItem
import com.ironmillennium.core.ui.model.WarRoomScreenView
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("Phase 3 E2E — Tier 3: Cross-Feature Interactions & Workflows")
class Tier3Phase3CrossFeatureTest {

    // =========================================================================
    // Workflow X1: Covert Ops -> Detection -> WorldDigest -> PromptBuilder
    // =========================================================================
    @Test
    @DisplayName("X1 — Covert Op Detection -> Diplomatic Fallout -> WorldDigest -> SLM Prompt Injection")
    fun testCovertOpToWorldDigestPromptWorkflow() {
        // Step 1: Covert Operation Detection & Blowback
        val opType = ActionKey.TECH_ACQUISITION
        val blowback = CovertOpsEngine.getBlowbackSeverity(opType)
        assertEquals(BlowbackSeverity.MAJOR, blowback)
        assertTrue(blowback.relationDelta < 0.0, "Relation delta must be negative on detection")

        // Step 2: Information Firewall & WorldDigest candidate assembly
        // Detected operation is INTERCEPTED (or publicly exposed)
        val candidate = WorldDigestAssembler.CandidateDigestRecord(
            actor = NationId.RUS,
            actionKey = ActionKey.TECH_ACQUISITION,
            target = NationId.USA,
            visibility = com.ironmillennium.core.engine.world.Visibility.INTERCEPTED,
            magnitude = 3,
            justification = "군사 항공 기술 탈취 공작 피탐"
        )
        val digest = WorldDigestAssembler.assemble(
            turn = 25,
            observerNation = NationId.KOR,
            candidateRecords = listOf(candidate),
            globalGravity = 0.80
        )
        assertEquals(1, digest.records.size, "Intercepted covert op must pass through firewall")
        assertEquals("RUS", digest.records[0].actor)

        // Step 3: Prompt Builder formats the intercepted op with an asterisk mark in [WORLD] block
        val aiRecord = NpcActionRecord(
            actor = digest.records[0].actor,
            action = digest.records[0].actionType,
            target = digest.records[0].target,
            visibility = Visibility.INTERCEPTED,
            magnitude = digest.records[0].magnitude
        )
        val aiDigest = WorldDigest(turn = 25, records = listOf(aiRecord))
        val compactWorld = SystemPromptBuilder.formatWorldDigest(aiDigest)
        assertTrue(compactWorld.contains("RUS:TECH_ACQUISITION*>USA"), "Intercepted action must have '*' marker")

        val promptSnapshot = PromptStateSnapshot(
            turnNumber = 25,
            nationId = "KOR",
            leaderName = "김대중",
            worldDigest = aiDigest
        )
        val systemPrompt = SystemPromptBuilder(persona = AiPersona.SATIRICAL_CYNIC).buildSystemPrompt(promptSnapshot)
        assertTrue(systemPrompt.contains("[WORLD]"), "Prompt must contain [WORLD] section")
        assertTrue(systemPrompt.contains("RUS:TECH_ACQUISITION*>USA"), "Prompt must contain intercepted event")
        assertTrue(SystemPromptBuilder.estimateTokenCount(systemPrompt) < 400)
    }

    // =========================================================================
    // Workflow X2: Speculative Pre-Gen -> Order Change -> Turn Invalidation
    // =========================================================================
    @Test
    @DisplayName("X2 — Speculative Pre-Gen Queue -> Decision Modification -> Atomic Turn Invalidation")
    fun testPreGenTurnInvalidationOnOrderMutation() = runBlocking {
        val mockEngine = MockLlmEngine(
            defaultResponse = """{"world_news":"Speculative Branch Prepared.","previous_turn_evaluation":"Audit OK.","active_crises":[],"suggested_actions":[]}"""
        )
        val queue = SpeculativePreGenQueue(engine = mockEngine, cacheCapacity = 8)
        try {
            val taskKeyA = SpeculativePreGenQueue.formatTurnKey(15, "order_peace")
            val taskKeyB = SpeculativePreGenQueue.formatTurnKey(15, "order_mobilize")

            queue.enqueueSpeculativeGeneration(
                PreGenTask(
                    targetTurnKey = taskKeyA,
                    prompt = "Prompt Peace",
                    fallbackReport = SpeculativePreGenQueue.createDefaultFallback(15)
                )
            )
            queue.enqueueSpeculativeGeneration(
                PreGenTask(
                    targetTurnKey = taskKeyB,
                    prompt = "Prompt Mobilize",
                    fallbackReport = SpeculativePreGenQueue.createDefaultFallback(15)
                )
            )

            var attempts = 0
            while ((!queue.hasReport(taskKeyA) || !queue.hasReport(taskKeyB)) && attempts < 30) {
                delay(15)
                attempts++
            }
            assertTrue(queue.hasReport(taskKeyA), "Task A must be cached")
            assertTrue(queue.hasReport(taskKeyB), "Task B must be cached")

            // Player changes order / policy before ending turn 15 -> triggers invalidateTurn(15)
            queue.invalidateTurn(15)

            assertFalse(queue.hasReport(taskKeyA), "Task A must be purged after order mutation")
            assertFalse(queue.hasReport(taskKeyB), "Task B must be purged after order mutation")
        } finally {
            queue.close()
        }
    }

    // =========================================================================
    // Workflow X3: Save Session -> Mutate Session -> Load Session Roundtrip
    // =========================================================================
    @Test
    @DisplayName("X3 — Save Session (Slot 3) -> Advance & Mutate -> Load Session Exact State Restoration")
    fun testSaveMutateLoadRoundtripWorkflow() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")

        // 1. Advance to Turn 5 and adjust policies
        val researchManager = ResearchManager()
        val activeOps = mutableListOf<ActiveCovertOpItem>()
        for (i in 1..4) {
            advanceTurnWithSubsystems(controller, researchManager, activeOps)
        }
        assertEquals(5, controller.engine.state.turn)

        controller.updatePolicy(
            defenseShare = 0.40,
            infraShare = 0.20,
            rdShare = 0.25,
            socialShare = 0.15,
            doctrine = TacticalDoctrine.FIREPOWER
        )
        val savedGdp = controller.engine.state.gdp
        val savedStability = controller.engine.state.stability

        // 2. Save into manual Slot 3
        val saveSuccess = controller.saveSession(slotId = 3, saveName = "E2E-Checkpoint-Turn5")
        assertTrue(saveSuccess, "Saving to Slot 3 must succeed")

        // 3. Mutate session by advancing 5 more turns and radically changing policies
        for (i in 1..5) {
            advanceTurnWithSubsystems(controller, researchManager, activeOps)
        }
        assertEquals(10, controller.engine.state.turn, "Turn must advance to 10")
        controller.updatePolicy(
            defenseShare = 0.10,
            infraShare = 0.10,
            rdShare = 0.10,
            socialShare = 0.70,
            doctrine = TacticalDoctrine.DEEP_DEFENSE
        )

        // 4. Reload from Slot 3
        val loadSuccess = controller.loadSession(slotId = 3)
        assertTrue(loadSuccess, "Loading Slot 3 must succeed")

        // 5. Assert exact simulation state restoration
        assertEquals(5, controller.engine.state.turn, "Turn must be restored to 5")
        assertEquals(savedGdp, controller.engine.state.gdp, 0.01, "GDP must match saved checkpoint")
        assertEquals(savedStability, controller.engine.state.stability, 0.01, "Stability must match saved checkpoint")
        assertTrue(controller.engine.state.money > 0.0, "Treasury funds must remain positive")
    }

    // =========================================================================
    // Workflow X4: Interactive Situation Room CLI Execution Sequence
    // =========================================================================
    @Test
    @DisplayName("X4 — Full CLI Execution Sequence: save -> crash -> dip -> intel -> saves -> load")
    fun testSituationRoomCliExecutionSequence() {
        val controller = GameSessionController()
        controller.startSession("KOR", "대한민국", "김대중")
        val renderer = AnsiBunkerRenderer(enableAnsiColor = false)
        val researchManager = ResearchManager()
        val activeOps = mutableListOf<ActiveCovertOpItem>()

        // 1. Save checkpoint via CLI
        assertTrue(handleSaveCommand(controller, "5 PreCrisis-Check"), "CLI save to slot 5 must succeed")

        // 2. Toggle crash research via CLI
        assertTrue(handleCrashCommand("on", researchManager), "CLI crash on must activate crash program")
        assertFalse(handleCrashCommand("off", researchManager), "CLI crash off must deactivate crash program")

        // 3. Navigate to Diplomacy View and render
        controller.navigateTo(WarRoomScreenView.DIPLOMACY)
        val dipView = renderer.renderDiplomacyMatrix(presentDiplomacyState(controller))
        assertTrue(dipView.contains("USA") && dipView.contains("ALLIANCE"), "Diplomacy matrix must show USA alliance")

        // 4. Launch covert operation via CLI
        assertTrue(handleIntelCommand(controller, "PRK 1", activeOps), "CLI intel PRK 1 must succeed")
        assertEquals(1, activeOps.size, "Active covert ops must contain 1 operation")
        assertEquals("PRK", activeOps[0].targetCountry)

        // 5. Navigate to Save Slots View and render
        controller.navigateTo(WarRoomScreenView.SAVE_SLOTS)
        val savesView = renderer.renderSaveSlots(controller.listSaveSlots())
        assertTrue(savesView.contains("PreCrisis-Check"), "Save slots view must show saved slot 5")

        // 6. Restore checkpoint via CLI
        assertTrue(handleLoadCommand(controller, "5"), "CLI load slot 5 must succeed")
        assertEquals(1, controller.engine.state.turn, "Turn 1 must be restored")
    }

    // =========================================================================
    // Workflow X5: Macroeconomic Stress -> Persona Weight Dynamic Shift
    // =========================================================================
    @Test
    @DisplayName("X5 — Macroeconomic Stress & War Escalation -> Dynamic Persona Selection Shift")
    fun testMacroeconomicStressToPersonaWeightShift() {
        // Initial peaceful state
        val peaceMetrics = PersonaMetrics(
            tensionIndex = 25.0,
            debtToGdpRatio = 0.40,
            isAtWar = false,
            defcon = 4,
            stability = 80.0
        )
        val peaceWeights = PersonaOrchestrator.calculateWeights(peaceMetrics)
        assertNotEquals(AiPersona.HARDLINE_MILITARISTIC, peaceWeights.winningPersona, "Peaceful state must not pick Hawk")

        // Wartime crisis escalation: DEFCON 2, Tension 90, At War
        val warMetrics = PersonaMetrics(
            tensionIndex = 90.0,
            debtToGdpRatio = 0.60,
            isAtWar = true,
            defcon = 2,
            stability = 50.0
        )
        val warWeights = PersonaOrchestrator.calculateWeights(warMetrics)
        assertEquals(AiPersona.HARDLINE_MILITARISTIC, warWeights.winningPersona, "War escalation must crown Hawk")
        assertTrue(warWeights.hawk > 100.0, "Hawk weight must surge during active war")

        // Sovereign debt crisis: Debt 140%, Tension 30
        val debtCrisisMetrics = PersonaMetrics(
            tensionIndex = 30.0,
            debtToGdpRatio = 1.40,
            isAtWar = false,
            defcon = 4,
            stability = 45.0
        )
        val debtWeights = PersonaOrchestrator.calculateWeights(debtCrisisMetrics)
        assertEquals(AiPersona.SATIRICAL_CYNIC, debtWeights.winningPersona, "Debt crisis must crown Cynic")

        // Disaster black swan override
        val disasterMetrics = PersonaMetrics(
            tensionIndex = 90.0,
            isAtWar = true,
            hasDisaster = true
        )
        val disasterWeights = PersonaOrchestrator.calculateWeights(disasterMetrics)
        assertEquals(AiPersona.SOLEMN_CHRONICLER, disasterWeights.winningPersona, "Disaster must override to Solemn Chronicler")
    }
}
