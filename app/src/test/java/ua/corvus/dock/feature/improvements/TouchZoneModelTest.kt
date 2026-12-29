package ua.corvus.dock.feature.improvements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchZoneModelTest {
    @Test
    fun clampExtraDp_staysWithinZeroAndSixteen() {
        assertEquals(0f, TouchZoneModel.clampExtraDp(-10f), 0f)
        assertEquals(0f, TouchZoneModel.clampExtraDp(Float.NaN), 0f)
        assertEquals(0f, TouchZoneModel.clampExtraDp(Float.NEGATIVE_INFINITY), 0f)
        assertEquals(16f, TouchZoneModel.clampExtraDp(40f), 0f)
        assertEquals(16f, TouchZoneModel.clampExtraDp(Float.POSITIVE_INFINITY), 0f)
        assertEquals(7.5f, TouchZoneModel.clampExtraDp(7.5f), 0f)
    }

    @Test
    fun isEnabled_requiresSwitchAndPositiveExtra() {
        assertFalse(TouchZoneModel.isEnabled(ImprovementsSettings()))
        assertFalse(
            TouchZoneModel.isEnabled(
                ImprovementsSettings(touchZoneEnabled = false, touchZoneExtraDp = 10f),
            ),
        )
        assertFalse(
            TouchZoneModel.isEnabled(
                ImprovementsSettings(touchZoneEnabled = true, touchZoneExtraDp = 0f),
            ),
        )
        assertTrue(
            TouchZoneModel.isEnabled(
                ImprovementsSettings(touchZoneEnabled = true, touchZoneExtraDp = 6f),
            ),
        )
    }

    @Test
    fun extraPx_usesDensityAndClampsInvalidValues() {
        assertEquals(20f, TouchZoneModel.extraPx(10f, 2f), 0f)
        assertEquals(32f, TouchZoneModel.extraPx(99f, 2f), 0f)
        assertEquals(0f, TouchZoneModel.extraPx(10f, Float.NaN), 0f)
        assertEquals(0f, TouchZoneModel.extraPx(10f, -2f), 0f)
    }

    @Test
    fun touchRadiusPx_addsExtraToBaseRadius() {
        assertEquals(58f, TouchZoneModel.touchRadiusPx(34f, 12f, 2f), 0f)
        assertEquals(32f, TouchZoneModel.touchRadiusPx(-5f, 16f, 2f), 0f)
        assertEquals(16f, TouchZoneModel.touchRadiusPx(16f, 0f, 3f), 0f)
    }
}
