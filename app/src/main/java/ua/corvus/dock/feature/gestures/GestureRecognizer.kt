package ua.corvus.dock.feature.gestures

import kotlin.math.abs
import kotlin.math.sqrt
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureMode
import ua.corvus.dock.gesture.GestureTimings

sealed interface GestureSignal {
    data class Recognized(val gesture: GestureId) : GestureSignal
    data object HoldStarted : GestureSignal
    data object DragStart : GestureSignal
    data class DragBy(val dx: Float, val dy: Float) : GestureSignal
    data object DragEnd : GestureSignal
}

enum class GestureDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
}

class GestureRecognizer(
    timings: GestureTimings = GestureTimings(),
    val mode: GestureMode = GestureMode.HUAWEI,
    density: Float = 1f,
    private val actionFor: (GestureId) -> ActionId = { ActionId.NOTHING },
) {
    val timings: GestureTimings = timings.sanitized()

    private val densitySafe: Float = if (density.isFinite() && density > 0f) density else 1f
    private val slopPx: Float = this.timings.slopPx(densitySafe)
    private val flickThresholdPx: Float = this.timings.flickThresholdPx(densitySafe)
    private val longSwipeThresholdPx: Float = this.timings.longSwipeThresholdPx(densitySafe)
    private val doubleTapEnabled: Boolean =
        actionFor(GestureId.DOUBLE_TAP) != ActionId.NOTHING
    private val tripleTapEnabled: Boolean =
        actionFor(GestureId.TRIPLE_TAP) != ActionId.NOTHING
    private val multiTapEnabled: Boolean = doubleTapEnabled || tripleTapEnabled

    private enum class State {
        IDLE,
        PRESSED,
        HELD,
        MOVING,
        DRAGGING,
        DONE,
    }

    private var state = State.IDLE
    private val activePointers = LinkedHashSet<Int>()
    private var ignoredMultiTouch = false
    private var activePointerId = NO_POINTER
    private var downX = 0f
    private var downY = 0f
    private var downTimeMs = 0L
    private var movingDx = 0f
    private var movingDy = 0f
    private var pendingTapCount = 0
    private var pendingDeadlineMs = NO_DEADLINE

    fun onDown(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureSignal> {
        activePointers.add(pointerId)
        if (ignoredMultiTouch) return emptyList()
        if (activePointerId != NO_POINTER) {
            ignoredMultiTouch = true
            clearActive()
            clearPendingTaps()
            return emptyList()
        }
        val out = ArrayList<GestureSignal>()
        resolvePendingAt(timeMs, out)
        activePointerId = pointerId
        downX = x
        downY = y
        downTimeMs = timeMs
        movingDx = 0f
        movingDy = 0f
        state = State.PRESSED
        return out
    }

    fun onMove(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureSignal> {
        if (ignoredMultiTouch || pointerId != activePointerId) return emptyList()
        val out = advanceActive(timeMs)
        when (state) {
            State.PRESSED -> {
                val dx = x - downX
                val dy = y - downY
                if (!beyondSlop(dx, dy)) return out
                if (mode == GestureMode.HUAWEI) {
                    flushPendingBeforeNonTap(out)
                    state = State.DRAGGING
                    out += GestureSignal.DragStart
                    out += GestureSignal.DragBy(dx, dy)
                } else {
                    state = State.MOVING
                    movingDx = dx
                    movingDy = dy
                    val dist = distance(dx, dy)
                    if (dist >= longSwipeThresholdPx && isFlickTime(timeMs)) {
                        flushPendingBeforeNonTap(out)
                        val direction = direction(dx, dy)
                        out += GestureSignal.Recognized(longSwipeId(direction))
                        state = State.DONE
                    }
                }
            }

            State.HELD -> {
                val dx = x - downX
                val dy = y - downY
                if (!beyondSlop(dx, dy)) return out
                val direction = direction(dx, dy)
                out += GestureSignal.Recognized(holdSwipeId(direction))
                state = State.DONE
            }

            State.MOVING -> {
                val dx = x - downX
                val dy = y - downY
                movingDx = dx
                movingDy = dy
                val dist = distance(dx, dy)
                if (dist >= longSwipeThresholdPx && isFlickTime(timeMs)) {
                    flushPendingBeforeNonTap(out)
                    val direction = direction(dx, dy)
                    out += GestureSignal.Recognized(longSwipeId(direction))
                    state = State.DONE
                }
            }

            State.DRAGGING -> {
                out += GestureSignal.DragBy(x - downX, y - downY)
            }

            State.IDLE, State.DONE -> Unit
        }
        return out
    }

    fun advance(timeMs: Long): List<GestureSignal> {
        val out = advanceActive(timeMs)
        if (activePointerId == NO_POINTER && pendingTapCount > 0 && pendingDeadlineMs <= timeMs) {
            emitPending(out)
        }
        return out
    }

    fun onUp(pointerId: Int, timeMs: Long): List<GestureSignal> {
        activePointers.remove(pointerId)
        if (ignoredMultiTouch) {
            if (activePointers.isEmpty()) ignoredMultiTouch = false
            return emptyList()
        }
        if (pointerId != activePointerId) return emptyList()
        val out = ArrayList<GestureSignal>()
        when (state) {
            State.PRESSED -> {
                if (timeMs - downTimeMs >= timings.holdMs) {
                    flushPendingBeforeNonTap(out)
                    out += GestureSignal.Recognized(GestureId.HOLD_RELEASE)
                } else {
                    out += handleTapUp(timeMs)
                }
            }

            State.HELD -> {
                out += GestureSignal.Recognized(GestureId.HOLD_RELEASE)
            }

            State.MOVING -> {
                flushPendingBeforeNonTap(out)
                val dx = movingDx
                val dy = movingDy
                val dist = distance(dx, dy)
                if (isFlickTime(timeMs) && dist >= flickThresholdPx) {
                    val direction = direction(dx, dy)
                    val gesture = if (dist >= longSwipeThresholdPx) {
                        longSwipeId(direction)
                    } else {
                        swipeId(direction)
                    }
                    out += GestureSignal.Recognized(gesture)
                } else {
                    out += GestureSignal.DragStart
                    out += GestureSignal.DragBy(dx, dy)
                    out += GestureSignal.DragEnd
                }
            }

            State.DRAGGING -> {
                out += GestureSignal.DragEnd
            }

            State.IDLE, State.DONE -> Unit
        }
        clearActive()
        return out
    }

    fun cancel(): List<GestureSignal> {
        val out = ArrayList<GestureSignal>()
        if (!ignoredMultiTouch && state == State.DRAGGING) {
            out += GestureSignal.DragEnd
        }
        activePointers.clear()
        ignoredMultiTouch = false
        clearActive()
        clearPendingTaps()
        return out
    }

    fun nextDeadlineMs(): Long? {
        val activeDeadline = when {
            activePointerId == NO_POINTER -> null
            state == State.PRESSED -> downTimeMs + timings.holdMs
            state == State.MOVING -> downTimeMs + FLICK_MAX_DURATION_MS
            else -> null
        }
        if (activeDeadline != null) return activeDeadline
        if (activePointerId == NO_POINTER && pendingTapCount > 0) return pendingDeadlineMs
        return null
    }

    private fun advanceActive(timeMs: Long): MutableList<GestureSignal> {
        val out = ArrayList<GestureSignal>()
        if (state == State.PRESSED && timeMs - downTimeMs >= timings.holdMs) {
            flushPendingBeforeNonTap(out)
            state = State.HELD
            out += GestureSignal.HoldStarted
        } else if (state == State.MOVING && timeMs - downTimeMs >= FLICK_MAX_DURATION_MS) {
            flushPendingBeforeNonTap(out)
            state = State.DRAGGING
            out += GestureSignal.DragStart
            out += GestureSignal.DragBy(movingDx, movingDy)
        }
        return out
    }

    private fun handleTapUp(timeMs: Long): List<GestureSignal> {
        if (!multiTapEnabled) return listOf(GestureSignal.Recognized(GestureId.TAP))
        val out = ArrayList<GestureSignal>()
        if (pendingTapCount > 0 && pendingDeadlineMs < timeMs) {
            emitPending(out)
        }
        val count = pendingTapCount + 1
        val maxTaps = if (tripleTapEnabled) 3 else 2
        if (count >= maxTaps) {
            val gesture = when {
                count >= 3 && tripleTapEnabled -> GestureId.TRIPLE_TAP
                count >= 2 && doubleTapEnabled -> GestureId.DOUBLE_TAP
                else -> GestureId.TAP
            }
            clearPendingTaps()
            out += GestureSignal.Recognized(gesture)
        } else {
            pendingTapCount = count
            pendingDeadlineMs = timeMs + timings.doubleTapMs
        }
        return out
    }

    private fun resolvePendingAt(timeMs: Long, out: MutableList<GestureSignal>) {
        if (pendingTapCount > 0 && pendingDeadlineMs <= timeMs) {
            emitPending(out)
        }
    }

    private fun flushPendingBeforeNonTap(out: MutableList<GestureSignal>) {
        if (pendingTapCount > 0) {
            emitPending(out)
        }
    }

    private fun emitPending(out: MutableList<GestureSignal>) {
        if (pendingTapCount <= 0) return
        out += GestureSignal.Recognized(pendingGesture())
        clearPendingTaps()
    }

    private fun pendingGesture(): GestureId {
        return when {
            pendingTapCount >= 3 -> GestureId.TRIPLE_TAP
            pendingTapCount == 2 -> if (doubleTapEnabled) {
                GestureId.DOUBLE_TAP
            } else {
                GestureId.TAP
            }

            else -> GestureId.TAP
        }
    }

    private fun clearActive() {
        state = State.IDLE
        activePointerId = NO_POINTER
        movingDx = 0f
        movingDy = 0f
    }

    private fun clearPendingTaps() {
        pendingTapCount = 0
        pendingDeadlineMs = NO_DEADLINE
    }

    private fun isFlickTime(timeMs: Long): Boolean {
        return timeMs - downTimeMs < FLICK_MAX_DURATION_MS
    }

    private fun beyondSlop(dx: Float, dy: Float): Boolean {
        return distance(dx, dy) > slopPx
    }

    private fun distance(dx: Float, dy: Float): Float {
        return sqrt(dx * dx + dy * dy)
    }

    private fun direction(dx: Float, dy: Float): GestureDirection {
        return if (abs(dx) > abs(dy)) {
            if (dx < 0f) GestureDirection.LEFT else GestureDirection.RIGHT
        } else {
            if (dy < 0f) GestureDirection.UP else GestureDirection.DOWN
        }
    }

    private fun swipeId(direction: GestureDirection): GestureId {
        return when (direction) {
            GestureDirection.UP -> GestureId.SWIPE_UP
            GestureDirection.DOWN -> GestureId.SWIPE_DOWN
            GestureDirection.LEFT -> GestureId.SWIPE_LEFT
            GestureDirection.RIGHT -> GestureId.SWIPE_RIGHT
        }
    }

    private fun longSwipeId(direction: GestureDirection): GestureId {
        return when (direction) {
            GestureDirection.UP -> GestureId.LONG_SWIPE_UP
            GestureDirection.DOWN -> GestureId.LONG_SWIPE_DOWN
            GestureDirection.LEFT -> GestureId.LONG_SWIPE_LEFT
            GestureDirection.RIGHT -> GestureId.LONG_SWIPE_RIGHT
        }
    }

    private fun holdSwipeId(direction: GestureDirection): GestureId {
        return when (direction) {
            GestureDirection.UP -> GestureId.HOLD_UP
            GestureDirection.DOWN -> GestureId.HOLD_DOWN
            GestureDirection.LEFT -> GestureId.HOLD_LEFT
            GestureDirection.RIGHT -> GestureId.HOLD_RIGHT
        }
    }

    companion object {
        const val FLICK_MAX_DURATION_MS = 220L
        private const val NO_POINTER = -1
        private const val NO_DEADLINE = Long.MIN_VALUE
    }
}
