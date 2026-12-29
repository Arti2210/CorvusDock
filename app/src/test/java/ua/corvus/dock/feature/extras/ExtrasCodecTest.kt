package ua.corvus.dock.feature.extras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtrasCodecTest {
    @Test
    fun emptyConfig_returnsDefaults() {
        val settings = ExtrasCodec.decode(emptyMap())
        assertTrue(settings.holdHintsEnabled)
        assertFalse(settings.touchZoneEnabled)
        assertEquals(ExtrasSettings.DEFAULT_TOUCH_EXTRA_DP, settings.touchZoneExtraDp, 0f)
        assertTrue(settings.crashGuardEnabled)
        assertFalse(settings.timersEnabled)
        assertEquals(ExtrasSettings.DEFAULT_TIMER_INTERVAL_SEC, settings.timerIntervalSec)
        assertFalse(settings.nightEnabled)
        assertEquals(NightTrigger.SCHEDULE, settings.nightTrigger)
        assertEquals(22 * 60, settings.nightStartMinute)
        assertEquals(7 * 60, settings.nightEndMinute)
    }

    @Test
    fun roundTrip_preservesNormalizedSettings() {
        val original = ExtrasSettings(
            holdHintsEnabled = false,
            touchZoneEnabled = true,
            touchZoneExtraDp = 12.5f,
            crashGuardEnabled = false,
            timersEnabled = true,
            timerIntervalSec = 120,
            nightEnabled = true,
            nightTrigger = NightTrigger.GESTURE,
            nightStartMinute = 21 * 60 + 30,
            nightEndMinute = 6 * 60 + 15,
        )
        val decoded = ExtrasCodec.decode(ExtrasCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun brokenConfig_fallsBackAndClampsSafely() {
        val raw = mapOf(
            ExtrasCodec.KEY_HINTS_ENABLED to "так",
            ExtrasCodec.KEY_TOUCH_ENABLED to 1,
            ExtrasCodec.KEY_TOUCH_EXTRA_DP to Float.NaN,
            ExtrasCodec.KEY_CRASH_GUARD_ENABLED to "ні",
            ExtrasCodec.KEY_TIMERS_ENABLED to 0,
            ExtrasCodec.KEY_TIMER_INTERVAL_SEC to 1,
            ExtrasCodec.KEY_NIGHT_ENABLED to "увімк",
            ExtrasCodec.KEY_NIGHT_TRIGGER to "unknown",
            ExtrasCodec.KEY_NIGHT_START_MINUTE to 2000,
            ExtrasCodec.KEY_NIGHT_END_MINUTE to -1,
        )
        val settings = ExtrasCodec.decode(raw)
        assertTrue(settings.holdHintsEnabled)
        assertFalse(settings.touchZoneEnabled)
        assertEquals(ExtrasSettings.DEFAULT_TOUCH_EXTRA_DP, settings.touchZoneExtraDp, 0f)
        assertTrue(settings.crashGuardEnabled)
        assertFalse(settings.timersEnabled)
        assertEquals(TimerLogic.MIN_INTERVAL_SEC, settings.timerIntervalSec)
        assertFalse(settings.nightEnabled)
        assertEquals(NightTrigger.SCHEDULE, settings.nightTrigger)
        assertEquals(2000 % ExtrasSettings.MINUTES_PER_DAY, settings.nightStartMinute)
        assertEquals(ExtrasSettings.MINUTES_PER_DAY - 1, settings.nightEndMinute)
    }

    @Test
    fun outOfRangeValues_areClamped() {
        val raw = mapOf(
            ExtrasCodec.KEY_TOUCH_EXTRA_DP to 99f,
            ExtrasCodec.KEY_TIMER_INTERVAL_SEC to 99999,
        )
        val high = ExtrasCodec.decode(raw)
        assertEquals(TouchZoneModel.MAX_EXTRA_DP, high.touchZoneExtraDp, 0f)
        assertEquals(TimerLogic.MAX_INTERVAL_SEC, high.timerIntervalSec)

        val low = ExtrasCodec.decode(
            mapOf(
                ExtrasCodec.KEY_TOUCH_EXTRA_DP to -4f,
                ExtrasCodec.KEY_TIMER_INTERVAL_SEC to 0,
            ),
        )
        assertEquals(TouchZoneModel.MIN_EXTRA_DP, low.touchZoneExtraDp, 0f)
        assertEquals(TimerLogic.MIN_INTERVAL_SEC, low.timerIntervalSec)
    }
}
