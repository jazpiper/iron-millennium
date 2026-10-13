package com.ironmillennium.core.ai.catalog

import com.ironmillennium.core.ai.catalog.NarrationModel.GEMMA4_E2B
import com.ironmillennium.core.ai.catalog.NarrationModel.NONE
import com.ironmillennium.core.ai.catalog.NarrationModel.QWEN2_5_0_5B
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NarrationModelEligibilityTest {

    private val flagship = DeviceSpec(totalRamMb = 8192, gpuCompatible = true, freeStorageMb = 20_000)
    private val midRange = DeviceSpec(totalRamMb = 4096, gpuCompatible = false, freeStorageMb = 10_000)
    private val lowEnd = DeviceSpec(totalRamMb = 2048, gpuCompatible = false, freeStorageMb = 10_000)

    private fun option(spec: DeviceSpec, model: NarrationModel) = NarrationModelEligibility.evaluate(spec).first { it.model == model }

    @Test
    fun catalogIsTheCanonicalLineupInQualityOrder() {
        assertEquals(listOf(NONE, QWEN2_5_0_5B, GEMMA4_E2B), NarrationModel.entries.toList())
        assertEquals(0, NONE.downloadMb)
    }

    @Test
    fun noneIsAlwaysAvailableEvenOnAnEmptyDevice() {
        val option = option(DeviceSpec(0, false, 0), NONE)
        assertTrue(option.available)
        assertNull(option.reason)
    }

    @Test
    fun flagshipCanRunEveryOption() {
        assertTrue(NarrationModelEligibility.evaluate(flagship).all { it.available })
    }

    @Test
    fun qwenNeedsFourGbRam() {
        assertTrue(option(midRange, QWEN2_5_0_5B).available)
        val low = option(lowEnd, QWEN2_5_0_5B)
        assertFalse(low.available)
        assertEquals("RAM 4GB 이상 필요", low.reason)
    }

    @Test
    fun gemmaNeedsSixGbRamAndGpu() {
        assertEquals("RAM 6GB 이상 필요, GPU 가속 미지원", option(midRange, GEMMA4_E2B).reason)
        val noGpu = option(flagship.copy(gpuCompatible = false), GEMMA4_E2B)
        assertFalse(noGpu.available)
        assertEquals("GPU 가속 미지원", noGpu.reason)
        val smallRam = option(flagship.copy(totalRamMb = 4096), GEMMA4_E2B)
        assertEquals("RAM 6GB 이상 필요", smallRam.reason)
    }

    @Test
    fun storageNeedsDownloadPlusMargin() {
        assertTrue(option(flagship.copy(freeStorageMb = 922), QWEN2_5_0_5B).available)
        assertEquals("저장 공간 0.1GB 부족", option(flagship.copy(freeStorageMb = 921), QWEN2_5_0_5B).reason)
    }

    @Test
    fun gemmaNeedsTwiceTheSizeForSplitPackMerge() {
        assertTrue(option(flagship.copy(freeStorageMb = 5816), GEMMA4_E2B).available)
        // 5816 MB required, 3000 MB free: 2816 MB short = 2.75 GB, shown rounded up
        assertEquals("저장 공간 2.8GB 부족", option(flagship.copy(freeStorageMb = 3000), GEMMA4_E2B).reason)
    }

    @Test
    fun recommendedIsTheBestAvailableOption() {
        assertEquals(GEMMA4_E2B, NarrationModelEligibility.recommended(flagship))
        assertEquals(QWEN2_5_0_5B, NarrationModelEligibility.recommended(midRange))
        assertEquals(QWEN2_5_0_5B, NarrationModelEligibility.recommended(flagship.copy(freeStorageMb = 3000)))
        assertEquals(NONE, NarrationModelEligibility.recommended(lowEnd))
    }

    @Test
    fun eligiblePreferenceResolvesWithoutNotice() {
        val effective = NarrationModelEligibility.resolve(GEMMA4_E2B, flagship)
        assertEquals(EffectiveModel(GEMMA4_E2B, null), effective)
        assertEquals(EffectiveModel(NONE, null), NarrationModelEligibility.resolve(NONE, lowEnd))
    }

    @Test
    fun ineligiblePreferenceFallsToBestLowerOptionWithNotice() {
        val effective = NarrationModelEligibility.resolve(GEMMA4_E2B, midRange)
        assertEquals(QWEN2_5_0_5B, effective.model)
        assertTrue(effective.notice!!.contains("RAM 6GB 이상 필요"), effective.notice)
    }

    @Test
    fun noEligibleOptionFallsToNone() {
        val effective = NarrationModelEligibility.resolve(QWEN2_5_0_5B, lowEnd)
        assertEquals(NONE, effective.model)
        assertTrue(effective.notice!!.contains("기본 템플릿"), effective.notice)
    }

    @Test
    fun fallbackNeverPicksAHigherOptionThanPreferred() {
        assertEquals(QWEN2_5_0_5B, NarrationModelEligibility.resolve(QWEN2_5_0_5B, flagship).model)
    }

    @Test
    fun fromIdParsesNamesAndRejectsUnknown() {
        assertEquals(GEMMA4_E2B, NarrationModel.fromId(" GEMMA4_E2B "))
        assertNull(NarrationModel.fromId("gpt"))
        assertNull(NarrationModel.fromId(null))
    }
}
