package com.ironmillennium.core.ui.audio

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem

class AudioEngineServiceTest {

    private fun resolveSfxDirectory(): File {
        val candidates = listOf(
            File("assets/audio/sfx"),
            File("../assets/audio/sfx"),
            File("../../assets/audio/sfx"),
            File("../../../assets/audio/sfx")
        )
        return candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("assets/audio/sfx directory not found from working directory: ${File(".").absolutePath}")
    }

    @Test
    fun testAllSixWavFilesExistAndCanBeParsed() {
        val sfxDir = resolveSfxDirectory()
        val clips = AudioClipId.values()
        assertEquals(6, clips.size, "Exactly 6 procedural SFX clips must be defined")

        val expectedFrameCounts = mapOf(
            AudioClipId.ALERT_KLAXON to 88200L,
            AudioClipId.BUNKER_AMBIENT to 176400L,
            AudioClipId.CLASSIFIED_STAMP to 19845L,
            AudioClipId.RADAR_PING to 66150L,
            AudioClipId.RADIO_CHIRP to 7938L,
            AudioClipId.TELETYPE_KEY to 5292L
        )

        for (clip in clips) {
            val file = File(sfxDir, clip.fileName)
            assertTrue(file.exists(), "File ${clip.fileName} must exist in $sfxDir")
            assertTrue(file.isFile, "File ${clip.fileName} must be a regular file")
            assertTrue(file.length() > 44, "File ${clip.fileName} must be larger than 44 bytes RIFF header")

            // Verify with javax.sound.sampled.AudioSystem
            AudioSystem.getAudioInputStream(file).use { ais ->
                val format = ais.format
                assertEquals(44100.0f, format.sampleRate, 0.01f, "Sample rate must be 44.1 kHz for ${clip.fileName}")
                assertEquals(16, format.sampleSizeInBits, "Bit depth must be 16-bit for ${clip.fileName}")
                assertEquals(1, format.channels, "Channel count must be Mono (1) for ${clip.fileName}")
                assertEquals(AudioFormat.Encoding.PCM_SIGNED, format.encoding, "Encoding must be PCM_SIGNED for ${clip.fileName}")

                val expectedFrames = expectedFrameCounts[clip]
                if (expectedFrames != null) {
                    assertEquals(expectedFrames, ais.frameLength, "Frame count mismatch for ${clip.fileName}")
                    val expectedBytes = (expectedFrames * format.channels * 2) + 44
                    assertEquals(expectedBytes, file.length(), "Byte size must match RIFF PCM formula for ${clip.fileName}")
                }
            }
        }
    }

