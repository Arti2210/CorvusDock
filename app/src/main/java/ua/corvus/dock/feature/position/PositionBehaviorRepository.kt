package ua.corvus.dock.feature.position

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

private val Context.positionBehaviorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "corvus_position_behavior",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class PositionBehaviorRepository private constructor(context: Context) {
    private val dataStore = context.applicationContext.positionBehaviorDataStore

    val settings: Flow<PositionBehaviorSettings> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences -> PositionBehaviorCodec.decode(preferences.asRawMap()) }

    suspend fun reset() {
        save(PositionBehaviorSettings())
    }

    suspend fun save(settings: PositionBehaviorSettings) {
        val normalized = settings.normalized()
        dataStore.edit { preferences ->
            preferences.clear()
            for ((name, value) in PositionBehaviorCodec.encode(normalized)) {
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
        private var instance: PositionBehaviorRepository? = null

        fun get(context: Context): PositionBehaviorRepository {
            return instance ?: synchronized(this) {
                instance ?: PositionBehaviorRepository(context).also { instance = it }
            }
        }
    }
}
