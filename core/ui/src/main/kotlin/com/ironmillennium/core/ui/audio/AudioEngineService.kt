package com.ironmillennium.core.ui.audio

import java.io.File
import javax.sound.sampled.AudioSystem

/**
 * Service Contract for Iron Millennium Procedural SFX Audio Engine.
 * Supports low-latency one-shots, continuous looping ambient audio,
 * volume/mute controls, cue resolution, and inspection of playback history.
 */
interface AudioEngineService {
    /**
     * The most recently dispatched audio clip, or null if no clip has been played yet.
     */
    val lastPlayedClip: AudioClipId?

    /**
     * Immutable snapshot of all clips dispatched during the service lifecycle.
     */
    val playedHistory: List<AudioClipId>

    /**
     * Mute state. When muted, audio playback is suppressed.
     */
    var isMuted: Boolean

    /**
     * Master volume level clamped between 0.0f (silent) and 1.0f (full volume).
     */
    var volume: Float

    /**
     * When true, [playSfx] and [playLoop] still record the dispatch but never touch audio hardware
     * (e.g. during fast-forward). Defaults to false.
     */
    var suppressPlayback: Boolean

    /**
     * Triggers playback of a one-shot procedural sound effect by ID.
     */
    fun playSfx(clip: AudioClipId)

    /**
     * Triggers playback of a one-shot sound effect by string cue, resolving through [AudioClipId.fromCue].
     */
    fun playSfx(cue: String?)

    /**
     * Starts continuous looping playback of an ambient soundbed (e.g. [AudioClipId.BUNKER_AMBIENT]).
     */
    fun playLoop(clip: AudioClipId)

    /**
     * Stops any currently active looping audio clip.
     */
    fun stopLoop()

    /**
     * Immediately terminates all active sound playback (loops and active one-shots).
     */
    fun stopAll()

    /**
     * Checks whether the WAV resource for the specified clip is available and ready for playback.
     */
    fun isLoaded(clip: AudioClipId): Boolean
}

/**
 * Factory creating the default audio engine service instance.
 * - Returns [NoOpAudioEngineService] when the system property `ironmillennium.audio` is `off`.
 * - If mixers are present and operational, instantiates [JavaSoundAudioEngineService].
 * - If running in a headless Linux server or container without audio lines,
 *   gracefully returns [MockAudioEngineService] to prevent runtime crashes.
 */
fun createDefaultAudioService(baseAssetDir: File? = null): AudioEngineService {
    if (System.getProperty("ironmillennium.audio") == "off") {
        return NoOpAudioEngineService()
    }
    return if (probeAudioHardware()) {
        JavaSoundAudioEngineService(baseAssetDir, hardwareAvailable = true)
    } else {
        MockAudioEngineService()
    }
}

/**
 * Probes whether the host has an operational audio mixer able to open a [javax.sound.sampled.Clip].
 */
internal fun probeAudioHardware(): Boolean {
    return try {
        val mixers = AudioSystem.getMixerInfo()
        if (mixers.isNullOrEmpty()) {
            false
        } else {
            AudioSystem.getClip().close()
            true
        }
    } catch (_: Throwable) {
        false
    }
}
