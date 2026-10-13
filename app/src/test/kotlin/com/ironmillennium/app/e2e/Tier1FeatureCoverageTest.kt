package com.ironmillennium.app.e2e

import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.nation.NationMacroeconomicTable
import com.ironmillennium.core.engine.nation.NationOrderOfBattleTable
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.project.CanonicalNationalProject
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.engine.project.ProjectDiscipline
import com.ironmillennium.core.engine.tech.Discipline
import com.ironmillennium.core.engine.tech.ResearchSlotGate
import com.ironmillennium.core.engine.tech.TechCatalog
import com.ironmillennium.core.engine.tech.TechTier
import com.ironmillennium.core.engine.tech.TechTree
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.io.File
import javax.sound.sampled.AudioSystem

@DisplayName("Tier 1: Feature Coverage E2E Suite")
class Tier1FeatureCoverageTest {

    // -------------------------------------------------------------------------
    // F1 & F2: Tech Tree Model & DAG Validator
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T1.1.1 — 44 Canonical Tech Nodes Completeness across 4 Disciplines & 4 Tiers")
    fun testTechTree44NodesCompleteness() {
        val allNodes = TechCatalog.ALL_NODES
        assertEquals(44, allNodes.size, "Total canonical tech nodes must be exactly 44")

        // 4 Disciplines: 11 nodes each
        val milNodes = allNodes.values.filter { it.discipline == Discipline.MIL }
        val itNodes = allNodes.values.filter { it.discipline == Discipline.IT }
        val matNodes = allNodes.values.filter { it.discipline == Discipline.MAT }
        val aeroNodes = allNodes.values.filter { it.discipline == Discipline.AERO }

        assertEquals(11, milNodes.size, "MIL discipline must contain exactly 11 nodes")
        assertEquals(11, itNodes.size, "IT discipline must contain exactly 11 nodes")
        assertEquals(11, matNodes.size, "MAT discipline must contain exactly 11 nodes")
        assertEquals(11, aeroNodes.size, "AERO discipline must contain exactly 11 nodes")

        // 4 Chronological Tiers: T1=12, T2=12, T3=12, T4=8
        val t1Nodes = allNodes.values.filter { it.tier == TechTier.TIER_1 }
        val t2Nodes = allNodes.values.filter { it.tier == TechTier.TIER_2 }
        val t3Nodes = allNodes.values.filter { it.tier == TechTier.TIER_3 }
        val t4Nodes = allNodes.values.filter { it.tier == TechTier.TIER_4 }

        assertEquals(12, t1Nodes.size, "Tier 1 must contain exactly 12 foundation nodes")
        assertEquals(12, t2Nodes.size, "Tier 2 must contain exactly 12 intermediate nodes")
        assertEquals(12, t3Nodes.size, "Tier 3 must contain exactly 12 advanced nodes")
        assertEquals(8, t4Nodes.size, "Tier 4 must contain exactly 8 pinnacle nodes")

        // Positive costs and valid durations
        for (node in allNodes.values) {
            assertTrue(node.costMoneyUsd > 0, "Tech node ${node.id} must have positive money cost")
            assertTrue(node.baseDurationMonths in 4..24, "Tech node ${node.id} duration must be between 4 and 24 months")
            assertTrue(node.nameKo.isNotBlank(), "Tech node ${node.id} must have Korean name")
            assertTrue(node.nameEn.isNotBlank(), "Tech node ${node.id} must have English name")
        }
    }

    @Test
    @DisplayName("T1.1.2 — Tech Tree DAG Acyclicity and Prerequisite Validation")
    fun testTechTreeDAGAcyclicity() {
        val tree = TechTree()
        assertDoesNotThrow {
            tree.validateAcyclicity()
        }

        // Roots (no prerequisites) should be eligible immediately
        val roots = TechCatalog.ALL_NODES.values.filter { it.prerequisites.isEmpty() }
        assertTrue(roots.isNotEmpty(), "Tech tree must have foundation root nodes")

        for (root in roots) {
            assertTrue(
                tree.canResearch(root.id, emptySet()),
                "Root node ${root.id} should be researchable with empty completed set"
            )
        }

        // Non-roots should require prerequisites
        val nonRoots = TechCatalog.ALL_NODES.values.filter { it.prerequisites.isNotEmpty() }
        for (child in nonRoots) {
            assertFalse(
                tree.canResearch(child.id, emptySet()),
                "Child node ${child.id} must NOT be researchable with empty completed set"
            )

            // When prerequisites are met, it becomes eligible
            assertTrue(
                tree.canResearch(child.id, child.prerequisites.toSet()),
                "Child node ${child.id} must be researchable when prerequisites are completed"
            )
        }
    }

