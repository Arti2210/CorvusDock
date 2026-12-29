package ua.corvus.dock.feature.position

import kotlin.math.abs
import kotlin.math.roundToInt
import ua.corvus.dock.overlay.Insets4
import ua.corvus.dock.overlay.Pos
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge
import ua.corvus.dock.settings.PositionSettings

data class PositionViewport(
    val width: Int,
    val height: Int,
    val insets: Insets4,
    val cornerRadiusPx: Int = 0,
)

data class PositionBounds(
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
)

data class SnapResult(
    val anchor: DockAnchor,
    val position: Pos,
)

data class KeyboardAdjustment(
    val basePosition: Pos,
    val visualPosition: Pos,
    val lifted: Boolean,
)

data class EdgeTuck(
    val marginPx: Int,
    val diameterPx: Int,
) {
    companion object {
        fun fromWindow(windowPx: Int, marginPx: Int): EdgeTuck? {
            if (windowPx <= 0) return null
            val safeMargin = marginPx.coerceAtLeast(0)
            val diameter = windowPx - 2 * safeMargin
            if (diameter <= 0) return null
            return EdgeTuck(marginPx = safeMargin, diameterPx = diameter)
        }
    }
}

object PositionGeometry {
    private const val DEFAULT_FRACTION = 0.6f
    const val EDGE_OVERLAP_FRACTION = 0.08f

    fun edgeTuckShiftPx(
        marginPx: Int,
        diameterPx: Int,
        overlapFraction: Float = EDGE_OVERLAP_FRACTION,
    ): Int {
        val margin = marginPx.coerceAtLeast(0)
        val diameter = diameterPx.coerceAtLeast(0)
        if (diameter <= 0) return 0
        val fraction = if (overlapFraction.isFinite()) {
            overlapFraction.coerceIn(0f, 0.5f)
        } else {
            EDGE_OVERLAP_FRACTION
        }
        val overlap = (diameter * fraction).roundToInt().coerceAtLeast(0)
        return margin + overlap
    }

    fun tuckToEdge(
        position: Pos,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
        edgeTuck: EdgeTuck?,
    ): Pos {
        val tuck = edgeTuck ?: return position
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        if (bounds.maxX <= bounds.minX) return position
        val inset = edgeInsetPx.coerceAtLeast(0)
        if (inset != 0) return position
        val shift = edgeTuckShiftPx(tuck.marginPx, tuck.diameterPx)
        if (shift <= 0) return position
        val clamped = clampToBounds(position, bounds)
        val target = when {
            viewport.insets.left <= 0 && clamped.x == bounds.minX ->
                Pos(bounds.minX - shift, clamped.y)

            viewport.insets.right <= 0 && clamped.x == bounds.maxX ->
                Pos(bounds.maxX + shift, clamped.y)

            else -> return position
        }
        return clampRounded(target, bounds, viewport, windowW, windowH)
    }

    fun safeBounds(
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
    ): PositionBounds {
        val inset = edgeInsetPx.coerceAtLeast(0)
        val minX = viewport.insets.left + inset
        val minY = viewport.insets.top + inset
        val maxX = maxOf(minX, viewport.width - viewport.insets.right - inset - windowW)
        val maxY = maxOf(minY, viewport.height - viewport.insets.bottom - inset - windowH)
        return PositionBounds(minX, maxX, minY, maxY)
    }

    fun clamp(
        position: Pos,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
    ): Pos {
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        return clampRounded(clampToBounds(position, bounds), bounds, viewport, windowW, windowH)
    }

    fun center(
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
    ): Pos {
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val raw = Pos(
            x = (bounds.minX + bounds.maxX) / 2,
            y = (bounds.minY + bounds.maxY) / 2,
        )
        return clampRounded(raw, bounds, viewport, windowW, windowH)
    }

