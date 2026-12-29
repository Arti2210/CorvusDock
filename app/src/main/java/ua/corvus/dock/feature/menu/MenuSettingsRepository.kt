package ua.corvus.dock.feature.menu

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.menuSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "corvus_menu_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class MenuSettingsRepository private constructor(context: Context) {
    private val dataStore = context.applicationContext.menuSettingsDataStore

    val config: Flow<MenuConfig> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { stored -> MenuConfigCodec.decode(stored.asRawMap()) }

    suspend fun reset() {
        save(MenuConfig())
    }

    suspend fun save(config: MenuConfig) {
        val normalized = config.normalized()
        dataStore.edit { stored ->
            stored.clear()
            for ((name, value) in MenuConfigCodec.encode(normalized)) {
                stored.putRaw(name, value)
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
            is String -> this[stringPreferencesKey(name)] = value
        }
    }

    companion object {
        @Volatile
        private var instance: MenuSettingsRepository? = null

        fun get(context: Context): MenuSettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: MenuSettingsRepository(context).also { instance = it }
            }
        }
    }
}
