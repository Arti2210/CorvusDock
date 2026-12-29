package ua.corvus.dock.feature.extras

import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState

object ExtrasUiPolicy {
    fun shouldRunUiTicker(visibility: VisibilityState, screenOn: Boolean): Boolean {
        return screenOn && visibility == VisibilityState.VISIBLE
    }

    fun shouldShowTimers(
        settings: ExtrasSettings,
        visibility: VisibilityState,
        screenOn: Boolean,
        reasons: Set<VisibilityReason> = emptySet(),
    ): Boolean {
        val screenAllowed = screenOn && VisibilityReason.SCREEN_OFF !in reasons
        return settings.timersEnabled && shouldRunUiTicker(visibility, screenAllowed)
    }
}
