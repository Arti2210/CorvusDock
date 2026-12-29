package ua.corvus.dock.feature.advanced

import android.graphics.Path
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import ua.corvus.dock.overlay.TouchBand
import ua.corvus.dock.settings.DockShape

object AdvancedShapeGeometry {
    private const val SQUIRCLE_EXPONENT = 4f
    private const val CAPSULE_RADIUS_FACTOR = 0.72f
    private const val HEX_HALF_HEIGHT = 0.8660254f

    fun contains(
        shape: DockShape,
        x: Float,
        y: Float,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ): Boolean {
        if (radius <= 0f || !x.isFinite() || !y.isFinite()) return false
        val dx = x - centerX
        val dy = y - centerY
        val half = halfWidthAt(shape, dy, radius) ?: return false
        return abs(dx) <= half
    }

    fun bands(
        shape: DockShape,
        width: Int,
        height: Int,
        radius: Float,
    ): List<TouchBand> {
        if (width <= 0 || height <= 0 || radius <= 0f || !radius.isFinite()) return emptyList()
        val centerX = width / 2f
        val centerY = height / 2f
        val extent = verticalExtent(shape, radius)
        val minY = floor((centerY - extent).toDouble()).toInt().coerceAtLeast(0)
        val maxY = ceil((centerY + extent).toDouble()).toInt().coerceAtMost(height - 1)
        val result = ArrayList<TouchBand>()
        for (y in minY..maxY) {
            val dy = y + 0.5f - centerY
            val half = halfWidthAt(shape, dy, radius) ?: continue
            if (half <= 0f) continue
            val left = floor((centerX - half).toDouble()).toInt().coerceIn(0, width)
            val right = ceil((centerX + half).toDouble()).toInt().coerceIn(0, width)
            if (right > left) {
                result += TouchBand(left, y, right, y + 1)
            }
        }
        return result
    }

    fun buildPath(shape: DockShape, radius: Float): Path {
        val path = Path()
        path.fillType = Path.FillType.WINDING
        when (shape) {
            DockShape.CIRCLE -> path.addCircle(0f, 0f, radius, Path.Direction.CW)
            DockShape.SQUIRCLE -> {
                val samples = 96
                val exponent = 2.0 / SQUIRCLE_EXPONENT
                for (index in 0 until samples) {
                    val angle = Math.toRadians(index * 360.0 / samples)
                    val cosine = cos(angle)
                    val sine = sin(angle)
                    val x = (sign(cosine) * abs(cosine).pow(exponent) * radius).toFloat()
                    val y = (sign(sine) * abs(sine).pow(exponent) * radius).toFloat()
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            DockShape.HEXAGON -> {
                for (index in 0 until 6) {
                    val angle = Math.toRadians(-90.0 + index * 60.0)
                    val x = (radius * cos(angle)).toFloat()
                    val y = (radius * sin(angle)).toFloat()
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            DockShape.CAPSULE -> {
                val halfHeight = radius * CAPSULE_RADIUS_FACTOR
                path.addRoundRect(
                    -radius,
                    -halfHeight,
                    radius,
                    halfHeight,
                    halfHeight,
                    halfHeight,
                    Path.Direction.CW,
                )
            }
        }
        return path
    }

    private fun verticalExtent(shape: DockShape, radius: Float): Float {
        return when (shape) {
            DockShape.CIRCLE, DockShape.SQUIRCLE -> radius
            DockShape.HEXAGON -> radius * HEX_HALF_HEIGHT
            DockShape.CAPSULE -> radius * CAPSULE_RADIUS_FACTOR
        }
    }

    private fun halfWidthAt(shape: DockShape, dy: Float, radius: Float): Float? {
        val absoluteDy = abs(dy)
        return when (shape) {
            DockShape.CIRCLE -> {
                if (absoluteDy > radius) return null
                sqrt((radius * radius - dy * dy).coerceAtLeast(0f))
            }

            DockShape.SQUIRCLE -> {
                if (absoluteDy > radius) return null
                val normalizedY = (absoluteDy / radius).toDouble()
                val remainder = 1.0 - normalizedY.pow(SQUIRCLE_EXPONENT.toDouble())
                if (remainder <= 0.0) return 0f
                (radius * remainder.pow(1.0 / SQUIRCLE_EXPONENT.toDouble())).toFloat()
            }

            DockShape.HEXAGON -> {
                val extent = radius * HEX_HALF_HEIGHT
                if (absoluteDy > extent) return null
                val ratio = (absoluteDy / extent).coerceIn(0f, 1f)
                radius * (1f - 0.5f * ratio)
            }

            DockShape.CAPSULE -> {
                val capRadius = radius * CAPSULE_RADIUS_FACTOR
                if (absoluteDy > capRadius) return null
                val straightHalf = radius - capRadius
                straightHalf + sqrt((capRadius * capRadius - dy * dy).coerceAtLeast(0f))
            }
        }
    }
}
