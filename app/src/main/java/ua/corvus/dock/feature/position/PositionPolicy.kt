package ua.corvus.dock.feature.position

import ua.corvus.dock.core.VisibilityState

data class DockOpacityState(
    val opacity: Float,
    val fadeDelayMs: Long,
)

data class BurnInOffset(
    val dxDp: Float,
    val dyDp: Float,
)

object PositionPolicy {
    private val BURN_IN_CYCLE = listOf(
        BurnInOffset(0f, 0f),
        BurnInOffset(1f, 0f),
        BurnInOffset(1f, 1f),
        BurnInOffset(0f, 1f),
        BurnInOffset(-1f, 1f),
        BurnInOffset(-1f, 0f),
        BurnInOffset(-1f, -1f),
        BurnInOffset(0f, -1f),
    )

    fun opacity(
        active: Boolean,
        dragging: Boolean,
        pressed: Boolean,
        settings: PositionBehaviorSettings,
    ): DockOpacityState {
        val normalized = settings.normalized()
        val current = if (active || dragging || pressed) {
            normalized.activeOpacity
        } else {
            normalized.idleOpacity
        }
        return DockOpacityState(
            opacity = current,
            fadeDelayMs = normalized.fadeDelayMs,
        )
    }

    fun shouldAnimateMotion(
        screenOn: Boolean,
        visibility: VisibilityState,
        systemAnimationsEnabled: Boolean,
    ): Boolean {
        return screenOn &&
            visibility == VisibilityState.VISIBLE &&
            systemAnimationsEnabled
    }

    fun shouldRunIdleTimers(
        screenOn: Boolean,
        visibility: VisibilityState,
    ): Boolean {
        return screenOn && visibility == VisibilityState.VISIBLE
    }

    fun shouldStartHalfHide(
        enabled: Boolean,
        screenOn: Boolean,
        visibility: VisibilityState,
        active: Boolean,
        dragging: Boolean,
        keyboardVisible: Boolean,
        idleElapsedMs: Long,
        delayMs: Long,
    ): Boolean {
        if (!enabled || !screenOn) return false
        if (visibility != VisibilityState.VISIBLE) return false
        if (active || dragging || keyboardVisible) return false
        val normalizedDelay = delayMs.coerceIn(
            PositionBehaviorSettings.MIN_HALF_HIDE_DELAY_MS,
            PositionBehaviorSettings.MAX_HALF_HIDE_DELAY_MS,
        )
        return idleElapsedMs >= normalizedDelay
    }

    fun acceptsFirstTouch(visibility: VisibilityState): Boolean {
        return visibility != VisibilityState.HIDDEN
    }

    fun mustCancelGesture(visibility: VisibilityState): Boolean {
        return visibility == VisibilityState.HIDDEN
    }

    fun burnInAllowed(
        enabled: Boolean,
        screenOn: Boolean,
        visibility: VisibilityState,
        active: Boolean,
        dragging: Boolean,
    ): Boolean {
        return enabled &&
            screenOn &&
            visibility == VisibilityState.VISIBLE &&
            !active &&
            !dragging
    }

    fun burnInOffsetDp(
        elapsedMs: Long,
        enabled: Boolean,
        intervalMs: Long = DEFAULT_BURN_IN_INTERVAL_MS,
        amplitudeDp: Float = DEFAULT_BURN_IN_AMPLITUDE_DP,
    ): BurnInOffset {
        if (!enabled || elapsedMs < 0L) return BurnInOffset(0f, 0f)
        val safeInterval = intervalMs.coerceAtLeast(1L)
        val safeAmplitude = amplitudeDp
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, MAX_BURN_IN_AMPLITUDE_DP)
            ?: DEFAULT_BURN_IN_AMPLITUDE_DP
        val step = (elapsedMs / safeInterval) % BURN_IN_CYCLE.size
        val point = BURN_IN_CYCLE[step.toInt()]
        return BurnInOffset(
            dxDp = point.dxDp * safeAmplitude,
            dyDp = point.dyDp * safeAmplitude,
        )
    }

    const val DEFAULT_BURN_IN_INTERVAL_MS = 180_000L
    const val DEFAULT_BURN_IN_AMPLITUDE_DP = 2f
    const val MAX_BURN_IN_AMPLITUDE_DP = 2f
}
