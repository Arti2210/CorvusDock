package ua.corvus.dock.feature.gestures

import androidx.annotation.StringRes
import ua.corvus.dock.R
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureMode

@StringRes
fun gestureLabelRes(gesture: GestureId): Int {
    return when (gesture) {
        GestureId.TAP -> R.string.gestures_gesture_tap
        GestureId.DOUBLE_TAP -> R.string.gestures_gesture_double_tap
        GestureId.TRIPLE_TAP -> R.string.gestures_gesture_triple_tap
        GestureId.HOLD_RELEASE -> R.string.gestures_gesture_hold_release
        GestureId.HOLD_LEFT -> R.string.gestures_gesture_hold_left
        GestureId.HOLD_RIGHT -> R.string.gestures_gesture_hold_right
        GestureId.HOLD_UP -> R.string.gestures_gesture_hold_up
        GestureId.HOLD_DOWN -> R.string.gestures_gesture_hold_down
        GestureId.SWIPE_UP -> R.string.gestures_gesture_swipe_up
        GestureId.SWIPE_DOWN -> R.string.gestures_gesture_swipe_down
        GestureId.SWIPE_LEFT -> R.string.gestures_gesture_swipe_left
        GestureId.SWIPE_RIGHT -> R.string.gestures_gesture_swipe_right
        GestureId.LONG_SWIPE_UP -> R.string.gestures_gesture_long_swipe_up
        GestureId.LONG_SWIPE_DOWN -> R.string.gestures_gesture_long_swipe_down
        GestureId.LONG_SWIPE_LEFT -> R.string.gestures_gesture_long_swipe_left
        GestureId.LONG_SWIPE_RIGHT -> R.string.gestures_gesture_long_swipe_right
    }
}

@StringRes
fun signalLabelRes(signal: GestureSignal): Int {
    return when (signal) {
        is GestureSignal.Recognized -> gestureLabelRes(signal.gesture)
        GestureSignal.HoldStarted -> R.string.gestures_trainer_hold_started
        GestureSignal.DragStart -> R.string.gestures_trainer_drag_started
        is GestureSignal.DragBy -> R.string.gestures_trainer_drag_by
        GestureSignal.DragEnd -> R.string.gestures_trainer_drag_ended
    }
}

@StringRes
fun modeLabelRes(mode: GestureMode): Int {
    return when (mode) {
        GestureMode.HUAWEI -> R.string.gestures_mode_value_huawei
        GestureMode.GESTURES -> R.string.gestures_mode_value_gestures
    }
}
