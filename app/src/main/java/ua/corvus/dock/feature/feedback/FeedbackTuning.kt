package ua.corvus.dock.feature.feedback

import kotlin.math.roundToInt

object FeedbackTuning {
    fun amplitudeForStrength(strengthPercent: Int): Int {
        val clamped = strengthPercent.coerceIn(1, 100)
        return ((clamped / 100f) * 255f).roundToInt().coerceIn(1, 255)
    }

    fun scaledDuration(baseMs: Long, speed: Float): Long {
        val normalizedSpeed = if (speed.isFinite() && speed > 0f) speed else 1f
        return (baseMs / normalizedSpeed).toLong().coerceAtLeast(1L)
    }

    fun animationsActive(respectRemoveAnimations: Boolean, systemAnimationsEnabled: Boolean): Boolean {
        return !(respectRemoveAnimations && !systemAnimationsEnabled)
    }
}
