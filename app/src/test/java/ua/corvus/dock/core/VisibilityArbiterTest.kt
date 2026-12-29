package ua.corvus.dock.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisibilityArbiterTest {
    @Test
    fun emptyReasons_visible() {
        assertEquals(VisibilityState.VISIBLE, VisibilityArbiter.state(emptySet()))
    }

    @Test
    fun hideReason_wins() {
        assertEquals(
            VisibilityState.HIDDEN,
            VisibilityArbiter.state(setOf(VisibilityReason.SCREEN_OFF)),
        )
        assertEquals(
            VisibilityState.HIDDEN,
            VisibilityArbiter.state(setOf(VisibilityReason.SCREEN_OFF, VisibilityReason.FULLSCREEN_HALF)),
        )
        assertEquals(
            VisibilityState.HIDDEN,
            VisibilityArbiter.state(
                setOf(
                    VisibilityReason.KEYGUARD_LOCKED,
                    VisibilityReason.SELECTED_APP_HALF,
                    VisibilityReason.TEMPORARY_HIDE,
                ),
            ),
        )
    }

    @Test
    fun halfReason_onlyWhenNoHideReason() {
        assertEquals(
            VisibilityState.HALF_HIDDEN,
            VisibilityArbiter.state(setOf(VisibilityReason.FULLSCREEN_HALF)),
        )
        assertEquals(
            VisibilityState.HALF_HIDDEN,
            VisibilityArbiter.state(
                setOf(VisibilityReason.FULLSCREEN_HALF, VisibilityReason.SELECTED_APP_HALF),
            ),
        )
    }

    @Test
    fun returnsVisibleAfterAllReasonsRemoved() {
        val reasons = mutableSetOf(VisibilityReason.SCREEN_OFF, VisibilityReason.FULLSCREEN_HALF)
        assertEquals(VisibilityState.HIDDEN, VisibilityArbiter.state(reasons))
        reasons.remove(VisibilityReason.SCREEN_OFF)
        assertEquals(VisibilityState.HALF_HIDDEN, VisibilityArbiter.state(reasons))
        reasons.remove(VisibilityReason.FULLSCREEN_HALF)
        assertEquals(VisibilityState.VISIBLE, VisibilityArbiter.state(reasons))
    }

    @Test
    fun screenPolicy_hiddenWhenScreenOffOrLockedOrAod() {
        assertTrue(ScreenVisibilityPolicy.shouldShow(screenOn = true, keyguardLocked = false))
        assertFalse(ScreenVisibilityPolicy.shouldShow(screenOn = false, keyguardLocked = false))
        assertFalse(ScreenVisibilityPolicy.shouldShow(screenOn = true, keyguardLocked = true))
        assertFalse(ScreenVisibilityPolicy.shouldShow(screenOn = false, keyguardLocked = true))
        assertFalse(
            ScreenVisibilityPolicy.shouldShow(
                screenOn = true,
                keyguardLocked = false,
                alwaysOnDisplay = true,
            ),
        )
    }

    @Test
    fun screenPolicy_reasonsMatchState() {
        assertEquals(emptySet<VisibilityReason>(), ScreenVisibilityPolicy.reasons(true, false))
        assertEquals(
            setOf(VisibilityReason.SCREEN_OFF),
            ScreenVisibilityPolicy.reasons(false, false),
        )
        assertEquals(
            setOf(VisibilityReason.KEYGUARD_LOCKED),
            ScreenVisibilityPolicy.reasons(true, true),
        )
        assertEquals(
            setOf(VisibilityReason.SCREEN_OFF, VisibilityReason.KEYGUARD_LOCKED),
            ScreenVisibilityPolicy.reasons(false, true),
        )
        assertEquals(
            VisibilityState.HIDDEN,
            VisibilityArbiter.state(ScreenVisibilityPolicy.reasons(true, true)),
        )
    }
}
