package ua.corvus.dock.feature.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.StringRes
import ua.corvus.dock.R
import ua.corvus.dock.core.AppPalette

enum class AppTheme(
    val id: String,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
) {
    CROW_DARK(
        id = "crow_dark",
        labelRes = R.string.m06_theme_crow_dark,
        descriptionRes = R.string.m06_theme_crow_dark_desc,
    ),
    LIGHT(
        id = "light",
        labelRes = R.string.m06_theme_light,
        descriptionRes = R.string.m06_theme_light_desc,
    ),
    BLACK(
        id = "black",
        labelRes = R.string.m06_theme_black,
        descriptionRes = R.string.m06_theme_black_desc,
    ),
    AMBER(
        id = "amber",
        labelRes = R.string.m06_theme_amber,
        descriptionRes = R.string.m06_theme_amber_desc,
    ),
    TACTICAL(
        id = "tactical",
        labelRes = R.string.m06_theme_tactical,
        descriptionRes = R.string.m06_theme_tactical_desc,
    ),
    WALLPAPER(
        id = "wallpaper",
        labelRes = R.string.m06_theme_wallpaper,
        descriptionRes = R.string.m06_theme_wallpaper_desc,
    ),
    SYSTEM(
        id = "system",
        labelRes = R.string.m06_theme_system,
        descriptionRes = R.string.m06_theme_system_desc,
    ),
    ;

    companion object {
        val byId: Map<String, AppTheme> = entries.associateBy { it.id }
    }
}

enum class WallpaperTone {
    ACCENT1_0,
    ACCENT1_200,
    ACCENT1_600,
    ACCENT1_900,
    ACCENT2_0,
    ACCENT2_200,
    ACCENT2_600,
    ACCENT2_900,
    NEUTRAL1_50,
    NEUTRAL1_100,
    NEUTRAL1_800,
    NEUTRAL1_900,
    NEUTRAL2_100,
    NEUTRAL2_200,
    NEUTRAL2_500,
    NEUTRAL2_700,
    NEUTRAL2_800,
}

object AppThemeCatalog {
    const val DEFAULT_ID = "crow_dark"

    val crowDark = AppPalette(
        dark = true,
        primary = 0xFF8E9AE0.toInt(),
        onPrimary = 0xFF0E1016.toInt(),
        secondary = 0xFFA98BD8.toInt(),
        onSecondary = 0xFF0E1016.toInt(),
        background = 0xFF0E1016.toInt(),
        onBackground = 0xFFE9EAF2.toInt(),
        surface = 0xFF171A24.toInt(),
        onSurface = 0xFFE9EAF2.toInt(),
        surfaceVariant = 0xFF171A24.toInt(),
        onSurfaceVariant = 0xFFE9EAF2.toInt(),
        outline = 0xFF3B4A8C.toInt(),
    )

    val light = AppPalette(
        dark = false,
        primary = 0xFF3B4A8C.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        secondary = 0xFF6B4E9E.toInt(),
        onSecondary = 0xFFFFFFFF.toInt(),
        background = 0xFFF5F6FA.toInt(),
        onBackground = 0xFF171A24.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        onSurface = 0xFF171A24.toInt(),
        surfaceVariant = 0xFFE6E9F2.toInt(),
        onSurfaceVariant = 0xFF3A4054.toInt(),
        outline = 0xFFAEB5C8.toInt(),
    )

    val black = AppPalette(
        dark = true,
        primary = 0xFFC7CEFF.toInt(),
        onPrimary = 0xFF101226.toInt(),
        secondary = 0xFFC6B0E8.toInt(),
        onSecondary = 0xFF1E1628.toInt(),
        background = 0xFF000000.toInt(),
        onBackground = 0xFFF2F3F8.toInt(),
        surface = 0xFF0A0A0C.toInt(),
        onSurface = 0xFFF2F3F8.toInt(),
        surfaceVariant = 0xFF141418.toInt(),
        onSurfaceVariant = 0xFFC9CCD8.toInt(),
        outline = 0xFF3A3A44.toInt(),
    )

