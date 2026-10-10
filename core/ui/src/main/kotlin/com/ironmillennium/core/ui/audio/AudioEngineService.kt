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
 * Automatically detects whether hardware audio mixers are available:
 * - If mixers are present and operational, instantiates [JavaSoundAudioEngineService].
 * - If running in a headless Linux server or container without audio lines,
 *   gracefully returns [MockAudioEngineService] to prevent runtime crashes.
 */
fun createDefaultAudioService(baseAssetDir: File? = null): AudioEngineService {
    val mixersAvailable = try {
        val mixers = AudioSystem.getMixerInfo()
        if (mixers.isNullOrEmpty()) {
            false
        } else {
            val clip = AudioSystem.getClip()
            clip.close()
            true
        }
    } catch (_: Throwable) {
        false
    }

    return if (mixersAvailable) {
        JavaSoundAudioEngineService(baseAssetDir)
    } else {
        MockAudioEngineService()
    }
}
