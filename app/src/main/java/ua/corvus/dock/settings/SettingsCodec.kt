package ua.corvus.dock.settings

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.actions.ActionRegistry
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureSettingsCodec

object SettingsCodec {
    private const val MIN_OPACITY = 0.2f
    private const val MAX_RECENT_COLORS = 8
    private const val MAX_URI_LENGTH = 2048

    fun decode(raw: Map<String, Any?>): DockSettings {
        val defaults = DockSettings()

        val appearance = decodeAppearance(raw)

        val portrait = decodeAnchor(
            raw,
            SettingsKeys.POSITION_PORTRAIT_EDGE,
            SettingsKeys.POSITION_PORTRAIT_FRACTION,
            defaults.position.portrait,
        )
        val landscape = decodeAnchor(
            raw,
            SettingsKeys.POSITION_LANDSCAPE_EDGE,
            SettingsKeys.POSITION_LANDSCAPE_FRACTION,
            defaults.position.landscape,
        )

        val actions = LinkedHashMap<GestureId, ActionId>()
        for (gesture in GestureId.entries) {
            val rawAction = raw[SettingsKeys.gesture(gesture)] as? String
            val action = when {
                rawAction == null -> DefaultGestureActions.actionFor(gesture)
                else -> ActionRegistry.byId(rawAction) ?: DefaultGestureActions.actionFor(gesture)
            }
            actions[gesture] = action
        }

        val themeId = (raw[SettingsKeys.UI_THEME_ID] as? String)
            ?.takeIf { isValidThemeId(it) }
            ?: defaults.themeId

        val feedbackDefaults = FeedbackSettings()
        val feedback = FeedbackSettings(
            hapticsEnabled = (raw[SettingsKeys.FEEDBACK_HAPTICS_ENABLED] as? Boolean)
                ?: feedbackDefaults.hapticsEnabled,
            tapStrength = decodeIntInRange(
                raw[SettingsKeys.FEEDBACK_TAP_STRENGTH],
                FeedbackSettings.MIN_STRENGTH,
                FeedbackSettings.MAX_STRENGTH,
                feedbackDefaults.tapStrength,
            ),
            tapDurationMs = decodeIntInRange(
                raw[SettingsKeys.FEEDBACK_TAP_DURATION_MS],
                FeedbackSettings.MIN_DURATION_MS,
                FeedbackSettings.MAX_DURATION_MS,
                feedbackDefaults.tapDurationMs,
            ),
            holdStrength = decodeIntInRange(
                raw[SettingsKeys.FEEDBACK_HOLD_STRENGTH],
                FeedbackSettings.MIN_STRENGTH,
                FeedbackSettings.MAX_STRENGTH,
                feedbackDefaults.holdStrength,
            ),
            holdDurationMs = decodeIntInRange(
                raw[SettingsKeys.FEEDBACK_HOLD_DURATION_MS],
                FeedbackSettings.MIN_DURATION_MS,
                FeedbackSettings.MAX_DURATION_MS,
                feedbackDefaults.holdDurationMs,
            ),
            soundEnabled = (raw[SettingsKeys.FEEDBACK_SOUND_ENABLED] as? Boolean)
                ?: feedbackDefaults.soundEnabled,
            animationSpeed = decodeFloatInRange(
                raw[SettingsKeys.FEEDBACK_ANIMATION_SPEED],
                FeedbackSettings.MIN_ANIMATION_SPEED,
                FeedbackSettings.MAX_ANIMATION_SPEED,
                feedbackDefaults.animationSpeed,
            ),
            respectRemoveAnimations =
                (raw[SettingsKeys.FEEDBACK_RESPECT_REMOVE_ANIMATIONS] as? Boolean)
                    ?: feedbackDefaults.respectRemoveAnimations,
        )

        val gestures = GestureSettingsCodec.decode(raw)

        val version = (raw[SettingsKeys.SCHEMA_VERSION] as? Number)?.toInt()
            ?.takeIf { it >= 0 }
            ?: SettingsSchema.CURRENT_VERSION

        return DockSettings(
            appearance = appearance,
            position = PositionSettings(portrait = portrait, landscape = landscape),
            actions = actions,
            gestures = gestures,
            themeId = themeId,
            feedback = feedback,
            schemaVersion = version,
        )
    }

