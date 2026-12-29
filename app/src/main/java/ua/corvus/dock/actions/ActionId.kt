package ua.corvus.dock.actions

import androidx.annotation.StringRes
import ua.corvus.dock.R

enum class ActionGroup {
    NAVIGATION,
    SYSTEM,
    MEDIA,
    OTHER,
}

enum class ActionId(
    val id: String,
    @StringRes val labelRes: Int,
    val group: ActionGroup,
) {
    NOTHING("nothing", R.string.action_nothing, ActionGroup.OTHER),
    BACK("back", R.string.action_back, ActionGroup.NAVIGATION),
    BACK_TWICE("back_twice", R.string.action_back_twice, ActionGroup.NAVIGATION),
    HOME("home", R.string.action_home, ActionGroup.NAVIGATION),
    RECENTS("recents", R.string.action_recents, ActionGroup.NAVIGATION),
    PREVIOUS_APP("previous_app", R.string.action_previous_app, ActionGroup.NAVIGATION),
    SPLIT_SCREEN("split_screen", R.string.action_split_screen, ActionGroup.NAVIGATION),
    NOTIFICATIONS("notifications", R.string.action_notifications, ActionGroup.SYSTEM),
    QUICK_SETTINGS("quick_settings", R.string.action_quick_settings, ActionGroup.SYSTEM),
    POWER_MENU("power_menu", R.string.action_power_menu, ActionGroup.SYSTEM),
    LOCK_SCREEN("lock_screen", R.string.action_lock_screen, ActionGroup.SYSTEM),
    SCREENSHOT("screenshot", R.string.action_screenshot, ActionGroup.SYSTEM),
    CLEAR_BACKGROUND("clear_background", R.string.action_clear_background, ActionGroup.SYSTEM),
    BRIGHTNESS("brightness", R.string.action_brightness, ActionGroup.SYSTEM),
    ROTATION("rotation", R.string.action_rotation, ActionGroup.SYSTEM),
    PLAY_PAUSE("play_pause", R.string.action_play_pause, ActionGroup.MEDIA),
    NEXT_TRACK("next_track", R.string.action_next_track, ActionGroup.MEDIA),
    PREVIOUS_TRACK("previous_track", R.string.action_previous_track, ActionGroup.MEDIA),
    VOLUME_PANEL("volume_panel", R.string.action_volume_panel, ActionGroup.MEDIA),
    TORCH("torch", R.string.action_torch, ActionGroup.OTHER),
    LAUNCH_APP("launch_app", R.string.action_launch_app, ActionGroup.OTHER),
    SHORTCUT("shortcut", R.string.action_shortcut, ActionGroup.OTHER),
    DOCK_MENU("dock_menu", R.string.action_dock_menu, ActionGroup.OTHER),
    HIDE_10S("hide_10s", R.string.action_hide_10s, ActionGroup.OTHER),
    DISABLE_SELF("disable_self", R.string.action_disable_self, ActionGroup.OTHER),
    OPEN_SETTINGS("open_settings", R.string.action_open_settings, ActionGroup.OTHER),
    ;

    companion object {
        val byId: Map<String, ActionId> = entries.associateBy { it.id }
    }
}

object ActionRegistry {
    fun byId(rawId: String?): ActionId? = rawId?.let { ActionId.byId[it] }

    fun byGroup(group: ActionGroup): List<ActionId> = ActionId.entries.filter { it.group == group }

    fun grouped(): Map<ActionGroup, List<ActionId>> {
        return ActionGroup.entries.associateWith { group -> byGroup(group) }
    }
}
