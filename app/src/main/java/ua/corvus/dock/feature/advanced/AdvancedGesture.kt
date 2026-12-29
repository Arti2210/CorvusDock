package ua.corvus.dock.feature.advanced

import kotlin.math.abs
import kotlin.math.sqrt
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockGestureRecognizer
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureMode
import ua.corvus.dock.gesture.GestureTimings

sealed interface AdvancedGestureSignal {
    data class Recognized(val gesture: GestureId) : AdvancedGestureSignal
    data object HoldStarted : AdvancedGestureSignal
    data object DragStart : AdvancedGestureSignal
    data class DragBy(val dx: Float, val dy: Float) : AdvancedGestureSignal
    data object DragEnd : AdvancedGestureSignal
}

enum class AdvancedGestureDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
}

class AdvancedGestureRecognizer(
    timings: GestureTimings = GestureTimings(),
    val mode: GestureMode = GestureMode.HUAWEI,
    density: Float = 1f,
    private val flickMaxDurationMs: Long = GloveModePolicy.DEFAULT_FLICK_DURATION_MS,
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

    fun onDown(pointerId: Int, x: Float, y: Float, timeMs: Long): List<AdvancedGestureSignal> {
        activePointers.add(pointerId)
        if (ignoredMultiTouch) return emptyList()
        if (activePointerId != NO_POINTER) {
            ignoredMultiTouch = true
            clearActive()
            clearPendingTaps()
            return emptyList()
        }
        val out = ArrayList<AdvancedGestureSignal>()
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

    fun onMove(pointerId: Int, x: Float, y: Float, timeMs: Long): List<AdvancedGestureSignal> {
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
                    out += AdvancedGestureSignal.DragStart
                    out += AdvancedGestureSignal.DragBy(dx, dy)
                } else {
                    state = State.MOVING
                    movingDx = dx
                    movingDy = dy
                    val dist = distance(dx, dy)
                    if (dist >= longSwipeThresholdPx && isFlickTime(timeMs)) {
                        flushPendingBeforeNonTap(out)
                        val direction = direction(dx, dy)
                        out += AdvancedGestureSignal.Recognized(longSwipeId(direction))
                        state = State.DONE
                    }
                }
            }

            State.HELD -> {
                val dx = x - downX
                val dy = y - downY
                if (!beyondSlop(dx, dy)) return out
                val direction = direction(dx, dy)
                out += AdvancedGestureSignal.Recognized(holdSwipeId(direction))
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
                    out += AdvancedGestureSignal.Recognized(longSwipeId(direction))
                    state = State.DONE
                }
            }

            State.DRAGGING -> {
                out += AdvancedGestureSignal.DragBy(x - downX, y - downY)
            }

            State.IDLE, State.DONE -> Unit
        }
        return out
    }

    fun advance(timeMs: Long): List<AdvancedGestureSignal> {
        val out = advanceActive(timeMs)
        if (activePointerId == NO_POINTER && pendingTapCount > 0 && pendingDeadlineMs <= timeMs) {
            emitPending(out)
        }
        return out
    }

    fun onUp(pointerId: Int, timeMs: Long): List<AdvancedGestureSignal> {
        activePointers.remove(pointerId)
        if (ignoredMultiTouch) {
            if (activePointers.isEmpty()) ignoredMultiTouch = false
            return emptyList()
        }
        if (pointerId != activePointerId) return emptyList()
        val out = ArrayList<AdvancedGestureSignal>()
        when (state) {
            State.PRESSED -> {
                if (timeMs - downTimeMs >= timings.holdMs) {
                    flushPendingBeforeNonTap(out)
                    out += AdvancedGestureSignal.Recognized(GestureId.HOLD_RELEASE)
                } else {
                    out += handleTapUp(timeMs)
                }
            }

            State.HELD -> {
                out += AdvancedGestureSignal.Recognized(GestureId.HOLD_RELEASE)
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
                    out += AdvancedGestureSignal.Recognized(gesture)
                } else {
                    out += AdvancedGestureSignal.DragStart
                    out += AdvancedGestureSignal.DragBy(dx, dy)
                    out += AdvancedGestureSignal.DragEnd
                }
            }

            State.DRAGGING -> {
                out += AdvancedGestureSignal.DragEnd
            }

            State.IDLE, State.DONE -> Unit
        }
        clearActive()
        return out
    }

    fun cancel(): List<AdvancedGestureSignal> {
        val out = ArrayList<AdvancedGestureSignal>()
        if (!ignoredMultiTouch && state == State.DRAGGING) {
            out += AdvancedGestureSignal.DragEnd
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
            state == State.MOVING -> downTimeMs + flickMaxDurationMs
            else -> null
        }
        if (activeDeadline != null) return activeDeadline
        if (activePointerId == NO_POINTER && pendingTapCount > 0) return pendingDeadlineMs
        return null
    }

    private fun advanceActive(timeMs: Long): MutableList<AdvancedGestureSignal> {
        val out = ArrayList<AdvancedGestureSignal>()
        if (state == State.PRESSED && timeMs - downTimeMs >= timings.holdMs) {
            flushPendingBeforeNonTap(out)
            state = State.HELD
            out += AdvancedGestureSignal.HoldStarted
        } else if (state == State.MOVING && timeMs - downTimeMs >= flickMaxDurationMs) {
            flushPendingBeforeNonTap(out)
            state = State.DRAGGING
            out += AdvancedGestureSignal.DragStart
            out += AdvancedGestureSignal.DragBy(movingDx, movingDy)
        }
        return out
    }

    private fun handleTapUp(timeMs: Long): List<AdvancedGestureSignal> {
        if (!multiTapEnabled) return listOf(AdvancedGestureSignal.Recognized(GestureId.TAP))
        val out = ArrayList<AdvancedGestureSignal>()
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
            out += AdvancedGestureSignal.Recognized(gesture)
        } else {
            pendingTapCount = count
            pendingDeadlineMs = timeMs + timings.doubleTapMs
        }
        return out
    }

    private fun resolvePendingAt(timeMs: Long, out: MutableList<AdvancedGestureSignal>) {
        if (pendingTapCount > 0 && pendingDeadlineMs <= timeMs) {
            emitPending(out)
        }
    }

    private fun flushPendingBeforeNonTap(out: MutableList<AdvancedGestureSignal>) {
        if (pendingTapCount > 0) {
            emitPending(out)
        }
    }

    private fun emitPending(out: MutableList<AdvancedGestureSignal>) {
        if (pendingTapCount <= 0) return
        out += AdvancedGestureSignal.Recognized(pendingGesture())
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
        return timeMs - downTimeMs < flickMaxDurationMs
    }

    private fun beyondSlop(dx: Float, dy: Float): Boolean {
        return distance(dx, dy) > slopPx
    }

    private fun distance(dx: Float, dy: Float): Float {
        return sqrt(dx * dx + dy * dy)
    }

    private fun direction(dx: Float, dy: Float): AdvancedGestureDirection {
        return if (abs(dx) > abs(dy)) {
            if (dx < 0f) AdvancedGestureDirection.LEFT else AdvancedGestureDirection.RIGHT
        } else {
            if (dy < 0f) AdvancedGestureDirection.UP else AdvancedGestureDirection.DOWN
        }
    }

    private fun swipeId(direction: AdvancedGestureDirection): GestureId {
        return when (direction) {
            AdvancedGestureDirection.UP -> GestureId.SWIPE_UP
            AdvancedGestureDirection.DOWN -> GestureId.SWIPE_DOWN
            AdvancedGestureDirection.LEFT -> GestureId.SWIPE_LEFT
            AdvancedGestureDirection.RIGHT -> GestureId.SWIPE_RIGHT
        }
    }

    private fun longSwipeId(direction: AdvancedGestureDirection): GestureId {
        return when (direction) {
            AdvancedGestureDirection.UP -> GestureId.LONG_SWIPE_UP
            AdvancedGestureDirection.DOWN -> GestureId.LONG_SWIPE_DOWN
            AdvancedGestureDirection.LEFT -> GestureId.LONG_SWIPE_LEFT
            AdvancedGestureDirection.RIGHT -> GestureId.LONG_SWIPE_RIGHT
        }
    }

    private fun holdSwipeId(direction: AdvancedGestureDirection): GestureId {
        return when (direction) {
            AdvancedGestureDirection.UP -> GestureId.HOLD_UP
            AdvancedGestureDirection.DOWN -> GestureId.HOLD_DOWN
            AdvancedGestureDirection.LEFT -> GestureId.HOLD_LEFT
            AdvancedGestureDirection.RIGHT -> GestureId.HOLD_RIGHT
        }
    }

    companion object {
        private const val NO_POINTER = -1
        private const val NO_DEADLINE = Long.MIN_VALUE
    }
}

