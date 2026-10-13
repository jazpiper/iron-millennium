package com.ironmillennium.android.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironmillennium.android.data.SettingsRepository
import com.ironmillennium.core.ai.catalog.DeviceSpec
import com.ironmillennium.core.ai.catalog.NarrationModel
import com.ironmillennium.core.ai.catalog.NarrationModelEligibility
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

data class ModelOptionUiState(
    val model: NarrationModel,
    val displayName: String,
    val downloadSize: String,
    val summary: String,
    val isAvailable: Boolean,
    val unavailableReason: String?,
    val isRecommended: Boolean,
    val isSelected: Boolean
)

data class SettingsUiState(
    val options: List<ModelOptionUiState> = emptyList(),
    val preferredModel: NarrationModel = NarrationModel.NONE,
    val effectiveModel: NarrationModel = NarrationModel.NONE,
    val effectiveNotice: String? = null,
    val downloadStatusNotice: String? = null
)

class SettingsViewModel(
    val spec: DeviceSpec,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(mapState(spec, NarrationModel.NONE))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.dismissFirstSessionHint()
        }

        viewModelScope.launch {
            settingsRepository.preferredModel.collect { preferred ->
                _uiState.value = mapState(spec, preferred)
            }
        }
    }

    fun selectModel(model: NarrationModel) {
        val option = NarrationModelEligibility.evaluate(spec).firstOrNull { it.model == model }
        if (option?.available == true) {
            viewModelScope.launch {
                settingsRepository.setPreferredModel(model)
            }
        }
    }

    class Factory(
        private val spec: DeviceSpec,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                val casted = modelClass.cast(SettingsViewModel(spec, settingsRepository))
                if (casted != null) {
                    return casted
                }
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    companion object {
        fun mapState(spec: DeviceSpec, preferred: NarrationModel): SettingsUiState {
            val evaluated = NarrationModelEligibility.evaluate(spec)
            val recommended = NarrationModelEligibility.recommended(spec)
            val effective = NarrationModelEligibility.resolve(preferred, spec)

            val options = evaluated.map { opt ->
                val model = opt.model
                val sizeStr = if (model.downloadMb == 0) {
                    "다운로드 없음"
                } else {
                    String.format(Locale.US, "%.2f GB", model.downloadMb / 1024.0)
                }
                ModelOptionUiState(
                    model = model,
                    displayName = model.displayNameKo,
                    downloadSize = sizeStr,
                    summary = model.summaryKo,
                    isAvailable = opt.available,
                    unavailableReason = opt.reason,
                    isRecommended = (model == recommended && model != NarrationModel.NONE),
                    isSelected = (model == preferred)
                )
            }

            val downloadNotice = if (preferred != NarrationModel.NONE) {
                "다운로드: 아직 지원되지 않음 (이 빌드는 기본 템플릿으로 진행)"
            } else {
                null
            }

            return SettingsUiState(
                options = options,
                preferredModel = preferred,
                effectiveModel = effective.model,
                effectiveNotice = effective.notice,
                downloadStatusNotice = downloadNotice
            )
        }
    }
}
