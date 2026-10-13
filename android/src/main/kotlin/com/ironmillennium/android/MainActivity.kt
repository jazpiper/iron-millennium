package com.ironmillennium.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ironmillennium.android.data.AndroidDeviceProbe
import com.ironmillennium.android.data.DataBootstrap
import com.ironmillennium.android.data.DataStoreSettingsRepository
import com.ironmillennium.android.data.SettingsRepository
import com.ironmillennium.android.data.settingsDataStore
import com.ironmillennium.android.ui.dashboard.DashboardScreen
import com.ironmillennium.android.ui.dashboard.DashboardViewModel
import com.ironmillennium.android.ui.picker.NationPickerScreen
import com.ironmillennium.android.ui.picker.NationPickerViewModel
import com.ironmillennium.android.ui.settings.SettingsScreen
import com.ironmillennium.android.ui.settings.SettingsViewModel
import com.ironmillennium.android.ui.theme.BunkerTheme
import com.ironmillennium.android.ui.theme.BunkerVoid
import com.ironmillennium.android.ui.title.TitleScreen
import com.ironmillennium.android.ui.title.TitleViewModel
import com.ironmillennium.core.ai.catalog.DeviceSpec

sealed interface AppScreen {
    data object Title : AppScreen
    data class Settings(val returnTo: AppScreen = AppScreen.Title) : AppScreen
    data object NationPicker : AppScreen
    data class Dashboard(val nationId: String) : AppScreen
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DataBootstrap.ensureDataInstalled(applicationContext)
        val settingsRepository = DataStoreSettingsRepository(applicationContext.settingsDataStore)
        val deviceSpec = AndroidDeviceProbe.probe(applicationContext)

        setContent {
            BunkerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BunkerVoid
                ) {
                    IronMillenniumApp(
                        settingsRepository = settingsRepository,
                        deviceSpec = deviceSpec
                    )
                }
            }
        }
    }
}

@Composable
fun IronMillenniumApp(
    settingsRepository: SettingsRepository,
    deviceSpec: DeviceSpec
) {
    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Title) }

    when (val screen = currentScreen) {
        is AppScreen.Title -> {
            val titleVm: TitleViewModel = viewModel()
            TitleScreen(
                viewModel = titleVm,
                onStartNewGame = { currentScreen = AppScreen.NationPicker },
                onOpenSettings = { currentScreen = AppScreen.Settings(AppScreen.Title) }
            )
        }
        is AppScreen.Settings -> {
            val settingsVm: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(deviceSpec, settingsRepository)
            )
            SettingsScreen(
                viewModel = settingsVm,
                onBack = { currentScreen = screen.returnTo }
            )
        }
        is AppScreen.NationPicker -> {
            val pickerVm: NationPickerViewModel = viewModel()
            NationPickerScreen(
                viewModel = pickerVm,
                onNationSelected = { nationId ->
                    currentScreen = AppScreen.Dashboard(nationId)
                },
                onBack = { currentScreen = AppScreen.Title }
            )
        }
        is AppScreen.Dashboard -> {
            val dashboardVm: DashboardViewModel = viewModel(
                key = screen.nationId,
                factory = DashboardViewModel.Factory(screen.nationId, settingsRepository)
            )
            DashboardScreen(
                viewModel = dashboardVm,
                onExitGame = { currentScreen = AppScreen.NationPicker },
                onOpenSettings = { currentScreen = AppScreen.Settings(AppScreen.Dashboard(screen.nationId)) }
            )
        }
    }
}
