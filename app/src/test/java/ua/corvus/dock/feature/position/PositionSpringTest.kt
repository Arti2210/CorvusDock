package ua.corvus.dock.feature.position

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionSpringTest {
    @Test
    fun zeroOrNegativeDelta_doesNotMove() {
        val state = SpringPoint(10f, 20f, velocityX = 3f, velocityY = -4f)
        assertEquals(state, PositionSpring.step(state, 100f, 200f, 0L))
        assertEquals(state, PositionSpring.step(state, 100f, 200f, -16L))
    }

    @Test
    fun springConvergesAndSettlesAtTarget() {
        var state = SpringPoint(0f, 0f)
        repeat(300) {
            state = PositionSpring.step(state, 100f, 600f, 16L)
        }
        assertEquals(100f, state.x, 0.5f)
        assertEquals(600f, state.y, 0.5f)
        assertTrue(PositionSpring.isSettled(state, 100f, 600f))
    }

    @Test
    fun settledState_staysAtTarget() {
        val settled = SpringPoint(100f, 600f)
        assertTrue(PositionSpring.isSettled(settled, 100f, 600f))
        val moved = PositionSpring.step(settled, 100f, 600f, 16L)
        assertEquals(100f, moved.x, 0f)
        assertEquals(600f, moved.y, 0f)
        assertEquals(0f, moved.velocityX, 0f)
        assertEquals(0f, moved.velocityY, 0f)
    }

    @Test
    fun invalidParameters_leaveStateUnchanged() {
        val state = SpringPoint(10f, 20f, 1f, 2f)
        assertEquals(state, PositionSpring.step(state, 0f, 0f, 16L, stiffness = 0f))
        assertEquals(state, PositionSpring.step(state, 0f, 0f, 16L, damping = -1f))
        assertEquals(
            state,
            PositionSpring.step(state, 0f, 0f, 16L, stiffness = Float.NaN),
        )
    }

    @Test
    fun largeDelta_isSubsteppedAndStable() {
        var state = SpringPoint(0f, 0f)
        repeat(100) {
            state = PositionSpring.step(state, 400f, -400f, 500L)
        }
        assertEquals(400f, state.x, 0.5f)
        assertEquals(-400f, state.y, 0.5f)
        assertTrue(state.x.isFinite() && state.y.isFinite())
    }
}
