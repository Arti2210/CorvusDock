package ua.corvus.dock.feature.extras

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

    fun point(
        centerX: Float,
        centerY: Float,
        radius: Float,
        direction: HintDirection,
        distanceFactor: Float = DISTANCE_FACTOR,
    ): HintPoint {
        val safeRadius = radius.coerceAtLeast(0f)
        val distance = safeRadius * distanceFactor.coerceAtLeast(0f)
        return when (direction) {
            HintDirection.UP -> HintPoint(centerX, centerY - distance)
            HintDirection.DOWN -> HintPoint(centerX, centerY + distance)
            HintDirection.LEFT -> HintPoint(centerX - distance, centerY)
            HintDirection.RIGHT -> HintPoint(centerX + distance, centerY)
            HintDirection.CENTER -> HintPoint(centerX, centerY)
        }
    }
}
