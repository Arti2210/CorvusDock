package ua.corvus.dock.feature.menu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId

object MenuSlots {
    const val MIN = 4
    const val MAX = 8
    const val DEFAULT_TIMEOUT_MS = 5_000L

    val DEFAULT: List<ActionId> = listOf(
        ActionId.BACK,
        ActionId.HOME,
        ActionId.RECENTS,
        ActionId.NOTIFICATIONS,
        ActionId.QUICK_SETTINGS,
        ActionId.LOCK_SCREEN,
    )

    val FORBIDDEN: Set<ActionId> = setOf(ActionId.NOTHING, ActionId.DOCK_MENU)

    fun normalize(raw: List<ActionId>): List<ActionId> {
        val allowed = raw.filter { it !in FORBIDDEN }.distinct().take(MAX)
        if (allowed.isEmpty()) return DEFAULT
        val result = ArrayList<ActionId>(allowed)
        val candidates = DEFAULT + ActionId.entries
        for (candidate in candidates) {
            if (result.size >= MIN) break
            if (candidate in FORBIDDEN) continue
            if (candidate !in result) result += candidate
        }
        return result.take(MAX)
    }

    fun move(slots: List<ActionId>, from: Int, to: Int): List<ActionId> {
        if (from !in slots.indices || to !in slots.indices || from == to) return slots
        val result = slots.toMutableList()
        val item = result.removeAt(from)
        result.add(to, item)
        return result
    }

    fun add(slots: List<ActionId>, action: ActionId): List<ActionId> {
        if (action in FORBIDDEN) return slots
        if (slots.size >= MAX) return slots
        if (action in slots) return slots
        return normalize(slots + action)
    }

    fun removeAt(slots: List<ActionId>, index: Int): List<ActionId> {
        if (slots.size <= MIN || index !in slots.indices) return slots
        val result = slots.toMutableList()
        result.removeAt(index)
        return result
    }

    fun replaceAt(slots: List<ActionId>, index: Int, action: ActionId): List<ActionId> {
        if (index !in slots.indices || action in FORBIDDEN) return slots
        if (action in slots && slots[index] != action) return slots
        val result = slots.toMutableList()
        result[index] = action
        return result
    }

    fun visibleSlots(slots: List<ActionId>, splitScreenAvailable: Boolean): List<ActionId> {
        val filtered = slots.filter { action ->
            action != ActionId.SPLIT_SCREEN || splitScreenAvailable
        }.take(MAX)
        if (filtered.size >= MIN) return filtered
        val result = ArrayList<ActionId>(filtered)
        for (candidate in DEFAULT + ActionId.entries) {
            if (result.size >= MIN) break
            if (candidate in FORBIDDEN) continue
            if (candidate == ActionId.SPLIT_SCREEN && !splitScreenAvailable) continue
            if (candidate !in result) result += candidate
        }
        return result.take(MAX)
    }
}

data class MenuConfig(
    val slots: List<ActionId> = MenuSlots.DEFAULT,
    val launchPackage: String = "",
    val shortcutPackage: String = "",
    val shortcutActivity: String = "",
) {
    fun normalized(): MenuConfig {
        return copy(
            slots = MenuSlots.normalize(slots),
            launchPackage = launchPackage.trim(),
            shortcutPackage = shortcutPackage.trim(),
            shortcutActivity = shortcutActivity.trim(),
        )
    }
}

object MenuConfigCodec {
    const val PREFIX = "corvus.menu."
    const val SLOTS = PREFIX + "slots"
    const val LAUNCH_PACKAGE = PREFIX + "launch_package"
    const val SHORTCUT_PACKAGE = PREFIX + "shortcut_package"
    const val SHORTCUT_ACTIVITY = PREFIX + "shortcut_activity"

    fun decode(raw: Map<String, Any?>): MenuConfig {
        val defaults = MenuConfig()
        val rawSlots = (raw[SLOTS] as? String)
        val slots = if (rawSlots == null) {
            defaults.slots
        } else {
            val parsed = rawSlots.split(',')
                .mapNotNull { token -> ActionId.byId[token.trim()] }
            if (parsed.isEmpty()) defaults.slots else MenuSlots.normalize(parsed)
        }
        return MenuConfig(
            slots = slots,
            launchPackage = (raw[LAUNCH_PACKAGE] as? String)?.trim().orEmpty(),
            shortcutPackage = (raw[SHORTCUT_PACKAGE] as? String)?.trim().orEmpty(),
            shortcutActivity = (raw[SHORTCUT_ACTIVITY] as? String)?.trim().orEmpty(),
        ).normalized()
    }

