package com.ironmillennium.android.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ironmillennium.core.ai.catalog.NarrationModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "iron_millennium_settings")

interface SettingsRepository {
    val preferredModel: Flow<NarrationModel>
    val isFirstSessionHintDismissed: Flow<Boolean>

    suspend fun setPreferredModel(model: NarrationModel)
    suspend fun dismissFirstSessionHint()
}

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {

    companion object {
        val KEY_NARRATION_MODEL = stringPreferencesKey("narration.model")
        val KEY_HINT_DISMISSED = booleanPreferencesKey("narration.first_session_hint_dismissed")

        fun parseNarrationModel(raw: String?): NarrationModel =
            NarrationModel.fromId(raw) ?: NarrationModel.NONE
    }

    override val preferredModel: Flow<NarrationModel> = dataStore.data.map { prefs ->
        parseNarrationModel(prefs[KEY_NARRATION_MODEL])
    }

    override val isFirstSessionHintDismissed: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_HINT_DISMISSED] ?: false
    }

    override suspend fun setPreferredModel(model: NarrationModel) {
        dataStore.edit { prefs ->
            prefs[KEY_NARRATION_MODEL] = model.name
        }
    }

    override suspend fun dismissFirstSessionHint() {
        dataStore.edit { prefs ->
            prefs[KEY_HINT_DISMISSED] = true
        }
    }
}
