package ua.corvus.dock.feature.actions

import ua.corvus.dock.gesture.GestureId

class DoubleTapPlanner(
    val windowMs: Long = GestureMappings.DOUBLE_TAP_WINDOW_MS,
) {
    data class Decision(
        val emit: GestureId? = null,
        val schedulePending: Boolean = false,
        val cancelPending: Boolean = false,
    )

    private var firstTapAt: Long? = null

    fun onTap(nowMs: Long, doubleTapEnabled: Boolean): Decision {
        if (!doubleTapEnabled) {
            firstTapAt = null
            return Decision(emit = GestureId.TAP, cancelPending = true)
        }
        val pending = firstTapAt
        if (pending == null) {
            firstTapAt = nowMs
            return Decision(schedulePending = true)
        }
        return if (nowMs - pending <= windowMs) {
            firstTapAt = null
            Decision(
                emit = GestureId.DOUBLE_TAP,
                cancelPending = true,
            )
        } else {
            firstTapAt = nowMs
            Decision(
                emit = GestureId.TAP,
                schedulePending = true,
                cancelPending = true,
            )
        }
    }

    fun onTimeout(): GestureId? {
        if (firstTapAt == null) return null
        firstTapAt = null
        return GestureId.TAP
    }

    fun onOtherGesture(): GestureId? {
        if (firstTapAt == null) return null
        firstTapAt = null
        return GestureId.TAP
    }

    fun cancel() {
        firstTapAt = null
    }

    fun hasPending(): Boolean = firstTapAt != null
}
