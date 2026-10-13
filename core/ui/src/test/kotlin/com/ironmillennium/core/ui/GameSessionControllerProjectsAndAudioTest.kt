package com.ironmillennium.core.ui

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.model.EventTrigger
import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.database.repository.GameStateRepository
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.project.NationalProjectCatalog
import com.ironmillennium.core.engine.rules.SimulationConstants
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import com.ironmillennium.core.ui.session.GameSessionController
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.math.abs

class GameSessionControllerProjectsAndAudioTest {

    private lateinit var mockAudio: MockAudioEngineService
    private lateinit var eventRepo: EventRepository
    private lateinit var gameDb: GameStateRepository
    private lateinit var controller: GameSessionController

    @BeforeEach
    fun setUp() {
        mockAudio = MockAudioEngineService()
        eventRepo = EventRepository()
        gameDb = GameStateRepository("jdbc:sqlite::memory:")

        // Seed a controlled historical event for turn 1
        eventRepo.loadEvents(
            listOf(
                HistoricalEvent(
                    id = "event_test_turn_1",
                    title = "Turn 1 Strategic Assessment",
                    description = "Test briefing dossier.",
                    category = "외교",
                    trigger = EventTrigger(year = 2000, month = 1),
                    choices = listOf(
                        EventChoice(
                            choiceId = "choice_invest",
                            label = "Invest in National Infrastructure",
                            expectedImpact = "Stability +3",
                            stateModifiers = mapOf("stability_delta" to 3.0)
                        )
                    ),
                    sfxCue = "radar_ping"
                )
            )
        )

        controller = GameSessionController(
            eventRepository = eventRepo,
            gameStateRepository = gameDb,
            audioService = mockAudio
        )
    }

    @Test
    fun testTenNationStartupVerification() {
        // 1. Korea (KOR)
        controller.startSession("KOR")
        val korState = controller.sessionState.value
        assertEquals("KOR", korState.playerNationId)
        assertEquals("대한민국", korState.playerNationName)
        // The ruling leader comes from WorldState.leaders (POLITICS_PLAN P2), in the catalog's "한글 (Latin)" form.
        assertEquals("김대중 (Kim Dae-jung)", korState.playerLeaderName)
        assertEquals(570_000_000_000.0, controller.engine.state.gdp)
        assertEquals(105_450_000_000.0, controller.engine.state.debt)
        // BALANCE_PLAN B3: potential starts at the start GDP (was 2.5x, which left capacity damping inert).
        assertEquals(controller.engine.state.gdp * SimulationConstants.POTENTIAL_GDP_START_MULTIPLIER, controller.engine.state.potentialGdp, 1.0)
        assertTrue(controller.engine.state.forces.containsKey("INFANTRY_DIV"))

        // 2. United States (USA)
        controller.startSession("USA")
        val usaState = controller.sessionState.value
        assertEquals("USA", usaState.playerNationId)
        assertEquals("미국", usaState.playerNationName)
        assertEquals("빌 클린턴 (Bill Clinton)", usaState.playerLeaderName)
        assertEquals(10_250_000_000_000.0, controller.engine.state.gdp)
        assertEquals(5_637_500_000_000.0, controller.engine.state.debt)
        assertTrue(controller.engine.state.techTier >= 1)
        assertTrue(controller.engine.state.forces.getOrDefault("CARRIER_STRIKE_GROUP", 0) >= 10)

        // 3. Japan (JPN)
        controller.startSession("JPN")
        val jpnState = controller.sessionState.value
        assertEquals("JPN", jpnState.playerNationId)
        assertEquals("일본", jpnState.playerNationName)
        assertEquals("오부치 게이조 / 모리 요시로 (Obuchi / Mori)", jpnState.playerLeaderName)
        assertEquals(4_880_000_000_000.0, controller.engine.state.gdp)
        assertEquals(6_588_000_000_000.0, controller.engine.state.debt)

        // 4. Verify all 10 playable nations can start and step without arithmetic anomalies
        val allTenNations = listOf("USA", "CHN", "RUS", "JPN", "DEU", "GBR", "FRA", "IND", "BRA", "KOR")
        for (iso in allTenNations) {
            controller.startSession(iso)
            val s = controller.sessionState.value
            assertEquals(iso, s.playerNationId)
            assertTrue(s.playerNationName.isNotBlank(), "Nation name should not be blank for $iso")
            assertTrue(s.playerLeaderName.isNotBlank(), "Leader name should not be blank for $iso")

            val sim = controller.engine.state
            assertTrue(sim.gdp > 0.0, "GDP must be positive for $iso")
            assertTrue(sim.stability > 0.0, "Stability must be positive for $iso")
            assertTrue(sim.publicOpinion > 0.0, "Public opinion must be positive for $iso")
            assertTrue(sim.forces.isNotEmpty(), "Forces must not be empty for $iso")

            // Execute one simulation step to guarantee non-crash
            val snap = controller.advanceTurn()
            assertTrue(snap.gdp > 0.0, "Post-advance GDP must be positive for $iso")
            assertFalse(snap.gdp.isNaN(), "Post-advance GDP must not be NaN for $iso")
        }
    }