class AdvancedGestureAdapter(
    private val delegate: AdvancedGestureRecognizer,
    private val interceptRecognized: (GestureId) -> Boolean = { false },
) : DockGestureRecognizer {
    override fun onDown(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureEvent> {
        return delegate.onDown(pointerId, x, y, timeMs).toEvents()
    }

    override fun onMove(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureEvent> {
        return delegate.onMove(pointerId, x, y, timeMs).toEvents()
    }

    override fun onUp(pointerId: Int, timeMs: Long): List<GestureEvent> {
        return delegate.onUp(pointerId, timeMs).toEvents()
    }

    override fun cancel(): List<GestureEvent> {
        return delegate.cancel().toEvents()
    }

    override fun advance(timeMs: Long): List<GestureEvent> {
        return delegate.advance(timeMs).toEvents()
    }

    override fun nextDeadlineMs(): Long? = delegate.nextDeadlineMs()

    private fun List<AdvancedGestureSignal>.toEvents(): List<GestureEvent> {
        if (isEmpty()) return emptyList()
        val events = ArrayList<GestureEvent>(size)
        for (signal in this) {
            when (signal) {
                is AdvancedGestureSignal.Recognized -> {
                    if (interceptRecognized(signal.gesture)) continue
                    events += GestureEvent.Recognized(signal.gesture)
                }

                AdvancedGestureSignal.HoldStarted -> events += GestureEvent.HoldStarted
                AdvancedGestureSignal.DragStart -> events += GestureEvent.DragStart
                is AdvancedGestureSignal.DragBy -> events += GestureEvent.DragBy(signal.dx, signal.dy)
                AdvancedGestureSignal.DragEnd -> events += GestureEvent.DragEnd
            }
        }
        return events
    }
}
