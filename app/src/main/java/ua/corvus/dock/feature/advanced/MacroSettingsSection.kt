package ua.corvus.dock.feature.advanced

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.ActionAvailability
import ua.corvus.dock.gesture.GestureId

@Composable
internal fun MacroSettingsSection(
    settings: AdvancedSettings,
    onUpdate: AdvancedUpdate,
) {
    var editingGesture by remember { mutableStateOf<GestureId?>(null) }

    Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (gesture in GestureId.entries) {
            val steps = settings.macros[gesture]
            val gestureTitle = stringResource(gestureLabelRes(gesture))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = gestureTitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (steps != null) {
                            stringResource(R.string.advanced_macro_row, gestureTitle, steps.size)
                        } else {
                            stringResource(R.string.advanced_macro_none)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { editingGesture = gesture },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (steps == null) {
                                R.string.advanced_macro_create
                            } else {
                                R.string.advanced_macro_edit
                            },
                        ),
                    )
                }
                if (steps != null) {
                    TextButton(
                        onClick = {
                            onUpdate { current ->
                                current.copy(macros = current.macros - gesture)
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.advanced_macro_delete))
                    }
                }
            }
        }
    }

    val activeGesture = editingGesture
    if (activeGesture != null) {
        val existing = settings.macros[activeGesture]
        MacroEditorDialog(
            gesture = activeGesture,
            initial = existing ?: MacroModel.defaultSteps(),
            canDelete = existing != null,
            onDismiss = { editingGesture = null },
            onDelete = {
                onUpdate { current ->
                    current.copy(macros = current.macros - activeGesture)
                }
                editingGesture = null
            },
            onSave = { steps ->
                onUpdate { current ->
                    current.copy(macros = current.macros + (activeGesture to steps))
                }
                editingGesture = null
            },
        )
    }
}

@Composable
private fun MacroEditorDialog(
    gesture: GestureId,
    initial: List<MacroStep>,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (List<MacroStep>) -> Unit,
) {
    var steps by remember(gesture, initial) {
        mutableStateOf(
            MacroModel.normalizeSteps(initial).ifEmpty { MacroModel.defaultSteps() },
        )
    }
    var pickIndex by remember { mutableStateOf<Int?>(null) }
    val gestureTitle = stringResource(gestureLabelRes(gesture))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.advanced_macro_title, gestureTitle))
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for ((index, step) in steps.withIndex()) {
                    val actionLabel = stringResource(step.action.labelRes)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.advanced_macro_step, index + 1, actionLabel),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { pickIndex = index },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.advanced_macro_change_action))
                            }
                            TextButton(
                                onClick = {
                                    if (steps.size > 1) {
                                        steps = steps.filterIndexed { stepIndex, _ ->
                                            stepIndex != index
                                        }
                                    }
                                },
                                enabled = steps.size > 1,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.advanced_macro_remove_step))
                            }
                        }
                        Text(
                            text = stringResource(R.string.advanced_macro_pause, step.pauseAfterMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = step.pauseAfterMs
                                .coerceIn(0L, MacroModel.MAX_PAUSE_MS)
                                .toFloat(),
                            onValueChange = { value ->
                                val pause = value.toLong().coerceIn(0L, MacroModel.MAX_PAUSE_MS)
                                steps = steps.mapIndexed { stepIndex, current ->
                                    if (stepIndex == index) {
                                        current.copy(pauseAfterMs = pause)
                                    } else {
                                        current
                                    }
                                }
                            },
                            valueRange = 0f..MacroModel.MAX_PAUSE_MS.toFloat(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (steps.size < MacroModel.MAX_STEPS) {
                    OutlinedButton(
                        onClick = {
                            steps = steps + MacroStep(
                                action = ActionId.HOME,
                                pauseAfterMs = MacroModel.DEFAULT_PAUSE_MS,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.advanced_macro_add_step))
                    }
                }
                if (!MacroModel.isValid(steps)) {
                    Text(
                        text = stringResource(R.string.advanced_macro_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(MacroModel.normalizeSteps(steps)) },
                enabled = MacroModel.isValid(steps),
            ) {
                Text(stringResource(R.string.advanced_macro_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canDelete) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.advanced_macro_delete))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.advanced_dialog_cancel))
                }
            }
        },
    )

    val index = pickIndex
    val step = index?.let { steps.getOrNull(it) }
    if (index != null && step != null) {
        ActionPickerDialog(
            stepIndex = index,
            current = step.action,
            onDismiss = { pickIndex = null },
            onPick = { action ->
                steps = steps.mapIndexed { stepIndex, current ->
                    if (stepIndex == index) current.copy(action = action) else current
                }
                pickIndex = null
            },
        )
    }
}

@Composable
private fun ActionPickerDialog(
    stepIndex: Int,
    current: ActionId,
    onDismiss: () -> Unit,
    onPick: (ActionId) -> Unit,
) {
    val splitScreenAvailable = ActionAvailability.splitScreen
    val actions = remember(splitScreenAvailable) {
        MacroModel.pickerActions(splitScreenAvailable)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.advanced_macro_pick_action, stepIndex + 1))
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                for (action in actions) {
                    TextButton(
                        onClick = { onPick(action) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(action.labelRes),
                            color = if (action == current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.advanced_dialog_cancel))
            }
        },
    )
}

internal fun gestureLabelRes(gesture: GestureId): Int = when (gesture) {
    GestureId.TAP -> R.string.advanced_gesture_tap
    GestureId.DOUBLE_TAP -> R.string.advanced_gesture_double_tap
    GestureId.TRIPLE_TAP -> R.string.advanced_gesture_triple_tap
    GestureId.HOLD_RELEASE -> R.string.advanced_gesture_hold_release
    GestureId.HOLD_LEFT -> R.string.advanced_gesture_hold_left
    GestureId.HOLD_RIGHT -> R.string.advanced_gesture_hold_right
    GestureId.HOLD_UP -> R.string.advanced_gesture_hold_up
    GestureId.HOLD_DOWN -> R.string.advanced_gesture_hold_down
    GestureId.SWIPE_UP -> R.string.advanced_gesture_swipe_up
    GestureId.SWIPE_DOWN -> R.string.advanced_gesture_swipe_down
    GestureId.SWIPE_LEFT -> R.string.advanced_gesture_swipe_left
    GestureId.SWIPE_RIGHT -> R.string.advanced_gesture_swipe_right
    GestureId.LONG_SWIPE_UP -> R.string.advanced_gesture_long_swipe_up
    GestureId.LONG_SWIPE_DOWN -> R.string.advanced_gesture_long_swipe_down
    GestureId.LONG_SWIPE_LEFT -> R.string.advanced_gesture_long_swipe_left
    GestureId.LONG_SWIPE_RIGHT -> R.string.advanced_gesture_long_swipe_right
}
