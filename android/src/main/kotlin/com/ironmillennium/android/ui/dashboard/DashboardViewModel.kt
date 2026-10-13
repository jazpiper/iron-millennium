package com.ironmillennium.android.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ironmillennium.android.data.SettingsRepository
import com.ironmillennium.core.engine.IronMillenniumEngine
import com.ironmillennium.core.engine.model.PolicyControls
import com.ironmillennium.core.engine.model.SimulationState
import com.ironmillennium.core.engine.model.TacticalDoctrine
import com.ironmillennium.core.engine.nation.NationStateFactory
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
                val policy = createDefaultPolicy(turnEngine.playerEngine.state)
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
        val defconLevel = calculateDefcon(s)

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
        fun calculateDefcon(state: SimulationState): Int {
            if (state.isAtWar) return 1
            val stabBand = when {
                state.stability >= 70.0 -> 5
                state.stability >= 50.0 -> 4
                state.stability >= 35.0 -> 3
                state.stability >= 20.0 -> 2
                else -> 1
            }
            val threatBand = when {
                state.regionalWar || state.rivalRelation <= -70.0 -> 2
                state.deterrenceRatio < 0.7 -> 3
                state.deterrenceRatio < 1.0 -> 4
                else -> 5
            }
            return minOf(stabBand, threatBand)
        }

        fun createDefaultPolicy(state: SimulationState): PolicyControls {
            val monthlyGdpB = (state.gdp / 12.0) / 1e9
            val oilDemand = 0.12 * monthlyGdpB
            val neededOil = maxOf(0.0, oilDemand - state.baseProduction.getOrDefault("oil", 0.0))
            val neededSteel = maxOf(35.0, (0.08 * state.industrialTier * monthlyGdpB - state.baseProduction.getOrDefault("steel", 0.0)) * 1.1)

            return PolicyControls(
                defenseShare = 0.25,
                infraShare = 0.20,
                rdShare = 0.15,
                socialShare = 0.20,
                targetDoctrine = TacticalDoctrine.MANEUVER,
                oilImportTarget = maxOf(150.0, neededOil),
                steelImportTarget = maxOf(35.0, neededSteel)
            )
        }

        fun formatBillions(amount: Double): String =
            "%.1f".format(Locale.US, amount / 1e9)
    }
}