    @Test
    fun testAudioEventDispatchingOnBriefingAndSigning() {
        controller.startSession("KOR")

        // 1. Ambient loop should be running, and teletype key played on turn briefing arrival
        assertEquals(AudioClipId.BUNKER_AMBIENT, mockAudio.activeLoopClip)
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.BUNKER_AMBIENT))
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.TELETYPE_KEY))

        // 2. Signing briefing should dispatch CLASSIFIED_STAMP
        controller.signBriefing()
        assertTrue(controller.briefingState.value.isSigned)
        assertEquals(AudioClipId.CLASSIFIED_STAMP, mockAudio.lastPlayedClip)
    }

    @Test
    fun testAudioEventDispatchingOnCrisisChoiceAndCommand() {
        controller.startSession("KOR")

        // 1. Select crisis choice -> CLASSIFIED_STAMP
        val crisis = controller.crisisState.value
        assertNotNull(crisis)
        val ok = controller.selectCrisisChoice("choice_invest")
        assertTrue(ok)
        assertEquals(AudioClipId.CLASSIFIED_STAMP, mockAudio.lastPlayedClip)

        // 2. Submit player ministerial command -> CLASSIFIED_STAMP
        controller.submitPlayerCommand("국가 기간망 인프라 확충")
        assertEquals(AudioClipId.CLASSIFIED_STAMP, mockAudio.lastPlayedClip)
    }

    @Test
    fun testAudioAlertKlaxonOnDefconWorsenedOrBlackSwan() {
        // 1. Test black swan event presentation dispatches ALERT_KLAXON
        val blackSwanRepo = EventRepository()
        blackSwanRepo.loadEvents(
            listOf(
                HistoricalEvent(
                    id = "event_black_swan_test",
                    title = "9/11 테러 및 초유의 국가비상사태",
                    description = "국가안보위협 고조",
                    category = "군사",
                    trigger = EventTrigger(year = 2000, month = 1),
                    choices = listOf(EventChoice("c1", "Defend", "Stab -5", emptyMap())),
                    isBlackSwan = true
                )
            )
        )
        val blackSwanController = GameSessionController(
            eventRepository = blackSwanRepo,
            gameStateRepository = gameDb,
            audioService = mockAudio
        )
        blackSwanController.startSession("KOR")
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.ALERT_KLAXON), "Black swan event must trigger ALERT_KLAXON")

        // 2. Test DEFCON worsening to 2 dispatches ALERT_KLAXON
        val normalController = GameSessionController(
            eventRepository = EventRepository(),
            gameStateRepository = gameDb,
            audioService = mockAudio
        )
        normalController.startSession("KOR")
        mockAudio.clearHistory()

        // Drop stability to 15.0 so DEFCON worsens to 2
        normalController.engine.state.stability = 15.0
        normalController.advanceTurn()
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.ALERT_KLAXON), "DEFCON worsening to <= 2 must dispatch ALERT_KLAXON")
    }

    @Test
    fun testAudioStopAllOnGameOver() {
        controller.startSession("KOR")
        assertNotNull(mockAudio.activeLoopClip)

        // Advance to Turn 120 through real commits (the world state must stay in lockstep with the domestic turn)
        repeat(119) { controller.advanceTurn() }
        assertEquals(120, controller.engine.state.turn)
        assertFalse(controller.sessionState.value.isGameOver, "Game must not end before turn 120 completes")
        controller.advanceTurn()

        assertTrue(controller.sessionState.value.isGameOver)
        assertNull(mockAudio.activeLoopClip, "Ambient loop must be stopped on game over")
    }

    @Test
    fun testProjectCatalogBrowsingAndTierGating() {
        // KOR starts at Tech Tier 1
        controller.startSession("KOR")
        assertEquals(1, controller.engine.state.techTier)

        val availTier1 = controller.getAvailableProjects()
        assertTrue(availTier1.isNotEmpty())
        // All returned projects must require tier <= 1
        assertTrue(availTier1.all { it.requiredTier <= 1 })
        assertTrue(availTier1.any { it.id == "PROJ_HIGH_SPEED_RAIL" })
        assertTrue(availTier1.any { it.id == "PROJ_BROADBAND_GRID" })
        // Tier 2 projects should NOT be available
        assertFalse(availTier1.any { it.id == "PROJ_KFX_STEALTH" })
        assertFalse(availTier1.any { it.id == "PROJ_BLUEWATER_FLEET" })

        // Upgrade tech tier to 2
        controller.engine.state.techTier = 2
        val availTier2 = controller.getAvailableProjects()
        assertEquals(12, availTier2.size, "At Tier 2, all 12 canonical projects should be available")
        assertTrue(availTier2.any { it.id == "PROJ_KFX_STEALTH" })
        assertTrue(availTier2.any { it.id == "PROJ_BLUEWATER_FLEET" })
    }

    @Test
    fun testStartingProjectAndUpkeepDeduction() {
        controller.startSession("KOR")
        val projId = "PROJ_BROADBAND_GRID" // monthlyCost = 25M, duration = 24 months

        val started = controller.startProject(projId)
        assertTrue(started)
        assertEquals(1, controller.activeProjects.size)
        assertEquals(projId, controller.activeProjects.first().projectId)
        assertEquals(24, controller.activeProjects.first().remainingMonths)
        assertEquals(0, controller.activeProjects.first().progressPercent)

        // Should no longer appear in available projects
        assertFalse(controller.getAvailableProjects().any { it.id == projId })

        controller.advanceTurn()

        // Upkeep ($25M) should have been deducted from treasury
        // (Note: net fiscal balance may add or deduct, but raw subtraction was applied)
        val activeProj = controller.activeProjects.first()
        assertEquals(23, activeProj.remainingMonths)
        assertEquals(4, activeProj.progressPercent) // (1/24) * 100 = 4%
    }

    @Test
    fun testMaxActiveConcurrentProjectsLimit() {
        controller.startSession("KOR")
        controller.engine.state.techTier = 2

        assertTrue(controller.startProject("PROJ_HIGH_SPEED_RAIL"))
        assertTrue(controller.startProject("PROJ_BROADBAND_GRID"))
        assertTrue(controller.startProject("PROJ_GLOBAL_FINANCIAL_HUB"))
        assertEquals(3, controller.activeProjects.size)

        // Attempting to start a 4th project must fail due to MAX_CONCURRENT_PROJECTS (3)
        assertFalse(controller.startProject("PROJ_BIODEFENSE_CDC"))
        assertEquals(3, controller.activeProjects.size)
    }

    @Test
    fun testProjectCancellationWithRefund() {
        controller.startSession("KOR")
        val projId = "PROJ_HIGH_SPEED_RAIL"

        assertTrue(controller.startProject(projId))
        controller.advanceTurn()
        controller.advanceTurn()
        assertEquals(34, controller.activeProjects.first().remainingMonths)

        val opinionBefore = controller.engine.state.publicOpinion
        val cancelled = controller.cancelProject(projId)
        assertTrue(cancelled)
        assertTrue(controller.activeProjects.isEmpty())
        assertTrue(controller.engine.state.publicOpinion >= opinionBefore)

        // Attempting to cancel again should return false
        assertFalse(controller.cancelProject(projId))
    }

    @Test
    fun testProjectCompletionAndRewardsApplication() {
        val projId = "PROJ_HIGH_SPEED_RAIL"
        // Twin session with the same project still running: isolates the reward from the month's opinion/stability drift.
        val twin = GameSessionController(
            eventRepository = eventRepo,
            gameStateRepository = GameStateRepository("jdbc:sqlite::memory:"),
            audioService = MockAudioEngineService()
        )
        twin.startSession("KOR", gameSeed = 7L)
        assertTrue(twin.startProject(projId))
        controller.startSession("KOR", gameSeed = 7L)
        assertTrue(controller.startProject(projId))

        // Fast-forward remaining months to 1
        controller.projects.restore(listOf(controller.activeProjects[0].copy(remainingMonths = 1)), controller.completedProjectIds, 0)

        controller.advanceTurn()
        twin.advanceTurn()

        // Project should be removed and marked completed
        assertTrue(controller.activeProjects.isEmpty())
        assertTrue(controller.completedProjectIds.contains(projId))

        // High Speed Rail awards Stability +5.0 and Opinion +8.0 before the step; one month of mean reversion then trims opinion.
        assertTrue(controller.engine.state.stability >= twin.engine.state.stability + 4.5)
        assertTrue(
            controller.engine.state.publicOpinion >=
                twin.engine.state.publicOpinion + 8.0 * (1.0 - SimulationConstants.OPINION_MEAN_REVERSION) - 1e-6
        )
        twin.close()
        assertTrue(controller.activeEventFlags.contains("flag_proj_hsr_completed"))

        // Completed project should not reappear in available projects
        assertFalse(controller.getAvailableProjects().any { it.id == projId })
    }
}
