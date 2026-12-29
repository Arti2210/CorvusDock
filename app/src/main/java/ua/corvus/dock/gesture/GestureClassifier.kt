package ua.corvus.dock.gesture

import kotlin.math.abs

enum class HoldDirection {
    LEFT,
    RIGHT,
    UP,
    DOWN,
}

sealed interface GestureEvent {
    data object Tap : GestureEvent
    data object HoldStarted : GestureEvent
    data object HoldRelease : GestureEvent
    data class HoldSwipe(val direction: HoldDirection) : GestureEvent
    data object DragStart : GestureEvent
    data class DragBy(val dx: Float, val dy: Float) : GestureEvent
    data object DragEnd : GestureEvent
    data class Recognized(val gesture: GestureId) : GestureEvent
}

class GestureClassifier(
    private val slopPx: Float,
    val holdMs: Long = 350,
) {
    private enum class State {
        IDLE,
        PRESSED,
        HELD,
        DRAGGING,
        DONE,
    }

    private var state = State.IDLE
    private var downX = 0f
    private var downY = 0f
    private var downTimeMs = 0L

    fun onDown(x: Float, y: Float, timeMs: Long): List<GestureEvent> {
        downX = x
        downY = y
        downTimeMs = timeMs
        state = State.PRESSED
        return emptyList()
    }

    fun onMove(x: Float, y: Float, timeMs: Long): List<GestureEvent> {
        val dx = x - downX
        val dy = y - downY
        return when (state) {
            State.PRESSED -> {
                if (!isBeyondSlop(dx, dy)) {
                    emptyList()
                } else if (timeMs - downTimeMs < holdMs) {
                    state = State.DRAGGING
                    listOf(GestureEvent.DragStart, GestureEvent.DragBy(dx, dy))
                } else {
                    state = State.HELD
                    val events = mutableListOf<GestureEvent>(GestureEvent.HoldStarted)
                    applyHeldMove(dx, dy, events)
                    events
                }
            }

            State.HELD -> {
                val events = mutableListOf<GestureEvent>()
                applyHeldMove(dx, dy, events)
                events
            }

            State.DRAGGING -> listOf(GestureEvent.DragBy(dx, dy))
            State.IDLE, State.DONE -> emptyList()
        }
    }

    fun onHoldTimeout(): List<GestureEvent> {
        if (state != State.PRESSED) return emptyList()
        state = State.HELD
        return listOf(GestureEvent.HoldStarted)
    }

    fun onUp(timeMs: Long): List<GestureEvent> {
        return when (state) {
            State.PRESSED -> {
                state = State.IDLE
                if (timeMs - downTimeMs < holdMs) {
                    listOf(GestureEvent.Tap)
                } else {
                    listOf(GestureEvent.HoldRelease)
                }
            }

            State.HELD -> {
                state = State.IDLE
                listOf(GestureEvent.HoldRelease)
            }

            State.DRAGGING -> {
                state = State.IDLE
                listOf(GestureEvent.DragEnd)
            }

            State.DONE -> {
                state = State.IDLE
                emptyList()
            }

            State.IDLE -> emptyList()
        }
    }

    fun reset() {
        state = State.IDLE
    }

    fun onCancel(): List<GestureEvent> {
        return when (state) {
            State.PRESSED, State.HELD -> {
                state = State.IDLE
                emptyList()
            }

            State.DRAGGING -> {
                state = State.IDLE
                listOf(GestureEvent.DragEnd)
            }

            State.DONE -> {
                state = State.IDLE
                emptyList()
            }

            State.IDLE -> emptyList()
        }
    }

    private fun isBeyondSlop(dx: Float, dy: Float): Boolean {
        return dx * dx + dy * dy > slopPx * slopPx
    }

    private fun applyHeldMove(dx: Float, dy: Float, events: MutableList<GestureEvent>) {
        val absDx = abs(dx)
        val absDy = abs(dy)
        if (absDx > slopPx && absDx > absDy) {
            state = State.DONE
            val direction = if (dx < 0f) HoldDirection.LEFT else HoldDirection.RIGHT
            events += GestureEvent.HoldSwipe(direction)
        } else if (absDy > slopPx && absDy >= absDx) {
            state = State.DONE
            val direction = if (dy < 0f) HoldDirection.UP else HoldDirection.DOWN
            events += GestureEvent.HoldSwipe(direction)
        }
    }
}