    // -------------------------------------------------------------------------
    // F3: Anti-Snowballing Research Slot Gates (Baseline)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T1.1.3 — Research Slot Gate Default Baseline (Slot 1 Unconditional)")
    fun testSlotGateDefaultBaseline() {
        // At Turn 1 with 0 completed techs, all nations have exactly 1 unlocked research slot
        val slotsTurn1 = ResearchSlotGate.calculateUnlockedSlots(
            turn = 1,
            completedTechs = emptySet(),
            globalGdpRank = 1
        )
        assertEquals(1, slotsTurn1, "Default slot count at Turn 1 must be exactly 1")

        assertTrue(
            ResearchSlotGate.isSlotUnlocked(1, turn = 1, completedTechs = emptySet()),
            "Slot 1 must always be unlocked"
        )
        assertFalse(
            ResearchSlotGate.isSlotUnlocked(2, turn = 1, completedTechs = emptySet()),
            "Slot 2 must be locked at Turn 1"
        )
        assertFalse(
            ResearchSlotGate.isSlotUnlocked(3, turn = 1, completedTechs = emptySet()),
            "Slot 3 must be locked at Turn 1"
        )
    }

    // -------------------------------------------------------------------------
    // F6 & F7: 10-Nation Dynamic State Factory & Macro/OOB Reconciliation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T1.2.1 — 10-Nation Dynamic Instantiation & Macroeconomic Reconciliation")
    fun test10NationDynamicInstantiation() {
        val nations = listOf("USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA", "KOR")

        for (iso in nations) {
            val state = NationStateFactory.createSimulationState(iso)
            assertNotNull(state, "State for $iso must instantiate successfully")

            // GDP and Debt reconciliation from SIMULATION_FORMULAS.md §8.2
            val expectedMacro = NationMacroeconomicTable.getBaseline(iso)
            assertEquals(expectedMacro.gdp, state.gdp, 1000.0, "$iso GDP must match canonical baseline")
            assertEquals(expectedMacro.debt, state.debt, 1000.0, "$iso debt must match canonical baseline")
            assertEquals(
                expectedMacro.gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER,
                state.potentialGdp,
                1000.0,
                "$iso potentialGdp must start at gdp * POTENTIAL_GDP_START_MULTIPLIER"
            )

            // Positive treasury and valid metrics
            assertTrue(state.money > 0.0, "$iso treasury must be strictly positive")
            assertTrue(state.stability in 0.0..100.0, "$iso stability must be in [0, 100]")
            assertTrue(state.publicOpinion in 0.0..100.0, "$iso publicOpinion must be in [0, 100]")
            assertTrue(state.supplyLevel in 50.0..100.0, "$iso supplyLevel must be in [50, 100]")

            // Forces mapped to normalized 12-archetype standing force table
            assertTrue(state.forces.isNotEmpty(), "$iso forces map must not be empty")
            val expectedOob = NationOrderOfBattleTable.getOrderOfBattle(iso)
            for ((unitCode, expectedCount) in expectedOob) {
                assertEquals(
                    expectedCount,
                    state.forces[unitCode] ?: 0,
                    "$iso unit count for $unitCode must match normalized OOB"
                )
            }

            // Can execute 1 simulation step in IronMillenniumEngine without throwing
            val engine = IronMillenniumEngine(state)
            assertDoesNotThrow {
                val snapshot = engine.step(
                    com.ironmillennium.core.engine.model.PolicyControls(
                        defenseShare = 0.25,
                        infraShare = 0.25,
                        rdShare = 0.25,
                        socialShare = 0.25,
                        targetDoctrine = com.ironmillennium.core.engine.model.TacticalDoctrine.MANEUVER,
                        oilImportTarget = 0.0,
                        steelImportTarget = 0.0
                    )
                )
                assertNotNull(snapshot)
                assertEquals(1, snapshot.turn)
                assertTrue(snapshot.gdp > 0.0)
            }
        }
    }