    val amber = AppPalette(
        dark = true,
        primary = 0xFFE0A030.toInt(),
        onPrimary = 0xFF1A1204.toInt(),
        secondary = 0xFFFFD27A.toInt(),
        onSecondary = 0xFF1A1204.toInt(),
        background = 0xFF141008.toInt(),
        onBackground = 0xFFF6EBD5.toInt(),
        surface = 0xFF1F180C.toInt(),
        onSurface = 0xFFF6EBD5.toInt(),
        surfaceVariant = 0xFF2A2113.toInt(),
        onSurfaceVariant = 0xFFE6D5B0.toInt(),
        outline = 0xFF6B4A18.toInt(),
    )

    val tactical = AppPalette(
        dark = true,
        primary = 0xFFA3B16B.toInt(),
        onPrimary = 0xFF14170D.toInt(),
        secondary = 0xFFC8B46A.toInt(),
        onSecondary = 0xFF14170D.toInt(),
        background = 0xFF12140D.toInt(),
        onBackground = 0xFFE6E8D8.toInt(),
        surface = 0xFF1C2015.toInt(),
        onSurface = 0xFFE6E8D8.toInt(),
        surfaceVariant = 0xFF262B1C.toInt(),
        onSurfaceVariant = 0xFFC7CDB3.toInt(),
        outline = 0xFF5B6236.toInt(),
    )

    fun fromId(rawId: String?): AppTheme {
        return rawId?.let { AppTheme.byId[it] } ?: AppTheme.CROW_DARK
    }

    fun resolve(
        theme: AppTheme,
        systemDark: Boolean,
        wallpaperColor: (WallpaperTone) -> Int,
    ): AppPalette {
        return when (theme) {
            AppTheme.CROW_DARK -> crowDark
            AppTheme.LIGHT -> light
            AppTheme.BLACK -> black
            AppTheme.AMBER -> amber
            AppTheme.TACTICAL -> tactical
            AppTheme.SYSTEM -> if (systemDark) crowDark else light
            AppTheme.WALLPAPER -> if (systemDark) {
                wallpaperDark(wallpaperColor)
            } else {
                wallpaperLight(wallpaperColor)
            }
        }
    }

    fun palette(context: Context, rawId: String?): AppPalette {
        val theme = fromId(rawId)
        return palette(context, theme)
    }

    fun palette(context: Context, theme: AppTheme): AppPalette {
        val systemDark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return resolve(theme, systemDark) { tone -> readTone(context, tone) }
    }

    private fun wallpaperLight(wallpaperColor: (WallpaperTone) -> Int): AppPalette {
        return AppPalette(
            dark = false,
            primary = wallpaperColor(WallpaperTone.ACCENT1_600),
            onPrimary = wallpaperColor(WallpaperTone.ACCENT1_0),
            secondary = wallpaperColor(WallpaperTone.ACCENT2_600),
            onSecondary = wallpaperColor(WallpaperTone.ACCENT2_0),
            background = wallpaperColor(WallpaperTone.NEUTRAL1_50),
            onBackground = wallpaperColor(WallpaperTone.NEUTRAL1_900),
            surface = wallpaperColor(WallpaperTone.NEUTRAL1_50),
            onSurface = wallpaperColor(WallpaperTone.NEUTRAL1_900),
            surfaceVariant = wallpaperColor(WallpaperTone.NEUTRAL2_100),
            onSurfaceVariant = wallpaperColor(WallpaperTone.NEUTRAL2_700),
            outline = wallpaperColor(WallpaperTone.NEUTRAL2_500),
        )
    }

