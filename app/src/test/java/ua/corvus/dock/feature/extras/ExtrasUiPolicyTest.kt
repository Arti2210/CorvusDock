package ua.corvus.dock.feature.extras

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState

class ExtrasUiPolicyTest {
    @Test
    fun ticker_runsOnlyWhenVisibleAndScreenOn() {
        assertTrue(ExtrasUiPolicy.shouldRunUiTicker(VisibilityState.VISIBLE, true))
        assertFalse(ExtrasUiPolicy.shouldRunUiTicker(VisibilityState.VISIBLE, false))
        assertFalse(ExtrasUiPolicy.shouldRunUiTicker(VisibilityState.HIDDEN, true))
        assertFalse(ExtrasUiPolicy.shouldRunUiTicker(VisibilityState.HALF_HIDDEN, true))
    }

    @Test
    fun timersUi_respectsSwitchVisibilityAndScreenReason() {
        val enabled = ExtrasSettings(timersEnabled = true)
        assertTrue(
            ExtrasUiPolicy.shouldShowTimers(enabled, VisibilityState.VISIBLE, true),
        )
        assertFalse(
            ExtrasUiPolicy.shouldShowTimers(
                ExtrasSettings(timersEnabled = false),
                VisibilityState.VISIBLE,
                true,
            ),
        )
        assertFalse(
            ExtrasUiPolicy.shouldShowTimers(enabled, VisibilityState.HIDDEN, true),
        )
        assertFalse(
            ExtrasUiPolicy.shouldShowTimers(
                enabled,
                VisibilityState.VISIBLE,
                true,
                setOf(VisibilityReason.SCREEN_OFF),
            ),
        )
    }
}
