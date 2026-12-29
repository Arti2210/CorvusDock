package ua.corvus.dock.feature.improvements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImprovementsCodecTest {
    @Test
    fun emptyConfig_returnsDefaults() {
        val settings = ImprovementsCodec.decode(emptyMap())
        assertTrue(settings.holdHintsEnabled)
        assertFalse(settings.touchZoneEnabled)
        assertEquals(ImprovementsSettings.DEFAULT_TOUCH_EXTRA_DP, settings.touchZoneExtraDp, 0f)
        assertTrue(settings.crashGuardEnabled)
        assertFalse(settings.timersEnabled)
        assertEquals(ImprovementsSettings.DEFAULT_TIMER_INTERVAL_SEC, settings.timerIntervalSec)
        assertFalse(settings.nightEnabled)
        assertEquals(NightTrigger.SCHEDULE, settings.nightTrigger)
        assertEquals(22 * 60, settings.nightStartMinute)
        assertEquals(7 * 60, settings.nightEndMinute)
    }

    @Test
    fun roundTrip_preservesNormalizedSettings() {
        val original = ImprovementsSettings(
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
        val decoded = ImprovementsCodec.decode(ImprovementsCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun brokenConfig_fallsBackAndClampsSafely() {
        val raw = mapOf(
            ImprovementsCodec.KEY_HINTS_ENABLED to "так",
            ImprovementsCodec.KEY_TOUCH_ENABLED to 1,
            ImprovementsCodec.KEY_TOUCH_EXTRA_DP to Float.NaN,
            ImprovementsCodec.KEY_CRASH_GUARD_ENABLED to "ні",
            ImprovementsCodec.KEY_TIMERS_ENABLED to 0,
            ImprovementsCodec.KEY_TIMER_INTERVAL_SEC to 1,
            ImprovementsCodec.KEY_NIGHT_ENABLED to "увімк",
            ImprovementsCodec.KEY_NIGHT_TRIGGER to "unknown",
            ImprovementsCodec.KEY_NIGHT_START_MINUTE to 2000,
            ImprovementsCodec.KEY_NIGHT_END_MINUTE to -1,
        )
        val settings = ImprovementsCodec.decode(raw)
        assertTrue(settings.holdHintsEnabled)
        assertFalse(settings.touchZoneEnabled)
        assertEquals(ImprovementsSettings.DEFAULT_TOUCH_EXTRA_DP, settings.touchZoneExtraDp, 0f)
        assertTrue(settings.crashGuardEnabled)
        assertFalse(settings.timersEnabled)
        assertEquals(TimerLogic.MIN_INTERVAL_SEC, settings.timerIntervalSec)
        assertFalse(settings.nightEnabled)
        assertEquals(NightTrigger.SCHEDULE, settings.nightTrigger)
        assertEquals(2000 % ImprovementsSettings.MINUTES_PER_DAY, settings.nightStartMinute)
        assertEquals(ImprovementsSettings.MINUTES_PER_DAY - 1, settings.nightEndMinute)
    }

    @Test
    fun outOfRangeValues_areClamped() {
        val raw = mapOf(
            ImprovementsCodec.KEY_TOUCH_EXTRA_DP to 99f,
            ImprovementsCodec.KEY_TIMER_INTERVAL_SEC to 99999,
        )
        val high = ImprovementsCodec.decode(raw)
        assertEquals(TouchZoneModel.MAX_EXTRA_DP, high.touchZoneExtraDp, 0f)
        assertEquals(TimerLogic.MAX_INTERVAL_SEC, high.timerIntervalSec)

        val low = ImprovementsCodec.decode(
            mapOf(
                ImprovementsCodec.KEY_TOUCH_EXTRA_DP to -4f,
                ImprovementsCodec.KEY_TIMER_INTERVAL_SEC to 0,
            ),
        )
        assertEquals(TouchZoneModel.MIN_EXTRA_DP, low.touchZoneExtraDp, 0f)
        assertEquals(TimerLogic.MIN_INTERVAL_SEC, low.timerIntervalSec)
    }
}
