package com.ironmillennium.core.ui.session

import com.ironmillennium.core.database.model.HistoricalEvent
import com.ironmillennium.core.ui.audio.AudioClipId
import com.ironmillennium.core.ui.audio.AudioEngineService

/** Session audio cues: ambient loop, briefing/stamp SFX and crisis / DEFCON-escalation alarms. */
class SessionAudioDirector(val service: AudioEngineService) {

    private var previousDefcon: Int = 5

    fun resetDefcon(defcon: Int) {
        previousDefcon = defcon
    }

    fun startAmbient() = service.playLoop(AudioClipId.BUNKER_AMBIENT)

    fun briefingArrived() = service.playSfx(AudioClipId.TELETYPE_KEY)

    fun stamp() = service.playSfx(AudioClipId.CLASSIFIED_STAMP)

    /** Klaxon for DEFCON <= 2, black swans or a worsening into DEFCON <= 2; otherwise the crisis' own cue. */
    fun turnPrepared(crisis: HistoricalEvent?, defcon: Int) {
        val defconWorsened = previousDefcon > defcon && defcon <= 2
        previousDefcon = defcon
        when {
            crisis != null && (defcon <= 2 || crisis.isBlackSwan || defconWorsened) -> service.playSfx(AudioClipId.ALERT_KLAXON)
            crisis != null -> service.playSfx(AudioClipId.fromCue(crisis.sfxCue))
            defconWorsened -> service.playSfx(AudioClipId.ALERT_KLAXON)
        }
    }

    fun stopAll() = service.stopAll()

    fun close() {
        service.stopAll()
        (service as? AutoCloseable)?.close()
    }
}
