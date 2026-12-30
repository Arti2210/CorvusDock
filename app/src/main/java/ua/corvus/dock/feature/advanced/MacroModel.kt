package ua.corvus.dock.feature.advanced

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.actions.ActionRegistry
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.HoldDirection

data class MacroStep(
    val action: ActionId,
    val pauseAfterMs: Long = MacroModel.DEFAULT_PAUSE_MS,
)

data class MacroInvocation(
    val action: ActionId,
    val delayMs: Long,
)

object MacroModel {
    const val MIN_STEPS = 2
    const val MAX_STEPS = 5
    const val DEFAULT_PAUSE_MS = 150L
    const val MIN_PAUSE_MS = 0L
    const val MAX_PAUSE_MS = 5000L

    fun normalizeStep(step: MacroStep): MacroStep? {
        if (step.action == ActionId.NOTHING) return null
        return MacroStep(
            action = step.action,
            pauseAfterMs = step.pauseAfterMs.coerceIn(MIN_PAUSE_MS, MAX_PAUSE_MS),
        )
    }

    fun normalizeSteps(steps: List<MacroStep>): List<MacroStep> {
        val result = ArrayList<MacroStep>()
        for (step in steps) {
            val normalized = normalizeStep(step) ?: continue
            result += normalized
            if (result.size >= MAX_STEPS) break
        }
        return result
    }

    fun isValid(steps: List<MacroStep>): Boolean {
        val normalized = normalizeSteps(steps)
        return normalized.size == steps.size && normalized.size in MIN_STEPS..MAX_STEPS
    }

    fun pickerActions(splitScreenAvailable: Boolean): List<ActionId> {
        return ActionId.entries.filter { action ->
            action != ActionId.NOTHING &&
                (action != ActionId.SPLIT_SCREEN || splitScreenAvailable)
        }
    }

    fun defaultSteps(): List<MacroStep> {
        return listOf(
            MacroStep(action = ActionId.BACK, pauseAfterMs = DEFAULT_PAUSE_MS),
            MacroStep(action = ActionId.HOME, pauseAfterMs = 0L),
        )
    }

    fun compile(steps: List<MacroStep>): List<MacroInvocation> {
        val normalized = normalizeSteps(steps)
        if (normalized.size !in MIN_STEPS..MAX_STEPS) return emptyList()
        val result = ArrayList<MacroInvocation>(normalized.size)
        var delay = 0L
        for (step in normalized) {
            result += MacroInvocation(action = step.action, delayMs = delay)
            delay += step.pauseAfterMs
        }
        return result
    }

    fun encodeSteps(steps: List<MacroStep>): String {
        return normalizeSteps(steps).joinToString(",") { step ->
            "${step.action.id}:${step.pauseAfterMs}"
        }
    }

    fun decodeSteps(raw: String?): List<MacroStep> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        val result = ArrayList<MacroStep>()
        for (part in text.split(',')) {
            val pieces = part.trim().split(':', limit = 2)
            val action = ActionRegistry.byId(pieces.getOrNull(0)?.trim()) ?: continue
            if (action == ActionId.NOTHING) continue
            val pause = pieces.getOrNull(1)?.trim()?.toLongOrNull() ?: DEFAULT_PAUSE_MS
            val normalized = normalizeStep(MacroStep(action, pause)) ?: continue
            result += normalized
            if (result.size >= MAX_STEPS) break
        }
        return result
    }

    fun gestureIdFor(event: GestureEvent): GestureId? {
        return when (event) {
            GestureEvent.Tap -> GestureId.TAP
            GestureEvent.HoldRelease -> GestureId.HOLD_RELEASE
            is GestureEvent.HoldSwipe -> when (event.direction) {
                HoldDirection.LEFT -> GestureId.HOLD_LEFT
                HoldDirection.RIGHT -> GestureId.HOLD_RIGHT
                HoldDirection.UP -> GestureId.HOLD_UP
                HoldDirection.DOWN -> GestureId.HOLD_DOWN
            }

            is GestureEvent.Recognized -> event.gesture

            GestureEvent.HoldStarted,
            GestureEvent.DragStart,
            is GestureEvent.DragBy,
            GestureEvent.DragEnd -> null
        }
    }
}
