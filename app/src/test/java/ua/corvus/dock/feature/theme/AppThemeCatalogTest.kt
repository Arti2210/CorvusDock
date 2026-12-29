package ua.corvus.dock.feature.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.core.AppPalette
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.SettingsCodec
import ua.corvus.dock.settings.SettingsKeys

class AppThemeCatalogTest {
    private val testWallpaper: (WallpaperTone) -> Int = { tone ->
        0xFF100000.toInt() + tone.ordinal + 1
    }

    @Test
    fun catalogHasSevenThemesWithUniqueIds() {
        assertEquals(7, AppTheme.entries.size)
        val ids = AppTheme.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(DockSettings.DEFAULT_THEME_ID, AppThemeCatalog.DEFAULT_ID)
        assertEquals(AppTheme.CROW_DARK.id, AppThemeCatalog.DEFAULT_ID)
    }

    @Test
    fun defaultAndUnknownIdsResolveToCrowDark() {
        assertEquals(AppTheme.CROW_DARK, AppThemeCatalog.fromId(null))
        assertEquals(AppTheme.CROW_DARK, AppThemeCatalog.fromId(""))
        assertEquals(AppTheme.CROW_DARK, AppThemeCatalog.fromId("unknown_theme"))
        for (theme in AppTheme.entries) {
            assertEquals(theme, AppThemeCatalog.fromId(theme.id))
        }
    }

    @Test
    fun crowDarkMatchesCoreDefaultPalette() {
        val resolved = AppThemeCatalog.resolve(AppTheme.CROW_DARK, false, testWallpaper)
        assertEquals(AppPalette.default(), resolved)
        assertTrue(resolved.dark)
    }

    @Test
    fun fixedThemesHaveExpectedBrightness() {
        assertFalse(AppThemeCatalog.resolve(AppTheme.LIGHT, true, testWallpaper).dark)
        assertTrue(AppThemeCatalog.resolve(AppTheme.CROW_DARK, false, testWallpaper).dark)
        assertTrue(AppThemeCatalog.resolve(AppTheme.BLACK, false, testWallpaper).dark)
        assertTrue(AppThemeCatalog.resolve(AppTheme.AMBER, false, testWallpaper).dark)
        assertTrue(AppThemeCatalog.resolve(AppTheme.TACTICAL, false, testWallpaper).dark)
    }

    @Test
    fun systemThemeFollowsSystemDarkness() {
        assertEquals(
            AppThemeCatalog.crowDark,
            AppThemeCatalog.resolve(AppTheme.SYSTEM, true, testWallpaper),
        )
        assertEquals(
            AppThemeCatalog.light,
            AppThemeCatalog.resolve(AppTheme.SYSTEM, false, testWallpaper),
        )
    }

    @Test
    fun wallpaperThemeUsesDynamicColorsForBothModes() {
        val dark = AppThemeCatalog.resolve(AppTheme.WALLPAPER, true, testWallpaper)
        assertTrue(dark.dark)
        assertEquals(testWallpaper(WallpaperTone.NEUTRAL1_900), dark.background)
        assertEquals(testWallpaper(WallpaperTone.NEUTRAL1_800), dark.surface)
        assertEquals(testWallpaper(WallpaperTone.ACCENT1_200), dark.primary)
        assertEquals(testWallpaper(WallpaperTone.ACCENT1_900), dark.onPrimary)
        assertEquals(testWallpaper(WallpaperTone.NEUTRAL1_100), dark.onBackground)

        val light = AppThemeCatalog.resolve(AppTheme.WALLPAPER, false, testWallpaper)
        assertFalse(light.dark)
        assertEquals(testWallpaper(WallpaperTone.NEUTRAL1_50), light.background)
        assertEquals(testWallpaper(WallpaperTone.ACCENT1_600), light.primary)
        assertEquals(testWallpaper(WallpaperTone.ACCENT1_0), light.onPrimary)
        assertEquals(testWallpaper(WallpaperTone.NEUTRAL1_900), light.onBackground)
    }

    @Test
    fun everyThemeHasReadableForegroundContrast() {
        for (theme in AppTheme.entries) {
            for (systemDark in listOf(false, true)) {
                val palette = AppThemeCatalog.resolve(theme, systemDark, testWallpaper)
                assertNotEquals("${theme.id} background", palette.background, palette.onBackground)
                assertNotEquals("${theme.id} surface", palette.surface, palette.onSurface)
                assertNotEquals("${theme.id} primary", palette.primary, palette.onPrimary)
                assertNotEquals("${theme.id} secondary", palette.secondary, palette.onSecondary)
                assertNotEquals(
                    "${theme.id} surfaceVariant",
                    palette.surfaceVariant,
                    palette.onSurfaceVariant,
                )
            }
        }
    }

    @Test
    fun settingsCodecRoundTripsThemeIdAndRejectsBrokenValue() {
        val decoded = SettingsCodec.decode(mapOf(SettingsKeys.UI_THEME_ID to "amber"))
        assertEquals("amber", decoded.themeId)
        assertEquals("amber", SettingsCodec.encode(decoded)[SettingsKeys.UI_THEME_ID])

        val broken = SettingsCodec.decode(mapOf(SettingsKeys.UI_THEME_ID to "не тема!"))
        assertEquals(DockSettings.DEFAULT_THEME_ID, broken.themeId)
        assertEquals(AppTheme.CROW_DARK, AppThemeCatalog.fromId(broken.themeId))
    }
}
