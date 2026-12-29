package ua.corvus.dock.gesture

import ua.corvus.dock.actions.ActionId

enum class GestureId(val id: String) {
    TAP("tap"),
    DOUBLE_TAP("double_tap"),
    TRIPLE_TAP("triple_tap"),
    HOLD_RELEASE("hold_release"),
    HOLD_LEFT("hold_left"),
    HOLD_RIGHT("hold_right"),
    HOLD_UP("hold_up"),
    HOLD_DOWN("hold_down"),
    SWIPE_UP("swipe_up"),
    SWIPE_DOWN("swipe_down"),
    SWIPE_LEFT("swipe_left"),
    SWIPE_RIGHT("swipe_right"),
    LONG_SWIPE_UP("long_swipe_up"),
    LONG_SWIPE_DOWN("long_swipe_down"),
    LONG_SWIPE_LEFT("long_swipe_left"),
    LONG_SWIPE_RIGHT("long_swipe_right"),
    ;

    companion object {
        val byId: Map<String, GestureId> = entries.associateBy { it.id }
    }
}

object DefaultGestureActions {
    private val defaults: Map<GestureId, ActionId> = mapOf(
        GestureId.TAP to ActionId.BACK,
        GestureId.DOUBLE_TAP to ActionId.NOTHING,
        GestureId.HOLD_RELEASE to ActionId.HOME,
        GestureId.HOLD_LEFT to ActionId.RECENTS,
        GestureId.HOLD_RIGHT to ActionId.RECENTS,
        GestureId.HOLD_UP to ActionId.NOTHING,
        GestureId.HOLD_DOWN to ActionId.NOTHING,
    )

    fun map(): Map<GestureId, ActionId> {
        return GestureId.entries.associateWith { gesture -> defaults[gesture] ?: ActionId.NOTHING }
    }

    fun actionFor(gesture: GestureId): ActionId = defaults[gesture] ?: ActionId.NOTHING
}