    private fun wallpaperDark(wallpaperColor: (WallpaperTone) -> Int): AppPalette {
        return AppPalette(
            dark = true,
            primary = wallpaperColor(WallpaperTone.ACCENT1_200),
            onPrimary = wallpaperColor(WallpaperTone.ACCENT1_900),
            secondary = wallpaperColor(WallpaperTone.ACCENT2_200),
            onSecondary = wallpaperColor(WallpaperTone.ACCENT2_900),
            background = wallpaperColor(WallpaperTone.NEUTRAL1_900),
            onBackground = wallpaperColor(WallpaperTone.NEUTRAL1_100),
            surface = wallpaperColor(WallpaperTone.NEUTRAL1_800),
            onSurface = wallpaperColor(WallpaperTone.NEUTRAL1_100),
            surfaceVariant = wallpaperColor(WallpaperTone.NEUTRAL2_800),
            onSurfaceVariant = wallpaperColor(WallpaperTone.NEUTRAL2_200),
            outline = wallpaperColor(WallpaperTone.NEUTRAL2_500),
        )
    }

    private fun readTone(context: Context, tone: WallpaperTone): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fallbackTone(tone)
        val resId = when (tone) {
            WallpaperTone.ACCENT1_0 -> android.R.color.system_accent1_0
            WallpaperTone.ACCENT1_200 -> android.R.color.system_accent1_200
            WallpaperTone.ACCENT1_600 -> android.R.color.system_accent1_600
            WallpaperTone.ACCENT1_900 -> android.R.color.system_accent1_900
            WallpaperTone.ACCENT2_0 -> android.R.color.system_accent2_0
            WallpaperTone.ACCENT2_200 -> android.R.color.system_accent2_200
            WallpaperTone.ACCENT2_600 -> android.R.color.system_accent2_600
            WallpaperTone.ACCENT2_900 -> android.R.color.system_accent2_900
            WallpaperTone.NEUTRAL1_50 -> android.R.color.system_neutral1_50
            WallpaperTone.NEUTRAL1_100 -> android.R.color.system_neutral1_100
            WallpaperTone.NEUTRAL1_800 -> android.R.color.system_neutral1_800
            WallpaperTone.NEUTRAL1_900 -> android.R.color.system_neutral1_900
            WallpaperTone.NEUTRAL2_100 -> android.R.color.system_neutral2_100
            WallpaperTone.NEUTRAL2_200 -> android.R.color.system_neutral2_200
            WallpaperTone.NEUTRAL2_500 -> android.R.color.system_neutral2_500
            WallpaperTone.NEUTRAL2_700 -> android.R.color.system_neutral2_700
            WallpaperTone.NEUTRAL2_800 -> android.R.color.system_neutral2_800
        }
        return try {
            context.getColor(resId)
        } catch (_: Throwable) {
            fallbackTone(tone)
        }
    }

    private fun fallbackTone(tone: WallpaperTone): Int {
        return when (tone) {
            WallpaperTone.ACCENT1_0 -> 0xFFFFFFFF.toInt()
            WallpaperTone.ACCENT1_200 -> 0xFFD0BCFF.toInt()
            WallpaperTone.ACCENT1_600 -> 0xFF6750A4.toInt()
            WallpaperTone.ACCENT1_900 -> 0xFF21005D.toInt()
            WallpaperTone.ACCENT2_0 -> 0xFFFFFFFF.toInt()
            WallpaperTone.ACCENT2_200 -> 0xFFCCC2DC.toInt()
            WallpaperTone.ACCENT2_600 -> 0xFF625B71.toInt()
            WallpaperTone.ACCENT2_900 -> 0xFF1D192B.toInt()
            WallpaperTone.NEUTRAL1_50 -> 0xFFFEF7FF.toInt()
            WallpaperTone.NEUTRAL1_100 -> 0xFFE6E0E9.toInt()
            WallpaperTone.NEUTRAL1_800 -> 0xFF2B2930.toInt()
            WallpaperTone.NEUTRAL1_900 -> 0xFF1D1B20.toInt()
            WallpaperTone.NEUTRAL2_100 -> 0xFFE7E0EC.toInt()
            WallpaperTone.NEUTRAL2_200 -> 0xFFCAC4D0.toInt()
            WallpaperTone.NEUTRAL2_500 -> 0xFF79747E.toInt()
            WallpaperTone.NEUTRAL2_700 -> 0xFF49454F.toInt()
            WallpaperTone.NEUTRAL2_800 -> 0xFF36343B.toInt()
        }
    }
}
