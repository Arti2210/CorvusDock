package ua.corvus.dock.gesture

import org.junit.Assert.assertEquals
import org.junit.Test

class GestureSettingsCodecTest {
    @Test
    fun emptyMapDecodesToDefaults() {
        val decoded = GestureSettingsCodec.decode(emptyMap())
        assertEquals(GesturePreferences(), decoded)
        assertEquals(GestureMode.HUAWEI, decoded.mode)
        assertEquals(GestureTimings(), decoded.timings)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val original = GesturePreferences(
            mode = GestureMode.GESTURES,
            timings = GestureTimings(
                slopDp = 12f,
                holdMs = 600,
                doubleTapMs = 300,
                flickSensitivity = 1.5f,
                longSwipeFactor = 6f,
            ),
        )
        val encoded = GestureSettingsCodec.encode(original)
        assertEquals(GestureSettingsCodec.CURRENT_VERSION, encoded[GestureSettingsKeys.SCHEMA_VERSION])

        val decoded = GestureSettingsCodec.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun unknownModeAndBrokenValuesDecodeToDefaults() {
        val decoded = GestureSettingsCodec.decode(
            mapOf(
                GestureSettingsKeys.MODE to "невідомий",
                GestureSettingsKeys.SLOP_DP to "багато",
                GestureSettingsKeys.HOLD_MS to 5000,
                GestureSettingsKeys.DOUBLE_TAP_MS to 10,
                GestureSettingsKeys.FLICK_SENSITIVITY to 99f,
                GestureSettingsKeys.LONG_SWIPE_FACTOR to Float.NaN,
            ),
        )
        assertEquals(GestureMode.HUAWEI, decoded.mode)
        assertEquals(GestureTimings(), decoded.timings)
    }

    @Test
    fun validFieldsSurviveNextToBrokenOnes() {
        val decoded = GestureSettingsCodec.decode(
            mapOf(
                GestureSettingsKeys.MODE to "gestures",
                GestureSettingsKeys.SLOP_DP to 16f,
                GestureSettingsKeys.HOLD_MS to 800,
                GestureSettingsKeys.DOUBLE_TAP_MS to "хибне",
                GestureSettingsKeys.FLICK_SENSITIVITY to 0.5,
                GestureSettingsKeys.LONG_SWIPE_FACTOR to 8,
            ),
        )
        assertEquals(GestureMode.GESTURES, decoded.mode)
        assertEquals(16f, decoded.timings.slopDp, 0f)
        assertEquals(800, decoded.timings.holdMs)
        assertEquals(GestureTimings.DEFAULT_DOUBLE_TAP_MS, decoded.timings.doubleTapMs)
        assertEquals(0.5f, decoded.timings.flickSensitivity, 0f)
        assertEquals(8f, decoded.timings.longSwipeFactor, 0f)
    }

    @Test
    fun encodeNormalizesOutOfRangeValues() {
        val encoded = GestureSettingsCodec.encode(
            GesturePreferences(
                mode = GestureMode.HUAWEI,
                timings = GestureTimings(
                    slopDp = 0f,
                    holdMs = 10,
                    doubleTapMs = 9999,
                    flickSensitivity = 100f,
                    longSwipeFactor = -5f,
                ),
            ),
        )
        val decoded = GestureSettingsCodec.decode(encoded)
        assertEquals(GestureTimings.SLOP_MIN_DP, decoded.timings.slopDp, 0f)
        assertEquals(GestureTimings.HOLD_MIN_MS, decoded.timings.holdMs)
        assertEquals(GestureTimings.DOUBLE_TAP_MAX_MS, decoded.timings.doubleTapMs)
        assertEquals(GestureTimings.FLICK_SENSITIVITY_MAX, decoded.timings.flickSensitivity, 0f)
        assertEquals(GestureTimings.LONG_SWIPE_FACTOR_MIN, decoded.timings.longSwipeFactor, 0f)
    }

    @Test
    fun modeIdsAreStableAndUnknownFallsBackToHuawei() {
        assertEquals("huawei", GestureMode.HUAWEI.id)
        assertEquals("gestures", GestureMode.GESTURES.id)
        assertEquals(GestureMode.HUAWEI, GestureMode.fromId(null))
        assertEquals(GestureMode.HUAWEI, GestureMode.fromId(""))
        assertEquals(GestureMode.HUAWEI, GestureMode.fromId("unknown"))
        assertEquals(GestureMode.GESTURES, GestureMode.fromId("gestures"))
    }
}
