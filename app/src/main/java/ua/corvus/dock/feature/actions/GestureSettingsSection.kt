package ua.corvus.dock.feature.actions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionGroup
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.ActionAvailability
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository

@Composable
fun GestureSettingsSection() {
    val context = LocalContext.current
    val repository = remember(context) {
        DockSettingsRepository.get(context.applicationContext)
    }
    val settings by repository.settings.collectAsState(initial = DockSettings())
    val scope = rememberCoroutineScope()
    val splitScreenAvailable = ActionAvailability.splitScreen
    var dialogGesture by remember { mutableStateOf<GestureId?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (gesture in ActionCatalog.assignableGestures) {
            val action = settings.actions[gesture] ?: DefaultGestureActions.actionFor(gesture)
            val gestureLabel = stringResource(gestureLabelRes(gesture))
            val actionLabel = stringResource(action.labelRes)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { dialogGesture = gesture }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.gesture_row_format,
                        gestureLabel,
                        actionLabel,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.gesture_drag_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.gesture_drag_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        OutlinedButton(
            onClick = {
                scope.launch {
                    repository.save(
                        settings.copy(actions = DefaultGestureActions.map()),
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.gesture_reset_defaults))
        }
    }

    val selectedGesture = dialogGesture
    if (selectedGesture != null) {
        ActionPickerDialog(
            gesture = selectedGesture,
            currentAction = settings.actions[selectedGesture]
                ?: DefaultGestureActions.actionFor(selectedGesture),
            splitScreenAvailable = splitScreenAvailable,
            onDismiss = { dialogGesture = null },
            onSelect = { action ->
                dialogGesture = null
                scope.launch {
                    repository.setGestureAction(selectedGesture, action)
                }
            },
        )
    }
}

@Composable
private fun ActionPickerDialog(
    gesture: GestureId,
    currentAction: ActionId,
    splitScreenAvailable: Boolean,
    onDismiss: () -> Unit,
    onSelect: (ActionId) -> Unit,
) {
    val grouped = ActionCatalog.groupedVisible(splitScreenAvailable)
    val gestureLabel = stringResource(gestureLabelRes(gesture))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.action_dialog_title, gestureLabel))
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                for ((group, actions) in grouped) {
                    Text(
                        text = stringResource(groupLabelRes(group)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    for (action in actions) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onSelect(action) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = currentAction == action,
                                onClick = null,
                            )
                            Text(
                                text = stringResource(action.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun gestureLabelRes(gesture: GestureId): Int = when (gesture) {
    GestureId.TAP -> R.string.gesture_tap
    GestureId.DOUBLE_TAP -> R.string.gesture_double_tap
    GestureId.TRIPLE_TAP -> R.string.gesture_triple_tap
    GestureId.HOLD_RELEASE -> R.string.gesture_hold_release
    GestureId.HOLD_LEFT -> R.string.gesture_hold_left
    GestureId.HOLD_RIGHT -> R.string.gesture_hold_right
    GestureId.HOLD_UP -> R.string.gesture_hold_up
    GestureId.HOLD_DOWN -> R.string.gesture_hold_down
    GestureId.SWIPE_UP -> R.string.gesture_swipe_up
    GestureId.SWIPE_DOWN -> R.string.gesture_swipe_down
    GestureId.SWIPE_LEFT -> R.string.gesture_swipe_left
    GestureId.SWIPE_RIGHT -> R.string.gesture_swipe_right
    GestureId.LONG_SWIPE_UP -> R.string.gesture_long_swipe_up
    GestureId.LONG_SWIPE_DOWN -> R.string.gesture_long_swipe_down
    GestureId.LONG_SWIPE_LEFT -> R.string.gesture_long_swipe_left
    GestureId.LONG_SWIPE_RIGHT -> R.string.gesture_long_swipe_right
}

private fun groupLabelRes(group: ActionGroup): Int = when (group) {
    ActionGroup.NAVIGATION -> R.string.actions_group_navigation
    ActionGroup.SYSTEM -> R.string.actions_group_system
    ActionGroup.MEDIA -> R.string.actions_group_media
    ActionGroup.OTHER -> R.string.actions_group_other
}
