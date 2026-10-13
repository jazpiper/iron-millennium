package com.ironmillennium.app

import com.ironmillennium.core.ai.catalog.DeviceSpec
import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.engine.MockLlmEngine
import com.ironmillennium.core.ai.engine.UnavailableLlmEngine
import com.ironmillennium.core.ui.model.WarRoomScreenView
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class NarrationSettingsTest {

    @TempDir
    lateinit var dir: Path

    private val flagship = DeviceSpec(8192, true, 20_000)
    private val midRange = DeviceSpec(4096, false, 10_000)

    private fun store() = NarrationSettingsStore(dir.resolve(NarrationSettingsStore.FILE_NAME))

    @Test
    fun missingFileDefaultsToNone() {
        assertEquals(NarrationModel.NONE, store().load())
    }

    @Test
    fun saveAndLoadRoundTrip() {
        assertTrue(store().save(NarrationModel.QWEN2_5_0_5B))
        assertEquals(NarrationModel.QWEN2_5_0_5B, store().load())
    }

    @Test
    fun corruptOrUnknownContentDefaultsToNone() {
        val file = dir.resolve(NarrationSettingsStore.FILE_NAME)
        Files.write(file, byteArrayOf(0, -1, 7, 0x5c, 0x75, 0x7a)) // binary junk ending in a bad \u escape
        assertEquals(NarrationModel.NONE, store().load())
        Files.writeString(file, "narration.model=GPT_99\n")
        assertEquals(NarrationModel.NONE, store().load())
        Files.writeString(file, "")
        assertEquals(NarrationModel.NONE, store().load())
    }

    @Test
    fun saveFailureIsReportedNotThrown() {
        val blocker = dir.resolve("blocker")
        Files.writeString(blocker, "a file where a directory is needed")
        assertFalse(NarrationSettingsStore(blocker.resolve(NarrationSettingsStore.FILE_NAME)).save(NarrationModel.NONE))
    }

    @Test
    fun listShowsSizesAvailabilityAndReasons() {
        val text = NarrationSettings(store(), midRange).render()
        assertTrue(text.contains("1. AI 서술 끔 (기본 템플릿)  [다운로드 없음]  (선택됨)"), text)
        assertTrue(text.contains("2. Qwen2.5 0.5B (CPU)  [0.40 GB]  (추천)"), text)
        assertTrue(text.contains("3. Gemma 4 E2B (GPU)  [2.59 GB]"), text)
        assertTrue(text.contains("사용 불가: RAM 6GB 이상 필요, GPU 가속 미지원"), text)
    }

    @Test
    fun chooseByNumberPersistsTheSelection() {
        val settings = NarrationSettings(store(), flagship)
        assertTrue(settings.choose("3").startsWith("[+]"))
        assertEquals(NarrationModel.GEMMA4_E2B, settings.preferred)
        assertEquals(NarrationModel.GEMMA4_E2B, store().load())
    }

    @Test
    fun unavailableOrInvalidChoiceKeepsThePreference() {
        val settings = NarrationSettings(store(), midRange)
        assertTrue(settings.choose("3").contains("RAM 6GB 이상 필요"))
        assertTrue(settings.choose("9").startsWith("[-]"))
        assertTrue(settings.choose("abc").startsWith("[-]"))
        assertEquals(NarrationModel.NONE, settings.preferred)
        assertEquals(NarrationModel.NONE, store().load())
    }

    @Test
    fun savedChoiceThatBecameIneligibleFallsBackWithoutOverwritingTheFile() {
        store().save(NarrationModel.GEMMA4_E2B)
        val settings = NarrationSettings(store(), midRange)
        assertEquals(NarrationModel.GEMMA4_E2B, settings.preferred)
        assertEquals(NarrationModel.QWEN2_5_0_5B, settings.effective.model)
        assertTrue(settings.effective.notice!!.contains("RAM 6GB 이상 필요"))
        assertEquals(NarrationModel.GEMMA4_E2B, store().load())
        assertTrue(settings.render().contains("(현재 사용"))
    }

    @Test
    fun engineWiringUsesTemplatesUnlessMockFlagged() {
        assertTrue(NarrationEngines.wire(NarrationModel.NONE, false).engine is UnavailableLlmEngine)
        assertTrue(NarrationEngines.wire(NarrationModel.GEMMA4_E2B, false).engine is UnavailableLlmEngine)
        assertTrue(NarrationEngines.wire(NarrationModel.NONE, true).engine is MockLlmEngine)
        assertTrue(NarrationEngines.wire(NarrationModel.QWEN2_5_0_5B, true).engine is MockLlmEngine)
        assertTrue(NarrationEngines.wire(NarrationModel.NONE, false).label.contains("기본 템플릿"))
        assertTrue(NarrationEngines.wire(NarrationModel.QWEN2_5_0_5B, false).label.contains("실제 엔진이 없어"))
    }

    @Test
    fun deviceFlagsOverrideTheProbe() {
        val cli = CliArgs(deviceRamMb = 3000, deviceGpu = true, deviceFreeMb = 1234)
        assertEquals(DeviceSpec(3000, true, 1234), DeviceProbe.detect(dir, cli))
        val measured = DeviceProbe.detect(dir.resolve("not/yet/created"), CliArgs())
        assertFalse(measured.gpuCompatible)
        assertTrue(measured.totalRamMb > 0)
        assertTrue(measured.freeStorageMb > 0)
    }

    @Test
    fun commandParsesToSettingsWithRawArgument() {
        fun parse(input: String) = CliCommandParser.parse(input, WarRoomScreenView.COMMAND_CONSOLE, false)
        assertEquals(CliCommand.Settings(""), parse("settings"))
        assertEquals(CliCommand.Settings("2"), parse("settings 2"))
        assertEquals(CliCommand.Settings(""), parse("모델"))
        assertEquals(CliCommand.Settings("3"), parse("모델 3"))
    }
}
