package ua.corvus.dock.feature.position

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.core.VisibilityState

class PositionPolicyTest {
    @Test
    fun opacity_usesActiveValueWhileTouched() {
        val settings = PositionBehaviorSettings(idleOpacity = 0.4f, activeOpacity = 0.95f)
        val idle = PositionPolicy.opacity(
            active = false, dragging = false, pressed = false, settings = settings,
        )
        assertEquals(0.4f, idle.opacity, 0f)
        assertEquals(15_000L, idle.fadeDelayMs)

        assertEquals(
            0.95f,
            PositionPolicy.opacity(false, true, false, settings).opacity,
            0f,
        )
        assertEquals(
            0.95f,
            PositionPolicy.opacity(true, false, false, settings).opacity,
            0f,
        )
        assertEquals(
            0.95f,
            PositionPolicy.opacity(false, false, true, settings).opacity,
            0f,
        )
    }

    @Test
    fun animations_onlyWhenScreenOnVisibleAndEnabled() {
        assertTrue(
            PositionPolicy.shouldAnimateMotion(
                screenOn = true,
                visibility = VisibilityState.VISIBLE,
                systemAnimationsEnabled = true,
            ),
        )
        assertFalse(
            PositionPolicy.shouldAnimateMotion(
                screenOn = false,
                visibility = VisibilityState.VISIBLE,
                systemAnimationsEnabled = true,
            ),
        )
        assertFalse(
            PositionPolicy.shouldAnimateMotion(
                screenOn = true,
                visibility = VisibilityState.HIDDEN,
                systemAnimationsEnabled = true,
            ),
        )
        assertFalse(
            PositionPolicy.shouldAnimateMotion(
                screenOn = true,
                visibility = VisibilityState.HALF_HIDDEN,
                systemAnimationsEnabled = true,
            ),
        )
        assertFalse(
            PositionPolicy.shouldAnimateMotion(
                screenOn = true,
                visibility = VisibilityState.VISIBLE,
                systemAnimationsEnabled = false,
            ),
        )
    }

    @Test
    fun idleTimersDisabledOnScreenOffOrHidden() {
        assertTrue(PositionPolicy.shouldRunIdleTimers(true, VisibilityState.VISIBLE))
        assertFalse(PositionPolicy.shouldRunIdleTimers(false, VisibilityState.VISIBLE))
        assertFalse(PositionPolicy.shouldRunIdleTimers(true, VisibilityState.HIDDEN))
        assertFalse(PositionPolicy.shouldRunIdleTimers(true, VisibilityState.HALF_HIDDEN))
    }

    @Test
    fun halfHide_onlyWhenIdleVisibleAndDelayPassed() {
        assertTrue(
            PositionPolicy.shouldStartHalfHide(
                enabled = true,
                screenOn = true,
                visibility = VisibilityState.VISIBLE,
                active = false,
                dragging = false,
                keyboardVisible = false,
                idleElapsedMs = 5_000L,
                delayMs = 5_000L,
            ),
        )
        assertFalse(
            PositionPolicy.shouldStartHalfHide(
                true, true, VisibilityState.VISIBLE, false, false, false, 4_999L, 5_000L,
            ),
        )
        assertFalse(
            PositionPolicy.shouldStartHalfHide(
                false, true, VisibilityState.VISIBLE, false, false, false, 9_000L, 5_000L,
            ),
        )
        assertFalse(
            PositionPolicy.shouldStartHalfHide(
                true, false, VisibilityState.VISIBLE, false, false, false, 9_000L, 5_000L,
            ),
        )
        assertFalse(
            PositionPolicy.shouldStartHalfHide(
                true, true, VisibilityState.VISIBLE, true, false, false, 9_000L, 5_000L,
            ),
        )
        assertFalse(
            PositionPolicy.shouldStartHalfHide(
                true, true, VisibilityState.VISIBLE, false, true, false, 9_000L, 5_000L,
            ),
        )
        assertFalse(
            PositionPolicy.shouldStartHalfHide(
                true, true, VisibilityState.VISIBLE, false, false, true, 9_000L, 5_000L,
            ),
        )
        assertFalse(
            PositionPolicy.shouldStartHalfHide(
                true, true, VisibilityState.HALF_HIDDEN, false, false, false, 9_000L, 5_000L,
            ),
        )
    }

