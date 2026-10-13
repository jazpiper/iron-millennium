package com.ironmillennium.core.ui.audio

import java.io.File
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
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
    baseAssetDir: File? = null,
    hardwareAvailable: Boolean? = null
) : AudioEngineService, AutoCloseable {

    /**
     * Data structure holding pre-decoded audio format and raw PCM frame bytes in memory.
     */
    private data class CachedSound(
        val format: AudioFormat,
        val data: ByteArray,
        val file: File
    )

    private val historyLock = Any()
    private val _playedHistory = ArrayDeque<AudioClipId>()
    private val _dispatchCount = AtomicLong(0)
    private val cachedSounds = ConcurrentHashMap<AudioClipId, CachedSound>()

    // Bounded clip pools: lines are opened once and reused, never created on the playback path.
    private val clipPools = ConcurrentHashMap<AudioClipId, ArrayBlockingQueue<PooledClip>>()
    private val openedClips = CopyOnWriteArrayList<Clip>()
    private val poolLock = Any()
    private val loopLock = Any()

    @Volatile
    private var closed: Boolean = false

    @Volatile
    private var _lastPlayedClip: AudioClipId? = null

    @Volatile
    private var _isMuted: Boolean = false

    @Volatile
    private var _volume: Float = 1.0f

    @Volatile
    override var suppressPlayback: Boolean = false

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
     * Pass `false` to force silent operation (tests); `null` probes the host.
     */
    val isAudioHardwareAvailable: Boolean = hardwareAvailable ?: probeAudioHardware()

    init {
        preloadAudioAssets()
    }

    override val lastPlayedClip: AudioClipId?
        get() = _lastPlayedClip

    /**
     * Snapshot of the most recent [MAX_HISTORY] dispatches (older entries are discarded).
     */
    override val playedHistory: List<AudioClipId>
        get() = synchronized(historyLock) { _playedHistory.toList() }

    /**
     * Total number of recorded dispatches over the service lifetime (not capped).
     */
    val dispatchCount: Long
        get() = _dispatchCount.get()

    override var isMuted: Boolean
        get() = _isMuted
        set(value) {
            synchronized(loopLock) {
                _isMuted = value
                val line = currentLoopLine
                if (value) {
                    line?.let { applyVolume(it, 0.0f) }
                } else if (line != null) {
                    applyVolume(line, _volume)
                } else {
                    currentLoopClip?.let { startLoopLine(it) }
                }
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
        recordDispatch(clip)

        // Headless/suppressed: record dispatch, never touch AudioSystem or any Clip
        if (!isAudioHardwareAvailable || suppressPlayback || closed) return

        try {
            val pool = poolFor(clip) ?: return
            val pooled = acquireIdleClip(pool) ?: return
            try {
                val line = pooled.line
                applyVolume(line, _volume)
                line.stop()
                line.framePosition = 0
                pooled.markStarted(System.nanoTime())
                line.start()
            } finally {
                pool.offer(pooled)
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
        synchronized(loopLock) {
            stopLoop()
            currentLoopClip = clip
            if (isMuted) return
            recordDispatch(clip)
            startLoopLine(clip)
        }
    }

    override fun stopLoop() {
        synchronized(loopLock) {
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
    }

    override fun stopAll() {
        stopLoop()
        for (line in openedClips) {
            try {
                if (line.isRunning) line.stop()
            } catch (_: Throwable) {
                // Ignore stop issues
            }
        }
    }

    /**
     * Stops playback and releases every pooled line plus the loop line. Safe to call repeatedly.
     */
    override fun close() {
        closed = true
        stopLoop()
        synchronized(poolLock) {
            for (line in openedClips) {
                try {
                    if (line.isRunning) line.stop()
                    line.close()
                } catch (_: Throwable) {
                    // Ignore close issues
                }
            }
            openedClips.clear()
            clipPools.clear()
        }
    }

    private fun recordDispatch(clip: AudioClipId) {
        _dispatchCount.incrementAndGet()
        synchronized(historyLock) {
            if (_playedHistory.size >= MAX_HISTORY) _playedHistory.removeFirst()
            _playedHistory.addLast(clip)
        }
        _lastPlayedClip = clip
    }

    /**
     * Starts the looping line for [clip] if hardware is present and playback is neither muted nor suppressed.
     * Caller must hold [loopLock].
     */
    private fun startLoopLine(clip: AudioClipId) {
        if (!isAudioHardwareAvailable || suppressPlayback || closed || _isMuted) return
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

    /**
     * Returns the pool for [clip], opening its lines once on first use. A pool may be empty
     * if the asset is missing or lines could not be opened; that clip then stays silent.
     */
    private fun poolFor(clip: AudioClipId): ArrayBlockingQueue<PooledClip>? {
        clipPools[clip]?.let { return it }
        synchronized(poolLock) {
            if (closed) return null
            clipPools[clip]?.let { return it }
            val size = if (clip == AudioClipId.TELETYPE_KEY) KEY_POOL_SIZE else DEFAULT_POOL_SIZE
            val pool = ArrayBlockingQueue<PooledClip>(size)
            val sound = cachedSounds[clip] ?: loadSound(clip)
            if (sound != null) {
                try {
                    repeat(size) {
                        val line = AudioSystem.getClip()
                        openedClips.add(line)
                        line.open(sound.format, sound.data, 0, sound.data.size)
                        pool.offer(PooledClip(line))
                    }
                } catch (_: Throwable) {
                    // Keep whatever lines opened successfully
                }
            }
            clipPools[clip] = pool
            return pool
        }
    }

    /**
     * Takes an idle clip out of [pool], or null if all are busy or held by other threads.
     * Busy clips are put back; the caller must return the acquired clip.
     */
    private fun acquireIdleClip(pool: ArrayBlockingQueue<PooledClip>): PooledClip? {
        val busy = ArrayList<PooledClip>(2)
        var idle: PooledClip? = null
        val now = System.nanoTime()
        while (idle == null) {
            val candidate = pool.poll() ?: break
            if (candidate.isIdle(now)) idle = candidate else busy.add(candidate)
        }
        busy.forEach { pool.offer(it) }
        return idle
    }

    /** A pooled line plus its own play deadline: `isRunning` lags `start()`, so it alone cannot prove idleness. */
    internal class PooledClip(val line: Clip) {
        @Volatile
        private var busyUntilNanos: Long? = null

        fun markStarted(nowNanos: Long) {
            busyUntilNanos = nowNanos + line.microsecondLength.coerceAtLeast(0L) * 1_000L
        }

        fun isIdle(nowNanos: Long): Boolean {
            val until = busyUntilNanos
            return !line.isRunning && (until == null || nowNanos - until >= 0)
        }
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

    private companion object {
        const val MAX_HISTORY = 256
        const val DEFAULT_POOL_SIZE = 2
        const val KEY_POOL_SIZE = 4
    }
}
