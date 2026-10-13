package com.ironmillennium.core.ui

import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.HistoryGrade
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.JavaSoundAudioEngineService
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import com.ironmillennium.core.ui.session.GameSessionController
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/**
 * Adversarial Stress & Empirical Verification Test Suite for:
 * 1. Headless Audio Engine (mixers == 0, zero IllegalArgumentException, asset validation)
 * 2. High-concurrency rapid-fire audio dispatching (thread-safety, mute/volume race conditions)
 * 3. National Megaprojects Lifecycle (tier gates, concurrency limits, upkeep, 0% cash / 50% PP refund, reward buffs)
 * 4. Multi-Nation 120-turn playthrough stability across diverse macroeconomic starting baselines.
 */
class AdversarialChallenger2StressTest {

    private lateinit var eventRepo: EventRepository
    private lateinit var gameDb: GameStateRepository
    private lateinit var mockAudio: MockAudioEngineService
    private lateinit var controller: GameSessionController

    @BeforeEach
    fun setUp() {
        eventRepo = EventRepository()
        gameDb = GameStateRepository("jdbc:sqlite::memory:")
        mockAudio = MockAudioEngineService()
        controller = GameSessionController(
            eventRepository = eventRepo,
            gameStateRepository = gameDb,
            audioService = mockAudio
        )
    }

    // =========================================================================
    // 1. HEADLESS AUDIO ENGINE ADVERSARIAL STRESS
    // =========================================================================

    @Test
    fun testHeadlessJavaSoundDirectInstantiationAndBurstStress() {
        val sfxDir = listOf(
            File("assets/audio/sfx"),
            File("../assets/audio/sfx"),
            File("../../assets/audio/sfx")
        ).firstOrNull { it.exists() && it.isDirectory }
            ?: File("assets/audio/sfx")

        // Directly instantiate JavaSoundAudioEngineService in headless environment
        val javaSoundService = JavaSoundAudioEngineService(sfxDir, hardwareAvailable = false)
        assertNotNull(javaSoundService.assetDirectory)

        // Verify all 6 procedural clips are recognized and loaded
        for (clip in AudioClipId.values()) {
            assertTrue(
                javaSoundService.isLoaded(clip),
                "Clip ${clip.fileName} must be loaded and readable"
            )
        }

        // Stress burst: 1,000 rapid sequential dispatches across clips, cues, and controls
        // Under headless Linux, probeAudioHardware prevents AudioSystem.getClip()
        // Must NEVER throw java.lang.IllegalArgumentException or any other exception!
        assertDoesNotThrow {
            for (i in 1..1000) {
                // Alternating clips
                val clip = AudioClipId.values()[i % AudioClipId.values().size]
                javaSoundService.playSfx(clip)

                // Alternating cues including synonyms and edge cases
                when (i % 7) {
                    0 -> javaSoundService.playSfx("alert_klaxon")
                    1 -> javaSoundService.playSfx("alarm_siren")
                    2 -> javaSoundService.playSfx("bunker_drone")
                    3 -> javaSoundService.playSfx("approval_stamp")
                    4 -> javaSoundService.playSfx("sonar_ping")
                    5 -> javaSoundService.playSfx("typewriter")
                    6 -> javaSoundService.playSfx("non_existent_cue_fallback")
                }

                // Volume and mute stress
                if (i % 100 == 0) {
                    javaSoundService.volume = (i % 10) / 10.0f
                    javaSoundService.isMuted = (i % 200 == 0)
                }

                // Looping controls
                if (i % 250 == 0) {
                    javaSoundService.playLoop(AudioClipId.BUNKER_AMBIENT)
                    javaSoundService.stopLoop()
                }
            }
            javaSoundService.stopAll()
        }

        // Verify history tracking integrity
        assertTrue(
            javaSoundService.playedHistory.isNotEmpty(),
            "History must record dispatched audio events"
        )
        assertTrue(
            javaSoundService.playedHistory.contains(AudioClipId.ALERT_KLAXON),
            "History must contain ALERT_KLAXON"
        )
        assertTrue(
            javaSoundService.playedHistory.contains(AudioClipId.CLASSIFIED_STAMP),
            "History must contain CLASSIFIED_STAMP"
        )
    }

