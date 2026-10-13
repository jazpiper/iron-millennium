package com.ironmillennium.core.ui

import com.ironmillennium.core.database.model.*
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.ScorecardResult
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import com.ironmillennium.core.ui.model.*
import com.ironmillennium.core.ui.session.GameSessionController
import com.ironmillennium.core.ui.session.SaveSlotMetadata
import com.ironmillennium.core.ui.terminal.AnsiBunkerRenderer
import org.json.JSONException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.io.File
import java.sql.DriverManager
import java.util.Locale

@DisplayName("Adversarial Challenger 2 — Phase 3 Stress & Empirical Verification")
class AdversarialChallenger2Phase3StressTest {

    private lateinit var eventRepo: EventRepository
    private lateinit var gameDb: GameStateRepository
    private lateinit var mockAudio: MockAudioEngineService
    private lateinit var controller: GameSessionController
    private lateinit var renderer: AnsiBunkerRenderer
    private lateinit var tempDbFile: File
    private lateinit var dbUrl: String

    @BeforeEach
    fun setUp() {
        tempDbFile = File.createTempFile("iron_test_adv_", ".db")
        dbUrl = "jdbc:sqlite:${tempDbFile.absolutePath}"
        eventRepo = EventRepository()
        gameDb = GameStateRepository(dbUrl)
        mockAudio = MockAudioEngineService()
        controller = GameSessionController(
            eventRepository = eventRepo,
            gameStateRepository = gameDb,
            audioService = mockAudio
        )
        renderer = AnsiBunkerRenderer(enableAnsiColor = true)
    }

    @AfterEach
    fun tearDown() {
        if (::tempDbFile.isInitialized && tempDbFile.exists()) {
            tempDbFile.delete()
        }
    }

    private fun stripAnsi(text: String): String {
        return text.replace(Regex("\u001B\\[[;\\d]*m"), "")
    }

    private fun calculateVisualWidth(line: String): Int {
        val stripped = stripAnsi(line)
        var w = 0
        for (ch in stripped) {
            val code = ch.code
            val isWide = (code in 0x1100..0x11FF || code in 0x2E80..0x9FFF ||
                    code in 0xAC00..0xD7AF || code in 0xF900..0xFAFF ||
                    code in 0xFE30..0xFE4F)
            w += if (isWide) 2 else 1
        }
        return w
    }

    // =========================================================================
    // 1. MULTI-SLOT PERSISTENCE BOUNDARY & INTEGRITY STRESS
    // =========================================================================

    @Test
    @DisplayName("Persistence 1.1 — Slot Boundary Validation (-1, 0, 10, 11, 99)")
    fun testPersistenceSlotBoundaryValidation() {
        controller.startSession("KOR")

        // 1. saveSession: allowed strictly for 1..10
        // Slot -1, 0, 11, 99, -999 must return false
        assertFalse(controller.saveSession(-1, "Invalid-1"), "saveSession(-1) must return false")
        assertFalse(controller.saveSession(0, "Invalid0"), "saveSession(0) must return false (slot 0 reserved for autosave)")
        assertFalse(controller.saveSession(11, "Invalid11"), "saveSession(11) must return false")
        assertFalse(controller.saveSession(99, "Invalid99"), "saveSession(99) must return false")
        assertFalse(controller.saveSession(-999, "InvalidNeg"), "saveSession(-999) must return false")

        // Valid boundary slots 1 and 10 must succeed
        assertTrue(controller.saveSession(1, "ValidSlot1"), "saveSession(1) must succeed")
        assertTrue(controller.saveSession(10, "ValidSlot10"), "saveSession(10) must succeed")

        // Autosave explicitly allowed for slot 0 via saveAutosave
        assertTrue(controller.saveAutosave("AutosaveTest"), "saveAutosave must write slot 0")

        // 2. loadSession: allowed for 0..10
        assertFalse(controller.loadSession(-1), "loadSession(-1) must return false")
        assertFalse(controller.loadSession(11), "loadSession(11) must return false (empty act checkpoint slot)")
        assertFalse(controller.loadSession(99), "loadSession(99) must return false")

        assertTrue(controller.loadSession(0), "loadSession(0) must succeed for autosave")
        assertTrue(controller.loadSession(1), "loadSession(1) must succeed")
        assertTrue(controller.loadSession(10), "loadSession(10) must succeed")

        // 3. deleteSession: allowed for 0..10
        assertFalse(controller.deleteSession(-1), "deleteSession(-1) must return false")
        // 11..13 are valid (read-only act checkpoint) slots now; the first invalid slot above the range is 14
        assertFalse(controller.deleteSession(14), "deleteSession(14) must return false")
        assertFalse(controller.deleteSession(99), "deleteSession(99) must return false")

        assertTrue(controller.deleteSession(1), "deleteSession(1) must succeed")
        assertTrue(controller.deleteSession(10), "deleteSession(10) must succeed")

        // 4. getSaveSlot: boundary checks
        assertNull(controller.getSaveSlot(-1), "getSaveSlot(-1) must return null")
        assertNull(controller.getSaveSlot(11), "getSaveSlot(11) must return null")
        assertNull(controller.getSaveSlot(99), "getSaveSlot(99) must return null")
    }

