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
    const val FEEDBACK_HAPTICS_ENABLED = PREFIX + "feedback.haptics_enabled"
    const val FEEDBACK_TAP_STRENGTH = PREFIX + "feedback.tap_strength"
    const val FEEDBACK_TAP_DURATION_MS = PREFIX + "feedback.tap_duration_ms"
    const val FEEDBACK_HOLD_STRENGTH = PREFIX + "feedback.hold_strength"
    const val FEEDBACK_HOLD_DURATION_MS = PREFIX + "feedback.hold_duration_ms"
    const val FEEDBACK_SOUND_ENABLED = PREFIX + "feedback.sound_enabled"
    const val FEEDBACK_ANIMATION_SPEED = PREFIX + "feedback.animation_speed"
    const val FEEDBACK_RESPECT_REMOVE_ANIMATIONS = PREFIX + "feedback.respect_remove_animations"

    fun gesture(gesture: GestureId): String = GESTURE_PREFIX + gesture.id
}
