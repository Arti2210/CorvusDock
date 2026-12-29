package ua.corvus.dock.feature.advanced

import kotlin.math.roundToInt
import ua.corvus.dock.core.DockLayoutState
import ua.corvus.dock.overlay.Pos
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge
import ua.corvus.dock.settings.PositionSettings

data class AppPosition(
    val portrait: DockAnchor = DockAnchor(),
    val landscape: DockAnchor = DockAnchor(),
)

data class SmartPositionSettings(
    val selectedPackages: Set<String> = emptySet(),
    val positions: Map<String, AppPosition> = emptyMap(),
    val fallback: AppPosition = AppPosition(),
) {
    fun fallbackPosition(): PositionSettings {
        val normalized = SmartPositionModel.normalizePosition(fallback)
        return PositionSettings(
            portrait = normalized.portrait,
            landscape = normalized.landscape,
        )
    }
}

object SmartPositionModel {
    const val MAX_APPS = 64

    fun isValidPackageName(value: String): Boolean {
        return value.isNotEmpty() &&
            value.length <= 255 &&
            value.none { it.isWhitespace() }
    }

    fun normalizeAnchor(anchor: DockAnchor, fallback: DockAnchor = DockAnchor()): DockAnchor {
        val edge = if (anchor.edge in DockEdge.entries && anchor.edge != DockEdge.FREE) {
            anchor.edge
        } else {
            fallback.edge
        }
        val fraction = if (anchor.fraction.isFinite()) {
            anchor.fraction.coerceIn(0f, 1f)
        } else {
            fallback.fraction.coerceIn(0f, 1f)
        }
        return DockAnchor(edge = edge, fraction = fraction)
    }

    fun normalizePosition(position: AppPosition): AppPosition {
        return AppPosition(
            portrait = normalizeAnchor(position.portrait),
            landscape = normalizeAnchor(position.landscape),
        )
    }

    fun normalize(settings: SmartPositionSettings): SmartPositionSettings {
        val selected = LinkedHashSet<String>()
        for (raw in settings.selectedPackages) {
            val packageName = raw.trim()
            if (!isValidPackageName(packageName)) continue
            selected += packageName
            if (selected.size >= MAX_APPS) break
        }
        val positions = LinkedHashMap<String, AppPosition>()
        for (packageName in selected) {
            val position = settings.positions[packageName] ?: continue
            positions[packageName] = normalizePosition(position)
        }
        return SmartPositionSettings(
            selectedPackages = selected,
            positions = positions,
            fallback = normalizePosition(settings.fallback),
        )
    }

    fun selectPackage(
        settings: SmartPositionSettings,
        packageName: String,
    ): SmartPositionSettings {
        val normalized = normalize(settings)
        val cleanPackage = packageName.trim()
        if (!isValidPackageName(cleanPackage)) return normalized
        if (cleanPackage in normalized.selectedPackages) return normalized
        if (normalized.selectedPackages.size >= MAX_APPS) return normalized
        return normalized.copy(
            selectedPackages = normalized.selectedPackages + cleanPackage,
        )
    }

    fun unselectPackage(
        settings: SmartPositionSettings,
        packageName: String,
    ): SmartPositionSettings {
        val normalized = normalize(settings)
        val cleanPackage = packageName.trim()
        if (cleanPackage !in normalized.selectedPackages) return normalized
        return normalized.copy(
            selectedPackages = normalized.selectedPackages - cleanPackage,
            positions = normalized.positions - cleanPackage,
        )
    }

    fun isSelected(settings: SmartPositionSettings, packageName: String): Boolean {
        val cleanPackage = packageName.trim()
        return cleanPackage.isNotEmpty() && cleanPackage in settings.selectedPackages
    }

    fun remember(
        settings: SmartPositionSettings,
        packageName: String,
        anchor: DockAnchor,
        landscape: Boolean,
    ): SmartPositionSettings {
        val normalized = normalize(settings)
        val cleanPackage = packageName.trim()
        if (cleanPackage !in normalized.selectedPackages) return normalized
        val safeAnchor = normalizeAnchor(anchor)
        val current = normalized.positions[cleanPackage] ?: AppPosition(
            portrait = normalized.fallback.portrait,
            landscape = normalized.fallback.landscape,
        )
        val next = if (landscape) {
            current.copy(landscape = safeAnchor)
        } else {
            current.copy(portrait = safeAnchor)
        }
        return normalized.copy(
            positions = normalized.positions + (cleanPackage to normalizePosition(next)),
        )
    }

    fun withFallback(
        settings: SmartPositionSettings,
        fallback: AppPosition,
    ): SmartPositionSettings {
        return normalize(settings).copy(fallback = normalizePosition(fallback))
    }

    fun positionFor(
        settings: SmartPositionSettings,
        enabled: Boolean,
        packageName: String?,
        fallback: PositionSettings,
    ): PositionSettings {
        val base = normalizePosition(
            AppPosition(
                portrait = normalizeAnchor(fallback.portrait),
                landscape = normalizeAnchor(fallback.landscape),
            ),
        )
        if (!enabled) {
            return PositionSettings(
                portrait = base.portrait,
                landscape = base.landscape,
            )
        }
        val normalized = normalize(settings)
        val cleanPackage = packageName?.trim()?.takeIf { isValidPackageName(it) }
        val stored = if (cleanPackage != null && cleanPackage in normalized.selectedPackages) {
            normalized.positions[cleanPackage] ?: base
        } else {
            normalized.fallback
        }
        return PositionSettings(
            portrait = stored.portrait,
            landscape = stored.landscape,
        )
    }

