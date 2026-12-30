package ua.corvus.dock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformCompatTest {
    @Test
    fun androidTenDoesNotSupportNewerApis() {
        assertFalse(PlatformCompat.supportsWindowMetrics(29))
        assertFalse(PlatformCompat.supportsRoundedCorner(29))
        assertFalse(PlatformCompat.supportsVibratorManager(29))
        assertFalse(PlatformCompat.supportsSystemActions(29))
        assertFalse(PlatformCompat.supportsRootSurfaceTouchableRegion(29))
        assertFalse(PlatformCompat.supportsRequestAddTile(29))
        assertFalse(PlatformCompat.requiresNotificationPermission(29))
        assertTrue(PlatformCompat.notificationsGrantedByDefault(29))
        assertFalse(PlatformCompat.supportsPerAppLocale(29))
        assertFalse(PlatformCompat.supportsImeInsets(29))
        assertFalse(PlatformCompat.supportsAlwaysCutoutMode(29))
        assertFalse(PlatformCompat.supportsSystemPalette(29))
    }

    @Test
    fun androidElevenSupportsWindowMetricsButNotSOrTPostApis() {
        assertTrue(PlatformCompat.supportsWindowMetrics(30))
        assertTrue(PlatformCompat.supportsSystemActions(30))
        assertTrue(PlatformCompat.supportsImeInsets(30))
        assertTrue(PlatformCompat.supportsAlwaysCutoutMode(30))
        assertFalse(PlatformCompat.supportsRoundedCorner(30))
        assertFalse(PlatformCompat.supportsVibratorManager(30))
        assertFalse(PlatformCompat.supportsSystemPalette(30))
        assertTrue(PlatformCompat.notificationsGrantedByDefault(30))
        assertFalse(PlatformCompat.supportsPerAppLocale(30))
    }

    @Test
    fun androidTwelveSupportsSButNotTiramisuApis() {
        assertTrue(PlatformCompat.supportsRoundedCorner(31))
        assertTrue(PlatformCompat.supportsVibratorManager(31))
        assertTrue(PlatformCompat.supportsSystemPalette(31))
        assertTrue(PlatformCompat.notificationsGrantedByDefault(31))
        assertFalse(PlatformCompat.supportsRequestAddTile(31))
        assertFalse(PlatformCompat.requiresNotificationPermission(31))
        assertFalse(PlatformCompat.supportsRootSurfaceTouchableRegion(31))
        assertFalse(PlatformCompat.supportsPerAppLocale(31))
    }

    @Test
    fun androidThirteenKeepsCurrentBehavior() {
        assertTrue(PlatformCompat.supportsRequestAddTile(33))
        assertTrue(PlatformCompat.requiresNotificationPermission(33))
        assertFalse(PlatformCompat.notificationsGrantedByDefault(33))
        assertTrue(PlatformCompat.supportsRootSurfaceTouchableRegion(33))
        assertTrue(PlatformCompat.supportsPerAppLocale(33))
        assertTrue(PlatformCompat.supportsSystemActions(33))
        assertTrue(PlatformCompat.supportsWindowMetrics(33))
        assertFalse(PlatformCompat.supportsStartActivityAndCollapsePendingIntent(33))
        assertTrue(PlatformCompat.supportsStartActivityAndCollapsePendingIntent(34))
    }

    @Test
    fun legacyInsetsPortraitUsesTopAndBottomBars() {
        val insets = PlatformCompat.legacyInsets(
            widthPx = 1080,
            heightPx = 2400,
            usableWidthPx = 1080,
            usableHeightPx = 2280,
            statusBarHeightPx = 72,
        )
        assertEquals(0, insets.left)
        assertEquals(72, insets.top)
        assertEquals(0, insets.right)
        assertEquals(48, insets.bottom)
    }

    @Test
    fun legacyInsetsLandscapePlacesReservedWidthOnRight() {
        val insets = PlatformCompat.legacyInsets(
            widthPx = 2400,
            heightPx = 1080,
            usableWidthPx = 2280,
            usableHeightPx = 1016,
            statusBarHeightPx = 64,
        )
        assertEquals(0, insets.left)
        assertEquals(64, insets.top)
        assertEquals(120, insets.right)
        assertEquals(0, insets.bottom)
    }

    @Test
    fun legacyInsetsLandscapeReversePlacesReservedWidthOnLeft() {
        val insets = PlatformCompat.legacyInsets(
            widthPx = 2400,
            heightPx = 1080,
            usableWidthPx = 2280,
            usableHeightPx = 1016,
            statusBarHeightPx = 64,
            navBarOnLeft = true,
        )
        assertEquals(120, insets.left)
        assertEquals(64, insets.top)
        assertEquals(0, insets.right)
        assertEquals(0, insets.bottom)
    }

    @Test
    fun legacyInsetsLandscapeKeepsBottomBarOnTablet() {
        val insets = PlatformCompat.legacyInsets(
            widthPx = 2560,
            heightPx = 1600,
            usableWidthPx = 2560,
            usableHeightPx = 1536,
            statusBarHeightPx = 32,
        )
        assertEquals(0, insets.left)
        assertEquals(32, insets.top)
        assertEquals(0, insets.right)
        assertEquals(32, insets.bottom)
    }

    @Test
    fun shapeHitTestRequiredWhenPlatformRegionUnavailable() {
        assertFalse(PlatformCompat.requiresShapeHitTest(applyTouchableRegion = true, sdkInt = 33))
        assertTrue(PlatformCompat.requiresShapeHitTest(applyTouchableRegion = true, sdkInt = 32))
        assertTrue(PlatformCompat.requiresShapeHitTest(applyTouchableRegion = true, sdkInt = 29))
        assertTrue(PlatformCompat.requiresShapeHitTest(applyTouchableRegion = false, sdkInt = 33))
    }

    @Test
    fun legacyInsetsHandlesZeroSizeAndMissingUsableArea() {
        assertEquals(LegacyInsets(0, 0, 0, 0), PlatformCompat.legacyInsets(0, 2400, 0, 2400, 72))
        val insets = PlatformCompat.legacyInsets(1080, 2400, 1080, 2400, 72)
        assertEquals(LegacyInsets(0, 0, 0, 0), insets)
    }
}
