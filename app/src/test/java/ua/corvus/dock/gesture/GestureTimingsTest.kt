package ua.corvus.dock.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureTimingsTest {
    @Test
    fun defaultsAreInsideRanges() {
        val timings = GestureTimings()
        assertEquals(GestureTimings.DEFAULT_SLOP_DP, timings.slopDp, 0f)
        assertEquals(GestureTimings.DEFAULT_HOLD_MS, timings.holdMs)
        assertEquals(GestureTimings.DEFAULT_DOUBLE_TAP_MS, timings.doubleTapMs)
        assertEquals(GestureTimings.DEFAULT_FLICK_SENSITIVITY, timings.flickSensitivity, 0f)
        assertEquals(GestureTimings.DEFAULT_LONG_SWIPE_FACTOR, timings.longSwipeFactor, 0f)

        assertTrue(timings.holdMs in GestureTimings.HOLD_MIN_MS..GestureTimings.HOLD_MAX_MS)
        assertTrue(
            timings.doubleTapMs in
                GestureTimings.DOUBLE_TAP_MIN_MS..GestureTimings.DOUBLE_TAP_MAX_MS,
        )
        assertEquals(timings, timings.sanitized())
    }

    @Test
    fun sanitizedClampsOutOfRangeValues() {
        val sanitized = GestureTimings(
            slopDp = 1f,
            holdMs = 50,
            doubleTapMs = 999,
            flickSensitivity = 10f,
            longSwipeFactor = 0.1f,
        ).sanitized()

        assertEquals(GestureTimings.SLOP_MIN_DP, sanitized.slopDp, 0f)
        assertEquals(GestureTimings.HOLD_MIN_MS, sanitized.holdMs)
        assertEquals(GestureTimings.DOUBLE_TAP_MAX_MS, sanitized.doubleTapMs)
        assertEquals(GestureTimings.FLICK_SENSITIVITY_MAX, sanitized.flickSensitivity, 0f)
        assertEquals(GestureTimings.LONG_SWIPE_FACTOR_MIN, sanitized.longSwipeFactor, 0f)

        val upper = GestureTimings(
            slopDp = 100f,
            holdMs = 5000,
            doubleTapMs = 10,
            flickSensitivity = 0.01f,
            longSwipeFactor = 99f,
        ).sanitized()

        assertEquals(GestureTimings.SLOP_MAX_DP, upper.slopDp, 0f)
        assertEquals(GestureTimings.HOLD_MAX_MS, upper.holdMs)
        assertEquals(GestureTimings.DOUBLE_TAP_MIN_MS, upper.doubleTapMs)
        assertEquals(GestureTimings.FLICK_SENSITIVITY_MIN, upper.flickSensitivity, 0f)
        assertEquals(GestureTimings.LONG_SWIPE_FACTOR_MAX, upper.longSwipeFactor, 0f)
    }

    @Test
    fun sanitizedReplacesNonFiniteValuesWithDefaults() {
        val sanitized = GestureTimings(
            slopDp = Float.NaN,
            holdMs = 350,
            doubleTapMs = 250,
            flickSensitivity = Float.POSITIVE_INFINITY,
            longSwipeFactor = Float.NaN,
        ).sanitized()

        assertEquals(GestureTimings.DEFAULT_SLOP_DP, sanitized.slopDp, 0f)
        assertEquals(GestureTimings.DEFAULT_FLICK_SENSITIVITY, sanitized.flickSensitivity, 0f)
        assertEquals(GestureTimings.DEFAULT_LONG_SWIPE_FACTOR, sanitized.longSwipeFactor, 0f)
    }

    @Test
    fun thresholdsScaleWithDensity() {
        val timings = GestureTimings()
        assertEquals(8f, timings.slopPx(1f), 0.001f)
        assertEquals(24f, timings.slopPx(3f), 0.001f)
        assertEquals(8f, timings.flickThresholdPx(1f), 0.001f)
        assertEquals(32f, timings.longSwipeThresholdPx(1f), 0.001f)
        assertEquals(96f, timings.longSwipeThresholdPx(3f), 0.001f)
    }

    @Test
    fun thresholdsUseFlickSensitivity() {
        val sensitive = GestureTimings(flickSensitivity = 2f)
        val strict = GestureTimings(flickSensitivity = 0.5f)

        assertEquals(4f, sensitive.flickThresholdPx(1f), 0.001f)
        assertEquals(16f, strict.flickThresholdPx(1f), 0.001f)
    }

    @Test
    fun thresholdsFallbackOnInvalidDensity() {
        val timings = GestureTimings()
        assertEquals(8f, timings.slopPx(0f), 0.001f)
        assertEquals(8f, timings.slopPx(-2f), 0.001f)
        assertEquals(8f, timings.slopPx(Float.NaN), 0.001f)
        assertEquals(8f, timings.flickThresholdPx(Float.POSITIVE_INFINITY), 0.001f)
    }
}