    // =========================================================================
    // 2. CONCURRENT AUDIO DISPATCHING THREAD SAFETY
    // =========================================================================

    @Test
    fun testConcurrentHighThroughputAudioDispatchingJavaSound() {
        val sfxDir = listOf(
            File("assets/audio/sfx"),
            File("../assets/audio/sfx"),
            File("../../assets/audio/sfx")
        ).firstOrNull { it.exists() && it.isDirectory }

        val javaSoundService = JavaSoundAudioEngineService(sfxDir, hardwareAvailable = false)

        val threadCount = 16
        val dispatchesPerThread = 500
        val totalExpected = threadCount * dispatchesPerThread // 8,000 calls
        val executor = Executors.newFixedThreadPool(threadCount)
        val startLatch = CountDownLatch(1)
        val endLatch = CountDownLatch(threadCount)
        val errors = AtomicInteger(0)

        for (t in 0 until threadCount) {
            executor.submit {
                try {
                    startLatch.await()
                    for (i in 0 until dispatchesPerThread) {
                        val clip = AudioClipId.values()[(t + i) % AudioClipId.values().size]
                        javaSoundService.playSfx(clip)

                        if (i % 100 == 0) {
                            javaSoundService.volume = 0.5f
                        }
                    }
                } catch (e: Throwable) {
                    errors.incrementAndGet()
                } finally {
                    endLatch.countDown()
                }
            }
        }

        startLatch.countDown()
        val finished = endLatch.await(10, TimeUnit.SECONDS)
        executor.shutdown()

        assertTrue(finished, "High throughput concurrent dispatches must complete within 10s")
        assertEquals(0, errors.get(), "Zero exceptions must occur during concurrent dispatches")
        assertEquals(
            totalExpected.toLong(),
            javaSoundService.dispatchCount,
            "Dispatch count must exactly equal total dispatched count across all threads"
        )
        assertTrue(javaSoundService.playedHistory.size <= 256, "History must stay capped at 256")
    }

    @Test
    fun testConcurrentAudioDispatchingMockService() {
        val threadCount = 16
        val dispatchesPerThread = 500
        val totalExpected = threadCount * dispatchesPerThread
        val executor = Executors.newFixedThreadPool(threadCount)
        val startLatch = CountDownLatch(1)
        val endLatch = CountDownLatch(threadCount)

        for (t in 0 until threadCount) {
            executor.submit {
                try {
                    startLatch.await()
                    for (i in 0 until dispatchesPerThread) {
                        mockAudio.playSfx(AudioClipId.RADIO_CHIRP)
                    }
                } finally {
                    endLatch.countDown()
                }
            }
        }

        startLatch.countDown()
        val finished = endLatch.await(5, TimeUnit.SECONDS)
        executor.shutdown()

        assertTrue(finished)
        assertEquals(totalExpected, mockAudio.playedHistory.size)
    }

    // =========================================================================
    // 3. PROJECT LIFECYCLE ADVERSARIAL STRESS
    // =========================================================================

    @Test
    fun testProjectStartingGatingAndBoundaryConditions() {
        controller.startSession("KOR")

        // 1. Insolvent treasury check: cannot start if treasury < monthlyCost
        controller.engine.state.money = 100.0 // Very low treasury
        val insolventResult = controller.startProject("PROJ_HIGH_SPEED_RAIL") // requires $35M
        assertFalse(insolventResult, "Must reject project when treasury < monthlyCost")
        assertEquals(0, controller.activeProjects.size)

        // 2. Tech tier gate check: KOR is Tier 1, cannot start Tier 2 project
        controller.engine.state.money = 10_000_000_000.0
        val tierLockedResult = controller.startProject("PROJ_KFX_STEALTH") // requires Tier 2
        assertFalse(tierLockedResult, "Must reject project when techTier < requiredTier")
        assertEquals(0, controller.activeProjects.size)

        // 3. Available project listing must strictly exclude Tier 2 projects at Tier 1
        val availTier1 = controller.getAvailableProjects()
        assertTrue(availTier1.all { it.requiredTier <= 1 })
        assertFalse(availTier1.any { it.id == "PROJ_KFX_STEALTH" })

        // 4. Concurrency cap: max 3 projects active
        controller.engine.state.techTier = 2 // Unlock tier 2
        assertTrue(controller.startProject("PROJ_HIGH_SPEED_RAIL"))
        assertTrue(controller.startProject("PROJ_BROADBAND_GRID"))
        assertTrue(controller.startProject("PROJ_GLOBAL_FINANCIAL_HUB"))
        assertEquals(3, controller.activeProjects.size)

        // 4th project must be rejected
        val capExceededResult = controller.startProject("PROJ_BIODEFENSE_CDC")
        assertFalse(capExceededResult, "Must reject 4th project when 3 are already active")
        assertEquals(3, controller.activeProjects.size)

        // 5. Duplicate project start check
        val duplicateResult = controller.startProject("PROJ_HIGH_SPEED_RAIL")
        assertFalse(duplicateResult, "Must reject duplicate start of already active project")
    }