    @Test
    fun testAudioClipIdFromCueMappings() {
        // Direct matches
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("alert_klaxon"))
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("alert_klaxon.wav"))
        assertEquals(AudioClipId.BUNKER_AMBIENT, AudioClipId.fromCue("bunker_ambient"))
        assertEquals(AudioClipId.BUNKER_AMBIENT, AudioClipId.fromCue("bunker_ambient.wav"))
        assertEquals(AudioClipId.CLASSIFIED_STAMP, AudioClipId.fromCue("classified_stamp"))
        assertEquals(AudioClipId.CLASSIFIED_STAMP, AudioClipId.fromCue("classified_stamp.wav"))
        assertEquals(AudioClipId.RADAR_PING, AudioClipId.fromCue("radar_ping"))
        assertEquals(AudioClipId.RADAR_PING, AudioClipId.fromCue("radar_ping.wav"))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("radio_chirp"))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("radio_chirp.wav"))
        assertEquals(AudioClipId.TELETYPE_KEY, AudioClipId.fromCue("teletype_key"))
        assertEquals(AudioClipId.TELETYPE_KEY, AudioClipId.fromCue("teletype_key.wav"))

        // Case insensitivity and whitespace
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("  ALERT_KLAXON  "))
        assertEquals(AudioClipId.RADAR_PING, AudioClipId.fromCue("RaDaR_pInG"))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("  Radio_Chirp.wav  "))

        // Legacy / synonym mappings
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("alarm_siren"), "Legacy cue alarm_siren must resolve to ALERT_KLAXON")
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("red_alert"))
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("siren"))
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("klaxon"))
        assertEquals(AudioClipId.ALERT_KLAXON, AudioClipId.fromCue("black_swan_alert"))

        assertEquals(AudioClipId.BUNKER_AMBIENT, AudioClipId.fromCue("ambient"))
        assertEquals(AudioClipId.BUNKER_AMBIENT, AudioClipId.fromCue("bunker_drone"))
        assertEquals(AudioClipId.BUNKER_AMBIENT, AudioClipId.fromCue("heartbeat_loop"))

        assertEquals(AudioClipId.CLASSIFIED_STAMP, AudioClipId.fromCue("stamp_thud"))
        assertEquals(AudioClipId.CLASSIFIED_STAMP, AudioClipId.fromCue("executive_seal"))
        assertEquals(AudioClipId.CLASSIFIED_STAMP, AudioClipId.fromCue("approval_stamp"))

        assertEquals(AudioClipId.RADAR_PING, AudioClipId.fromCue("sonar_ping"))
        assertEquals(AudioClipId.RADAR_PING, AudioClipId.fromCue("intel_ping"))

        assertEquals(AudioClipId.TELETYPE_KEY, AudioClipId.fromCue("typewriter"))
        assertEquals(AudioClipId.TELETYPE_KEY, AudioClipId.fromCue("briefing_stream"))

        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("minister_quip"))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("tactical_comm"))

        // Null, empty, blank and unknown fallbacks -> default to RADIO_CHIRP
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue(null))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue(""))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("   "))
        assertEquals(AudioClipId.RADIO_CHIRP, AudioClipId.fromCue("non_existent_random_sound_cue_12345"))
    }

    @Test
    fun testMockAudioEngineServiceRecording() {
        val mock = MockAudioEngineService()
        assertNull(mock.lastPlayedClip)
        assertTrue(mock.playedHistory.isEmpty())
        assertFalse(mock.isMuted)
        assertEquals(1.0f, mock.volume)

        // Play SFX by enum
        mock.playSfx(AudioClipId.CLASSIFIED_STAMP)
        assertEquals(AudioClipId.CLASSIFIED_STAMP, mock.lastPlayedClip)
        assertEquals(listOf(AudioClipId.CLASSIFIED_STAMP), mock.playedHistory)

        // Play SFX by legacy cue
        mock.playSfx("alarm_siren")
        assertEquals(AudioClipId.ALERT_KLAXON, mock.lastPlayedClip)
        assertEquals(listOf(AudioClipId.CLASSIFIED_STAMP, AudioClipId.ALERT_KLAXON), mock.playedHistory)

        // Play Loop
        mock.playLoop(AudioClipId.BUNKER_AMBIENT)
        assertEquals(AudioClipId.BUNKER_AMBIENT, mock.lastPlayedClip)
        assertEquals(AudioClipId.BUNKER_AMBIENT, mock.activeLoopClip)
        assertEquals(listOf(AudioClipId.CLASSIFIED_STAMP, AudioClipId.ALERT_KLAXON, AudioClipId.BUNKER_AMBIENT), mock.playedHistory)

        // Stop Loop
        mock.stopLoop()
        assertNull(mock.activeLoopClip)

        // Stop All
        mock.playLoop(AudioClipId.BUNKER_AMBIENT)
        mock.stopAll()
        assertNull(mock.activeLoopClip)

        // IsLoaded
        assertTrue(mock.isLoaded(AudioClipId.RADAR_PING))

        // Clear history
        mock.clearHistory()
        assertNull(mock.lastPlayedClip)
        assertTrue(mock.playedHistory.isEmpty())

        // Reset
        mock.volume = 0.5f
        mock.isMuted = true
        mock.reset()
        assertEquals(1.0f, mock.volume)
        assertFalse(mock.isMuted)
    }

    @Test
    fun testMockAudioEngineServiceMuteAndVolumeClamping() {
        val mock = MockAudioEngineService()

        mock.volume = -0.5f
        assertEquals(0.0f, mock.volume, "Volume must clamp to 0.0f on negative inputs")

        mock.volume = 1.8f
        assertEquals(1.0f, mock.volume, "Volume must clamp to 1.0f on inputs > 1.0f")

        mock.volume = 0.65f
        assertEquals(0.65f, mock.volume, 0.001f)

        // Test muting
        mock.isMuted = true
        mock.playSfx(AudioClipId.RADAR_PING)
        assertTrue(mock.playedHistory.isEmpty(), "Muted playback must not be recorded in playedHistory")
        assertNull(mock.lastPlayedClip)
        assertEquals(listOf(AudioClipId.RADAR_PING), mock.rawDispatchHistory, "Raw dispatch history tracks attempts")

        // Unmute
        mock.isMuted = false
        mock.playSfx(AudioClipId.TELETYPE_KEY)
        assertEquals(listOf(AudioClipId.TELETYPE_KEY), mock.playedHistory)
        assertEquals(AudioClipId.TELETYPE_KEY, mock.lastPlayedClip)
    }

    @Test
    fun testJavaSoundAudioEngineServiceHeadlessSafety() {
        val sfxDir = resolveSfxDirectory()
        val service = JavaSoundAudioEngineService(sfxDir, hardwareAvailable = false)

        assertNotNull(service.assetDirectory)
        assertTrue(service.assetDirectory!!.exists())

        // Verify that all 6 files report as loaded
        for (clip in AudioClipId.values()) {
            assertTrue(service.isLoaded(clip), "Clip ${clip.fileName} must report loaded in JavaSound service")
        }

        // CRITICAL HEADLESS TEST:
        // Must NOT throw java.lang.IllegalArgumentException even when AudioSystem.getMixerInfo() is empty!
        assertDoesNotThrow {
            service.playSfx(AudioClipId.ALERT_KLAXON)
            service.playSfx("alarm_siren")
            service.playSfx(AudioClipId.RADAR_PING)
            service.playLoop(AudioClipId.BUNKER_AMBIENT)
            service.stopLoop()
            service.stopAll()
        }

        // Verify that events were properly tracked even in headless mode
        val expected = listOf(
            AudioClipId.ALERT_KLAXON,
            AudioClipId.ALERT_KLAXON,
            AudioClipId.RADAR_PING,
            AudioClipId.BUNKER_AMBIENT
        )
        assertEquals(expected, service.playedHistory)
        assertEquals(AudioClipId.BUNKER_AMBIENT, service.lastPlayedClip)
    }

    @Test
    fun testCreateDefaultAudioServiceFactory() {
        val service = createDefaultAudioService()
        assertNotNull(service, "Factory must create non-null service")

        assertDoesNotThrow {
            service.playSfx(AudioClipId.RADIO_CHIRP)
            service.playSfx("classified_stamp")
            service.playLoop(AudioClipId.BUNKER_AMBIENT)
            service.stopLoop()
            service.stopAll()
        }

        if (System.getProperty("ironmillennium.audio") == "off") {
            assertTrue(service is NoOpAudioEngineService, "audio=off must yield the no-op service")
            assertTrue(service.playedHistory.isEmpty())
        } else {
            assertEquals(3, service.playedHistory.size)
            assertEquals(AudioClipId.RADIO_CHIRP, service.playedHistory[0])
            assertEquals(AudioClipId.CLASSIFIED_STAMP, service.playedHistory[1])
            assertEquals(AudioClipId.BUNKER_AMBIENT, service.playedHistory[2])
        }
    }

    @Test
    fun testFactoryReturnsNoOpWhenAudioPropertyOff() {
        val previous = System.getProperty("ironmillennium.audio")
        try {
            System.setProperty("ironmillennium.audio", "off")
            assertTrue(createDefaultAudioService() is NoOpAudioEngineService)
        } finally {
            if (previous == null) System.clearProperty("ironmillennium.audio")
            else System.setProperty("ironmillennium.audio", previous)
        }
    }

    @Test
    fun testJavaSoundHistoryIsCappedButDispatchCountIsNot() {
        val service = JavaSoundAudioEngineService(resolveSfxDirectory(), hardwareAvailable = false)
        repeat(1000) { service.playSfx(AudioClipId.TELETYPE_KEY) }
        service.playSfx(AudioClipId.ALERT_KLAXON)

        assertEquals(1001L, service.dispatchCount)
        assertEquals(256, service.playedHistory.size)
        assertEquals(AudioClipId.ALERT_KLAXON, service.playedHistory.last())
        assertEquals(AudioClipId.ALERT_KLAXON, service.lastPlayedClip)
    }

    @Test
    fun testSuppressPlaybackStillRecordsDispatches() {
        val service = JavaSoundAudioEngineService(resolveSfxDirectory(), hardwareAvailable = true)
        try {
            assertFalse(service.suppressPlayback)
            service.suppressPlayback = true
            service.playSfx(AudioClipId.RADAR_PING)
            service.playLoop(AudioClipId.BUNKER_AMBIENT)

            assertEquals(2L, service.dispatchCount)
            assertEquals(listOf(AudioClipId.RADAR_PING, AudioClipId.BUNKER_AMBIENT), service.playedHistory)
            assertEquals(AudioClipId.BUNKER_AMBIENT, service.currentLoopClip)
        } finally {
            service.close()
        }
    }

    @Test
    fun testLoopSurvivesMuteAndUnmute() {
        val service = JavaSoundAudioEngineService(resolveSfxDirectory(), hardwareAvailable = false)
        service.isMuted = true
        service.playLoop(AudioClipId.BUNKER_AMBIENT)
        assertEquals(AudioClipId.BUNKER_AMBIENT, service.currentLoopClip, "Muted playLoop must remember the loop")
        assertTrue(service.playedHistory.isEmpty(), "Muted dispatch is not recorded")

        service.isMuted = false
        assertEquals(AudioClipId.BUNKER_AMBIENT, service.currentLoopClip)

        service.stopLoop()
        assertNull(service.currentLoopClip)
        service.isMuted = true
        service.isMuted = false
        assertNull(service.currentLoopClip, "Stopped loop must not restart on unmute")
    }

    @Test
    fun testCloseIsIdempotentAndSafeWithoutHardware() {
        val service = JavaSoundAudioEngineService(resolveSfxDirectory(), hardwareAvailable = false)
        service.playSfx(AudioClipId.TELETYPE_KEY)
        assertDoesNotThrow {
            service.close()
            service.close()
            service.playSfx(AudioClipId.TELETYPE_KEY)
        }
    }

    @Test
    fun testConcurrentAudioDispatchesThreadSafety() {
        val mock = MockAudioEngineService()
        val threadCount = 8
        val dispatchesPerThread = 100
        val executor = Executors.newFixedThreadPool(threadCount)
        val latch = CountDownLatch(threadCount)

        for (i in 0 until threadCount) {
            executor.submit {
                try {
                    for (j in 0 until dispatchesPerThread) {
                        mock.playSfx(AudioClipId.TELETYPE_KEY)
                    }
                } finally {
                    latch.countDown()
                }
            }
        }

        val completed = latch.await(5, TimeUnit.SECONDS)
        executor.shutdown()
        assertTrue(completed == true, "Concurrent dispatches must complete within timeout")
        assertEquals(threadCount * dispatchesPerThread, mock.playedHistory.size, "Thread-safe history must record all concurrent events")
    }

    @Test
    fun javaSoundCountsEveryConcurrentDispatchExactly() {
        val service = JavaSoundAudioEngineService(resolveSfxDirectory(), hardwareAvailable = false)
        val threadCount = 16
        val dispatchesPerThread = 500
        val executor = Executors.newFixedThreadPool(threadCount)
        val startLatch = CountDownLatch(1)
        val endLatch = CountDownLatch(threadCount)
        val errors = AtomicInteger(0)

        for (t in 0 until threadCount) {
            executor.submit {
                try {
                    startLatch.await()
                    for (i in 0 until dispatchesPerThread) {
                        service.playSfx(AudioClipId.values()[(t + i) % AudioClipId.values().size])
                        if (i % 100 == 0) service.volume = 0.5f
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
        assertEquals((threadCount * dispatchesPerThread).toLong(), service.dispatchCount)
        assertTrue(service.playedHistory.size <= 256, "History must stay capped at 256")
    }

    @Test
    fun testNoOpAudioEngineService() {
        val noOp = NoOpAudioEngineService()
        assertNull(noOp.lastPlayedClip)
        assertTrue(noOp.playedHistory.isEmpty())
        assertTrue(noOp.isLoaded(AudioClipId.ALERT_KLAXON))

        assertDoesNotThrow {
            noOp.playSfx(AudioClipId.ALERT_KLAXON)
            noOp.playSfx("alarm_siren")
            noOp.playLoop(AudioClipId.BUNKER_AMBIENT)
            noOp.stopLoop()
            noOp.stopAll()
        }

        assertNull(noOp.lastPlayedClip)
        assertTrue(noOp.playedHistory.isEmpty())
    }

    @Test
    fun pooledClipStaysBusyForItsLengthEvenBeforeIsRunningFlips() {
        // A line whose isRunning still reports false right after start() (the lag that caused clip reuse).
        val line = java.lang.reflect.Proxy.newProxyInstance(
            javax.sound.sampled.Clip::class.java.classLoader,
            arrayOf(javax.sound.sampled.Clip::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "isRunning" -> false
                "getMicrosecondLength" -> 500_000L
                else -> null
            }
        } as javax.sound.sampled.Clip
        val pooled = JavaSoundAudioEngineService.PooledClip(line)

        assertTrue(pooled.isIdle(0L), "never-started clip is idle")
        pooled.markStarted(1_000L)
        assertFalse(pooled.isIdle(1_000L + 1_000_000L), "1 ms after start a 500 ms clip is still playing")
        assertTrue(pooled.isIdle(1_000L + 500_000_000L), "idle once its length has elapsed")
    }
}
