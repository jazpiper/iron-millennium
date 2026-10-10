package com.ironmillennium.core.ui.audio

import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import javax.sound.sampled.*

/**
 * Concrete JVM Audio Engine Service utilizing javax.sound.sampled.
 *
 * Automatically resolves audio assets from multiple candidate fallback directories:
 * - assets/audio/sfx
 * - ../assets/audio/sfx
 * - ../../assets/audio/sfx
 * - ../../../assets/audio/sfx
 *
 * CRITICAL HEADLESS RESILIENCE:
 * On Linux servers, CI environments, and container hosts where no hardware audio mixers
 * exist ([AudioSystem.getMixerInfo] is empty), acquiring a [Clip] throws [IllegalArgumentException].
 * This service automatically probes mixer capabilities and gracefully falls back to silent
 * non-throwing operation while maintaining dispatch history and state integrity.
 */
class JavaSoundAudioEngineService(
    baseAssetDir: File? = null
) : AudioEngineService {

    /**
     * Data structure holding pre-decoded audio format and raw PCM frame bytes in memory.
     */
    private data class CachedSound(
        val format: AudioFormat,
        val data: ByteArray,
        val file: File
    )

    private val _playedHistory = CopyOnWriteArrayList<AudioClipId>()
    private val cachedSounds = ConcurrentHashMap<AudioClipId, CachedSound>()

    @Volatile
    private var _lastPlayedClip: AudioClipId? = null

    @Volatile
    private var _isMuted: Boolean = false

    @Volatile
    private var _volume: Float = 1.0f

    @Volatile
    var currentLoopClip: AudioClipId? = null
        private set

    @Volatile
    private var currentLoopLine: Clip? = null

    /**
     * Resolved audio asset directory, or null if assets cannot be located on disk.
     */
    val assetDirectory: File? = resolveAssetDirectory(baseAssetDir)

    /**
     * Whether the host system has operational audio mixer lines for physical sound output.
     */
    val isAudioHardwareAvailable: Boolean = probeAudioHardware()

    init {
        preloadAudioAssets()
    }

    override val lastPlayedClip: AudioClipId?
        get() = _lastPlayedClip

    override val playedHistory: List<AudioClipId>
        get() = _playedHistory.toList()

    override var isMuted: Boolean
        get() = _isMuted
        set(value) {
            _isMuted = value
            if (value) {
                currentLoopLine?.let { applyVolume(it, 0.0f) }
            } else {
                currentLoopLine?.let { applyVolume(it, _volume) }
            }
        }

    override var volume: Float
        get() = _volume
        set(value) {
            _volume = value.coerceIn(0.0f, 1.0f)
            if (!_isMuted) {
                currentLoopLine?.let { applyVolume(it, _volume) }
            }
        }

    override fun playSfx(clip: AudioClipId) {
        if (isMuted) return
        _playedHistory.add(clip)
        _lastPlayedClip = clip

        if (!isAudioHardwareAvailable) {
            // Headless safe fallback: record dispatch, do not invoke AudioSystem.getClip()
            return
        }

        try {
            val sound = cachedSounds[clip] ?: loadSound(clip)
            if (sound != null) {
                val clipLine = AudioSystem.getClip()
                clipLine.open(sound.format, sound.data, 0, sound.data.size)
                applyVolume(clipLine, _volume)
                clipLine.addLineListener { event ->
                    if (event.type == LineEvent.Type.STOP) {
                        try {
                            clipLine.close()
                        } catch (_: Throwable) {
                            // Suppress line close exceptions
                        }
                    }
                }
                clipLine.start()
            }
        } catch (_: Throwable) {
            // Failsafe: audio hardware glitch must not crash gameplay
        }
    }

    override fun playSfx(cue: String?) {
        val clip = AudioClipId.fromCue(cue)
        playSfx(clip)
    }

    override fun playLoop(clip: AudioClipId) {
        stopLoop()
        if (isMuted) return
        _playedHistory.add(clip)
        _lastPlayedClip = clip
        currentLoopClip = clip

        if (!isAudioHardwareAvailable) {
            return
        }

        try {
            val sound = cachedSounds[clip] ?: loadSound(clip)
            if (sound != null) {
                val clipLine = AudioSystem.getClip()
                clipLine.open(sound.format, sound.data, 0, sound.data.size)
                applyVolume(clipLine, _volume)
                clipLine.loop(Clip.LOOP_CONTINUOUSLY)
                currentLoopLine = clipLine
            }
        } catch (_: Throwable) {
            // Failsafe
        }
    }

    override fun stopLoop() {
        currentLoopClip = null
        try {
            currentLoopLine?.let { line ->
                if (line.isRunning) {
                    line.stop()
                }
                line.close()
            }
        } catch (_: Throwable) {
            // Ignore close issues
        }
        currentLoopLine = null
    }

    override fun stopAll() {
        stopLoop()
    }

    override fun isLoaded(clip: AudioClipId): Boolean {
        if (cachedSounds.containsKey(clip)) return true
        val file = findFileForClip(clip)
        return file != null && file.exists() && file.isFile
    }

    private fun findFileForClip(clip: AudioClipId): File? {
        val dir = assetDirectory ?: return null
        val target = File(dir, clip.fileName)
        return if (target.exists() && target.isFile) target else null
    }

    private fun loadSound(clip: AudioClipId): CachedSound? {
        val file = findFileForClip(clip) ?: return null
        return try {
            AudioSystem.getAudioInputStream(file).use { ais ->
                val format = ais.format
                val data = ais.readBytes()
                val cached = CachedSound(format, data, file)
                cachedSounds[clip] = cached
                cached
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun preloadAudioAssets() {
        val dir = assetDirectory ?: return
        for (clip in AudioClipId.values()) {
            val file = File(dir, clip.fileName)
            if (file.exists() && file.isFile) {
                try {
                    AudioSystem.getAudioInputStream(file).use { ais ->
                        val format = ais.format
                        val data = ais.readBytes()
                        cachedSounds[clip] = CachedSound(format, data, file)
                    }
                } catch (_: Throwable) {
                    // Preload failure is non-fatal
                }
            }
        }
    }

    private fun applyVolume(clipLine: Clip, vol: Float) {
        try {
            if (clipLine.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                val gainControl = clipLine.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
                val clamped = vol.coerceIn(0.0001f, 1.0f)
                val dB = (20.0 * Math.log10(clamped.toDouble())).toFloat()
                gainControl.value = dB.coerceIn(gainControl.minimum, gainControl.maximum)
            }
        } catch (_: Throwable) {
            // Controls might not be supported on all lines
        }
    }

    private fun resolveAssetDirectory(baseAssetDir: File?): File? {
        val candidates = listOfNotNull(
            baseAssetDir,
            File("assets/audio/sfx"),
            File("../assets/audio/sfx"),
            File("../../assets/audio/sfx"),
            File("../../../assets/audio/sfx")
        )
        return candidates.firstOrNull { it.exists() && it.isDirectory }
    }

    private fun probeAudioHardware(): Boolean {
        return try {
            val mixers = AudioSystem.getMixerInfo()
            if (mixers.isNullOrEmpty()) {
                false
            } else {
                val testClip = AudioSystem.getClip()
                testClip.close()
                true
            }
        } catch (_: Throwable) {
            false
        }
    }
}