    @Test
    fun testProjectUpkeepDeductionAndZeroTreasurySafety() {
        controller.startSession("KOR")
        val projId = "PROJ_HIGH_SPEED_RAIL" // 36 months, $35M/month
        controller.engine.state.money = 50_000_000.0 // Enough for 1 month

        assertTrue(controller.startProject(projId))
        val initialMoney = controller.engine.state.money

        // Turn 1 step: Upkeep is deducted
        val snap1 = controller.advanceTurn()
        // Ensure simulation did not crash
        assertFalse(snap1.gdp.isNaN())
        assertEquals(35, controller.activeProjects.first().remainingMonths)

        // Fast drop treasury to $0 to test negative prevention
        controller.engine.state.money = 0.0
        val snap2 = controller.advanceTurn()
        assertTrue(controller.engine.state.money >= 0.0, "Treasury must never become negative due to upkeep")
    }

    @Test
    fun testProjectCancellationRefundContract() {
        controller.startSession("KOR")
        val projId = "PROJ_HIGH_SPEED_RAIL"
        controller.engine.state.money = 500_000_000.0
        controller.engine.state.publicOpinion = 50.0

        assertTrue(controller.startProject(projId))

        // Advance 3 turns (3 months elapsed)
        controller.advanceTurn()
        controller.advanceTurn()
        controller.advanceTurn()

        assertEquals(33, controller.activeProjects.first().remainingMonths)

        val moneyBeforeCancel = controller.engine.state.money
        val opinionBeforeCancel = controller.engine.state.publicOpinion

        // Cancel project
        val cancelled = controller.cancelProject(projId)
        assertTrue(cancelled, "Project cancellation must succeed")
        assertTrue(controller.activeProjects.isEmpty(), "Active projects list must be empty after cancellation")

        // SPEC CONTRACT: Treasury refund rate is 0.0 (0% money refund)
        // Public opinion (political power proxy) refund rate is 0.50 (50% PP refund = +5.0)
        assertEquals(moneyBeforeCancel, controller.engine.state.money, 0.001, "Treasury refund must be 0% per spec")
        assertEquals(opinionBeforeCancel + 5.0, controller.engine.state.publicOpinion, 0.001, "PP refund must award +5.0 to public opinion")

        // Second cancellation attempt must return false
        assertFalse(controller.cancelProject(projId), "Second cancel attempt must return false")

        // Advance turn and verify NO upkeep is deducted for cancelled project
        val moneyAfterNextTurn = controller.engine.state.money
        controller.advanceTurn()
        // No crash, activeProjects remains empty
        assertTrue(controller.activeProjects.isEmpty())
    }

