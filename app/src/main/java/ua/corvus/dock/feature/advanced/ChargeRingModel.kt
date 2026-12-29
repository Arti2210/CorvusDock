package ua.corvus.dock.feature.advanced

import kotlin.math.roundToInt

data class ChargeRingState(
    val levelPercent: Int = 0,
    val sweepDegrees: Float = 0f,
    val charging: Boolean = false,
    val enabled: Boolean = false,
)

object ChargeRingModel {
    const val MAX_LEVEL = 100
    const val START_ANGLE = -90f
    const val FULL_SWEEP = 360f

    fun normalizeLevel(level: Int, scale: Int): Int {
        if (scale <= 0 || level <= 0) return 0
        return ((level.toFloat() / scale.toFloat()) * MAX_LEVEL.toFloat())
            .roundToInt()
            .coerceIn(0, MAX_LEVEL)
    }

    fun sweepDegrees(levelPercent: Int): Float {
        val percent = levelPercent.coerceIn(0, MAX_LEVEL).toFloat()
        return percent * (FULL_SWEEP / MAX_LEVEL.toFloat())
    }

    fun state(level: Int, scale: Int, charging: Boolean, enabled: Boolean): ChargeRingState {
        val percent = normalizeLevel(level, scale)
        return ChargeRingState(
            levelPercent = percent,
            sweepDegrees = sweepDegrees(percent),
            charging = charging,
            enabled = enabled,
        )
    }
}
