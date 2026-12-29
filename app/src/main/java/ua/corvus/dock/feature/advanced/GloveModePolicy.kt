package ua.corvus.dock.feature.advanced

import kotlin.math.roundToInt
import ua.corvus.dock.gesture.GestureTimings

data class GestureTiming(
    val holdMs: Long = GloveModePolicy.DEFAULT_HOLD_MS,
    val doubleTapWindowMs: Long = GloveModePolicy.DEFAULT_DOUBLE_TAP_MS,
    val tripleTapWindowMs: Long = GloveModePolicy.DEFAULT_TRIPLE_TAP_MS,
)

object GloveModePolicy {
    const val SIZE_FACTOR = 1.25f
    const val TIMING_FACTOR = 1.5f
    const val MAX_DIAMETER_DP = 88f
    const val DEFAULT_DIAMETER_DP = 34f
    const val DEFAULT_HOLD_MS = 350L
    const val DEFAULT_DOUBLE_TAP_MS = 250L
    const val DEFAULT_TRIPLE_TAP_MS = 400L
    const val DEFAULT_FLICK_DURATION_MS = 220L
    const val MIN_TIMING_MS = 100L
    const val MAX_TIMING_MS = 2000L

    fun diameterDp(baseDiameterDp: Float, enabled: Boolean): Float {
        val base = if (baseDiameterDp.isFinite() && baseDiameterDp > 0f) {
            baseDiameterDp
        } else {
            DEFAULT_DIAMETER_DP
        }
        if (!enabled) return base
        return (base * SIZE_FACTOR)
            .roundToInt()
            .toFloat()
            .coerceIn(1f, MAX_DIAMETER_DP)
    }

    fun marginDp(baseMarginDp: Float, baseDiameterDp: Float, enabled: Boolean): Float {
        val baseDiameter = if (baseDiameterDp.isFinite() && baseDiameterDp > 0f) {
            baseDiameterDp
        } else {
            DEFAULT_DIAMETER_DP
        }
        val baseMargin = if (baseMarginDp.isFinite()) baseMarginDp.coerceAtLeast(0f) else 0f
        if (!enabled) return baseMargin
        val target = diameterDp(baseDiameter, true)
        val scaled = if (baseMargin > 0f) {
            baseMargin * (target / baseDiameter)
        } else {
            target / 2f * 0.5f
        }
        return scaled.coerceAtLeast(0f)
    }

    fun timing(base: GestureTiming = GestureTiming(), enabled: Boolean): GestureTiming {
        if (!enabled) return base
        return GestureTiming(
            holdMs = scaleTiming(base.holdMs, DEFAULT_HOLD_MS),
            doubleTapWindowMs = scaleTiming(base.doubleTapWindowMs, DEFAULT_DOUBLE_TAP_MS),
            tripleTapWindowMs = scaleTiming(base.tripleTapWindowMs, DEFAULT_TRIPLE_TAP_MS),
        )
    }

    fun doubleTapAllowed(baseEnabled: Boolean, enabled: Boolean): Boolean {
        return baseEnabled && !enabled
    }

    fun gestureTimings(base: GestureTimings, enabled: Boolean): GestureTimings {
        val safe = base.sanitized()
        if (!enabled) return safe
        val scaled = safe.copy(
            holdMs = scaleTiming(safe.holdMs.toLong(), DEFAULT_HOLD_MS).toInt(),
            doubleTapMs = scaleTiming(safe.doubleTapMs.toLong(), DEFAULT_DOUBLE_TAP_MS).toInt(),
        ).sanitized()
        return scaled
    }

    fun flickMaxDurationMs(enabled: Boolean): Long {
        return if (enabled) {
            (DEFAULT_FLICK_DURATION_MS * TIMING_FACTOR).toLong()
        } else {
            DEFAULT_FLICK_DURATION_MS
        }
    }

    private fun scaleTiming(value: Long, fallback: Long): Long {
        val base = if (value > 0L) value else fallback
        return (base.toDouble() * TIMING_FACTOR.toDouble())
            .toLong()
            .coerceIn(MIN_TIMING_MS, MAX_TIMING_MS)
    }
}
