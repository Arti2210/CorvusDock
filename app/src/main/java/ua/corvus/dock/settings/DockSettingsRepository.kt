package ua.corvus.dock.settings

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GesturePreferences
import ua.corvus.dock.gesture.GestureSettingsCodec

private val Context.dockSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "corvus_dock_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class DockSettingsRepository private constructor(context: Context) {
    private val dataStore = context.applicationContext.dockSettingsDataStore

    val settings: Flow<DockSettings> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .onStart { runCatching { migrateIfNeeded() } }
        .map { preferences -> SettingsCodec.decode(preferences.asRawMap()) }

    suspend fun migrateIfNeeded() {
        dataStore.edit { preferences ->
            val raw = preferences.asRawMap()
            if (SettingsSchema.needsMigration(raw)) {
                val migrated = SettingsSchema.migrate(raw)
                preferences.clear()
                for ((name, value) in migrated) {
                    preferences.putRaw(name, value)
                }
            }
        }
    }

    suspend fun setDiameterDp(diameterDp: Float) {
        if (!diameterDp.isFinite() || diameterDp <= 0f) return
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            preferences[floatPreferencesKey(SettingsKeys.APPEARANCE_DIAMETER_DP)] = diameterDp
        }
    }

    suspend fun setAppearance(appearance: AppearanceSettings) {
        if (!appearance.diameterDp.isFinite() || appearance.diameterDp <= 0f) return
        val normalized = SettingsCodec.decodeAppearance(SettingsCodec.encodeAppearance(appearance))
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            for ((name, value) in SettingsCodec.encodeAppearance(normalized)) {
                preferences.putRaw(name, value)
            }
        }
    }

    suspend fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            val current = SettingsCodec.decode(preferences.asRawMap()).appearance
            val updated = SettingsCodec.decodeAppearance(
                SettingsCodec.encodeAppearance(transform(current)),
            )
            for ((name, value) in SettingsCodec.encodeAppearance(updated)) {
                preferences.putRaw(name, value)
            }
        }
    }

    suspend fun setPosition(position: PositionSettings) {
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            preferences[stringPreferencesKey(SettingsKeys.POSITION_PORTRAIT_EDGE)] =
                position.portrait.edge.id
            preferences[floatPreferencesKey(SettingsKeys.POSITION_PORTRAIT_FRACTION)] =
                position.portrait.fraction.coerceIn(0f, 1f)
            preferences[stringPreferencesKey(SettingsKeys.POSITION_LANDSCAPE_EDGE)] =
                position.landscape.edge.id
            preferences[floatPreferencesKey(SettingsKeys.POSITION_LANDSCAPE_FRACTION)] =
                position.landscape.fraction.coerceIn(0f, 1f)
        }
    }

    suspend fun setThemeId(themeId: String) {
        val normalized = themeId.trim()
        if (
            normalized.isEmpty() || normalized.length > 40 ||
            normalized.any { it !in 'a'..'z' && it !in '0'..'9' && it != '_' }
        ) {
            return
        }
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            preferences[stringPreferencesKey(SettingsKeys.UI_THEME_ID)] = normalized
        }
    }

    suspend fun updateFeedback(transform: (FeedbackSettings) -> FeedbackSettings) {
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            val current = SettingsCodec.decode(preferences.asRawMap()).feedback
            val updated = transform(current)
            preferences[booleanPreferencesKey(SettingsKeys.FEEDBACK_HAPTICS_ENABLED)] =
                updated.hapticsEnabled
            preferences[intPreferencesKey(SettingsKeys.FEEDBACK_TAP_STRENGTH)] =
                updated.tapStrength.coerceIn(
                    FeedbackSettings.MIN_STRENGTH,
                    FeedbackSettings.MAX_STRENGTH,
                )
            preferences[intPreferencesKey(SettingsKeys.FEEDBACK_TAP_DURATION_MS)] =
                updated.tapDurationMs.coerceIn(
                    FeedbackSettings.MIN_DURATION_MS,
                    FeedbackSettings.MAX_DURATION_MS,
                )
            preferences[intPreferencesKey(SettingsKeys.FEEDBACK_HOLD_STRENGTH)] =
                updated.holdStrength.coerceIn(
                    FeedbackSettings.MIN_STRENGTH,
                    FeedbackSettings.MAX_STRENGTH,
                )
            preferences[intPreferencesKey(SettingsKeys.FEEDBACK_HOLD_DURATION_MS)] =
                updated.holdDurationMs.coerceIn(
                    FeedbackSettings.MIN_DURATION_MS,
                    FeedbackSettings.MAX_DURATION_MS,
                )
            preferences[booleanPreferencesKey(SettingsKeys.FEEDBACK_SOUND_ENABLED)] =
                updated.soundEnabled
            preferences[floatPreferencesKey(SettingsKeys.FEEDBACK_ANIMATION_SPEED)] =
                updated.animationSpeed.coerceIn(
                    FeedbackSettings.MIN_ANIMATION_SPEED,
                    FeedbackSettings.MAX_ANIMATION_SPEED,
                )
            preferences[booleanPreferencesKey(SettingsKeys.FEEDBACK_RESPECT_REMOVE_ANIMATIONS)] =
                updated.respectRemoveAnimations
        }
    }

    suspend fun exportRaw(): Map<String, Any?> {
        return dataStore.data
            .catch { emit(emptyPreferences()) }
            .first()
            .asRawMap()
    }

    suspend fun importRaw(raw: Map<String, Any?>) {
        val migrated = SettingsSchema.migrate(raw)
        dataStore.edit { preferences ->
            preferences.clear()
            for ((name, value) in migrated) {
                preferences.putRaw(name, value)
            }
        }
    }

    suspend fun setGestureAction(gesture: GestureId, action: ActionId) {
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            preferences[stringPreferencesKey(SettingsKeys.gesture(gesture))] = action.id
        }
    }

    suspend fun setGestureActions(actions: Map<GestureId, ActionId>) {
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            for (gesture in GestureId.entries) {
                val action = actions[gesture] ?: continue
                preferences[stringPreferencesKey(SettingsKeys.gesture(gesture))] = action.id
            }
        }
    }

    suspend fun setGestureSettings(gestures: GesturePreferences) {
        dataStore.edit { preferences ->
            preferences.ensureSchemaVersion()
            for ((name, value) in GestureSettingsCodec.encode(gestures)) {
                preferences.putRaw(name, value)
            }
        }
    }

    suspend fun save(settings: DockSettings) {
        dataStore.edit { preferences ->
            preferences.clear()
            for ((name, value) in SettingsCodec.encode(settings)) {
                preferences.putRaw(name, value)
            }
        }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { preferences ->
            preferences.clear()
            preferences[intPreferencesKey(SettingsKeys.SCHEMA_VERSION)] =
                SettingsSchema.CURRENT_VERSION
        }
    }

    private fun Preferences.asRawMap(): Map<String, Any?> {
        val result = LinkedHashMap<String, Any?>()
        for ((key, value) in asMap()) result[key.name] = value
        return result
    }

    private fun MutablePreferences.ensureSchemaVersion() {
        if (this[intPreferencesKey(SettingsKeys.SCHEMA_VERSION)] == null) {
            this[intPreferencesKey(SettingsKeys.SCHEMA_VERSION)] = SettingsSchema.CURRENT_VERSION
        }
    }

    private fun MutablePreferences.putRaw(name: String, value: Any?) {
        when (value) {
            null -> remove(stringPreferencesKey(name))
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
        private var instance: DockSettingsRepository? = null

        fun get(context: Context): DockSettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: DockSettingsRepository(context).also { instance = it }
            }
        }
    }
}
