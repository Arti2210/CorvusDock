package ua.corvus.dock.feature.improvements

import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState

object ImprovementsUiPolicy {
    fun shouldRunUiTicker(visibility: VisibilityState, screenOn: Boolean): Boolean {
        return screenOn && visibility == VisibilityState.VISIBLE
    }

    fun screenAllowed(
        screenOn: Boolean,
        reasons: Set<VisibilityReason> = emptySet(),
    ): Boolean {
        return screenOn &&
            VisibilityReason.SCREEN_OFF !in reasons &&
            VisibilityReason.ALWAYS_ON_DISPLAY !in reasons
    }

    fun shouldShowTimers(
        settings: ImprovementsSettings,
        visibility: VisibilityState,
        screenOn: Boolean,
        reasons: Set<VisibilityReason> = emptySet(),
    ): Boolean {
        return settings.timersEnabled &&
            shouldRunUiTicker(visibility, screenAllowed(screenOn, reasons))
    }

    fun needsPeriodicRefresh(
        settings: ImprovementsSettings,
        visibility: VisibilityState,
        screenOn: Boolean,
        reasons: Set<VisibilityReason> = emptySet(),
    ): Boolean {
        if (!shouldRunUiTicker(visibility, screenAllowed(screenOn, reasons))) return false
        if (settings.timersEnabled) return true
        return settings.nightEnabled && settings.nightTrigger == NightTrigger.SCHEDULE
    }
}
