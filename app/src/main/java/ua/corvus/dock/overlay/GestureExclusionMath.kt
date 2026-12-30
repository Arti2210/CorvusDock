package ua.corvus.dock.overlay

import kotlin.math.floor

data class ExclusionRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

object GestureExclusionMath {
    const val MAX_VERTICAL_EDGE_DP = 200f

    fun rects(
        viewWidth: Int,
        viewHeight: Int,
        density: Float,
        touchable: ExclusionRect?,
        visible: Boolean,
    ): List<ExclusionRect> {
        if (!visible) return emptyList()
        if (viewWidth <= 0 || viewHeight <= 0) return emptyList()
        if (touchable == null) return emptyList()
        if (!density.isFinite() || density <= 0f) return emptyList()

        val left = touchable.left.coerceIn(0, viewWidth)
        val right = touchable.right.coerceIn(0, viewWidth)
        val top = touchable.top.coerceIn(0, viewHeight)
        val bottom = touchable.bottom.coerceIn(0, viewHeight)
        if (right <= left || bottom <= top) return emptyList()

        val maxHeightPx = floor(MAX_VERTICAL_EDGE_DP * density).toInt().coerceAtLeast(1)
        if (bottom - top <= maxHeightPx) {
            return listOf(ExclusionRect(left, top, right, bottom))
        }

        val centerY = (top + bottom) / 2
        var clampedTop = centerY - maxHeightPx / 2
        var clampedBottom = clampedTop + maxHeightPx
        if (clampedTop < 0) {
            clampedTop = 0
            clampedBottom = maxHeightPx.coerceAtMost(viewHeight)
        }
        if (clampedBottom > viewHeight) {
            clampedBottom = viewHeight
            clampedTop = (viewHeight - maxHeightPx).coerceAtLeast(0)
        }
        return listOf(ExclusionRect(left, clampedTop, right, clampedBottom))
    }
}
