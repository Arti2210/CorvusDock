package ua.corvus.dock.settings

object SettingsSchema {
    const val CURRENT_VERSION = 2
    const val LEGACY_SIZE_DP = "dock_size_dp"

    fun versionOf(raw: Map<String, Any?>): Int {
        return (raw[SettingsKeys.SCHEMA_VERSION] as? Number)?.toInt() ?: 0
    }

    fun needsMigration(raw: Map<String, Any?>): Boolean = versionOf(raw) < CURRENT_VERSION

    fun migrate(raw: Map<String, Any?>): Map<String, Any?> {
        val result = raw.toMutableMap()
        val version = versionOf(raw)
        if (version < 2) {
            val legacy = result.remove(LEGACY_SIZE_DP)
            val legacyDiameter = when (legacy) {
                is Float -> legacy
                is Int -> legacy.toFloat()
                is Long -> legacy.toFloat()
                is Double -> legacy.toFloat()
                is String -> legacy.toFloatOrNull()
                else -> null
            }
            if (
                result[SettingsKeys.APPEARANCE_DIAMETER_DP] == null &&
                legacyDiameter != null &&
                legacyDiameter.isFinite() &&
                legacyDiameter > 0f
            ) {
                result[SettingsKeys.APPEARANCE_DIAMETER_DP] = legacyDiameter
            }
        }
        result[SettingsKeys.SCHEMA_VERSION] = CURRENT_VERSION
        return result
    }
}
