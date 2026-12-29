package ua.corvus.dock.settings

import kotlin.math.roundToInt

object N02Motion {
    const val BASE_DRAWER_MS = 280
    const val BASE_SCREEN_MS = 220

    fun durationMs(
        baseMs: Int,
        feedback: FeedbackSettings,
        systemAnimationsDisabled: Boolean,
    ): Int {
        val safeBase = baseMs.coerceAtLeast(0)
        if (safeBase == 0) return 0
        if (feedback.respectRemoveAnimations && systemAnimationsDisabled) return 0
        val speed = feedback.animationSpeed
            .takeIf { it.isFinite() }
            ?.coerceIn(FeedbackSettings.MIN_ANIMATION_SPEED, FeedbackSettings.MAX_ANIMATION_SPEED)
            ?: 1f
        return (safeBase / speed).roundToInt().coerceAtLeast(0)
    }
}