    fun effectiveAnchor(
        settings: SmartPositionSettings,
        enabled: Boolean,
        packageName: String?,
        landscape: Boolean,
        fallback: DockAnchor = DockAnchor(),
    ): DockAnchor {
        val safeFallback = normalizeAnchor(fallback)
        if (!enabled) return safeFallback
        val cleanPackage = packageName?.trim()?.takeIf { isValidPackageName(it) }
            ?: return safeFallback
        val normalized = normalize(settings)
        if (cleanPackage !in normalized.selectedPackages) return safeFallback
        val position = normalized.positions[cleanPackage] ?: return safeFallback
        val stored = if (landscape) position.landscape else position.portrait
        return normalizeAnchor(stored, safeFallback)
    }


    fun placeAnchor(anchor: DockAnchor, layout: DockLayoutState): Pos {
        val normalized = normalizeAnchor(anchor)
        val window = layout.windowSizePx.coerceAtLeast(0)
        val minX = layout.insets.left
        val minY = layout.insets.top
        val maxX = maxOf(minX, layout.displayWidth - layout.insets.right - window)
        val maxY = maxOf(minY, layout.displayHeight - layout.insets.bottom - window)
        val fraction = normalized.fraction.coerceIn(0f, 1f)
        val raw = when (normalized.edge) {
            DockEdge.LEFT -> Pos(
                x = minX,
                y = lerp(minY, maxY, fraction),
            )

            DockEdge.RIGHT -> Pos(
                x = maxX,
                y = lerp(minY, maxY, fraction),
            )

            DockEdge.TOP -> Pos(
                x = lerp(minX, maxX, fraction),
                y = minY,
            )

            DockEdge.BOTTOM -> Pos(
                x = lerp(minX, maxX, fraction),
                y = maxY,
            )

            DockEdge.FREE -> Pos(
                x = (minX + maxX) / 2,
                y = (minY + maxY) / 2,
            )
        }
        return Pos(
            x = raw.x.coerceIn(minX, maxX),
            y = raw.y.coerceIn(minY, maxY),
        )
    }

    fun placePosition(position: PositionSettings, layout: DockLayoutState): Pos {
        val anchor = if (layout.landscape) position.landscape else position.portrait
        return placeAnchor(anchor, layout)
    }

    fun anchorFromPosition(position: Pos, layout: DockLayoutState): DockAnchor {
        val window = layout.windowSizePx.coerceAtLeast(0)
        val minX = layout.insets.left
        val minY = layout.insets.top
        val maxX = maxOf(minX, layout.displayWidth - layout.insets.right - window)
        val maxY = maxOf(minY, layout.displayHeight - layout.insets.bottom - window)
        val x = position.x.coerceIn(minX, maxX)
        val y = position.y.coerceIn(minY, maxY)
        val left = x - minX
        val right = maxX - x
        val top = y - minY
        val bottom = maxY - y
        val nearest = minOf(left, right, top, bottom)
        return when (nearest) {
            left -> DockAnchor(DockEdge.LEFT, fraction(y, minY, maxY))
            right -> DockAnchor(DockEdge.RIGHT, fraction(y, minY, maxY))
            top -> DockAnchor(DockEdge.TOP, fraction(x, minX, maxX))
            else -> DockAnchor(DockEdge.BOTTOM, fraction(x, minX, maxX))
        }
    }

    private fun fraction(value: Int, start: Int, end: Int): Float {
        if (end <= start) return 0.5f
        return ((value - start).toFloat() / (end - start).toFloat()).coerceIn(0f, 1f)
    }

    private fun lerp(start: Int, end: Int, fraction: Float): Int {
        return (start + (end - start) * fraction).roundToInt()
    }

    fun encodePosition(position: AppPosition): String {
        val normalized = normalizePosition(position)
        return listOf(
            "${normalized.portrait.edge.id}:${normalized.portrait.fraction}",
            "${normalized.landscape.edge.id}:${normalized.landscape.fraction}",
        ).joinToString("|")
    }

    fun decodePosition(raw: String?): AppPosition? {
        val parts = raw?.trim()?.split('|') ?: return null
        if (parts.size != 2) return null
        val portrait = decodeAnchor(parts[0]) ?: return null
        val landscape = decodeAnchor(parts[1]) ?: return null
        return normalizePosition(AppPosition(portrait = portrait, landscape = landscape))
    }

    private fun decodeAnchor(raw: String): DockAnchor? {
        val pieces = raw.trim().split(':', limit = 2)
        if (pieces.size != 2) return null
        val edge = DockEdge.fromId(pieces[0].trim()) ?: return null
        val fraction = pieces[1].trim().toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
        return DockAnchor(edge = edge, fraction = fraction.coerceIn(0f, 1f))
    }
}
