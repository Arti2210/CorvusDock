package ua.corvus.dock.core

import ua.corvus.dock.gesture.GestureClassifier
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.settings.DockSettings

interface DockGestureRecognizer {
    fun onDown(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureEvent>

    fun onMove(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureEvent>

    fun onUp(pointerId: Int, timeMs: Long): List<GestureEvent>

    fun cancel(): List<GestureEvent>

    fun advance(timeMs: Long): List<GestureEvent>

    fun nextDeadlineMs(): Long?
}

interface GestureRecognitionHook {
    fun recognizer(settings: DockSettings, density: Float): DockGestureRecognizer? = null
}

class LegacyDockGestureRecognizer(
    private val classifier: GestureClassifier,
) : DockGestureRecognizer {
    private val activePointers = LinkedHashSet<Int>()
    private var primaryPointer = NO_POINTER
    private var ignoredMultiTouch = false
    private var holdDeadlineMs: Long? = null

    override fun onDown(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureEvent> {
        activePointers.add(pointerId)
        if (ignoredMultiTouch) return emptyList()
        if (primaryPointer != NO_POINTER) {
            ignoredMultiTouch = true
            primaryPointer = NO_POINTER
            holdDeadlineMs = null
            classifier.reset()
            return emptyList()
        }
        primaryPointer = pointerId
        holdDeadlineMs = timeMs + classifier.holdMs
        return classifier.onDown(x, y, timeMs)
    }

    override fun onMove(pointerId: Int, x: Float, y: Float, timeMs: Long): List<GestureEvent> {
        if (ignoredMultiTouch || pointerId != primaryPointer) return emptyList()
        val events = classifier.onMove(x, y, timeMs)
        if (events.isNotEmpty()) holdDeadlineMs = null
        return events
    }

    override fun onUp(pointerId: Int, timeMs: Long): List<GestureEvent> {
        activePointers.remove(pointerId)
        if (ignoredMultiTouch) {
            if (activePointers.isEmpty()) ignoredMultiTouch = false
            return emptyList()
        }
        if (pointerId != primaryPointer) return emptyList()
        primaryPointer = NO_POINTER
        holdDeadlineMs = null
        return classifier.onUp(timeMs)
    }

    override fun cancel(): List<GestureEvent> {
        activePointers.clear()
        ignoredMultiTouch = false
        primaryPointer = NO_POINTER
        holdDeadlineMs = null
        return classifier.onCancel()
    }

    override fun advance(timeMs: Long): List<GestureEvent> {
        if (ignoredMultiTouch || primaryPointer == NO_POINTER) return emptyList()
        val deadline = holdDeadlineMs ?: return emptyList()
        if (timeMs < deadline) return emptyList()
        holdDeadlineMs = null
        return classifier.onHoldTimeout()
    }

    override fun nextDeadlineMs(): Long? {
        if (ignoredMultiTouch || primaryPointer == NO_POINTER) return null
        return holdDeadlineMs
    }

    private companion object {
        const val NO_POINTER = -1
    }
}
