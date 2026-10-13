package com.ironmillennium.android.ui.title

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TitleUiState(
    val appTitle: String = "IRON MILLENNIUM",
    val subtitle: String = "2000-2009 COLD WAR AFTERMATH SIMULATION",
    val versionText: String = "v0.1.0-alpha (PROTOTYPE)",
    val engineStatus: String = "OFFLINE DETERMINISTIC ENGINE READY"
)

class TitleViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(TitleUiState())
    val uiState: StateFlow<TitleUiState> = _uiState.asStateFlow()
}