    // -------------------------------------------------------------------------
    // F8: 12 Canonical National Projects Catalog
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T1.3.1 — 12 Canonical National Projects Catalog Completeness & Properties")
    fun test12CanonicalNationalProjectsCatalog() {
        val projects = NationalProjectCatalog.getAll()
        assertEquals(12, projects.size, "Catalog must contain exactly 12 canonical megaprojects")

        val expectedIds = setOf(
            "PROJ_KFX_STEALTH",
            "PROJ_BLUEWATER_FLEET",
            "PROJ_HIGH_SPEED_RAIL",
            "PROJ_BROADBAND_GRID",
            "PROJ_SPACE_LAUNCH_SATELLITE",
            "PROJ_DEEPWATER_RESERVE",
            "PROJ_THEATER_BMD",
            "PROJ_CYBER_C4ISR",
            "PROJ_SEMICONDUCTOR_FAB",
            "PROJ_CLEAN_NUCLEAR_ENERGY",
            "PROJ_GLOBAL_FINANCIAL_HUB",
            "PROJ_BIODEFENSE_CDC"
        )

        val actualIds = projects.map { it.id }.toSet()
        assertEquals(expectedIds, actualIds, "Project IDs must match authoritative manifest in survey.md §6.2")

        for (proj in projects) {
            assertTrue(proj.durationMonths in 24..60, "Project ${proj.id} duration must be 24-60 months")
            assertTrue(proj.monthlyCost in 18_000_000.0..55_000_000.0, "Project ${proj.id} monthly cost must be $18M-$55M")
            assertTrue(proj.requiredTier in 1..2, "Project ${proj.id} tier must be 1 or 2")
            assertEquals(0.0, proj.treasuryRefundRate, "Treasury refund on cancel must be 0%")
            assertEquals(0.50, proj.politicalPowerRefundRate, "PP refund on cancel must be 50%")
            assertNotNull(proj.rewards, "Project ${proj.id} must have stat rewards")
            assertTrue(proj.name.isNotBlank(), "Project ${proj.id} must have a name")
        }
    }

    // -------------------------------------------------------------------------
    // F10, F11: SFX Audio Assets & Service
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("T1.4.1 — Procedural SFX WAV Files Verification & Audio Service Contract")
    fun testProceduralAudioAssetsAndService() {
        val expectedClips = listOf(
            AudioClipId.ALERT_KLAXON,
            AudioClipId.BUNKER_AMBIENT,
            AudioClipId.CLASSIFIED_STAMP,
            AudioClipId.RADAR_PING,
            AudioClipId.RADIO_CHIRP,
            AudioClipId.TELETYPE_KEY
        )

        assertEquals(6, expectedClips.size, "Must have exactly 6 procedural audio clips")

        // Check WAV files on disk
        val candidates = listOf(
            File("assets/audio/sfx"),
            File("../assets/audio/sfx"),
            File("../../assets/audio/sfx")
        )
        val sfxDir = candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("assets/audio/sfx directory not found")

        for (clip in expectedClips) {
            val file = File(sfxDir, clip.fileName)
            assertTrue(file.exists(), "Audio file ${clip.fileName} must exist on disk")
            assertTrue(file.length() > 1000, "Audio file ${clip.fileName} must have content (>1KB)")

            // Verify valid audio stream format
            assertDoesNotThrow {
                val stream = AudioSystem.getAudioInputStream(file)
                assertNotNull(stream)
                val format = stream.format
                assertEquals(16, format.sampleSizeInBits, "WAV must be 16-bit")
                assertEquals(1, format.channels, "WAV must be mono")
                stream.close()
            }
        }

        // Verify MockAudioEngineService dispatches and history tracking
        val mockService = MockAudioEngineService()
        mockService.playSfx(AudioClipId.ALERT_KLAXON)
        mockService.playSfx(AudioClipId.CLASSIFIED_STAMP)
        mockService.playLoop(AudioClipId.BUNKER_AMBIENT)
        mockService.stopLoop()

        assertEquals(AudioClipId.BUNKER_AMBIENT, mockService.lastPlayedClip)
        assertEquals(3, mockService.playedHistory.size)
        assertEquals(
            listOf(AudioClipId.ALERT_KLAXON, AudioClipId.CLASSIFIED_STAMP, AudioClipId.BUNKER_AMBIENT),
            mockService.playedHistory
        )
    }

    @Test
    @DisplayName("T1.4.2 — Fallback Audio Cue Resolution")
    fun testAudioCueFallbackResolution() {
        // Direct and exact cue matches
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("alert_klaxon"))
        assertEquals(AudioClipId.BUNKER_AMBIENT, AudioClipId.fromCue("bunker_ambient"))
        assertEquals(AudioClipId.CLASSIFIED_STAMP, AudioClipId.fromCue("classified_stamp"))
        assertEquals(AudioClipId.RADAR_PING, AudioClipId.fromCue("radar_ping"))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("radio_chirp"))
        assertEquals(AudioClipId.TELETYPE_KEY, AudioClipId.fromCue("teletype_key"))

        // Legacy / synonym mappings
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("alarm_siren"))
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("red_alert"))
        assertEquals(AudioClipId.CLASSIFIED_STAMP, AudioClipId.fromCue("stamp_order"))
        assertEquals(AudioClipId.RADAR_PING, AudioClipId.fromCue("sonar_ping"))

        // Safe fallback for null, blank, or unknown
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue(null))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue(""))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("completely_unknown_cue"))
    }
}
