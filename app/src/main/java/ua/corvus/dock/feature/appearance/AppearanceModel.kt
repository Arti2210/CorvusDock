package ua.corvus.dock.feature.appearance

import ua.corvus.dock.settings.AppearanceSettings
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind
import ua.corvus.dock.settings.SkinId

object AppearanceModel {
    const val FEATURE_ID = "appearance"
    const val MIN_OPACITY = 0.2f
    const val MAX_URI_LENGTH = 2048
    const val SHADOW_RADIUS_MIN = 70f
    const val SHADOW_RADIUS_SPAN = 116f
    const val SHADOW_OFFSET_MIN = -4f
    const val SHADOW_OFFSET_SPAN = 32f
    const val MAX_DRAW_SCALE = 1.06f

    val skins: List<SkinDefinition> get() = SkinCatalog.all
    val shapes: List<DockShape> get() = DockShape.entries
    val emblems: List<EmblemKind> get() = EmblemKind.entries

    fun defaults(): AppearanceSettings = AppearanceSettings()

    fun normalize(appearance: AppearanceSettings): AppearanceSettings {
        val skinId = SkinId.fromId(appearance.skinId)?.id ?: SkinCatalog.defaultSkinId
        val shape = if (appearance.shape in DockShape.entries) {
            appearance.shape
        } else {
            DockShape.CIRCLE
        }
        val emblem = if (appearance.emblem in EmblemKind.entries) {
            appearance.emblem
        } else {
            EmblemKind.DOT
        }
        val uri = appearance.customEmblemUri
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= MAX_URI_LENGTH }
        return appearance.copy(
            skinId = skinId,
            primaryColor = normalizeColor(
                appearance.primaryColor,
                AppearanceSettings.DEFAULT_PRIMARY_COLOR,
            ),
            accentColor = normalizeColor(
                appearance.accentColor,
                AppearanceSettings.DEFAULT_ACCENT_COLOR,
            ),
            opacity = clampOpacity(appearance.opacity),
            shape = shape,
            bevel = clampUnit(appearance.bevel, 0.5f),
            depth = clampUnit(appearance.depth, 0.5f),
            shadowRadius = clampUnit(appearance.shadowRadius, 0.5f),
            shadowOffset = clampUnit(appearance.shadowOffset, 0.5f),
            shadowStrength = clampUnit(appearance.shadowStrength, 0.5f),
            highlight = clampUnit(appearance.highlight, 0.5f),
            emblem = emblem,
            emblemSize = clampUnit(appearance.emblemSize, 0.5f),
            emblemColor = normalizeColor(
                appearance.emblemColor,
                AppearanceSettings.DEFAULT_EMBLEM_COLOR,
            ),
            customEmblemUri = uri,
            recentColors = ColorMath.normalizeRecent(appearance.recentColors),
        )
    }

    fun forSkin(current: AppearanceSettings, skinId: String): AppearanceSettings {
        val definition = SkinCatalog.forId(skinId)
        val normalized = normalize(current)
        return normalize(
            normalized.copy(
                skinId = definition.id,
                primaryColor = definition.primaryColor,
                accentColor = definition.accentColor,
                emblem = definition.defaultEmblem,
                emblemColor = definition.defaultEmblemColor,
            ),
        )
    }

    fun withRecentColor(appearance: AppearanceSettings, color: Int): AppearanceSettings {
        val normalized = normalize(appearance)
        return normalized.copy(
            recentColors = ColorMath.addRecent(normalized.recentColors, color),
        )
    }

    fun shadowRadiusUnits(appearance: AppearanceSettings): Float {
        return SHADOW_RADIUS_MIN + SHADOW_RADIUS_SPAN *
            clampUnit(appearance.shadowRadius, 0.5f)
    }

    fun shadowOffsetUnits(appearance: AppearanceSettings): Float {
        return SHADOW_OFFSET_MIN + SHADOW_OFFSET_SPAN *
            clampUnit(appearance.shadowOffset, 0.5f)
    }

    fun shadowExtentUnits(appearance: AppearanceSettings): Float {
        return shadowRadiusUnits(appearance) + maxOf(0f, shadowOffsetUnits(appearance))
    }

    fun requiredMarginDp(appearance: AppearanceSettings, diameterDp: Float): Float {
        if (clampUnit(appearance.shadowStrength, 0.5f) <= 0.01f) return 0f
        val radiusDp = when {
            !diameterDp.isFinite() || diameterDp <= 0f -> AppearanceSettings.DEFAULT_DIAMETER_DP / 2f
            else -> diameterDp / 2f
        }
        val extentFactor = shadowExtentUnits(appearance) / 100f * MAX_DRAW_SCALE
        val extra = radiusDp * (extentFactor - 1f)
        return if (extra > 0f) extra + 0.05f else 0f
    }

    fun normalizeColor(color: Int, fallback: Int): Int {
        return if ((color ushr 24) == 0) fallback else ColorMath.opaque(color)
    }

    fun clampUnit(value: Float, fallback: Float): Float {
        if (!value.isFinite()) return fallback
        return value.coerceIn(0f, 1f)
    }

    fun clampOpacity(value: Float): Float {
        if (!value.isFinite()) return 1f
        return value.coerceIn(MIN_OPACITY, 1f)
    }
}
