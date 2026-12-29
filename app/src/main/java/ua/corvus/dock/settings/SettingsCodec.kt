package ua.corvus.dock.settings

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.actions.ActionRegistry
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureSettingsCodec

object SettingsCodec {
    fun decode(raw: Map<String, Any?>): DockSettings {
        val defaults = DockSettings()

        val rawDiameter = (raw[SettingsKeys.APPEARANCE_DIAMETER_DP] as? Number)?.toFloat()
        val diameterDp = rawDiameter
            ?.takeIf { it.isFinite() && it > 0f }
            ?: defaults.appearance.diameterDp

        val skinId = SkinId.fromId(raw[SettingsKeys.APPEARANCE_SKIN_ID] as? String)?.id
            ?: defaults.appearance.skinId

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
            appearance = AppearanceSettings(diameterDp = diameterDp, skinId = skinId),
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
        result[SettingsKeys.APPEARANCE_DIAMETER_DP] = settings.appearance.diameterDp
        result[SettingsKeys.APPEARANCE_SKIN_ID] = settings.appearance.skinId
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
