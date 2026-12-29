package ua.corvus.dock.feature.improvements

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.improvementsTimersDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "corvus_improvements_timers",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class TimerRepository private constructor(context: Context) {
    private val dataStore = context.applicationContext.improvementsTimersDataStore

    val timers: Flow<List<DockTimer>> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { preferences ->
            TimerCodec.decode(preferences[TIMERS_KEY]).also { decoded ->
                ImprovementsRuntime.timers = decoded
            }
        }

    suspend fun reset() {
        save(emptyList())
    }

    suspend fun save(timers: List<DockTimer>) {
        ImprovementsRuntime.timers = timers
        dataStore.edit { preferences ->
            preferences[TIMERS_KEY] = TimerCodec.encode(timers)
        }
    }

    suspend fun startTimer(
        nowWallMs: Long,
        intervalSec: Int,
        label: String? = null,
    ): List<DockTimer> {
        var next = emptyList<DockTimer>()
        dataStore.edit { preferences ->
            val current = TimerCodec.decode(preferences[TIMERS_KEY])
            next = TimerLogic.start(current, nowWallMs, intervalSec, label)
            ImprovementsRuntime.timers = next
            preferences[TIMERS_KEY] = TimerCodec.encode(next)
        }
        return next
    }

    suspend fun stopTimer(id: String, confirmed: Boolean, nowWallMs: Long): List<DockTimer> {
        var next = emptyList<DockTimer>()
        dataStore.edit { preferences ->
            val current = TimerCodec.decode(preferences[TIMERS_KEY])
            next = TimerLogic.stop(current, id, confirmed, nowWallMs)
            ImprovementsRuntime.timers = next
            preferences[TIMERS_KEY] = TimerCodec.encode(next)
        }
        return next
    }

    companion object {
        private val TIMERS_KEY = stringPreferencesKey("timers")

        @Volatile
        private var instance: TimerRepository? = null

        fun get(context: Context): TimerRepository {
            return instance ?: synchronized(this) {
                instance ?: TimerRepository(context).also { instance = it }
            }
        }
    }
}
