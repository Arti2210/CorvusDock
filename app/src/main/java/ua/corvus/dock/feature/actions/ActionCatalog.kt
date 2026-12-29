package ua.corvus.dock.feature.actions

import ua.corvus.dock.actions.ActionGroup
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.HoldDirection

object ActionCatalog {
    val moduleActions: Set<ActionId> = linkedSetOf(
        ActionId.NOTHING,
        ActionId.BACK,
        ActionId.BACK_TWICE,
        ActionId.HOME,
        ActionId.RECENTS,
        ActionId.PREVIOUS_APP,
        ActionId.SPLIT_SCREEN,
        ActionId.NOTIFICATIONS,
        ActionId.QUICK_SETTINGS,
        ActionId.POWER_MENU,
        ActionId.LOCK_SCREEN,
        ActionId.SCREENSHOT,
        ActionId.PLAY_PAUSE,
        ActionId.NEXT_TRACK,
        ActionId.PREVIOUS_TRACK,
        ActionId.VOLUME_PANEL,
        ActionId.TORCH,
        ActionId.HIDE_10S,
        ActionId.OPEN_SETTINGS,
    )

    val assignableGestures: List<GestureId> = listOf(
        GestureId.TAP,
        GestureId.DOUBLE_TAP,
        GestureId.HOLD_RELEASE,
        GestureId.HOLD_LEFT,
        GestureId.HOLD_RIGHT,
        GestureId.HOLD_UP,
        GestureId.HOLD_DOWN,
    )

    fun visibleActions(splitScreenAvailable: Boolean): List<ActionId> {
        return ActionId.entries.filter { action ->
            action in moduleActions &&
                (action != ActionId.SPLIT_SCREEN || splitScreenAvailable)
        }
    }

    fun groupedVisible(splitScreenAvailable: Boolean): Map<ActionGroup, List<ActionId>> {
        val visible = visibleActions(splitScreenAvailable)
        return ActionGroup.entries
            .associateWith { group -> visible.filter { it.group == group } }
            .filterValues { it.isNotEmpty() }
    }
}

object GestureMappings {
    const val DOUBLE_TAP_WINDOW_MS = 250L
    const val BACK_TWICE_DELAY_MS = 150L
    const val PREVIOUS_APP_DELAY_MS = 150L
    const val SCREENSHOT_HIDE_DELAY_MS = 150L
    const val HIDE_10S_MS = 10_000L

    fun gestureFor(direction: HoldDirection): GestureId = when (direction) {
        HoldDirection.LEFT -> GestureId.HOLD_LEFT
        HoldDirection.RIGHT -> GestureId.HOLD_RIGHT
        HoldDirection.UP -> GestureId.HOLD_UP
        HoldDirection.DOWN -> GestureId.HOLD_DOWN
    }
}
