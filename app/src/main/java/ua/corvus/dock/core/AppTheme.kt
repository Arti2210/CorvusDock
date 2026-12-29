package ua.corvus.dock.core

import android.content.Context
import ua.corvus.dock.settings.DockSettings

data class AppPalette(
    val dark: Boolean,
    val primary: Int,
    val onPrimary: Int,
    val secondary: Int,
    val onSecondary: Int,
    val background: Int,
    val onBackground: Int,
    val surface: Int,
    val onSurface: Int,
    val surfaceVariant: Int,
    val onSurfaceVariant: Int,
    val outline: Int,
) {
    companion object {
        private val defaultPalette = AppPalette(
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

        fun default(): AppPalette = defaultPalette
    }
}

fun interface ThemeHook {
    fun palette(context: Context, settings: DockSettings): AppPalette
}
