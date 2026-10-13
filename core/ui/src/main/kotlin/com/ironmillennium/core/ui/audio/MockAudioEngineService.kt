package com.ironmillennium.core.ui.audio

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Thread-safe mock implementation of [AudioEngineService] designed for unit tests,
 * headless environments, and offline simulation runs.
 *
 * Records all audio event dispatches without requiring any operating system audio devices.
 */
class MockAudioEngineService : AudioEngineService {

    private val _playedHistory = CopyOnWriteArrayList<AudioClipId>()
    private val _rawDispatchHistory = CopyOnWriteArrayList<AudioClipId>()

    @Volatile
    private var _lastPlayedClip: AudioClipId? = null

    @Volatile
    private var _isMuted: Boolean = false

    @Volatile
    private var _volume: Float = 1.0f

    @Volatile
    override var suppressPlayback: Boolean = false

    @Volatile
    var activeLoopClip: AudioClipId? = null
        private set

    /**
     * Most recent clip played while not muted.
     */
    override val lastPlayedClip: AudioClipId?
        get() = _lastPlayedClip

    /**
     * Thread-safe snapshot of clips successfully played (excluding suppressed muted calls).
     */
    override val playedHistory: List<AudioClipId>
        get() = _playedHistory.toList()

    /**
     * Full raw history of all dispatches regardless of mute state.
     */
    val rawDispatchHistory: List<AudioClipId>
        get() = _rawDispatchHistory.toList()

    override var isMuted: Boolean
        get() = _isMuted
        set(value) {
            _isMuted = value
        }

    override var volume: Float
        get() = _volume
        set(value) {
            _volume = value.coerceIn(0.0f, 1.0f)
        }

    override fun playSfx(clip: AudioClipId) {
        _rawDispatchHistory.add(clip)
        if (isMuted) return
        _playedHistory.add(clip)
        _lastPlayedClip = clip
    }

    override fun playSfx(cue: String?) {
        val clip = AudioClipId.fromCue(cue)
        playSfx(clip)
    }

    override fun playLoop(clip: AudioClipId) {
        _rawDispatchHistory.add(clip)
        if (isMuted) return
        _playedHistory.add(clip)
        _lastPlayedClip = clip
        activeLoopClip = clip
    }

    override fun stopLoop() {
        activeLoopClip = null
    }

    override fun stopAll() {
        activeLoopClip = null
    }

    override fun isLoaded(clip: AudioClipId): Boolean {
        return true
    }

    /**
     * Resets recorded history buffers.
     */
    fun clearHistory() {
        _playedHistory.clear()
        _rawDispatchHistory.clear()
        _lastPlayedClip = null
    }

    /**
     * Completely resets all mock state including volume and mute settings.
     */
    fun reset() {
        clearHistory()
        activeLoopClip = null
        _isMuted = false
        _volume = 1.0f
    }
}
