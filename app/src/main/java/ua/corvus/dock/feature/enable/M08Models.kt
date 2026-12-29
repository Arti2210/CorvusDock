package ua.corvus.dock.feature.enable

import androidx.annotation.StringRes
import ua.corvus.dock.R

enum class M08TileStatus(@StringRes val subtitleRes: Int) {
    ON(R.string.m08_tile_subtitle_on),
    OFF(R.string.m08_tile_subtitle_off),
    NEEDS_SETUP(R.string.m08_tile_subtitle_setup),
    ;

    companion object {
        fun of(accessibilityEnabled: Boolean, toggleEnabled: Boolean): M08TileStatus {
            return when {
                !accessibilityEnabled -> NEEDS_SETUP
                toggleEnabled -> ON
                else -> OFF
            }
        }
    }
}

object AccessibilityServiceList {
    fun removeService(existing: String?, serviceComponent: String): String {
        if (existing.isNullOrBlank()) return ""
        val own = normalize(serviceComponent) ?: return existing
        return existing.split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() && normalize(it) != own }
            .joinToString(":")
    }

    private fun normalize(component: String): String? {
        val trimmed = component.trim()
        val slash = trimmed.indexOf('/')
        if (slash <= 0 || slash == trimmed.length - 1) return null
        val pkg = trimmed.substring(0, slash)
        val rawClass = trimmed.substring(slash + 1)
        val cls = if (rawClass.startsWith(".")) pkg + rawClass else rawClass
        return "$pkg/$cls"
    }
}
