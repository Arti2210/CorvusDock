package ua.corvus.dock.gesture

data class GestureTimings(
    val slopDp: Float = DEFAULT_SLOP_DP,
    val holdMs: Int = DEFAULT_HOLD_MS,
    val doubleTapMs: Int = DEFAULT_DOUBLE_TAP_MS,
    val flickSensitivity: Float = DEFAULT_FLICK_SENSITIVITY,
    val longSwipeFactor: Float = DEFAULT_LONG_SWIPE_FACTOR,
) {
    fun sanitized(): GestureTimings {
        return GestureTimings(
            slopDp = finiteOrDefault(slopDp, DEFAULT_SLOP_DP).coerceIn(SLOP_MIN_DP, SLOP_MAX_DP),
            holdMs = holdMs.coerceIn(HOLD_MIN_MS, HOLD_MAX_MS),
            doubleTapMs = doubleTapMs.coerceIn(DOUBLE_TAP_MIN_MS, DOUBLE_TAP_MAX_MS),
            flickSensitivity = finiteOrDefault(
                flickSensitivity,
                DEFAULT_FLICK_SENSITIVITY,
            ).coerceIn(FLICK_SENSITIVITY_MIN, FLICK_SENSITIVITY_MAX),
            longSwipeFactor = finiteOrDefault(
                longSwipeFactor,
                DEFAULT_LONG_SWIPE_FACTOR,
            ).coerceIn(LONG_SWIPE_FACTOR_MIN, LONG_SWIPE_FACTOR_MAX),
        )
    }

    fun slopPx(density: Float): Float {
        return sanitized().slopDp * safeDensity(density)
    }

    fun flickThresholdPx(density: Float): Float {
        val normalized = sanitized()
        return normalized.slopDp / normalized.flickSensitivity * safeDensity(density)
    }

    fun longSwipeThresholdPx(density: Float): Float {
        val normalized = sanitized()
        return normalized.slopDp * normalized.longSwipeFactor * safeDensity(density)
    }

    companion object {
        const val DEFAULT_SLOP_DP = 8f
        const val SLOP_MIN_DP = 4f
        const val SLOP_MAX_DP = 24f

        const val DEFAULT_HOLD_MS = 350
        const val HOLD_MIN_MS = 200
        const val HOLD_MAX_MS = 800

        const val DEFAULT_DOUBLE_TAP_MS = 250
        const val DOUBLE_TAP_MIN_MS = 150
        const val DOUBLE_TAP_MAX_MS = 400

        const val DEFAULT_FLICK_SENSITIVITY = 1f
        const val FLICK_SENSITIVITY_MIN = 0.5f
        const val FLICK_SENSITIVITY_MAX = 2f

        const val DEFAULT_LONG_SWIPE_FACTOR = 4f
        const val LONG_SWIPE_FACTOR_MIN = 2f
        const val LONG_SWIPE_FACTOR_MAX = 8f

        private fun finiteOrDefault(value: Float, default: Float): Float {
            return if (value.isFinite()) value else default
        }

        private fun safeDensity(density: Float): Float {
            return if (density.isFinite() && density > 0f) density else 1f
        }
    }
}
