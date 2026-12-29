package ua.corvus.dock.settings

import ua.corvus.dock.gesture.GestureId

object SettingsKeys {
    const val PREFIX = "corvus."
    const val SCHEMA_VERSION = PREFIX + "schema_version"
    const val APPEARANCE_DIAMETER_DP = PREFIX + "appearance.diameter_dp"
    const val APPEARANCE_SKIN_ID = PREFIX + "appearance.skin_id"
    const val POSITION_PORTRAIT_EDGE = PREFIX + "position.portrait.edge"
    const val POSITION_PORTRAIT_FRACTION = PREFIX + "position.portrait.fraction"
    const val POSITION_LANDSCAPE_EDGE = PREFIX + "position.landscape.edge"
    const val POSITION_LANDSCAPE_FRACTION = PREFIX + "position.landscape.fraction"
    const val GESTURE_PREFIX = PREFIX + "gesture."
    const val UI_THEME_ID = PREFIX + "ui.theme_id"

    fun gesture(gesture: GestureId): String = GESTURE_PREFIX + gesture.id
}
