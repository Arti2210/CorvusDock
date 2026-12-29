package ua.corvus.dock.feature.gestures

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View

@SuppressLint("ViewConstructor")
class GestureTrainerPadView(
    context: Context,
    recognizer: GestureRecognizer,
    private val onSignal: (GestureSignal) -> Unit,
) : View(context) {

    private var recognizer: GestureRecognizer = recognizer
    private val handler = Handler(Looper.getMainLooper())

    private val tick = Runnable {
        emit(recognizer.advance(SystemClock.uptimeMillis()))
        scheduleNext()
    }

    fun updateRecognizer(newRecognizer: GestureRecognizer) {
        if (recognizer === newRecognizer) return
        handler.removeCallbacks(tick)
        recognizer.cancel()
        recognizer = newRecognizer
        scheduleNext()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val pointerId = event.getPointerId(index)
        val out = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                recognizer.onDown(
                    pointerId,
                    event.getX(index),
                    event.getY(index),
                    event.eventTime,
                )
            }

            MotionEvent.ACTION_MOVE -> {
                recognizer.onMove(
                    event.getPointerId(0),
                    event.getX(0),
                    event.getY(0),
                    event.eventTime,
                )
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                recognizer.onUp(pointerId, event.eventTime)
            }

            MotionEvent.ACTION_CANCEL -> recognizer.cancel()
            else -> emptyList()
        }
        if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
        emit(out)
        scheduleNext()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tick)
        recognizer.cancel()
        super.onDetachedFromWindow()
    }

    private fun emit(signals: List<GestureSignal>) {
        for (signal in signals) onSignal(signal)
    }

    private fun scheduleNext() {
        handler.removeCallbacks(tick)
        val deadline = recognizer.nextDeadlineMs() ?: return
        val delay = (deadline - SystemClock.uptimeMillis()).coerceAtLeast(0L)
        handler.postDelayed(tick, delay)
    }
}
