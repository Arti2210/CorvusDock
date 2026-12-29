package ua.corvus.dock.feature.clearbg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearBackgroundLogicTest {

    @Test
    fun timeoutIsTwoSeconds() {
        assertEquals(2000L, ClearBackgroundLogic.TIMEOUT_MS)
    }

    @Test
    fun normalizePointMapsToFractionsAndClamps() {
        val center = ClearBackgroundLogic.normalizePoint(540f, 1200f, 1080, 2400)
        assertNotNull(center)
        assertEquals(0.5f, center!!.fx, 0.0001f)
        assertEquals(0.5f, center.fy, 0.0001f)

        val outside = ClearBackgroundLogic.normalizePoint(-20f, 99999f, 1080, 2400)
        assertNotNull(outside)
        assertEquals(0f, outside!!.fx, 0.0001f)
        assertEquals(1f, outside.fy, 0.0001f)
    }

    @Test
    fun normalizePointRejectsInvalidInput() {
        assertNull(ClearBackgroundLogic.normalizePoint(10f, 10f, 0, 100))
        assertNull(ClearBackgroundLogic.normalizePoint(10f, 10f, 100, -1))
        assertNull(ClearBackgroundLogic.normalizePoint(Float.NaN, 10f, 100, 100))
    }

    @Test
    fun sanitizePointRejectsOutOfRangeAndNonFinite() {
        assertNotNull(ClearBackgroundLogic.sanitizePoint(0f, 1f))
        assertNull(ClearBackgroundLogic.sanitizePoint(-0.01f, 0.5f))
        assertNull(ClearBackgroundLogic.sanitizePoint(0.5f, 1.01f))
        assertNull(ClearBackgroundLogic.sanitizePoint(Float.POSITIVE_INFINITY, 0.5f))
    }

    @Test
    fun toPixelsMapsFractionsToScreenAndStaysInBounds() {
        val center = ClearBackgroundLogic.toPixels(CalPoint(0.5f, 0.5f), 1080, 2400)
        assertNotNull(center)
        assertEquals(540f, center!!.first, 0.0001f)
        assertEquals(1200f, center.second, 0.0001f)

        val edge = ClearBackgroundLogic.toPixels(CalPoint(1f, 1f), 1080, 2400)
        assertNotNull(edge)
        assertEquals(1079f, edge!!.first, 0.0001f)
        assertEquals(2399f, edge.second, 0.0001f)
        assertNull(ClearBackgroundLogic.toPixels(CalPoint(0.5f, 0.5f), 0, 2400))
    }

    @Test
    fun viewIdCandidatesIncludeHyperOsClearAnimView() {
        val candidates = ClearBackgroundLogic.viewIdCandidates("com.miui.home")
        assertTrue(candidates.contains("com.miui.home:id/clearAnimView"))
        assertTrue(candidates.isNotEmpty())
        assertTrue(ClearBackgroundLogic.viewIdCandidates(" ").isEmpty())
    }

    @Test
    fun clearButtonDescriptionMatchesKnownLabelsOnly() {
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("Clear all"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("Очистити все"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("Close all apps"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("×"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("x"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("clear all button"))

        assertFalse(ClearBackgroundLogic.isClearButtonDescription(null))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription(""))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("Назад"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("Відкрити"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("text"))
    }

    @Test
    fun calibrationSelectsPointByOrientation() {
        val portrait = CalPoint(0.2f, 0.8f)
        val landscape = CalPoint(0.7f, 0.9f)
        val calibration = ClearCalibration(portrait = portrait, landscape = landscape)
        assertEquals(portrait, calibration.forOrientation(false))
        assertEquals(landscape, calibration.forOrientation(true))
        assertNull(ClearCalibration(portrait = portrait).forOrientation(true))
    }
}
