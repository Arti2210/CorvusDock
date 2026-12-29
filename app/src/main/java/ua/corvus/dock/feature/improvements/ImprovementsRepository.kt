package ua.corvus.dock.feature.improvements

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

private val Context.improvementsSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "corvus_improvements_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class ImprovementsRepository private constructor(context: Context) {
    private val dataStore = context.applicationContext.improvementsSettingsDataStore

    val settings: Flow<ImprovementsSettings> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences ->
            ImprovementsCodec.decode(preferences.asRawMap()).also { decoded ->
                ImprovementsRuntime.settings = decoded
            }
        }

    suspend fun requestCrashGuardReset() {
        dataStore.edit { preferences ->
            val current = preferences[GUARD_RESET_KEY] ?: 0L
            preferences[GUARD_RESET_KEY] = current + 1L
        }
    }

    suspend fun reset() {
        save(ImprovementsSettings())
    }

    suspend fun save(settings: ImprovementsSettings) {
        val normalized = settings.normalized()
        ImprovementsRuntime.settings = normalized
        dataStore.edit { preferences ->
            preferences.clear()
            for ((name, value) in ImprovementsCodec.encode(normalized)) {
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
        private val GUARD_RESET_KEY = longPreferencesKey("corvus.improvements.guard_reset_seq")

        @Volatile
        private var instance: ImprovementsRepository? = null

        fun get(context: Context): ImprovementsRepository {
            return instance ?: synchronized(this) {
                instance ?: ImprovementsRepository(context).also { instance = it }
            }
        }
    }
}