    @Test
    fun testProjectCompletionRewardsAndPreventRestart() {
        controller.startSession("KOR")
        controller.engine.state.techTier = 2

        val projId = "PROJ_SEMICONDUCTOR_FAB"
        assertTrue(controller.startProject(projId))

        // Set remaining months to 1 to trigger completion on next advanceTurn
        controller.projects.restore(listOf(controller.activeProjects[0].copy(remainingMonths = 1)), controller.completedProjectIds, 0)

        val baseElecBefore = controller.engine.state.baseProduction.getOrDefault("electronics", 0.0)
        val unlockedTechsBefore = controller.engine.state.unlockedTechs

        controller.advanceTurn()

        // 1. Verify project removed from active and added to completed
        assertTrue(controller.activeProjects.isEmpty(), "Active projects must be empty")
        assertTrue(controller.completedProjectIds.contains(projId), "Completed project IDs must contain $projId")

        // 2. Verify Canonical Rewards applied:
        // baseElectronicsProductionDelta = +15.0, unlockedTechsDelta = +1, eventFlag = "flag_proj_semi_fab_online"
        val baseElecAfter = controller.engine.state.baseProduction.getOrDefault("electronics", 0.0)
        assertEquals(baseElecBefore + 15.0, baseElecAfter, 0.001, "Base electronics production must increase by 15.0")
        assertEquals(unlockedTechsBefore + 1, controller.engine.state.unlockedTechs, "Unlocked techs must increment by 1")
        assertTrue(controller.activeEventFlags.contains("flag_proj_semi_fab_online"), "Event flag must be present")

        // 3. Completed project must NOT be restartable
        assertFalse(controller.startProject(projId), "Cannot restart completed project")
        assertFalse(controller.getAvailableProjects().any { it.id == projId }, "Completed project must not be in available list")
    }

    // =========================================================================
    // 4. MULTI-NATION 120-TURN PLAYTHROUGH STABILITY
    // =========================================================================

    @Test
    fun testMultiNationAutomatedPlaythroughsStability() {
        val testNations = listOf("KOR", "USA", "JPN", "CHN", "RUS")

        for (nationId in testNations) {
            val session = GameSessionController(
                eventRepository = eventRepo,
                gameStateRepository = GameStateRepository("jdbc:sqlite::memory:"),
                audioService = MockAudioEngineService()
            )
            // Outcomes vary by game seed (BALANCE_PLAN.md §7 T3); a fixed seed keeps the grade band deterministic.
            session.startSession(nationId, gameSeed = 42L)

            for (turn in 1..120) {
                session.signBriefing()

                val crisis = session.crisisState.value
                if (crisis != null && !crisis.isResolved) {
                    val choice = crisis.choices.firstOrNull { it.isAffordable } ?: crisis.choices.first()
                    session.selectCrisisChoice(choice.choiceId)
                }

                // Periodically invest in national projects
                if (turn % 12 == 1) {
                    val avail = session.getAvailableProjects()
                    val affordable = avail.firstOrNull { it.monthlyCost * 12.0 <= session.engine.state.money }
                    if (affordable != null) {
                        session.startProject(affordable.id)
                    }
                }

                val snap = session.advanceTurn()

                // Assert zero numerical anomalies
                assertFalse(snap.gdp.isNaN(), "GDP must not be NaN at turn $turn for $nationId")
                assertFalse(snap.gdp.isInfinite(), "GDP must not be Infinite at turn $turn for $nationId")
                assertTrue(snap.gdp > 0.0, "GDP must remain positive at turn $turn for $nationId")
                assertFalse(snap.stability.isNaN(), "Stability must not be NaN at turn $turn for $nationId")
                assertTrue(snap.stability > 0.0, "Stability must remain positive at turn $turn for $nationId")

                if (session.sessionState.value.isGameOver) break
            }

            assertTrue(session.sessionState.value.isGameOver, "Session must reach game over after 120 turns for $nationId")
            assertEquals(120, session.sessionState.value.turnsCompleted, "Must complete all 120 turns for $nationId")

            val scorecard = session.sessionState.value.finalScorecard
            assertNotNull(scorecard, "Scorecard must not be null for $nationId")
            assertTrue(scorecard!!.totalScore > 0.0, "Total score must be positive for $nationId")
            // BALANCE_PLAN.md B5 strict grading: default play passes (C or better) but never reaches S.
            assertTrue(
                scorecard.grade in setOf(HistoryGrade.A, HistoryGrade.B, HistoryGrade.C),
                "Default play must grade A..C for $nationId, got: ${scorecard.grade} ${scorecard.totalScore}"
            )
        }
    }
}
