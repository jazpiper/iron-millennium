package com.ironmillennium.android.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironmillennium.android.data.SettingsRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.nation.NationStateFactory
import com.ironmillennium.core.engine.policy.DefaultPolicy
import com.ironmillennium.core.engine.rules.DefconCalculator
import com.ironmillennium.core.engine.world.NationId
import com.ironmillennium.core.engine.world.TurnEngine
import com.ironmillennium.core.engine.world.state.WorldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class DashboardUiState(
    val nationId: String = "",
    val nationName: String = "",
    val turn: Int = 1,
    val year: Int = 2000,
    val month: Int = 1,
    val dateDisplay: String = "2000.01",
    val gdp: Double = 0.0,
    val stability: Double = 0.0,
    val publicOpinion: Double = 0.0,
    val treasury: Double = 0.0,
    val defcon: Int = 5,
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val lastTurnSummary: String? = null,
    val showFirstSessionHint: Boolean = false
)

class DashboardViewModel(
    nationId: String,
    gameSeed: Long = 42L,
    private val settingsRepository: SettingsRepository? = null
) : ViewModel() {

    private val turnEngine: TurnEngine
    private val nationIso: String = nationId.uppercase()
    private val nationName: String = NationStateFactory.listPlayableNations()
        .firstOrNull { it.id.equals(nationIso, ignoreCase = true) }?.name ?: nationIso

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        val state = NationStateFactory.createSimulationState(nationIso)
        val playerEngine = IronMillenniumEngine(state = state)
        val playerNationId = NationId.fromString(nationIso) ?: NationId.KOR
        turnEngine = TurnEngine(
            playerEngine = playerEngine,
            worldState = WorldState.initial(playerEngine.state.turn),
            gameSeed = gameSeed,
            playerNation = playerNationId
        )
        updateStateFromEngine(null)

        settingsRepository?.let { repo ->
            viewModelScope.launch {
                repo.isFirstSessionHintDismissed.collect { dismissed ->
                    _uiState.value = _uiState.value.copy(showFirstSessionHint = !dismissed)
                }
            }
        }
    }

    fun advanceTurn() {
        if (_uiState.value.isProcessing) return
        _uiState.value = _uiState.value.copy(isProcessing = true, errorMessage = null)

        viewModelScope.launch {
            try {
                val policy = DefaultPolicy.forEngine(turnEngine.playerEngine)
                val result = withContext(Dispatchers.Default) {
                    turnEngine.step(policy)
                }
                val snap = result.snapshot
                val summary = "T${snap.turn} 완료: GDP $${formatBillions(snap.gdp)}B (안정도 ${"%.1f".format(Locale.US, snap.stability)}%)"
                updateStateFromEngine(summary)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    errorMessage = e.message ?: "턴 진행 중 오류가 발생했습니다."
                )
            }
        }
    }

    fun dismissFirstSessionHint() {
        _uiState.value = _uiState.value.copy(showFirstSessionHint = false)
        viewModelScope.launch {
            settingsRepository?.dismissFirstSessionHint()
        }
    }

    private fun updateStateFromEngine(turnSummary: String?) {
        val s = turnEngine.playerEngine.state
        val turn = s.turn
        val year = 2000 + (turn - 1) / 12
        val month = (turn - 1) % 12 + 1
        val dateDisplay = "%04d.%02d".format(Locale.US, year, month)
        val defconLevel = DefconCalculator.of(s)

        _uiState.value = _uiState.value.copy(
            nationId = nationIso,
            nationName = nationName,
            turn = turn,
            year = year,
            month = month,
            dateDisplay = dateDisplay,
            gdp = s.gdp,
            stability = s.stability,
            publicOpinion = s.publicOpinion,
            treasury = s.money,
            defcon = defconLevel,
            isProcessing = false,
            errorMessage = null,
            lastTurnSummary = turnSummary
        )
    }

    class Factory(
        private val nationId: String,
        private val settingsRepository: SettingsRepository? = null
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
                val casted = modelClass.cast(DashboardViewModel(nationId, settingsRepository = settingsRepository))
                if (casted != null) {
                    return casted
                }
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    companion object {
        fun formatBillions(amount: Double): String =
            "%.1f".format(Locale.US, amount / 1e9)
    }
}
