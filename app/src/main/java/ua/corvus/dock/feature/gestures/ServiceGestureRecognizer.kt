package ua.corvus.dock.feature.gestures

import ua.corvus.dock.core.DockGestureRecognizer
import ua.corvus.dock.gesture.GestureEvent

class ServiceGestureRecognizer(
    private val delegate: GestureRecognizer,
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

    private fun List<GestureSignal>.toEvents(): List<GestureEvent> {
        if (isEmpty()) return emptyList()
        return map { signal ->
            when (signal) {
                is GestureSignal.Recognized -> GestureEvent.Recognized(signal.gesture)
                GestureSignal.HoldStarted -> GestureEvent.HoldStarted
                GestureSignal.DragStart -> GestureEvent.DragStart
                is GestureSignal.DragBy -> GestureEvent.DragBy(signal.dx, signal.dy)
                GestureSignal.DragEnd -> GestureEvent.DragEnd
            }
        }
    }
}
