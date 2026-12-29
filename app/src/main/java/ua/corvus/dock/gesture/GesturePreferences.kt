package ua.corvus.dock.gesture

data class GesturePreferences(
    val mode: GestureMode = GestureMode.HUAWEI,
    val timings: GestureTimings = GestureTimings(),
) {
    fun normalized(): GesturePreferences = copy(timings = timings.sanitized())
}

object GestureSettingsKeys {
    const val PREFIX = "corvus.gestures."
    const val SCHEMA_VERSION = PREFIX + "schema_version"
    const val MODE = PREFIX + "mode"
    const val SLOP_DP = PREFIX + "slop_dp"
    const val HOLD_MS = PREFIX + "hold_ms"
    const val DOUBLE_TAP_MS = PREFIX + "double_tap_ms"
    const val FLICK_SENSITIVITY = PREFIX + "flick_sensitivity"
    const val LONG_SWIPE_FACTOR = PREFIX + "long_swipe_factor"
}

object GestureSettingsCodec {
    const val CURRENT_VERSION = 1

    fun decode(raw: Map<String, Any?>): GesturePreferences {
        val defaults = GesturePreferences()
        return GesturePreferences(
            mode = GestureMode.fromId(raw[GestureSettingsKeys.MODE] as? String),
            timings = GestureTimings(
                slopDp = decodeFloat(
                    raw[GestureSettingsKeys.SLOP_DP],
                    defaults.timings.slopDp,
                    GestureTimings.SLOP_MIN_DP,
                    GestureTimings.SLOP_MAX_DP,
                ),
                holdMs = decodeInt(
                    raw[GestureSettingsKeys.HOLD_MS],
                    defaults.timings.holdMs,
                    GestureTimings.HOLD_MIN_MS,
                    GestureTimings.HOLD_MAX_MS,
                ),
                doubleTapMs = decodeInt(
                    raw[GestureSettingsKeys.DOUBLE_TAP_MS],
                    defaults.timings.doubleTapMs,
                    GestureTimings.DOUBLE_TAP_MIN_MS,
                    GestureTimings.DOUBLE_TAP_MAX_MS,
                ),
                flickSensitivity = decodeFloat(
                    raw[GestureSettingsKeys.FLICK_SENSITIVITY],
                    defaults.timings.flickSensitivity,
                    GestureTimings.FLICK_SENSITIVITY_MIN,
                    GestureTimings.FLICK_SENSITIVITY_MAX,
                ),
                longSwipeFactor = decodeFloat(
                    raw[GestureSettingsKeys.LONG_SWIPE_FACTOR],
                    defaults.timings.longSwipeFactor,
                    GestureTimings.LONG_SWIPE_FACTOR_MIN,
                    GestureTimings.LONG_SWIPE_FACTOR_MAX,
                ),
            ),
        )
    }

    fun encode(preferences: GesturePreferences): Map<String, Any?> {
        val normalized = preferences.normalized()
        val result = LinkedHashMap<String, Any?>()
        result[GestureSettingsKeys.SCHEMA_VERSION] = CURRENT_VERSION
        result[GestureSettingsKeys.MODE] = normalized.mode.id
        result[GestureSettingsKeys.SLOP_DP] = normalized.timings.slopDp
        result[GestureSettingsKeys.HOLD_MS] = normalized.timings.holdMs
        result[GestureSettingsKeys.DOUBLE_TAP_MS] = normalized.timings.doubleTapMs
        result[GestureSettingsKeys.FLICK_SENSITIVITY] = normalized.timings.flickSensitivity
        result[GestureSettingsKeys.LONG_SWIPE_FACTOR] = normalized.timings.longSwipeFactor
        return result
    }

    private fun decodeFloat(raw: Any?, default: Float, min: Float, max: Float): Float {
        val value = (raw as? Number)?.toFloat() ?: return default
        return value.takeIf { it.isFinite() && it in min..max } ?: default
    }

    private fun decodeInt(raw: Any?, default: Int, min: Int, max: Int): Int {
        val value = (raw as? Number)?.toFloat()?.takeIf { it.isFinite() } ?: return default
        val rounded = value.toInt()
        if (rounded.toFloat() != value) return default
        return rounded.takeIf { it in min..max } ?: default
    }
}
