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

    @Test
    fun maxScannedNodesIsEightHundred() {
        assertEquals(800, ClearBackgroundLogic.MAX_SCANNED_NODES)
    }

    @Test
    fun sanitizePointAcceptsBoundsAndRejectsNonFiniteValues() {
        assertEquals(CalPoint(0f, 0f), ClearBackgroundLogic.sanitizePoint(0f, 0f))
        assertEquals(CalPoint(1f, 1f), ClearBackgroundLogic.sanitizePoint(1f, 1f))
        assertNull(ClearBackgroundLogic.sanitizePoint(Float.NaN, 0.5f))
        assertNull(ClearBackgroundLogic.sanitizePoint(0.5f, Float.NaN))
        assertNull(ClearBackgroundLogic.sanitizePoint(Float.NEGATIVE_INFINITY, 0.5f))
    }

    @Test
    fun normalizePointRejectsNonPositiveSizeAndClampsNegativeRaw() {
        assertNull(ClearBackgroundLogic.normalizePoint(10f, 10f, 100, 0))
        assertNull(ClearBackgroundLogic.normalizePoint(10f, 10f, -100, 100))
        assertNull(ClearBackgroundLogic.normalizePoint(10f, Float.NaN, 100, 100))

        val clamped = ClearBackgroundLogic.normalizePoint(-50f, -50f, 100, 200)
        assertNotNull(clamped)
        assertEquals(0f, clamped!!.fx, 0.0001f)
        assertEquals(0f, clamped.fy, 0.0001f)
    }

    @Test
    fun toPixelsRejectsInvalidPointsAndTinyScreen() {
        assertNull(ClearBackgroundLogic.toPixels(CalPoint(-0.1f, 0.5f), 100, 100))
        assertNull(ClearBackgroundLogic.toPixels(CalPoint(0.5f, 1.1f), 100, 100))
        assertNull(ClearBackgroundLogic.toPixels(CalPoint(Float.NaN, 0.5f), 100, 100))
        assertNull(ClearBackgroundLogic.toPixels(CalPoint(0.5f, 0.5f), 100, 0))

        val tiny = ClearBackgroundLogic.toPixels(CalPoint(1f, 1f), 1, 1)
        assertNotNull(tiny)
        assertEquals(0f, tiny!!.first, 0.0001f)
        assertEquals(0f, tiny.second, 0.0001f)
    }

    @Test
    fun viewIdCandidatesAreUniqueAndPrefixedByPackage() {
        val candidates = ClearBackgroundLogic.viewIdCandidates("com.example.launcher")
        assertTrue(candidates.isNotEmpty())
        assertEquals(candidates.size, candidates.distinct().size)
        assertTrue(candidates.all { it.startsWith("com.example.launcher:id/") })
        assertTrue(candidates.any { it.endsWith("/clear_all_button") })
        assertTrue(ClearBackgroundLogic.viewIdCandidates("\t\n").isEmpty())
    }

    @Test
    fun clearButtonDescriptionIsCaseInsensitiveAndTrimmed() {
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("  CLEAR ALL \t"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("  X  "))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("ОЧИСТИТИ ВСЕ"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("Clear memory"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("free up memory"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("закрити все"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("очистити пам'ять"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("清理全部"))
    }

    @Test
    fun clearButtonDescriptionRejectsSimilarButUnrelatedLabels() {
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("   "))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("clear cache"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("close"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("clean cache"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("all clear"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("відкрити все"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("全部"))
    }

    @Test
    fun calibrationWithoutBothOrientationsFallsBackToNull() {
        val empty = ClearCalibration()
        assertNull(empty.forOrientation(false))
        assertNull(empty.forOrientation(true))
        val onlyLandscape = ClearCalibration(landscape = CalPoint(0.4f, 0.6f))
        assertNull(onlyLandscape.forOrientation(false))
        assertEquals(CalPoint(0.4f, 0.6f), onlyLandscape.forOrientation(true))
    }
}
