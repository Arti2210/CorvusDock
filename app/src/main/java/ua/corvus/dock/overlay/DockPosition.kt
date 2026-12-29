package ua.corvus.dock.overlay

import kotlin.math.roundToInt

data class Insets4(val left: Int, val top: Int, val right: Int, val bottom: Int)

data class Pos(val x: Int, val y: Int)

fun clamp(
    pos: Pos,
    displayW: Int,
    displayH: Int,
    windowW: Int,
    windowH: Int,
    insets: Insets4,
): Pos = clampImpl(pos, displayW, displayH, windowW, windowH, insets)

fun initial(
    displayW: Int,
    displayH: Int,
    windowW: Int,
    windowH: Int,
    insets: Insets4,
): Pos = initialImpl(displayW, displayH, windowW, windowH, insets)

fun remap(
    pos: Pos,
    oldDisplayW: Int,
    oldDisplayH: Int,
    oldWindowW: Int,
    oldWindowH: Int,
    oldInsets: Insets4,
    newDisplayW: Int,
    newDisplayH: Int,
    newWindowW: Int,
    newWindowH: Int,
    newInsets: Insets4,
): Pos = remapImpl(
    pos,
    oldDisplayW,
    oldDisplayH,
    oldWindowW,
    oldWindowH,
    oldInsets,
    newDisplayW,
    newDisplayH,
    newWindowW,
    newWindowH,
    newInsets,
)

object DockPosition {
    fun clamp(
        pos: Pos,
        displayW: Int,
        displayH: Int,
        windowW: Int,
        windowH: Int,
        insets: Insets4,
    ): Pos = clampImpl(pos, displayW, displayH, windowW, windowH, insets)

    fun initial(
        displayW: Int,
        displayH: Int,
        windowW: Int,
        windowH: Int,
        insets: Insets4,
    ): Pos = initialImpl(displayW, displayH, windowW, windowH, insets)

    fun remap(
        pos: Pos,
        oldDisplayW: Int,
        oldDisplayH: Int,
        oldWindowW: Int,
        oldWindowH: Int,
        oldInsets: Insets4,
        newDisplayW: Int,
        newDisplayH: Int,
        newWindowW: Int,
        newWindowH: Int,
        newInsets: Insets4,
    ): Pos = remapImpl(
        pos,
        oldDisplayW,
        oldDisplayH,
        oldWindowW,
        oldWindowH,
        oldInsets,
        newDisplayW,
        newDisplayH,
        newWindowW,
        newWindowH,
        newInsets,
    )
}

private data class Bounds(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int)

private fun bounds(
    displayW: Int,
    displayH: Int,
    windowW: Int,
    windowH: Int,
    insets: Insets4,
): Bounds {
    val minX = insets.left
    val minY = insets.top
    val maxX = maxOf(minX, displayW - insets.right - windowW)
    val maxY = maxOf(minY, displayH - insets.bottom - windowH)
    return Bounds(minX, maxX, minY, maxY)
}

private fun clampImpl(
    pos: Pos,
    displayW: Int,
    displayH: Int,
    windowW: Int,
    windowH: Int,
    insets: Insets4,
): Pos {
    val area = bounds(displayW, displayH, windowW, windowH, insets)
    return Pos(
        x = pos.x.coerceIn(area.minX, area.maxX),
        y = pos.y.coerceIn(area.minY, area.maxY),
    )
}

private fun initialImpl(
    displayW: Int,
    displayH: Int,
    windowW: Int,
    windowH: Int,
    insets: Insets4,
): Pos {
    val area = bounds(displayW, displayH, windowW, windowH, insets)
    val y = area.minY + ((area.maxY - area.minY) * 0.6).roundToInt()
    return Pos(x = area.maxX, y = y)
}

private fun remapImpl(
    pos: Pos,
    oldDisplayW: Int,
    oldDisplayH: Int,
    oldWindowW: Int,
    oldWindowH: Int,
    oldInsets: Insets4,
    newDisplayW: Int,
    newDisplayH: Int,
    newWindowW: Int,
    newWindowH: Int,
    newInsets: Insets4,
): Pos {
    val oldArea = bounds(oldDisplayW, oldDisplayH, oldWindowW, oldWindowH, oldInsets)
    val newArea = bounds(newDisplayW, newDisplayH, newWindowW, newWindowH, newInsets)
    val fractionX = if (oldArea.maxX == oldArea.minX) {
        0.0
    } else {
        (pos.x - oldArea.minX).toDouble() / (oldArea.maxX - oldArea.minX).toDouble()
    }
    val fractionY = if (oldArea.maxY == oldArea.minY) {
        0.0
    } else {
        (pos.y - oldArea.minY).toDouble() / (oldArea.maxY - oldArea.minY).toDouble()
    }
    val mapped = Pos(
        x = newArea.minX + (fractionX * (newArea.maxX - newArea.minX)).roundToInt(),
        y = newArea.minY + (fractionY * (newArea.maxY - newArea.minY)).roundToInt(),
    )
    return clampImpl(mapped, newDisplayW, newDisplayH, newWindowW, newWindowH, newInsets)
}
