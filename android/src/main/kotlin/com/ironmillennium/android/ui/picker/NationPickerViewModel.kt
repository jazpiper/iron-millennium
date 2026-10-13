package com.ironmillennium.android.ui.picker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.nation.NationSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NationPickerUiState(
    val nations: List<NationSummary> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class NationPickerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(NationPickerUiState())
    val uiState: StateFlow<NationPickerUiState> = _uiState.asStateFlow()

    init {
        loadNations()
    }

    fun loadNations() {
        _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
        viewModelScope.launch {
            try {
                val list = withContext(Dispatchers.Default) {
                    NationStateFactory.listPlayableNations()
                }
                _uiState.value = NationPickerUiState(
                    nations = list,
                    isLoading = false,
                    errorMessage = null
                )
            } catch (e: Exception) {
                _uiState.value = NationPickerUiState(
                    nations = emptyList(),
                    isLoading = false,
                    errorMessage = e.message ?: "국가 목록을 불러오지 못했습니다."
                )
            }
        }
    }
}