    fun encode(config: MenuConfig): Map<String, Any?> {
        val normalized = config.normalized()
        return linkedMapOf(
            SLOTS to normalized.slots.joinToString(",") { it.id },
            LAUNCH_PACKAGE to normalized.launchPackage,
            SHORTCUT_PACKAGE to normalized.shortcutPackage,
            SHORTCUT_ACTIVITY to normalized.shortcutActivity,
        )
    }
}

object MenuActionPolicy {
    val MODULE_ACTIONS: Set<ActionId> = linkedSetOf(
        ActionId.LAUNCH_APP,
        ActionId.SHORTCUT,
        ActionId.BRIGHTNESS,
        ActionId.ROTATION,
        ActionId.SPLIT_SCREEN,
        ActionId.DOCK_MENU,
    )

    fun isAvailable(action: ActionId, splitScreenAvailable: Boolean): Boolean {
        return action in MODULE_ACTIONS &&
            (action != ActionId.SPLIT_SCREEN || splitScreenAvailable)
    }

    fun availableActions(splitScreenAvailable: Boolean): Set<ActionId> {
        return MODULE_ACTIONS.filterTo(LinkedHashSet()) { action ->
            isAvailable(action, splitScreenAvailable)
        }
    }

    fun assignableActions(splitScreenAvailable: Boolean): List<ActionId> {
        return ActionId.entries.filter { action ->
            action !in MenuSlots.FORBIDDEN &&
                (action != ActionId.SPLIT_SCREEN || splitScreenAvailable)
        }
    }

    fun gestureActions(splitScreenAvailable: Boolean): List<ActionId> {
        return ActionId.entries.filter { action ->
            action != ActionId.SPLIT_SCREEN || splitScreenAvailable
        }
    }
}

object MenuGestureTargets {
    val ASSIGNABLE: List<GestureId> = listOf(
        GestureId.TAP,
        GestureId.DOUBLE_TAP,
        GestureId.HOLD_RELEASE,
        GestureId.HOLD_LEFT,
        GestureId.HOLD_RIGHT,
        GestureId.HOLD_UP,
        GestureId.HOLD_DOWN,
    )
}

object MenuRuntimeState {
    var splitScreenAvailable by mutableStateOf(false)
}

object BrightnessCycle {
    val LEVELS: List<Int> = listOf(64, 150, 235)

    fun next(current: Int): Int {
        val value = current.coerceIn(0, 255)
        return LEVELS.firstOrNull { it > value } ?: LEVELS.first()
    }
}

enum class MenuCloseReason {
    OUTSIDE_TAP,
    BACK,
    TIMEOUT,
    SLOT_INVOKED,
    HIDDEN,
    CONFIGURATION_CHANGED,
    SERVICE_DESTROYED,
}

class MenuSession(val timeoutMs: Long = MenuSlots.DEFAULT_TIMEOUT_MS) {
    var isOpen: Boolean = false
        private set

    var lastCloseReason: MenuCloseReason? = null
        private set

    private var openedAtMs: Long = 0L

    fun open(nowMs: Long): Boolean {
        if (isOpen) return false
        isOpen = true
        openedAtMs = nowMs
        lastCloseReason = null
        return true
    }

    fun close(reason: MenuCloseReason): Boolean {
        if (!isOpen) return false
        isOpen = false
        lastCloseReason = reason
        return true
    }

    fun onOutsideTap(): MenuCloseReason? {
        return if (close(MenuCloseReason.OUTSIDE_TAP)) MenuCloseReason.OUTSIDE_TAP else null
    }

    fun onBack(): MenuCloseReason? {
        return if (close(MenuCloseReason.BACK)) MenuCloseReason.BACK else null
    }

    fun onSlot(): MenuCloseReason? {
        return if (close(MenuCloseReason.SLOT_INVOKED)) MenuCloseReason.SLOT_INVOKED else null
    }

    fun onTimeout(nowMs: Long): MenuCloseReason? {
        if (!isOpen || nowMs - openedAtMs < timeoutMs) return null
        close(MenuCloseReason.TIMEOUT)
        return MenuCloseReason.TIMEOUT
    }

    fun remainingMs(nowMs: Long): Long {
        if (!isOpen) return 0L
        return (timeoutMs - (nowMs - openedAtMs)).coerceAtLeast(0L)
    }
}
