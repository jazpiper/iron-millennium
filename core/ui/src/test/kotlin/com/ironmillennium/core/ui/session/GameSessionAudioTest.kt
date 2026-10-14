package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.EventChoice
import com.ironmillennium.core.database.repository.EventRepository
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.MockAudioEngineService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/** Which clips the session dispatches on briefing, signing, crisis choices, commands, alerts and game over. */
class GameSessionAudioTest {

    @JvmField
    @RegisterExtension
    val sessions = SessionHarness()

    private val mockAudio = MockAudioEngineService()

    private fun korSession(events: EventRepository = turnOneCrisis()): GameSessionController =
        sessions.controller(events = events, audio = mockAudio).also { it.startSession("KOR") }

    private fun turnOneCrisis() = singleCrisisRepo(
        "event_test_turn_1",
        EventChoice("choice_invest", "Invest in National Infrastructure", "Stability +3", mapOf("stability_delta" to 3.0)),
        category = "외교",
        sfxCue = "radar_ping"
    )

    @Test
    fun briefingArrivalPlaysAmbientAndTeletypeAndSigningStamps() {
        val controller = korSession()
        assertEquals(AudioClipId.BUNKER_AMBIENT, mockAudio.activeLoopClip)
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.BUNKER_AMBIENT))
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.TELETYPE_KEY))

        controller.signBriefing()
        assertTrue(controller.briefingState.value.isSigned)
        assertEquals(AudioClipId.CLASSIFIED_STAMP, mockAudio.lastPlayedClip)
    }

    @Test
    fun crisisChoiceAndPlayerCommandStamp() {
        val controller = korSession()
        assertNotNull(controller.crisisState.value)
        assertTrue(controller.selectCrisisChoice("choice_invest"))
        assertEquals(AudioClipId.CLASSIFIED_STAMP, mockAudio.lastPlayedClip)

        controller.submitPlayerCommand("국가 기간망 인프라 확충")
        assertEquals(AudioClipId.CLASSIFIED_STAMP, mockAudio.lastPlayedClip)
    }

    @Test
    fun blackSwanCrisisAndDefconWorseningSoundTheKlaxon() {
        korSession(singleCrisisRepo("event_black_swan_test", EventChoice("c1", "Defend", "Stab -5", emptyMap()), category = "군사", isBlackSwan = true))
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.ALERT_KLAXON), "Black swan event must trigger ALERT_KLAXON")

        val normal = korSession(EventRepository())
        mockAudio.clearHistory()
        normal.engine.state.stability = 15.0 // DEFCON worsens to 2
        normal.advanceTurn()
        assertTrue(mockAudio.playedHistory.contains(AudioClipId.ALERT_KLAXON), "DEFCON worsening to <= 2 must dispatch ALERT_KLAXON")
    }

    @Test
    fun ambientLoopStopsOnlyWhenTheCampaignEndsAtTurn120() {
        val controller = korSession()
        assertNotNull(mockAudio.activeLoopClip)

        repeat(119) { controller.advanceTurn() }
        assertEquals(120, controller.engine.state.turn)
        assertFalse(controller.sessionState.value.isGameOver, "Game must not end before turn 120 completes")
        controller.advanceTurn()

        assertTrue(controller.sessionState.value.isGameOver)
        assertNull(mockAudio.activeLoopClip, "Ambient loop must be stopped on game over")
    }
}
