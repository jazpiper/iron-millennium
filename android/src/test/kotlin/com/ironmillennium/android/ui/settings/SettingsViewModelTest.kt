package com.ironmillennium.android.ui.settings

import com.ironmillennium.android.data.DataStoreSettingsRepository
import com.ironmillennium.android.data.SettingsRepository
import com.ironmillennium.core.ai.catalog.DeviceSpec
import com.ironmillennium.core.ai.catalog.NarrationModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FakeSettingsRepository(
    initialModel: NarrationModel = NarrationModel.NONE,
    initialDismissed: Boolean = false
) : SettingsRepository {

    private val _preferredModel = MutableStateFlow(initialModel)
    override val preferredModel: Flow<NarrationModel> = _preferredModel.asStateFlow()

    private val _isDismissed = MutableStateFlow(initialDismissed)
    override val isFirstSessionHintDismissed: Flow<Boolean> = _isDismissed.asStateFlow()

    val currentDismissed: Boolean get() = _isDismissed.value

    override suspend fun setPreferredModel(model: NarrationModel) {
        _preferredModel.value = model
    }

    override suspend fun dismissFirstSessionHint() {
        _isDismissed.value = true
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testPreferenceParsing() {
        assertEquals(NarrationModel.NONE, DataStoreSettingsRepository.parseNarrationModel(null))
        assertEquals(NarrationModel.NONE, DataStoreSettingsRepository.parseNarrationModel(""))
        assertEquals(NarrationModel.NONE, DataStoreSettingsRepository.parseNarrationModel("UNKNOWN_XYZ"))
        assertEquals(NarrationModel.NONE, DataStoreSettingsRepository.parseNarrationModel("NONE"))
        assertEquals(NarrationModel.QWEN2_5_0_5B, DataStoreSettingsRepository.parseNarrationModel("QWEN2_5_0_5B"))
        assertEquals(NarrationModel.GEMMA4_E2B, DataStoreSettingsRepository.parseNarrationModel("GEMMA4_E2B"))
    }

    @Test
    fun testLowEndDeviceSpecMapping() {
        val lowEndSpec = DeviceSpec(
            totalRamMb = 3072,
            gpuCompatible = false,
            freeStorageMb = 2000L
        )

        val state = SettingsViewModel.mapState(lowEndSpec, NarrationModel.NONE)

        assertEquals(3, state.options.size)
        val noneOpt = state.options.first { it.model == NarrationModel.NONE }
        val qwenOpt = state.options.first { it.model == NarrationModel.QWEN2_5_0_5B }
        val gemmaOpt = state.options.first { it.model == NarrationModel.GEMMA4_E2B }

        assertTrue(noneOpt.isAvailable)
        assertEquals("다운로드 없음", noneOpt.downloadSize)
        assertTrue(noneOpt.isSelected)
        assertFalse(noneOpt.isRecommended)

        assertFalse(qwenOpt.isAvailable)
        assertNotNull(qwenOpt.unavailableReason)
        assertTrue(qwenOpt.unavailableReason?.contains("RAM 4GB 이상 필요") == true)
        assertFalse(qwenOpt.isRecommended)

        assertFalse(gemmaOpt.isAvailable)
        assertNotNull(gemmaOpt.unavailableReason)
        assertTrue(gemmaOpt.unavailableReason?.contains("RAM 6GB 이상 필요") == true)
        assertTrue(gemmaOpt.unavailableReason?.contains("GPU 가속 미지원") == true)

        assertEquals(NarrationModel.NONE, state.effectiveModel)
        assertNull(state.effectiveNotice)
        assertNull(state.downloadStatusNotice)
    }

    @Test
    fun testMidRangeDeviceSpecMappingWithQwenRecommended() {
        val midSpec = DeviceSpec(
            totalRamMb = 4096,
            gpuCompatible = false,
            freeStorageMb = 1500L
        )

        val state = SettingsViewModel.mapState(midSpec, NarrationModel.QWEN2_5_0_5B)

        val qwenOpt = state.options.first { it.model == NarrationModel.QWEN2_5_0_5B }
        val gemmaOpt = state.options.first { it.model == NarrationModel.GEMMA4_E2B }

        assertTrue(qwenOpt.isAvailable)
        assertTrue(qwenOpt.isRecommended)
        assertTrue(qwenOpt.isSelected)
        assertEquals("0.40 GB", qwenOpt.downloadSize)

        assertFalse(gemmaOpt.isAvailable)
        assertTrue(gemmaOpt.unavailableReason?.contains("GPU 가속 미지원") == true)

        assertEquals(NarrationModel.QWEN2_5_0_5B, state.effectiveModel)
        assertNull(state.effectiveNotice)
        assertEquals(
            "다운로드: 아직 지원되지 않음 (이 빌드는 기본 템플릿으로 진행)",
            state.downloadStatusNotice
        )
    }

    @Test
    fun testFlagshipDeviceSpecMappingWithGemmaRecommended() {
        val flagshipSpec = DeviceSpec(
            totalRamMb = 8192,
            gpuCompatible = true,
            freeStorageMb = 10000L
        )

        val state = SettingsViewModel.mapState(flagshipSpec, NarrationModel.NONE)

        val qwenOpt = state.options.first { it.model == NarrationModel.QWEN2_5_0_5B }
        val gemmaOpt = state.options.first { it.model == NarrationModel.GEMMA4_E2B }
        val noneOpt = state.options.first { it.model == NarrationModel.NONE }

        assertTrue(qwenOpt.isAvailable)
        assertFalse(qwenOpt.isRecommended)

        assertTrue(gemmaOpt.isAvailable)
        assertTrue(gemmaOpt.isRecommended)
        assertEquals("2.59 GB", gemmaOpt.downloadSize)

        assertTrue(noneOpt.isSelected)
        assertNull(state.downloadStatusNotice)
    }

    @Test
    fun testEffectiveModelFallbackWhenPreferredUnavailable() {
        val midSpecNoGpu = DeviceSpec(
            totalRamMb = 4096,
            gpuCompatible = false,
            freeStorageMb = 1500L
        )

        val state = SettingsViewModel.mapState(midSpecNoGpu, NarrationModel.GEMMA4_E2B)

        assertEquals(NarrationModel.GEMMA4_E2B, state.preferredModel)
        assertEquals(NarrationModel.QWEN2_5_0_5B, state.effectiveModel)
        assertNotNull(state.effectiveNotice)
        assertTrue(state.effectiveNotice?.contains("Gemma 4 E2B (GPU)을(를) 쓸 수 없어") == true)
        assertEquals(
            "다운로드: 아직 지원되지 않음 (이 빌드는 기본 템플릿으로 진행)",
            state.downloadStatusNotice
        )
    }

    @Test
    fun testViewModelSelectAvailableModelPersists() = runTest {
        val spec = DeviceSpec(totalRamMb = 4096, gpuCompatible = false, freeStorageMb = 2000L)
        val repo = FakeSettingsRepository(initialModel = NarrationModel.NONE)
        val vm = SettingsViewModel(spec, repo)

        advanceUntilIdle()
        assertEquals(NarrationModel.NONE, vm.uiState.value.preferredModel)

        vm.selectModel(NarrationModel.QWEN2_5_0_5B)
        advanceUntilIdle()

        assertEquals(NarrationModel.QWEN2_5_0_5B, vm.uiState.value.preferredModel)
    }

    @Test
    fun testViewModelSelectUnavailableModelIgnored() = runTest {
        val spec = DeviceSpec(totalRamMb = 4096, gpuCompatible = false, freeStorageMb = 2000L)
        val repo = FakeSettingsRepository(initialModel = NarrationModel.NONE)
        val vm = SettingsViewModel(spec, repo)

        advanceUntilIdle()

        // GEMMA requires GPU, which is false in spec
        vm.selectModel(NarrationModel.GEMMA4_E2B)
        advanceUntilIdle()

        assertEquals(NarrationModel.NONE, vm.uiState.value.preferredModel)
    }

    @Test
    fun testOpeningSettingsDismissesFirstSessionHint() = runTest {
        val spec = DeviceSpec(totalRamMb = 4096, gpuCompatible = false, freeStorageMb = 2000L)
        val repo = FakeSettingsRepository(initialDismissed = false)

        SettingsViewModel(spec, repo)
        advanceUntilIdle()

        assertTrue(repo.currentDismissed)
    }
}
