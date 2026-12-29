package ua.corvus.dock.feature.improvements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NightModePolicyTest {
    @Test
    fun overnightSchedule_wrapsMidnight() {
        val start = 22 * 60
        val end = 7 * 60
        assertFalse(NightModePolicy.isScheduled(21 * 60 + 59, start, end))
        assertTrue(NightModePolicy.isScheduled(22 * 60, start, end))
        assertTrue(NightModePolicy.isScheduled(23 * 60 + 59, start, end))
        assertTrue(NightModePolicy.isScheduled(0, start, end))
        assertTrue(NightModePolicy.isScheduled(6 * 60 + 59, start, end))
        assertFalse(NightModePolicy.isScheduled(7 * 60, start, end))
        assertFalse(NightModePolicy.isScheduled(12 * 60, start, end))
    }

    @Test
    fun daytimeSchedule_respectsBoundariesAndWrapInput() {
        val start = 8 * 60
        val end = 18 * 60
        assertFalse(NightModePolicy.isScheduled(7 * 60 + 59, start, end))
        assertTrue(NightModePolicy.isScheduled(8 * 60, start, end))
        assertTrue(NightModePolicy.isScheduled(17 * 60 + 59, start, end))
        assertFalse(NightModePolicy.isScheduled(18 * 60, start, end))
        assertTrue(
            NightModePolicy.isScheduled(
                ImprovementsSettings.MINUTES_PER_DAY + 9 * 60,
                start,
                end,
            ),
        )
    }

    @Test
    fun equalStartAndEnd_neverActive() {
        assertFalse(NightModePolicy.isScheduled(0, 600, 600))
        assertFalse(NightModePolicy.isScheduled(600, 600, 600))
    }

    @Test
    fun isActive_obeysSwitchAndTrigger() {
        val schedule = ImprovementsSettings(
            nightEnabled = false,
            nightTrigger = NightTrigger.SCHEDULE,
            nightStartMinute = 22 * 60,
            nightEndMinute = 7 * 60,
        )
        assertFalse(NightModePolicy.isActive(schedule, 23 * 60))
        val enabled = schedule.copy(nightEnabled = true)
        assertTrue(NightModePolicy.isActive(enabled, 23 * 60))
        assertFalse(NightModePolicy.isActive(enabled, 12 * 60))

        val gesture = enabled.copy(nightTrigger = NightTrigger.GESTURE)
        assertFalse(NightModePolicy.isActive(gesture, 23 * 60, gestureActive = false))
        assertTrue(NightModePolicy.isActive(gesture, 12 * 60, gestureActive = true))
    }

    @Test
    fun gestureToggle_flipsState() {
        assertTrue(NightModePolicy.gestureToggled(false))
        assertFalse(NightModePolicy.gestureToggled(true))
    }

    @Test
    fun nightPalette_isDimRedWithoutHighlightsOrSound() {
        assertNull(NightModePolicy.paletteFor(false))
        val maybePalette = NightModePolicy.paletteFor(true)
        assertTrue(maybePalette != null)
        val palette = maybePalette ?: NightModePolicy.palette
        assertFalse(palette.highlightEnabled)
        assertFalse(palette.soundEnabled)
        assertTrue(palette.brightness > 0f && palette.brightness < 1f)
        assertTrue(red(palette.bodyColor) > green(palette.bodyColor))
        assertTrue(red(palette.bodyColor) > blue(palette.bodyColor))
        assertTrue(red(palette.rimColor) > green(palette.rimColor))
        assertTrue(red(palette.symbolColor) > green(palette.symbolColor))
        assertEquals(NightModePolicy.palette, palette)
    }

    private fun red(color: Int): Int = (color shr 16) and 0xFF
    private fun green(color: Int): Int = (color shr 8) and 0xFF
    private fun blue(color: Int): Int = color and 0xFF
}
