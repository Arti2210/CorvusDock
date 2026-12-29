package ua.corvus.dock.feature.improvements

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState

class ImprovementsUiPolicyTest {
    @Test
    fun ticker_runsOnlyWhenVisibleAndScreenOn() {
        assertTrue(ImprovementsUiPolicy.shouldRunUiTicker(VisibilityState.VISIBLE, true))
        assertFalse(ImprovementsUiPolicy.shouldRunUiTicker(VisibilityState.VISIBLE, false))
        assertFalse(ImprovementsUiPolicy.shouldRunUiTicker(VisibilityState.HIDDEN, true))
        assertFalse(ImprovementsUiPolicy.shouldRunUiTicker(VisibilityState.HALF_HIDDEN, true))
    }

    @Test
    fun tickInterval_isOneSecondForTimersAndMinuteOtherwise() {
        assertTrue(
            ImprovementsUiPolicy.tickIntervalMs(ImprovementsSettings(timersEnabled = true)) ==
                1_000L,
        )
        assertTrue(
            ImprovementsUiPolicy.tickIntervalMs(ImprovementsSettings(timersEnabled = false)) ==
                60_000L,
        )
    }

    @Test
    fun timersUi_respectsSwitchVisibilityAndScreenReason() {
        val enabled = ImprovementsSettings(timersEnabled = true)
        assertTrue(
            ImprovementsUiPolicy.shouldShowTimers(enabled, VisibilityState.VISIBLE, true),
        )
        assertFalse(
            ImprovementsUiPolicy.shouldShowTimers(
                ImprovementsSettings(timersEnabled = false),
                VisibilityState.VISIBLE,
                true,
            ),
        )
        assertFalse(
            ImprovementsUiPolicy.shouldShowTimers(enabled, VisibilityState.HIDDEN, true),
        )
        assertFalse(
            ImprovementsUiPolicy.shouldShowTimers(
                enabled,
                VisibilityState.VISIBLE,
                true,
                setOf(VisibilityReason.SCREEN_OFF),
            ),
        )
    }
}
