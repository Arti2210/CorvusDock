package ua.corvus.dock.feature.advanced

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GloveModePolicyTest {
    @Test
    fun diameter_disabledKeepsBase() {
        assertEquals(40f, GloveModePolicy.diameterDp(40f, false), 0f)
    }

    @Test
    fun diameter_enabledEnlargesAndClamps() {
        assertEquals(50f, GloveModePolicy.diameterDp(40f, true), 0f)
        assertEquals(88f, GloveModePolicy.diameterDp(80f, true), 0f)
        assertEquals(75f, GloveModePolicy.diameterDp(60f, true), 0f)
    }

    @Test
    fun diameter_invalidBaseUsesDefault() {
        assertEquals(34f, GloveModePolicy.diameterDp(Float.NaN, false), 0f)
        assertEquals(34f, GloveModePolicy.diameterDp(-5f, false), 0f)
        assertEquals(43f, GloveModePolicy.diameterDp(Float.NaN, true), 0f)
        assertEquals(43f, GloveModePolicy.diameterDp(0f, true), 0f)
    }

    @Test
    fun margin_disabledKeepsBase() {
        assertEquals(6f, GloveModePolicy.marginDp(6f, 40f, false), 0f)
    }

    @Test
    fun margin_enabledScalesProportionally() {
        assertEquals(7.5f, GloveModePolicy.marginDp(6f, 40f, true), 0.0001f)
        assertTrue(GloveModePolicy.marginDp(0f, 40f, true) > 0f)
        assertEquals(0f, GloveModePolicy.marginDp(-3f, 40f, false), 0f)
        assertTrue(GloveModePolicy.marginDp(Float.NaN, 40f, true) >= 0f)
    }

    @Test
    fun timing_disabledReturnsSame() {
        val base = GestureTiming(holdMs = 300L, doubleTapWindowMs = 200L, tripleTapWindowMs = 350L)
        assertEquals(base, GloveModePolicy.timing(base, false))
    }

    @Test
    fun timing_enabledScalesAndClamps() {
        val base = GestureTiming(holdMs = 300L, doubleTapWindowMs = 200L, tripleTapWindowMs = 350L)
        val scaled = GloveModePolicy.timing(base, true)
        assertEquals(450L, scaled.holdMs)
        assertEquals(300L, scaled.doubleTapWindowMs)
        assertEquals(525L, scaled.tripleTapWindowMs)

        val clamped = GloveModePolicy.timing(
            GestureTiming(holdMs = 5000L, doubleTapWindowMs = 10L, tripleTapWindowMs = 1L),
            true,
        )
        assertEquals(GloveModePolicy.MAX_TIMING_MS, clamped.holdMs)
        assertEquals(GloveModePolicy.MIN_TIMING_MS, clamped.doubleTapWindowMs)
        assertEquals(GloveModePolicy.MIN_TIMING_MS, clamped.tripleTapWindowMs)
    }

    @Test
    fun timing_invalidBaseUsesDefaults() {
        val scaled = GloveModePolicy.timing(
            GestureTiming(holdMs = 0L, doubleTapWindowMs = -1L, tripleTapWindowMs = 0L),
            true,
        )
        assertEquals(525L, scaled.holdMs)
        assertEquals(375L, scaled.doubleTapWindowMs)
        assertEquals(600L, scaled.tripleTapWindowMs)
    }

    @Test
    fun doubleTapAllowed_onlyWhenBaseEnabledAndGloveDisabled() {
        assertTrue(GloveModePolicy.doubleTapAllowed(true, false))
        assertFalse(GloveModePolicy.doubleTapAllowed(true, true))
        assertFalse(GloveModePolicy.doubleTapAllowed(false, false))
        assertFalse(GloveModePolicy.doubleTapAllowed(false, true))
    }
}