    fun encode(settings: DockSettings): Map<String, Any?> {
        val result = LinkedHashMap<String, Any?>()
        result[SettingsKeys.SCHEMA_VERSION] = SettingsSchema.CURRENT_VERSION
        result.putAll(encodeAppearance(settings.appearance))
        result[SettingsKeys.POSITION_PORTRAIT_EDGE] = settings.position.portrait.edge.id
        result[SettingsKeys.POSITION_PORTRAIT_FRACTION] = settings.position.portrait.fraction
        result[SettingsKeys.POSITION_LANDSCAPE_EDGE] = settings.position.landscape.edge.id
        result[SettingsKeys.POSITION_LANDSCAPE_FRACTION] = settings.position.landscape.fraction
        result[SettingsKeys.UI_THEME_ID] = settings.themeId
        for ((gesture, action) in settings.actions) {
            result[SettingsKeys.gesture(gesture)] = action.id
        }
        result.putAll(GestureSettingsCodec.encode(settings.gestures))
        val feedback = settings.feedback
        result[SettingsKeys.FEEDBACK_HAPTICS_ENABLED] = feedback.hapticsEnabled
        result[SettingsKeys.FEEDBACK_TAP_STRENGTH] = feedback.tapStrength
        result[SettingsKeys.FEEDBACK_TAP_DURATION_MS] = feedback.tapDurationMs
        result[SettingsKeys.FEEDBACK_HOLD_STRENGTH] = feedback.holdStrength
        result[SettingsKeys.FEEDBACK_HOLD_DURATION_MS] = feedback.holdDurationMs
        result[SettingsKeys.FEEDBACK_SOUND_ENABLED] = feedback.soundEnabled
        result[SettingsKeys.FEEDBACK_ANIMATION_SPEED] = feedback.animationSpeed
        result[SettingsKeys.FEEDBACK_RESPECT_REMOVE_ANIMATIONS] = feedback.respectRemoveAnimations
        return result
    }

    fun decodeAppearance(raw: Map<String, Any?>): AppearanceSettings {
        val defaults = AppearanceSettings()
        val rawDiameter = (raw[SettingsKeys.APPEARANCE_DIAMETER_DP] as? Number)?.toFloat()
        val diameterDp = rawDiameter
            ?.takeIf { it.isFinite() && it > 0f }
            ?: defaults.diameterDp

        val skinId = SkinId.fromId(raw[SettingsKeys.APPEARANCE_SKIN_ID] as? String)?.id
            ?: defaults.skinId
        val primaryColor = decodeColor(
            raw[SettingsKeys.APPEARANCE_PRIMARY_COLOR],
            defaults.primaryColor,
        )
        val accentColor = decodeColor(
            raw[SettingsKeys.APPEARANCE_ACCENT_COLOR],
            defaults.accentColor,
        )
        val emblemColor = decodeColor(
            raw[SettingsKeys.APPEARANCE_EMBLEM_COLOR],
            defaults.emblemColor,
        )
        val shape = DockShape.fromId(raw[SettingsKeys.APPEARANCE_SHAPE] as? String)
            ?: defaults.shape
        val emblem = EmblemKind.fromId(raw[SettingsKeys.APPEARANCE_EMBLEM] as? String)
            ?: defaults.emblem
        val opacity = decodeUnit(raw[SettingsKeys.APPEARANCE_OPACITY], defaults.opacity)
            .coerceIn(MIN_OPACITY, 1f)
        val customUri = (raw[SettingsKeys.APPEARANCE_CUSTOM_EMBLEM_URI] as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= MAX_URI_LENGTH }

        return AppearanceSettings(
            diameterDp = diameterDp,
            skinId = skinId,
            primaryColor = primaryColor,
            accentColor = accentColor,
            opacity = opacity,
            shape = shape,
            bevel = decodeUnit(raw[SettingsKeys.APPEARANCE_BEVEL], defaults.bevel),
            depth = decodeUnit(raw[SettingsKeys.APPEARANCE_DEPTH], defaults.depth),
            shadowRadius = decodeUnit(
                raw[SettingsKeys.APPEARANCE_SHADOW_RADIUS],
                defaults.shadowRadius,
            ),
            shadowOffset = decodeUnit(
                raw[SettingsKeys.APPEARANCE_SHADOW_OFFSET],
                defaults.shadowOffset,
            ),
            shadowStrength = decodeUnit(
                raw[SettingsKeys.APPEARANCE_SHADOW_STRENGTH],
                defaults.shadowStrength,
            ),
            highlight = decodeUnit(raw[SettingsKeys.APPEARANCE_HIGHLIGHT], defaults.highlight),
            emblem = emblem,
            emblemSize = decodeUnit(raw[SettingsKeys.APPEARANCE_EMBLEM_SIZE], defaults.emblemSize),
            emblemColor = emblemColor,
            customEmblemUri = customUri,
            useMaterialYou = (raw[SettingsKeys.APPEARANCE_USE_MATERIAL_YOU] as? Boolean)
                ?: defaults.useMaterialYou,
            recentColors = decodeRecentColors(
                raw[SettingsKeys.APPEARANCE_RECENT_COLORS] as? String,
            ),
        )
    }