    @Test
    @DisplayName("Persistence 1.2a — Corrupted NationState & TechProgress JSON Recovery")
    fun testPersistenceCorruptedStateAndTechJsonRecovery() {
        controller.startSession("KOR")
        assertTrue(controller.saveSession(3, "BeforeCorruption"))

        // Directly inject malformed/corrupted JSON payloads into tech_progress and nation_states
        DriverManager.getConnection(dbUrl).use { rawConn ->
            rawConn.createStatement().use { stmt ->
                // Corrupt tech_progress JSON columns
                stmt.executeUpdate(
                    "UPDATE tech_progress SET active_projects_json = '{malformed: [broken json' WHERE slot_id = 3"
                )
                stmt.executeUpdate(
                    "UPDATE tech_progress SET unlocked_techs_json = '<<NOT_JSON>>' WHERE slot_id = 3"
                )
                // Corrupt nation_states JSON columns
                stmt.executeUpdate(
                    "UPDATE nation_states SET resources_json = '{\"money\": \"not_a_number\", [corrupt' WHERE slot_id = 3"
                )
                stmt.executeUpdate(
                    "UPDATE nation_states SET economy_json = 'INVALID_JSON_STREAM' WHERE slot_id = 3"
                )
            }
        }

        // Listing save slots must NOT crash when encountering corrupted JSON in nation/tech tables
        val slots = controller.listSaveSlots()
        val slot3 = slots.firstOrNull { it.slotId == 3 }
        assertNotNull(slot3, "Slot 3 metadata must still be readable")

        // Loading session from corrupted slot must safely recover via runCatching
        val loadResult = controller.loadSession(3)
        assertTrue(loadResult, "loadSession(3) must safely recover without crashing")

        // Active projects and completed project IDs must default safely to empty
        assertTrue(controller.activeProjects.isEmpty(), "Corrupted projects JSON must safely parse as empty list")
        assertTrue(controller.completedProjectIds.isEmpty(), "Corrupted unlocked techs JSON must safely parse as empty set")
    }

    @Test
    @DisplayName("Persistence 1.2b — Corrupted event_flags_json Resilient Recovery")
    fun testPersistenceCorruptedEventFlagsVulnerability() {
        controller.startSession("KOR")
        assertTrue(controller.saveSession(5, "BeforeFlagCorruption"))

        // Invalidate event_flags_json in save_games table
        DriverManager.getConnection(dbUrl).use { rawConn ->
            rawConn.createStatement().use { stmt ->
                stmt.executeUpdate(
                    "UPDATE save_games SET event_flags_json = '{\"unclosed\":' WHERE slot_id = 5"
                )
            }
        }

        // Verified fix: GameStateRepository.readSaveGameRecord parses event_flags_json with runCatching,
        // returning safely without throwing JSONException and falling back to empty flags
        val slots = controller.listSaveSlots()
        val slot5 = slots.firstOrNull { it.slotId == 5 }
        assertNotNull(slot5, "Slot 5 must still be listed despite corrupted event_flags_json")
        assertTrue(controller.loadSession(5), "loadSession(5) must recover cleanly")
        assertTrue(controller.activeEventFlags.isEmpty(), "Corrupted event flags must default to empty")
    }

