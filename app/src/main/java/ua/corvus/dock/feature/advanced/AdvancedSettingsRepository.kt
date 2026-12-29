package ua.corvus.dock.feature.advanced

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.advancedDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "corvus_dock_advanced",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class AdvancedSettingsRepository private constructor(context: Context) {
    private val dataStore = context.applicationContext.advancedDataStore

    val settings: Flow<AdvancedSettings> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences -> AdvancedCodec.decode(preferences.asRawMap()) }

    suspend fun reset() {
        val defaults = AdvancedSettings().normalized()
        dataStore.edit { preferences ->
            preferences.clear()
            for ((name, value) in AdvancedCodec.encode(defaults)) {
                preferences.putRaw(name, value)
            }
        }
    }

    suspend fun update(transform: (AdvancedSettings) -> AdvancedSettings) {
        dataStore.edit { preferences ->
            val current = AdvancedCodec.decode(preferences.asRawMap())
            val next = transform(current).normalized()
            preferences.clear()
            for ((name, value) in AdvancedCodec.encode(next)) {
                preferences.putRaw(name, value)
            }
        }
    }

    private fun Preferences.asRawMap(): Map<String, Any?> {
        val result = LinkedHashMap<String, Any?>()
        for ((key, value) in asMap()) result[key.name] = value
        return result
    }

    private fun MutablePreferences.putRaw(name: String, value: Any?) {
        when (value) {
            null -> Unit
            is Boolean -> this[booleanPreferencesKey(name)] = value
            is Int -> this[intPreferencesKey(name)] = value
            is Long -> this[longPreferencesKey(name)] = value
            is Float -> this[floatPreferencesKey(name)] = value
            is Double -> this[floatPreferencesKey(name)] = value.toFloat()
            is String -> this[stringPreferencesKey(name)] = value
        }
    }

    companion object {
        @Volatile
        private var instance: AdvancedSettingsRepository? = null

        fun get(context: Context): AdvancedSettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: AdvancedSettingsRepository(context).also { instance = it }
            }
        }
    }
}
