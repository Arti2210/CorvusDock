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

    @Test
    fun matchPrioritizesUkrainianThenEnglishThenRussianThenExisting() {
        val uk = ClearBackgroundLogic.match("Очистити все")
        val en = ClearBackgroundLogic.match("Clear all")
        val ru = ClearBackgroundLogic.match("Очистить все")
        val zh = ClearBackgroundLogic.match("清理全部")
        assertNotNull(uk)
        assertNotNull(en)
        assertNotNull(ru)
        assertNotNull(zh)
        assertEquals(MatchPriority.UK, uk!!.priority)
        assertEquals(MatchPriority.EN, en!!.priority)
        assertEquals(MatchPriority.RU, ru!!.priority)
        assertEquals(MatchPriority.EXISTING, zh!!.priority)
        assertTrue(uk.exact)
        assertTrue(en.exact)
        assertTrue(ru.exact)
        assertFalse(zh.exact)
        assertTrue(uk.score < en.score)
        assertTrue(en.score < ru.score)
        assertTrue(ru.score < zh.score)
    }

    @Test
    fun matchAcceptsRussianDescriptionsExceptStandaloneVerbs() {
        assertNotNull(ClearBackgroundLogic.match("Очистить все"))
        assertNotNull(ClearBackgroundLogic.match("Закрыть все"))
        assertNotNull(ClearBackgroundLogic.match("Очистить память"))
        assertNotNull(ClearBackgroundLogic.match("Очистить оперативную память"))
        assertNull(ClearBackgroundLogic.match("Очистить"))
        assertNull(ClearBackgroundLogic.match("Закрыть"))
        assertNull(ClearBackgroundLogic.match("Очистить кэш"))
        assertNull(ClearBackgroundLogic.match("очистить  кэш"))
        assertNull(ClearBackgroundLogic.match("Закрыть вкладку"))
    }

    @Test
    fun matchNormalizesDashesWhitespaceAndApostrophes() {
        assertNotNull(ClearBackgroundLogic.match("  Очистить — все  "))
        assertNotNull(ClearBackgroundLogic.match("Очистити–все"))
        assertNotNull(ClearBackgroundLogic.match("CLEAR\tALL"))
        assertNotNull(ClearBackgroundLogic.match("clear\n\rall"))
        assertNotNull(ClearBackgroundLogic.match("clear\u00A0all"))
        assertNotNull(ClearBackgroundLogic.match("Очистити — пам’ять"))
        assertNotNull(ClearBackgroundLogic.match("clear - all"))
        assertNull(ClearBackgroundLogic.match("Очистить — кэш"))
        assertEquals("очистить все", ClearBackgroundLogic.normalizeDescription("  Очистить —  ВСЕ "))
        assertEquals("", ClearBackgroundLogic.normalizeDescription(null))
        assertEquals("", ClearBackgroundLogic.normalizeDescription(" \t\n "))
    }

    @Test
    fun matchReturnsNullForStandaloneAndUnrelatedDescriptions() {
        assertNull(ClearBackgroundLogic.match(null))
        assertNull(ClearBackgroundLogic.match(""))
        assertNull(ClearBackgroundLogic.match("   "))
        assertNull(ClearBackgroundLogic.match("clear"))
        assertNull(ClearBackgroundLogic.match("clean"))
        assertNull(ClearBackgroundLogic.match("close"))
        assertNull(ClearBackgroundLogic.match("закрити"))
        assertNull(ClearBackgroundLogic.match("очистить кэш"))
        assertNull(ClearBackgroundLogic.match("закрыть"))
        assertNotNull(ClearBackgroundLogic.match("清理"))
    }

    @Test
    fun selectBestChoosesSingleBestAndRejectsTies() {
        val uk = ClearBackgroundLogic.match("Очистити все")
        val en = ClearBackgroundLogic.match("Clear all")
        val ru = ClearBackgroundLogic.match("Очистить все")
        assertNotNull(uk)
        assertNotNull(en)
        assertNotNull(ru)
        assertEquals(uk, ClearBackgroundLogic.selectBest(listOf(en!!, uk!!, ru!!)))
        assertEquals(en, ClearBackgroundLogic.selectBest(listOf(en, ru)))
        assertNull(
            ClearBackgroundLogic.selectBest(
                listOf(en, ClearBackgroundLogic.match("Close all")!!),
            ),
        )
        assertNull(ClearBackgroundLogic.selectBest(emptyList()))
        assertEquals(uk.score, ClearBackgroundLogic.bestScore(listOf(en, uk, ru)))
        assertNull(ClearBackgroundLogic.bestScore(emptyList()))
    }

    @Test
    fun exactDescriptionBeatsPartialEvenWithLowerLanguagePriority() {
        val ukPartial = ClearBackgroundLogic.match("Очистити все кнопка")
        val enExact = ClearBackgroundLogic.match("Clear all")
        assertNotNull(ukPartial)
        assertNotNull(enExact)
        assertFalse(ukPartial!!.exact)
        assertTrue(enExact!!.exact)
        assertEquals(MatchPriority.UK, ukPartial.priority)
        assertTrue(enExact.score < ukPartial.score)
        assertEquals(enExact, ClearBackgroundLogic.selectBest(listOf(ukPartial, enExact)))
    }

    @Test
    fun isClearButtonDescriptionRemainsWrapperAroundMatch() {
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("Очистить все"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("Очистить"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("Закрыть"))
        assertFalse(ClearBackgroundLogic.isClearButtonDescription("очистить кэш"))
        assertTrue(ClearBackgroundLogic.isClearButtonDescription("Очистити — все"))
        assertEquals(
            ClearBackgroundLogic.match("Clear all") != null,
            ClearBackgroundLogic.isClearButtonDescription("Clear all"),
        )
    }

    @Test
    fun viewIdCandidatesCoverExtendedLauncherIds() {
        val candidates = ClearBackgroundLogic.viewIdCandidates("com.android.launcher3")
        assertTrue(candidates.contains("com.android.launcher3:id/recents_clear_all"))
        assertTrue(candidates.contains("com.android.launcher3:id/close_all_button"))
        assertTrue(candidates.contains("com.android.launcher3:id/clear_all_recents"))
        assertTrue(candidates.all { it.startsWith("com.android.launcher3:id/") })
        assertEquals(candidates.size, candidates.distinct().size)
    }
}