    fun placeAtAnchor(
        anchor: DockAnchor,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
        freePosition: Pos? = null,
    ): Pos {
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val fraction = anchor.fraction
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f)
            ?: DEFAULT_FRACTION
        val raw = when (anchor.edge) {
            DockEdge.LEFT -> Pos(
                x = bounds.minX,
                y = lerp(bounds.minY, bounds.maxY, fraction),
            )

            DockEdge.RIGHT -> Pos(
                x = bounds.maxX,
                y = lerp(bounds.minY, bounds.maxY, fraction),
            )

            DockEdge.TOP -> Pos(
                x = lerp(bounds.minX, bounds.maxX, fraction),
                y = bounds.minY,
            )

            DockEdge.BOTTOM -> Pos(
                x = lerp(bounds.minX, bounds.maxX, fraction),
                y = bounds.maxY,
            )

            DockEdge.FREE -> clampToBounds(
                freePosition ?: center(viewport, windowW, windowH, edgeInsetPx),
                bounds,
            )
        }
        return clampRounded(clampToBounds(raw, bounds), bounds, viewport, windowW, windowH)
    }

    fun anchorFromPosition(
        edge: DockEdge,
        position: Pos,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
    ): DockAnchor {
        if (edge == DockEdge.FREE) return DockAnchor(DockEdge.FREE, 0f)
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val clamped = clampRounded(clampToBounds(position, bounds), bounds, viewport, windowW, windowH)
        val fraction = when (edge) {
            DockEdge.LEFT, DockEdge.RIGHT -> fractionAlong(clamped.y, bounds.minY, bounds.maxY)
            DockEdge.TOP, DockEdge.BOTTOM -> fractionAlong(clamped.x, bounds.minX, bounds.maxX)
            DockEdge.FREE -> 0f
        }
        return DockAnchor(edge, fraction)
    }

    fun nearestEdge(
        position: Pos,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
        mode: SnapMode,
    ): DockEdge {
        val candidates = when (mode) {
            SnapMode.LEFT_RIGHT -> listOf(DockEdge.LEFT, DockEdge.RIGHT)
            SnapMode.FOUR_EDGES -> listOf(DockEdge.LEFT, DockEdge.RIGHT, DockEdge.TOP, DockEdge.BOTTOM)
            SnapMode.FREE -> return DockEdge.FREE
        }
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val clamped = clampRounded(clampToBounds(position, bounds), bounds, viewport, windowW, windowH)
        var best = candidates.first()
        var bestDistance = edgeDistance(best, clamped, bounds)
        for (edge in candidates.drop(1)) {
            val distance = edgeDistance(edge, clamped, bounds)
            if (distance < bestDistance) {
                best = edge
                bestDistance = distance
            }
        }
        return best
    }

    fun snap(
        position: Pos,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
        mode: SnapMode,
    ): SnapResult {
        val clamped = clamp(position, viewport, windowW, windowH, edgeInsetPx)
        val edge = nearestEdge(clamped, viewport, windowW, windowH, edgeInsetPx, mode)
        val anchor = anchorFromPosition(edge, clamped, viewport, windowW, windowH, edgeInsetPx)
        val target = placeAtAnchor(
            anchor = anchor,
            viewport = viewport,
            windowW = windowW,
            windowH = windowH,
            edgeInsetPx = edgeInsetPx,
            freePosition = clamped.takeIf { edge == DockEdge.FREE },
        )
        return SnapResult(anchor = anchor, position = target)
    }

    fun applyDrag(
        start: Pos,
        dx: Float,
        dy: Float,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
        positionLocked: Boolean,
    ): Pos {
        if (positionLocked) return clamp(start, viewport, windowW, windowH, edgeInsetPx)
        val raw = Pos(
            x = start.x + dx.roundToInt(),
            y = start.y + dy.roundToInt(),
        )
        return clamp(raw, viewport, windowW, windowH, edgeInsetPx)
    }

    fun keyboardAdjustment(
        basePosition: Pos,
        keyboardTopPx: Int,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
        avoidKeyboard: Boolean,
    ): KeyboardAdjustment {
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val base = clamp(basePosition, viewport, windowW, windowH, edgeInsetPx)
        if (!avoidKeyboard || keyboardTopPx <= 0 || keyboardTopPx >= viewport.height) {
            return KeyboardAdjustment(basePosition = base, visualPosition = base, lifted = false)
        }
        val coveredBottom = maxOf(viewport.insets.bottom, viewport.height - keyboardTopPx)
        val maxY = maxOf(bounds.minY, viewport.height - coveredBottom - windowH)
        val visualY = base.y.coerceAtMost(maxY)
        val visual = clampRounded(
            Pos(base.x, visualY),
            bounds,
            viewport,
            windowW,
            windowH,
        )
        return KeyboardAdjustment(
            basePosition = base,
            visualPosition = visual,
            lifted = visual.y < base.y,
        )
    }

    fun halfHideOffset(
        edge: DockEdge,
        windowW: Int,
        windowH: Int,
        fraction: Float = 0.5f,
    ): Pos {
        val safeFraction = fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
        return when (edge) {
            DockEdge.LEFT -> Pos(-(windowW * safeFraction).roundToInt(), 0)
            DockEdge.RIGHT -> Pos((windowW * safeFraction).roundToInt(), 0)
            DockEdge.TOP -> Pos(0, -(windowH * safeFraction).roundToInt())
            DockEdge.BOTTOM -> Pos(0, (windowH * safeFraction).roundToInt())
            DockEdge.FREE -> Pos(0, 0)
        }
    }

    fun anchorForOrientation(
        position: PositionSettings,
        landscape: Boolean,
    ): DockAnchor = if (landscape) position.landscape else position.portrait

    fun placeForOrientation(
        position: PositionSettings,
        landscape: Boolean,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
        freePosition: Pos? = null,
    ): Pos {
        return placeAtAnchor(
            anchor = anchorForOrientation(position, landscape),
            viewport = viewport,
            windowW = windowW,
            windowH = windowH,
            edgeInsetPx = edgeInsetPx,
            freePosition = freePosition,
        )
    }

    fun freeFraction(
        position: Pos,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
    ): FreePosition {
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val clamped = clamp(position, viewport, windowW, windowH, edgeInsetPx)
        return FreePosition(
            x = fractionAlong(clamped.x, bounds.minX, bounds.maxX),
            y = fractionAlong(clamped.y, bounds.minY, bounds.maxY),
        )
    }

    fun freePosition(
        free: FreePosition,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
    ): Pos {
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val safe = free.normalized()
        val x = bounds.minX + ((bounds.maxX - bounds.minX) * safe.x).roundToInt()
        val y = bounds.minY + ((bounds.maxY - bounds.minY) * safe.y).roundToInt()
        return clamp(Pos(x, y), viewport, windowW, windowH, edgeInsetPx)
    }

    fun isOverHideTarget(
        position: Pos,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
        edgeInsetPx: Int,
    ): Boolean {
        val bounds = safeBounds(viewport, windowW, windowH, edgeInsetPx)
        val centerX = position.x + windowW / 2f
        val centerY = position.y + windowH / 2f
        val targetCenterX = viewport.width / 2f
        val targetCenterY = viewport.height - viewport.insets.bottom - windowH / 2f
        val horizontalLimit = maxOf(viewport.width * 0.35f, windowW.toFloat())
        val verticalLimit = maxOf(windowH * 0.55f, (bounds.maxY - bounds.minY) * 0.12f)
        return abs(centerX - targetCenterX) <= horizontalLimit &&
            abs(centerY - targetCenterY) <= verticalLimit
    }

    private fun clampToBounds(position: Pos, bounds: PositionBounds): Pos {
        return Pos(
            x = position.x.coerceIn(bounds.minX, bounds.maxX),
            y = position.y.coerceIn(bounds.minY, bounds.maxY),
        )
    }

    private fun clampRounded(
        position: Pos,
        bounds: PositionBounds,
        viewport: PositionViewport,
        windowW: Int,
        windowH: Int,
    ): Pos {
        val rawRadius = viewport.cornerRadiusPx.coerceAtLeast(0)
        if (rawRadius <= 0) return position
        val left = bounds.minX
        val top = bounds.minY
        val right = bounds.maxX + windowW
        val bottom = bounds.maxY + windowH
        val maxRadius = minOf(rawRadius, (right - left) / 2, (bottom - top) / 2)
        if (maxRadius <= 0) return position

        var x = position.x
        var y = position.y
        repeat(4) {
            var shiftX = 0
            var shiftY = 0
            val corners = listOf(
                Triple(x, y, 0),
                Triple(x + windowW, y, 1),
                Triple(x, y + windowH, 2),
                Triple(x + windowW, y + windowH, 3),
            )
            for ((px, py, index) in corners) {
                val inLeft = index == 0 || index == 2
                val inTop = index == 0 || index == 1
                val cornerX = if (inLeft) left + maxRadius else right - maxRadius
                val cornerY = if (inTop) top + maxRadius else bottom - maxRadius
                val inCornerX = if (inLeft) px < cornerX else px > cornerX
                val inCornerY = if (inTop) py < cornerY else py > cornerY
                if (!inCornerX || !inCornerY) continue
                val dx = (px - cornerX).toDouble()
                val dy = (py - cornerY).toDouble()
                val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                if (distance <= maxRadius || distance == 0.0) continue
                val targetX = cornerX + (dx / distance * maxRadius)
                val targetY = cornerY + (dy / distance * maxRadius)
                shiftX += (targetX - px).toInt()
                shiftY += (targetY - py).toInt()
            }
            if (shiftX == 0 && shiftY == 0) return Pos(x, y)
            x = (x + shiftX).coerceIn(left, bounds.maxX)
            y = (y + shiftY).coerceIn(top, bounds.maxY)
        }
        return Pos(x, y)
    }

    private fun lerp(start: Int, end: Int, fraction: Float): Int {
        return start + ((end - start) * fraction).roundToInt()
    }

    private fun fractionAlong(value: Int, min: Int, max: Int): Float {
        if (max <= min) return 0f
        return ((value - min).toFloat() / (max - min).toFloat()).coerceIn(0f, 1f)
    }

    private fun edgeDistance(edge: DockEdge, position: Pos, bounds: PositionBounds): Int {
        return when (edge) {
            DockEdge.LEFT -> position.x - bounds.minX
            DockEdge.RIGHT -> bounds.maxX - position.x
            DockEdge.TOP -> position.y - bounds.minY
            DockEdge.BOTTOM -> bounds.maxY - position.y
            DockEdge.FREE -> 0
        }
    }
}
