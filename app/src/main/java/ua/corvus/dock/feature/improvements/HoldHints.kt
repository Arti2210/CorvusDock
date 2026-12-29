package ua.corvus.dock.feature.improvements

import kotlin.math.min
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId

enum class HintDirection(val angleDeg: Float) {
    UP(270f),
    DOWN(90f),
    LEFT(180f),
    RIGHT(0f),
    CENTER(-1f),
}

data class HoldHint(
    val direction: HintDirection,
    val gesture: GestureId,
    val action: ActionId,
)

data class HintPoint(val x: Float, val y: Float)

object HoldHints {
    private val directions: List<Pair<HintDirection, GestureId>> = listOf(
        HintDirection.UP to GestureId.HOLD_UP,
        HintDirection.DOWN to GestureId.HOLD_DOWN,
        HintDirection.LEFT to GestureId.HOLD_LEFT,
        HintDirection.RIGHT to GestureId.HOLD_RIGHT,
        HintDirection.CENTER to GestureId.HOLD_RELEASE,
    )

    fun hints(
        actions: Map<GestureId, ActionId>,
        includeNothing: Boolean = false,
    ): List<HoldHint> {
        val result = ArrayList<HoldHint>()
        for ((direction, gesture) in directions) {
            val action = actions[gesture] ?: ActionId.NOTHING
            if (!includeNothing && action == ActionId.NOTHING) continue
            result += HoldHint(direction, gesture, action)
        }
        return result
    }

    fun hintFor(
        actions: Map<GestureId, ActionId>,
        direction: HintDirection,
    ): HoldHint? = hints(actions, includeNothing = true).firstOrNull { it.direction == direction }
}

object HoldHintGeometry {
    const val DISTANCE_FACTOR = 1.22f
    const val SAFETY_PX = 2f

    fun point(
        centerX: Float,
        centerY: Float,
        radius: Float,
        direction: HintDirection,
        distanceFactor: Float = DISTANCE_FACTOR,
    ): HintPoint {
        val safeRadius = radius.coerceAtLeast(0f)
        val distance = safeRadius * distanceFactor.coerceAtLeast(0f)
        return pointAt(centerX, centerY, distance, direction)
    }

    fun pointAt(
        centerX: Float,
        centerY: Float,
        distance: Float,
        direction: HintDirection,
    ): HintPoint {
        val safeDistance = distance.coerceAtLeast(0f)
        return when (direction) {
            HintDirection.UP -> HintPoint(centerX, centerY - safeDistance)
            HintDirection.DOWN -> HintPoint(centerX, centerY + safeDistance)
            HintDirection.LEFT -> HintPoint(centerX - safeDistance, centerY)
            HintDirection.RIGHT -> HintPoint(centerX + safeDistance, centerY)
            HintDirection.CENTER -> HintPoint(centerX, centerY)
        }
    }

    fun hintDistance(radius: Float, markerRadius: Float, windowHalf: Float): Float? {
        val ideal = radius.coerceAtLeast(0f) * DISTANCE_FACTOR
        val room = windowHalf.coerceAtLeast(0f) - markerRadius.coerceAtLeast(0f) - SAFETY_PX
        if (room <= 0f) return null
        return min(ideal, room)
    }
}
