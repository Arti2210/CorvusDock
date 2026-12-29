package ua.corvus.dock.feature.position

import kotlin.math.abs
import kotlin.math.min

data class SpringPoint(
    val x: Float,
    val y: Float,
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
)

object PositionSpring {
    const val DEFAULT_STIFFNESS = 420f
    const val DEFAULT_DAMPING = 34f
    const val DEFAULT_POSITION_EPSILON = 0.5f
    const val DEFAULT_VELOCITY_EPSILON = 1f

    private const val MAX_STEP_MS = 64L
    private const val MAX_SUBSTEP_SECONDS = 1f / 240f

    fun step(
        state: SpringPoint,
        targetX: Float,
        targetY: Float,
        dtMs: Long,
        stiffness: Float = DEFAULT_STIFFNESS,
        damping: Float = DEFAULT_DAMPING,
    ): SpringPoint {
        val durationMs = dtMs.coerceIn(0L, MAX_STEP_MS)
        if (durationMs == 0L) return state
        if (!stiffness.isFinite() || stiffness <= 0f) return state
        if (!damping.isFinite() || damping < 0f) return state

        var x = state.x
        var y = state.y
        var vx = state.velocityX
        var vy = state.velocityY
        var remaining = durationMs / 1000f

        while (remaining > 0f) {
            val dt = min(remaining, MAX_SUBSTEP_SECONDS)
            val ax = -stiffness * (x - targetX) - damping * vx
            val ay = -stiffness * (y - targetY) - damping * vy
            vx += ax * dt
            vy += ay * dt
            x += vx * dt
            y += vy * dt
            remaining -= dt
        }

        if (abs(x - targetX) <= DEFAULT_POSITION_EPSILON && abs(vx) <= DEFAULT_VELOCITY_EPSILON) {
            x = targetX
            vx = 0f
        }
        if (abs(y - targetY) <= DEFAULT_POSITION_EPSILON && abs(vy) <= DEFAULT_VELOCITY_EPSILON) {
            y = targetY
            vy = 0f
        }
        return SpringPoint(x = x, y = y, velocityX = vx, velocityY = vy)
    }

    fun isSettled(
        state: SpringPoint,
        targetX: Float,
        targetY: Float,
        positionEpsilon: Float = DEFAULT_POSITION_EPSILON,
        velocityEpsilon: Float = DEFAULT_VELOCITY_EPSILON,
    ): Boolean {
        return abs(state.x - targetX) <= positionEpsilon &&
            abs(state.y - targetY) <= positionEpsilon &&
            abs(state.velocityX) <= velocityEpsilon &&
            abs(state.velocityY) <= velocityEpsilon
    }
}
