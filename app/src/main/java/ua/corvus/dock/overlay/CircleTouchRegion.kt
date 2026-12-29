package ua.corvus.dock.overlay

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

data class TouchBand(val left: Int, val top: Int, val right: Int, val bottom: Int)

object CircleTouchRegion {
    fun bands(width: Int, height: Int, radius: Float): List<TouchBand> {
        if (width <= 0 || height <= 0 || radius <= 0f) return emptyList()
        val centerX = width / 2f
        val centerY = height / 2f
        val radiusSq = radius * radius
        val result = ArrayList<TouchBand>()
        val minY = floor((centerY - radius).toDouble()).toInt().coerceAtLeast(0)
        val maxY = floor((centerY + radius).toDouble()).toInt().coerceAtMost(height - 1)
        for (y in minY..maxY) {
            val dy = y + 0.5f - centerY
            val halfSq = radiusSq - dy * dy
            if (halfSq <= 0f) continue
            val half = sqrt(halfSq)
            val left = floor((centerX - half).toDouble()).toInt().coerceIn(0, width)
            val right = ceil((centerX + half).toDouble()).toInt().coerceIn(0, width)
            if (right > left) {
                result += TouchBand(left, y, right, y + 1)
            }
        }
        return result
    }
}
