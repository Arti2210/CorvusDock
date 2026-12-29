package ua.corvus.dock.settings

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GesturePreferences

data class AppearanceSettings(
    val diameterDp: Float = DEFAULT_DIAMETER_DP,
    val skinId: String = SkinId.CROW_WING.id,
) {
    companion object {
        const val DEFAULT_DIAMETER_DP = 34f
    }
}

enum class DockEdge(val id: String) {
    LEFT("left"),
    RIGHT("right"),
    TOP("top"),
    BOTTOM("bottom"),
    FREE("free"),
    ;

    companion object {
        fun fromId(rawId: String?): DockEdge? = entries.firstOrNull { it.id == rawId }
    }
}

data class DockAnchor(
    val edge: DockEdge = DockEdge.RIGHT,
    val fraction: Float = 0.6f,
)

data class PositionSettings(
    val portrait: DockAnchor = DockAnchor(),
    val landscape: DockAnchor = DockAnchor(),
)

data class FeedbackSettings(
    val hapticsEnabled: Boolean = true,
    val tapStrength: Int = DEFAULT_TAP_STRENGTH,
    val tapDurationMs: Int = DEFAULT_TAP_DURATION_MS,
    val holdStrength: Int = DEFAULT_HOLD_STRENGTH,
    val holdDurationMs: Int = DEFAULT_HOLD_DURATION_MS,
    val soundEnabled: Boolean = false,
    val animationSpeed: Float = DEFAULT_ANIMATION_SPEED,
    val respectRemoveAnimations: Boolean = true,
) {
    companion object {
        const val MIN_STRENGTH = 1
        const val MAX_STRENGTH = 100
        const val MIN_DURATION_MS = 5
        const val MAX_DURATION_MS = 100
        const val MIN_ANIMATION_SPEED = 0.5f
        const val MAX_ANIMATION_SPEED = 2f
        const val DEFAULT_TAP_STRENGTH = 60
        const val DEFAULT_TAP_DURATION_MS = 15
        const val DEFAULT_HOLD_STRENGTH = 80
        const val DEFAULT_HOLD_DURATION_MS = 30
        const val DEFAULT_ANIMATION_SPEED = 1f
    }
}

data class DockSettings(
    val appearance: AppearanceSettings = AppearanceSettings(),
    val position: PositionSettings = PositionSettings(),
    val actions: Map<GestureId, ActionId> = DefaultGestureActions.map(),
    val gestures: GesturePreferences = GesturePreferences(),
    val themeId: String = DEFAULT_THEME_ID,
    val feedback: FeedbackSettings = FeedbackSettings(),
    val schemaVersion: Int = SettingsSchema.CURRENT_VERSION,
) {
    companion object {
        const val DEFAULT_THEME_ID = "crow_dark"
    }
}