    fun encodeAppearance(appearance: AppearanceSettings): Map<String, Any?> {
        val result = LinkedHashMap<String, Any?>()
        result[SettingsKeys.APPEARANCE_DIAMETER_DP] = appearance.diameterDp
        result[SettingsKeys.APPEARANCE_SKIN_ID] = appearance.skinId
        result[SettingsKeys.APPEARANCE_PRIMARY_COLOR] = appearance.primaryColor
        result[SettingsKeys.APPEARANCE_ACCENT_COLOR] = appearance.accentColor
        result[SettingsKeys.APPEARANCE_OPACITY] = appearance.opacity
        result[SettingsKeys.APPEARANCE_SHAPE] = appearance.shape.id
        result[SettingsKeys.APPEARANCE_BEVEL] = appearance.bevel
        result[SettingsKeys.APPEARANCE_DEPTH] = appearance.depth
        result[SettingsKeys.APPEARANCE_SHADOW_RADIUS] = appearance.shadowRadius
        result[SettingsKeys.APPEARANCE_SHADOW_OFFSET] = appearance.shadowOffset
        result[SettingsKeys.APPEARANCE_SHADOW_STRENGTH] = appearance.shadowStrength
        result[SettingsKeys.APPEARANCE_HIGHLIGHT] = appearance.highlight
        result[SettingsKeys.APPEARANCE_EMBLEM] = appearance.emblem.id
        result[SettingsKeys.APPEARANCE_EMBLEM_SIZE] = appearance.emblemSize
        result[SettingsKeys.APPEARANCE_EMBLEM_COLOR] = appearance.emblemColor
        result[SettingsKeys.APPEARANCE_CUSTOM_EMBLEM_URI] = appearance.customEmblemUri
        result[SettingsKeys.APPEARANCE_USE_MATERIAL_YOU] = appearance.useMaterialYou
        result[SettingsKeys.APPEARANCE_RECENT_COLORS] = appearance.recentColors
            .take(MAX_RECENT_COLORS)
            .joinToString(",") { (it or 0xFF000000.toInt()).toUInt().toString(16).uppercase() }
        return result
    }

    private fun decodeColor(raw: Any?, fallback: Int): Int {
        val value = (raw as? Number)?.toInt() ?: return fallback
        if ((value ushr 24) == 0) return fallback
        return value or 0xFF000000.toInt()
    }

    private fun decodeUnit(raw: Any?, fallback: Float): Float {
        val value = (raw as? Number)?.toFloat() ?: return fallback
        if (!value.isFinite()) return fallback
        return value.coerceIn(0f, 1f)
    }

    private fun decodeRecentColors(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = ArrayList<Int>()
        for (part in raw.split(',')) {
            val trimmed = part.trim().removePrefix("#")
            if (trimmed.isEmpty()) continue
            val parsed = trimmed.toLongOrNull(16)?.toInt() ?: continue
            val opaque = parsed or 0xFF000000.toInt()
            if (opaque !in result) result += opaque
            if (result.size >= MAX_RECENT_COLORS) break
        }
        return result
    }

    private fun isValidThemeId(id: String): Boolean {
        return id.isNotBlank() && id.length <= 40 &&
            id.all { it in 'a'..'z' || it in '0'..'9' || it == '_' }
    }

    private fun decodeIntInRange(raw: Any?, min: Int, max: Int, default: Int): Int {
        val value = (raw as? Number)?.toFloat()?.takeIf { it.isFinite() } ?: return default
        val rounded = value.toInt()
        if (rounded.toFloat() != value) return default
        return rounded.coerceIn(min, max)
    }

    private fun decodeFloatInRange(raw: Any?, min: Float, max: Float, default: Float): Float {
        val value = (raw as? Number)?.toFloat() ?: return default
        if (!value.isFinite()) return default
        return value.coerceIn(min, max)
    }

    private fun decodeAnchor(
        raw: Map<String, Any?>,
        edgeKey: String,
        fractionKey: String,
        default: DockAnchor,
    ): DockAnchor {
        val edge = DockEdge.fromId(raw[edgeKey] as? String) ?: default.edge
        val fraction = (raw[fractionKey] as? Number)?.toFloat()
            ?.takeIf { it.isFinite() && it in 0f..1f }
            ?: default.fraction
        return DockAnchor(edge = edge, fraction = fraction)
    }
}
