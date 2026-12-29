package ua.corvus.dock.feature.gestures

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId

object GesturePresets {
    private val ownerTable: Map<GestureId, ActionId> = mapOf(
        GestureId.TAP to ActionId.BACK,
        GestureId.DOUBLE_TAP to ActionId.NOTHING,
        GestureId.TRIPLE_TAP to ActionId.NOTHING,
        GestureId.HOLD_RELEASE to ActionId.HOME,
        GestureId.HOLD_LEFT to ActionId.RECENTS,
        GestureId.HOLD_RIGHT to ActionId.RECENTS,
        GestureId.HOLD_UP to ActionId.NOTHING,
        GestureId.HOLD_DOWN to ActionId.NOTHING,
        GestureId.SWIPE_UP to ActionId.NOTHING,
        GestureId.SWIPE_DOWN to ActionId.NOTHING,
        GestureId.SWIPE_LEFT to ActionId.NOTHING,
        GestureId.SWIPE_RIGHT to ActionId.NOTHING,
        GestureId.LONG_SWIPE_UP to ActionId.NOTHING,
        GestureId.LONG_SWIPE_DOWN to ActionId.NOTHING,
        GestureId.LONG_SWIPE_LEFT to ActionId.NOTHING,
        GestureId.LONG_SWIPE_RIGHT to ActionId.NOTHING,
    )

    fun huawei(): Map<GestureId, ActionId> = LinkedHashMap(ownerTable)

    fun standard(): Map<GestureId, ActionId> = LinkedHashMap(ownerTable)
}

object GestureActionRouter {
    fun actionFor(
        gesture: GestureId,
        actions: Map<GestureId, ActionId>,
    ): ActionId {
        return actions[gesture]
            ?: GesturePresets.standard()[gesture]
            ?: ActionId.NOTHING
    }
}
