package com.ironmillennium.core.ui.audio

/**
 * Silent no-op implementation of [AudioEngineService].
 * Useful for automated headless batch simulations requiring zero memory/recording overhead.
 */
class NoOpAudioEngineService : AudioEngineService {
    override val lastPlayedClip: AudioClipId? = null
    override val playedHistory: List<AudioClipId> = emptyList()
    override var isMuted: Boolean = false
    override var volume: Float = 1.0f
    override var suppressPlayback: Boolean = false

    override fun playSfx(clip: AudioClipId) {}
    override fun playSfx(cue: String?) {}
    override fun playLoop(clip: AudioClipId) {}
    override fun stopLoop() {}
    override fun stopAll() {}
    override fun isLoaded(clip: AudioClipId): Boolean = true
}
