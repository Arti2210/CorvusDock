package ua.corvus.dock.core

enum class VisibilityState {
    VISIBLE,
    HALF_HIDDEN,
    HIDDEN,
}

enum class VisibilityReason(val state: VisibilityState) {
    SCREEN_OFF(VisibilityState.HIDDEN),
    KEYGUARD_LOCKED(VisibilityState.HIDDEN),
    ALWAYS_ON_DISPLAY(VisibilityState.HIDDEN),
    USER_DISABLED(VisibilityState.HIDDEN),
    CORRUPTION(VisibilityState.HIDDEN),
    M08_DISABLED(VisibilityState.HIDDEN),
    TEMPORARY_HIDE(VisibilityState.HIDDEN),
    SCREENSHOT(VisibilityState.HIDDEN),
    IDLE_HALF_HIDE(VisibilityState.HALF_HIDDEN),
    FULLSCREEN_HALF(VisibilityState.HALF_HIDDEN),
    FULLSCREEN_HIDE(VisibilityState.HIDDEN),
    LANDSCAPE_HIDE(VisibilityState.HIDDEN),
    SELECTED_APP_HALF(VisibilityState.HALF_HIDDEN),
    SELECTED_APP_HIDE(VisibilityState.HIDDEN),
    HOME_SCREEN_HIDE(VisibilityState.HIDDEN),
}

object VisibilityArbiter {
    fun state(reasons: Set<VisibilityReason>): VisibilityState {
        if (reasons.any { it.state == VisibilityState.HIDDEN }) return VisibilityState.HIDDEN
        if (reasons.any { it.state == VisibilityState.HALF_HIDDEN }) return VisibilityState.HALF_HIDDEN
        return VisibilityState.VISIBLE
    }
}

object ScreenVisibilityPolicy {
    fun reasons(
        screenOn: Boolean,
        keyguardLocked: Boolean,
        alwaysOnDisplay: Boolean = false,
    ): Set<VisibilityReason> {
        val result = LinkedHashSet<VisibilityReason>()
        if (!screenOn) result += VisibilityReason.SCREEN_OFF
        if (keyguardLocked) result += VisibilityReason.KEYGUARD_LOCKED
        if (alwaysOnDisplay) result += VisibilityReason.ALWAYS_ON_DISPLAY
        return result
    }

    fun shouldShow(
        screenOn: Boolean,
        keyguardLocked: Boolean,
        alwaysOnDisplay: Boolean = false,
    ): Boolean {
        return VisibilityArbiter.state(
            reasons(screenOn, keyguardLocked, alwaysOnDisplay),
        ) == VisibilityState.VISIBLE
    }
}