    @Test
    fun halfHidden_acceptsFirstTouchAndOnlyHiddenCancelsGesture() {
        assertTrue(PositionPolicy.acceptsFirstTouch(VisibilityState.VISIBLE))
        assertTrue(PositionPolicy.acceptsFirstTouch(VisibilityState.HALF_HIDDEN))
        assertFalse(PositionPolicy.acceptsFirstTouch(VisibilityState.HIDDEN))

        assertTrue(PositionPolicy.mustCancelGesture(VisibilityState.HIDDEN))
        assertFalse(PositionPolicy.mustCancelGesture(VisibilityState.VISIBLE))
        assertFalse(PositionPolicy.mustCancelGesture(VisibilityState.HALF_HIDDEN))
    }

    @Test
    fun burnInAllowed_onlyInIdleVisibleState() {
        assertTrue(
            PositionPolicy.burnInAllowed(
                enabled = true,
                screenOn = true,
                visibility = VisibilityState.VISIBLE,
                active = false,
                dragging = false,
            ),
        )
        assertFalse(PositionPolicy.burnInAllowed(true, false, VisibilityState.VISIBLE, false, false))
        assertFalse(PositionPolicy.burnInAllowed(false, true, VisibilityState.VISIBLE, false, false))
        assertFalse(PositionPolicy.burnInAllowed(true, true, VisibilityState.VISIBLE, true, false))
        assertFalse(PositionPolicy.burnInAllowed(true, true, VisibilityState.VISIBLE, false, true))
        assertFalse(PositionPolicy.burnInAllowed(true, true, VisibilityState.HIDDEN, false, false))
    }

    @Test
    fun burnInOffset_isBoundedPeriodicAndDisabledIsZero() {
        assertEquals(BurnInOffset(0f, 0f), PositionPolicy.burnInOffsetDp(1_000_000L, false))
        assertEquals(BurnInOffset(0f, 0f), PositionPolicy.burnInOffsetDp(-1L, true))
        assertEquals(BurnInOffset(0f, 0f), PositionPolicy.burnInOffsetDp(0L, true))
        assertEquals(BurnInOffset(2f, 0f), PositionPolicy.burnInOffsetDp(1_000L, true, 1_000L))
        assertEquals(BurnInOffset(2f, 2f), PositionPolicy.burnInOffsetDp(2_000L, true, 1_000L))
        assertEquals(BurnInOffset(-2f, 2f), PositionPolicy.burnInOffsetDp(4_000L, true, 1_000L))
        assertEquals(BurnInOffset(0f, 0f), PositionPolicy.burnInOffsetDp(8_000L, true, 1_000L))

        for (step in 0 until 50) {
            val offset = PositionPolicy.burnInOffsetDp(
                elapsedMs = step * 180_000L,
                enabled = true,
                amplitudeDp = 999f,
            )
            assertTrue(kotlin.math.abs(offset.dxDp) <= PositionPolicy.MAX_BURN_IN_AMPLITUDE_DP)
            assertTrue(kotlin.math.abs(offset.dyDp) <= PositionPolicy.MAX_BURN_IN_AMPLITUDE_DP)
        }
    }

    @Test
    fun defaults_darkenToTwentyPercentAfterFifteenSeconds() {
        val defaults = PositionBehaviorSettings()
        val idle = PositionPolicy.opacity(
            active = false, dragging = false, pressed = false, settings = defaults,
        )
        assertEquals(0.2f, idle.opacity, 0f)
        assertEquals(15_000L, idle.fadeDelayMs)

        val active = PositionPolicy.opacity(
            active = true, dragging = false, pressed = false, settings = defaults,
        )
        assertEquals(1f, active.opacity, 0f)
        assertEquals(15_000L, active.fadeDelayMs)
    }
}