    @Test
    @DisplayName("Persistence 1.3 — Atomic Transaction Rollback on Database Failure")
    fun testPersistenceTransactionRollbackOnFailure() {
        controller.startSession("KOR")
        controller.engine.state.money = 777_000_000.0
        controller.engine.state.turn = 15
        assertTrue(controller.saveSession(4, "Slot4Original"))

        val originalMeta = controller.getSaveSlot(4)
        assertNotNull(originalMeta)
        assertEquals(15, originalMeta?.turnNumber)

        // Attempt an atomic saveGame with a record that violates foreign keys with PRAGMA foreign_keys = ON
        DriverManager.getConnection(dbUrl).use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute("PRAGMA foreign_keys = ON;")
            }
        }

        val saveRecord = SaveGameRecord(
            slotId = 4,
            saveName = "CorruptAttempt",
            currentYear = 2005,
            currentMonth = 6,
            currentTurn = 66,
            playerNationId = "KOR",
            playerNationName = "대한민국",
            playerLeader = "김대중",
            ideology = "민주주의",
            eventFlags = listOf("flag_fail"),
            updatedAt = System.currentTimeMillis()
        )

        val badNations = listOf(
            NationStateRecord(
                slotId = 9999, // Foreign key mismatch with slotId 4
                nationId = "KOR",
                nationName = "대한민국",
                leaderName = "김대중",
                ideology = "민주주의",
                defconLevel = 3,
                tensionIndex = 50.0,
                militaryReadiness = 70,
                resourcesJson = "{}",
                economyJson = "{}",
                militaryJson = "{}",
                domesticJson = "{}",
                intelligenceJson = "{}",
                diplomacyJson = "{}",
                isPlayer = true,
                updatedAt = System.currentTimeMillis()
            )
        )

        // Verifying that if an exception occurs during saveGame, transaction is rolled back
        assertThrows(Exception::class.java) {
            gameDb.saveGame(
                save = saveRecord,
                nations = badNations // violates foreign key to save_games(slot_id = 4)
            )
        }

        // Slot 4 in database must still contain the ORIGINAL data prior to the failed transaction
        val reloaded = gameDb.loadSaveGame(4)
        assertNotNull(reloaded, "Slot 4 must still exist after rollback")
        assertEquals(15, reloaded?.saveGame?.currentTurn, "Turn number must remain 15, not 66")
        assertEquals("Slot4Original", reloaded?.saveGame?.saveName, "Save name must remain Slot4Original")
    }

    @Test
    @DisplayName("Persistence 1.4 — Full Roundtrip State Serialization & Deserialization Fidelity")
    fun testPersistenceRoundtripDataFidelity() {
        controller.startSession("KOR", "대한민국", "김대중")
        controller.engine.state.money = 888_999_111.0
        controller.engine.state.gdp = 654_321_000_000.0
        controller.engine.state.stability = 85.5
        controller.engine.state.publicOpinion = 72.0
        controller.engine.state.techTier = 2
        controller.engine.state.unlockedTechs = 5
        controller.addEventFlags(listOf("flag_sunshine_policy", "flag_semi_fab_online"))

        // Add an active project
        assertTrue(controller.startProject("PROJ_HIGH_SPEED_RAIL"))
        assertEquals(1, controller.activeProjects.size)

        // Save to slot 7
        assertTrue(controller.saveSession(7, "HighFidelitySlot7"))

        // Create a completely separate session with USA
        val newSession = GameSessionController(
            eventRepository = eventRepo,
            gameStateRepository = gameDb,
            audioService = MockAudioEngineService()
        )
        newSession.startSession("USA", "미국", "빌 클린턴")
        assertEquals("USA", newSession.sessionState.value.playerNationId)

        // Restore slot 7 into new session
        assertTrue(newSession.loadSession(7), "loadSession(7) must return true")

        // Assert 100% state restoration fidelity
        assertEquals("KOR", newSession.sessionState.value.playerNationId)
        assertEquals("대한민국", newSession.sessionState.value.playerNationName)
        assertEquals("김대중", newSession.sessionState.value.playerLeaderName)
        assertEquals(85.5, newSession.engine.state.stability, 0.001)
        assertEquals(72.0, newSession.engine.state.publicOpinion, 0.001)
        assertEquals(2, newSession.engine.state.techTier)
        assertEquals(654_321_000_000.0, newSession.engine.state.gdp, 1.0)
        assertEquals(1, newSession.activeProjects.size)
        assertEquals("PROJ_HIGH_SPEED_RAIL", newSession.activeProjects.first().projectId)
        assertTrue(newSession.activeEventFlags.contains("flag_sunshine_policy"))
        assertTrue(newSession.activeEventFlags.contains("flag_semi_fab_online"))
    }

    // =========================================================================
    // 2. 120-TURN AUTOMATED PLAYTHROUGHS FOR KOR, USA, JPN, RUS
    // =========================================================================

    @Test
    @DisplayName("Playthrough 2.1 — 120-Turn Empirical Playthroughs: each nation within its seed band, nobody S")
    fun test120TurnPlaythroughsKoreaUsaJapanRussia() {
        val testNations = listOf("KOR", "USA", "JPN", "RUS")

        for (nationCode in testNations) {
            val session = GameSessionController(
                eventRepository = eventRepo,
                gameStateRepository = GameStateRepository("jdbc:sqlite::memory:"),
                audioService = MockAudioEngineService()
            )
            // B4: coercion dice follow the game seed, so a fixed seed keeps the score assertions deterministic.
            session.startSession(nationCode, gameSeed = 42L)

            val initialGdp = session.engine.state.gdp
            assertTrue(initialGdp > 0.0, "Initial GDP for $nationCode must be positive")

            for (turn in 1..120) {
                // Step 1: Sign briefing
                session.signBriefing()

                // Step 2: Handle crisis
                val crisis = session.crisisState.value
                if (crisis != null && !crisis.isResolved) {
                    val choice = crisis.choices.firstOrNull { it.isAffordable } ?: crisis.choices.first()
                    session.selectCrisisChoice(choice.choiceId)
                }

                // Step 3: Balanced directive & project investment
                if (turn % 12 == 1) {
                    session.submitPlayerCommand("국가 핵심 기간망 통신 인프라 및 전산 보안 투자")
                    val avail = session.getAvailableProjects()
                    val affordable = avail.firstOrNull { it.monthlyCost * 12.0 <= session.engine.state.money }
                    if (affordable != null) {
                        session.startProject(affordable.id)
                    }
                }

                // Step 4: Advance turn
                val snap = session.advanceTurn()

                // Strict empirical invariants
                assertTrue(snap.gdp > 0.0, "Turn $turn $nationCode: GDP must be strictly positive (actual: ${snap.gdp})")
                assertFalse(snap.gdp.isNaN() || snap.gdp.isInfinite(), "Turn $turn $nationCode: GDP must not be NaN/Inf")
                assertTrue(snap.stability > 0.0, "Turn $turn $nationCode: Stability must remain > 0 (actual: ${snap.stability})")
                assertFalse(snap.stability.isNaN() || snap.stability.isInfinite(), "Turn $turn $nationCode: Stability must not be NaN/Inf")
                assertFalse(snap.debt.isNaN() || snap.debt.isInfinite(), "Turn $turn $nationCode: Debt must not be NaN/Inf")

                if (session.sessionState.value.isGameOver) break
            }

            assertTrue(session.sessionState.value.isGameOver, "$nationCode session must finish at turn 120")
            assertEquals(120, session.sessionState.value.turnsCompleted, "$nationCode must complete exactly 120 turns")

            val scorecard = session.sessionState.value.finalScorecard
            assertNotNull(scorecard, "$nationCode scorecard must be generated")
            // BALANCE_PLAN.md B5 strict grading (never S) with §7 T3 seed variance: each set is the nation's grade spread
            // over the harness's 10 seeds (KOR/JPN sit on the B/C line, RUS ends in the GFC trough).
            val allowed = when (nationCode) {
                "USA" -> setOf(HistoryGrade.A, HistoryGrade.B)
                "RUS" -> setOf(HistoryGrade.B, HistoryGrade.C, HistoryGrade.D)
                else -> setOf(HistoryGrade.B, HistoryGrade.C)
            }
            assertTrue(
                scorecard!!.grade in allowed,
                "$nationCode must land in $allowed, but got ${scorecard.grade} with score ${scorecard.totalScore}"
            )
        }
    }

    // =========================================================================
    // 3. ANSI BUNKER RENDERER 67-COLUMN WIDTH COMPLIANCE STRESS
    // =========================================================================

    @Test
    @DisplayName("Renderer 3.1 — 67-Column Width Compliance with CJK & ANSI Codes")
    fun testAnsiBunkerRendererWidthComplianceUnderCJKAndAnsi() {
        val mixedCjkAnsi = "\u001B[31;1m[긴급속보]\u001B[0m " + "\u001B[38;2;0;255;102m초광대역전산망\u001B[0m ".repeat(5)

        // 1. Stress renderBriefing (excluding known buggy footer lines 212/214)
        val briefingState = BriefingReportState(
            folderCode = "NSC-2005-TOP",
            classificationLabel = "TOP SECRET // EYES ONLY",
            title = "동북아 군사 위기 및 나비효과",
            dateFormatted = "2005.08",
            turnNumber = 68,
            personaDisplayName = "풍자적 냉소주의자",
            personaSeed = "[SEED:P1_CYNIC]",
            worldNews = "전 세계적인 유가 급등과 전략물자 품귀 현상이 심화되고 있습니다. $mixedCjkAnsi",
            previousTurnAudit = "지난 달 발행된 긴급 국채는 인플레이션을 자극하지 않고 안정적으로 소화되었습니다.",
            betrayalHazardWarning = "동맹국의 비밀 군사협정 파기 첩보 입수",
            isSigned = false
        )
        val briefingOutput = renderer.renderBriefing(briefingState)
        assertWidthCompliance(briefingOutput, "renderBriefing")

        // 2. Stress renderDiplomacyMatrix with CJK treaties and names
        val diploState = DiplomacyMatrixUiState(
            playerNationId = "KOR",
            playerNationName = "대한민국",
            dateFormatted = "2004.11",
            relations = listOf(
                NationRelationItem(
                    nationId = "USA",
                    nationNameKo = "미국",
                    relationScore = 88.5,
                    statusLabel = "ALLIANCE",
                    treaties = listOf("한미상호방위조약", "한미연합사"),
                    betrayalRisk = 5.2,
                    threatLevel = "LOW"
                ),
                NationRelationItem(
                    nationId = "PRK",
                    nationNameKo = "북한",
                    relationScore = -85.0,
                    statusLabel = "CRISIS",
                    treaties = listOf("정전협정"),
                    betrayalRisk = 95.0,
                    threatLevel = "CRIT"
                )
            ),
            unResolutions = listOf(
                UnResolutionItem(
                    resId = "UNSC Res. 1718",
                    title = "대북 제재 결의",
                    status = "통과",
                    globalCoverage = 92.5
                )
            ),
            p5VetoCount = mapOf("USA" to 0, "RUS" to 2, "CHN" to 1, "GBR" to 0, "FRA" to 0)
        )
        val diploOutput = renderer.renderDiplomacyMatrix(diploState)
        assertWidthCompliance(diploOutput, "renderDiplomacyMatrix")

        // 4. Stress renderCovertOpsBoard
        val covertState = CovertOpsUiState(
            playerNationId = "KOR",
            intelTier = 5,
            maxConcurrentOps = 5,
            counterIntelLevel = 3.5,
            isSweepActive = false,
            activeOps = listOf(
                ActiveCovertOpItem(
                    opId = "OP_BLACK_LOTUS_99",
                    targetCountry = "PRK",
                    opNameKo = "영변 핵시설 사이버 교란",
                    opType = "CYBER",
                    tier = 5,
                    progressPercent = 75,
                    remainingMonths = 3,
                    monthlyCost = 500_000_000.0,
                    successRate = 88.0,
                    detectionRisk = 12.0,
                    blowbackSeverity = "CRIT",
                    description = "적 방공망 제어 바이러스 침투"
                )
            ),
            networks = listOf(
                IntelNetworkItem("PRK", 85, 100),
                IntelNetworkItem("CHN", 60, 75)
            )
        )
        val covertOutput = renderer.renderCovertOpsBoard(covertState)
        assertWidthCompliance(covertOutput, "renderCovertOpsBoard")

        // 5. Stress renderSaveSlots
        val saveSlots = listOf(
            SaveSlotMetadata(
                slotId = 0,
                saveName = "자동저장-2005",
                savedAtTimestamp = System.currentTimeMillis(),
                nationCode = "KOR",
                turnNumber = 45,
                defconLevel = 3,
                treasuryBillions = 150.5,
                domesticStability = 88.0
            ),
            SaveSlotMetadata(
                slotId = 1,
                saveName = "수동저장-전시작전",
                savedAtTimestamp = System.currentTimeMillis(),
                nationCode = "USA",
                turnNumber = 120,
                defconLevel = 4,
                treasuryBillions = 2500.0,
                domesticStability = 95.0
            )
        )
        val saveOutput = renderer.renderSaveSlots(saveSlots)
        assertWidthCompliance(saveOutput, "renderSaveSlots")
    }

    @Test
    @DisplayName("Renderer 3.2 — Truncation of Extreme Header Overflow (>65 cols) in boxLine")
    fun testAnsiBunkerRendererExtremeHeaderOverflowVulnerability() {
        val longClassification = "TOP SECRET // NOFORN // " + "A".repeat(100)
        val briefingState = BriefingReportState(
            folderCode = "NSC-OVERFLOW-TEST",
            classificationLabel = longClassification,
            title = "정례 브리핑",
            dateFormatted = "2000.01",
            turnNumber = 1,
            worldNews = "정상 뉴스",
            previousTurnAudit = "정상 감사"
        )

        val rendered = renderer.renderBriefing(briefingState)
        val offendingLine = rendered.lines().firstOrNull { it.contains("TOP SECRET") }
        assertNotNull(offendingLine, "Offending line containing classification label must exist")

        val visualWidth = calculateVisualWidth(offendingLine!!)
        assertTrue(
            visualWidth <= 69,
            "Visual width $visualWidth must never exceed 69 columns!"
        )
    }

    @Test
    @DisplayName("Renderer 3.3 — Compliant Footer Width (69 cols) in renderBriefing")
    fun testAnsiBunkerRendererBriefingFooterHardcodedOverflowDefect() {
        val standardState = BriefingReportState(
            folderCode = "NSC-NORMAL",
            classificationLabel = "TOP SECRET",
            title = "정례 브리핑",
            dateFormatted = "2000.01",
            turnNumber = 1,
            worldNews = "정상 정세",
            previousTurnAudit = "정상 감사",
            isSigned = false
        )
        val rendered = renderer.renderBriefing(standardState)
        val footerUnsigned = rendered.lines().firstOrNull { it.contains("통치권자 열람 완료") }
        assertNotNull(footerUnsigned, "Footer line must exist in renderBriefing output")

        val widthUnsigned = calculateVisualWidth(footerUnsigned!!)
        assertEquals(69, widthUnsigned, "renderBriefing unsigned footer width is 69 cols")

        val signedState = standardState.copy(isSigned = true)
        val renderedSigned = renderer.renderBriefing(signedState)
        val footerSigned = renderedSigned.lines().firstOrNull { it.contains("통치권자 서명 및 결재 완료") }
        assertNotNull(footerSigned, "Signed footer line must exist")
        val widthSigned = calculateVisualWidth(footerSigned!!)
        assertEquals(69, widthSigned, "renderBriefing signed footer width is 69 cols")
    }

    @Test
    @DisplayName("Renderer 3.4 — Crisis Modal Header Line Width Compliant (<= 69 cols)")
    fun testAnsiBunkerRendererCrisisModalHeaderOverflowDefect() {
        val crisisModalState = CrisisModalState(
            eventId = "CRISIS_TEST_01",
            category = "군사 충돌",
            title = "동해상 미확인 잠수함 침투 사태",
            dateFormatted = "2003.04",
            description = "영해 침범 잠수함에 대한 격침 명령과 외교적 항의 사이에서 결단이 요구됩니다.",
            alertHeader = "CRITICAL DEFCON ESCALATION",
            defconLevel = 2,
            isBlackSwan = true,
            imageFallbackKey = "SUBMARINE_DETECTED"
        )
        val rendered = renderer.renderCrisisModal(crisisModalState)
        val headerLine = rendered.lines().firstOrNull { it.contains("카테고리:") }
        assertNotNull(headerLine, "Category/Date/Title header line must exist in renderCrisisModal")

        val width = calculateVisualWidth(headerLine!!)
        assertTrue(width <= 69, "renderCrisisModal header width $width must be <= 69 cols")
    }

    private fun assertWidthCompliance(renderedText: String, viewName: String) {
        val lines = renderedText.lines()
        for ((idx, line) in lines.withIndex()) {
            if (line.isBlank()) continue
            val visualWidth = calculateVisualWidth(line)
            assertTrue(
                visualWidth <= 69,
                "[$viewName Line ${idx + 1}] Visual width $visualWidth exceeds 69 columns! Offending line:\n$line"
            )
        }
    }
}
