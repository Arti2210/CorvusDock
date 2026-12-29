package ua.corvus.dock.feature.menu

import kotlin.math.cos
import kotlin.math.sin

enum class MenuEdge {
    LEFT,
    RIGHT,
    TOP,
    BOTTOM,
}

data class MenuPoint(val x: Float, val y: Float)

object MenuGeometry {
    const val DEFAULT_SPREAD_DEGREES = 150f

    fun edgeFromId(rawId: String?): MenuEdge {
        return when (rawId) {
            "left" -> MenuEdge.LEFT
            "top" -> MenuEdge.TOP
            "bottom" -> MenuEdge.BOTTOM
            else -> MenuEdge.RIGHT
        }
    }

    fun anchorFor(
        edge: MenuEdge,
        fraction: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): MenuPoint {
        val t = fraction.coerceIn(0f, 1f)
        val width = (right - left).coerceAtLeast(0f)
        val height = (bottom - top).coerceAtLeast(0f)
        return when (edge) {
            MenuEdge.LEFT -> MenuPoint(left, top + height * t)
            MenuEdge.RIGHT -> MenuPoint(right, top + height * t)
            MenuEdge.TOP -> MenuPoint(left + width * t, top)
            MenuEdge.BOTTOM -> MenuPoint(left + width * t, bottom)
        }
    }

    fun fanPositions(
        edge: MenuEdge,
        anchorX: Float,
        anchorY: Float,
        radius: Float,
        count: Int,
        spreadDegrees: Float = DEFAULT_SPREAD_DEGREES,
    ): List<MenuPoint> {
        if (count <= 0) return emptyList()
        val base = when (edge) {
            MenuEdge.LEFT -> 0f
            MenuEdge.RIGHT -> 180f
            MenuEdge.TOP -> 90f
            MenuEdge.BOTTOM -> 270f
        }
        val safeRadius = radius.coerceAtLeast(0f)
        return List(count) { index ->
            val offset = if (count == 1) {
                0f
            } else {
                -spreadDegrees / 2f + spreadDegrees * index / (count - 1)
            }
            val radians = Math.toRadians((base + offset).toDouble())
            MenuPoint(
                x = anchorX + safeRadius * cos(radians).toFloat(),
                y = anchorY + safeRadius * sin(radians).toFloat(),
            )
        }
    }
}
