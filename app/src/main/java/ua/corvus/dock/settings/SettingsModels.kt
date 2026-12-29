package ua.corvus.dock.settings

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId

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

data class DockSettings(
    val appearance: AppearanceSettings = AppearanceSettings(),
    val position: PositionSettings = PositionSettings(),
    val actions: Map<GestureId, ActionId> = DefaultGestureActions.map(),
    val themeId: String = DEFAULT_THEME_ID,
    val schemaVersion: Int = SettingsSchema.CURRENT_VERSION,
) {
    companion object {
        const val DEFAULT_THEME_ID = "crow_dark"
    }
}
