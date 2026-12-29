package ua.corvus.dock.feature.menu

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository

private const val MENU_FEATURE_ID = "m10-menu"
private val SLOT_ROW_HEIGHT = 64.dp

@Composable
fun MenuSettingsContent() {
    val context = LocalContext.current
    val repository = remember(context) {
        MenuSettingsRepository.get(context.applicationContext)
    }
    val dockRepository = remember(context) {
        DockSettingsRepository.get(context.applicationContext)
    }
    val stored by repository.config.collectAsState(initial = MenuConfig())
    val dockSettings by dockRepository.settings.collectAsState(initial = DockSettings())
    val scope = rememberCoroutineScope()
    val latestStored = rememberUpdatedState(stored)

    var pending by remember { mutableStateOf<MenuConfig?>(null) }
    val config = pending ?: stored

    LaunchedEffect(stored) {
        if (pending != null && stored == pending) pending = null
    }

    var pickerOpen by remember { mutableStateOf(false) }
    var pickerIndex by remember { mutableStateOf<Int?>(null) }
    var appPickerOpen by remember { mutableStateOf(false) }
    var shortcutPickerOpen by remember { mutableStateOf(false) }
    var gesturePicker by remember { mutableStateOf<GestureId?>(null) }
    var draggingAction by remember { mutableStateOf<ActionId?>(null) }

    val rowHeightPx = with(LocalDensity.current) { SLOT_ROW_HEIGHT.toPx() }
    val splitScreenAvailable = MenuRuntimeState.splitScreenAvailable

    fun persist(next: MenuConfig) {
        val normalized = next.normalized()
        pending = normalized
        scope.launch {
            try {
                repository.save(normalized)
            } catch (throwable: Throwable) {
                LocalLog.error(MENU_FEATURE_ID, "saveMenuConfig", throwable)
            }
        }
    }

    fun chooseAction(action: ActionId) {
        if (action == ActionId.BRIGHTNESS || action == ActionId.ROTATION) {
            requestWriteSettings(context)
        }
        val index = pickerIndex
        val nextSlots = if (index != null) {
            MenuSlots.replaceAt(config.slots, index, action)
        } else {
            MenuSlots.add(config.slots, action)
        }
        persist(config.copy(slots = nextSlots))
        pickerOpen = false
        pickerIndex = null
    }

    fun assignGesture(gesture: GestureId, action: ActionId) {
        if (action == ActionId.BRIGHTNESS || action == ActionId.ROTATION) {
            requestWriteSettings(context)
        }
        gesturePicker = null
        scope.launch {
            try {
                dockRepository.setGestureAction(gesture, action)
            } catch (throwable: Throwable) {
                LocalLog.error(MENU_FEATURE_ID, "setGestureAction", throwable)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.menu_slots_title, config.slots.size),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.menu_slots_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        for ((index, action) in config.slots.withIndex()) {
            key(action) {
                Surface(
                    color = if (draggingAction == action) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(SLOT_ROW_HEIGHT),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .pointerInput(action) {
                                    var startIndex = 0
                                    var offsetY = 0f
                                    detectDragGestures(
                                        onDragStart = {
                                            val current = pending ?: latestStored.value
                                            startIndex = current.slots.indexOf(action)
                                                .coerceAtLeast(0)
                                            offsetY = 0f
                                            draggingAction = action
                                            if (pending == null) pending = current
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            offsetY += dragAmount.y
                                            val current = pending ?: latestStored.value
                                            val currentIndex = current.slots.indexOf(action)
                                            if (currentIndex >= 0) {
                                                val desired = (
                                                    startIndex +
                                                        (offsetY / rowHeightPx).roundToInt()
                                                    ).coerceIn(0, current.slots.lastIndex)
                                                if (desired != currentIndex) {
                                                    pending = current.copy(
                                                        slots = MenuSlots.move(
                                                            current.slots,
                                                            currentIndex,
                                                            desired,
                                                        ),
                                                    ).normalized()
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            draggingAction = null
                                            persist(pending ?: latestStored.value)
                                        },
                                        onDragCancel = {
                                            draggingAction = null
                                            persist(pending ?: latestStored.value)
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.menu_slot_drag),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = stringResource(action.labelRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable {
                                    pickerIndex = index
                                    pickerOpen = true
                                }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                        )
                        TextButton(
                            onClick = {
                                persist(
                                    config.copy(
                                        slots = MenuSlots.removeAt(config.slots, index),
                                    ),
                                )
                            },
                            enabled = config.slots.size > MenuSlots.MIN,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.menu_slot_remove))
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                pickerIndex = null
                pickerOpen = true
            },
            enabled = config.slots.size < MenuSlots.MAX,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.menu_add_slot))
        }

        Text(
            text = stringResource(R.string.menu_app_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = config.launchPackage.ifBlank {
                stringResource(R.string.menu_app_not_selected)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { appPickerOpen = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.menu_app_pick))
        }

        Text(
            text = stringResource(R.string.menu_shortcut_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = if (config.shortcutPackage.isBlank()) {
                stringResource(R.string.menu_shortcut_not_selected)
            } else {
                "${config.shortcutPackage}/${config.shortcutActivity}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { shortcutPickerOpen = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.menu_shortcut_pick))
        }

        Text(
            text = stringResource(R.string.menu_gestures_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.menu_gestures_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for (gesture in MenuGestureTargets.ASSIGNABLE) {
            val currentAction = dockSettings.actions[gesture]
                ?: DefaultGestureActions.actionFor(gesture)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { gesturePicker = gesture }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.menu_gesture_row_format,
                            stringResource(gestureLabelRes(gesture)),
                            stringResource(currentAction.labelRes),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    if (pickerOpen) {
        ActionPickerDialog(
            slots = config.slots,
            replacingIndex = pickerIndex,
            splitScreenAvailable = splitScreenAvailable,
            onDismiss = {
                pickerOpen = false
                pickerIndex = null
            },
            onChoose = { action -> chooseAction(action) },
        )
    }

    if (appPickerOpen) {
        TargetPickerDialog(
            title = stringResource(R.string.menu_app_title),
            distinctPackages = true,
            onDismiss = { appPickerOpen = false },
            onChoose = { target ->
                persist(config.copy(launchPackage = target.packageName))
                appPickerOpen = false
            },
        )
    }

    if (shortcutPickerOpen) {
        TargetPickerDialog(
            title = stringResource(R.string.menu_shortcut_title),
            distinctPackages = false,
            onDismiss = { shortcutPickerOpen = false },
            onChoose = { target ->
                persist(
                    config.copy(
                        shortcutPackage = target.packageName,
                        shortcutActivity = target.activityName,
                    ),
                )
                shortcutPickerOpen = false
            },
        )
    }

    val selectedGesture = gesturePicker
    if (selectedGesture != null) {
        val currentAction = dockSettings.actions[selectedGesture]
            ?: DefaultGestureActions.actionFor(selectedGesture)
        GestureActionPickerDialog(
            gesture = selectedGesture,
            currentAction = currentAction,
            splitScreenAvailable = splitScreenAvailable,
            onDismiss = { gesturePicker = null },
            onChoose = { action -> assignGesture(selectedGesture, action) },
        )
    }
}

@Composable
private fun ActionPickerDialog(
    slots: List<ActionId>,
    replacingIndex: Int?,
    splitScreenAvailable: Boolean,
    onDismiss: () -> Unit,
    onChoose: (ActionId) -> Unit,
) {
    val choices = remember(slots, replacingIndex, splitScreenAvailable) {
        MenuActionPolicy.assignableActions(splitScreenAvailable)
            .filter { action ->
                action !in slots ||
                    (replacingIndex != null && slots.getOrNull(replacingIndex) == action)
            }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_action_picker_title)) },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.menu_cancel))
            }
        },
        text = {
            if (choices.isEmpty()) {
                Text(stringResource(R.string.menu_no_actions))
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(choices) { action ->
                        TextButton(
                            onClick = { onChoose(action) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = stringResource(action.labelRes),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun GestureActionPickerDialog(
    gesture: GestureId,
    currentAction: ActionId,
    splitScreenAvailable: Boolean,
    onDismiss: () -> Unit,
    onChoose: (ActionId) -> Unit,
) {
    val choices = remember(splitScreenAvailable) {
        MenuActionPolicy.gestureActions(splitScreenAvailable)
    }
    val gestureLabel = stringResource(gestureLabelRes(gesture))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_gesture_action_title, gestureLabel)) },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.menu_cancel))
            }
        },
        text = {
            Column {
                for (action in choices) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onChoose(action) }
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
        },
    )
}

@Composable
private fun TargetPickerDialog(
    title: String,
    distinctPackages: Boolean,
    onDismiss: () -> Unit,
    onChoose: (LaunchTarget) -> Unit,
) {
    val context = LocalContext.current
    val targets = remember(distinctPackages) {
        val all = MenuTargets.launchableActivities(context)
        if (distinctPackages) all.distinctBy { it.packageName } else all
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.menu_cancel))
            }
        },
        text = {
            if (targets.isEmpty()) {
                Text(stringResource(R.string.menu_no_apps))
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(targets, key = { it.packageName + "/" + it.activityName }) { target ->
                        TextButton(
                            onClick = { onChoose(target) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(target.label)
                                Text(
                                    text = target.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

private fun gestureLabelRes(gesture: GestureId): Int = when (gesture) {
    GestureId.TAP -> R.string.menu_gesture_tap
    GestureId.DOUBLE_TAP -> R.string.menu_gesture_double_tap
    GestureId.HOLD_RELEASE -> R.string.menu_gesture_hold_release
    GestureId.HOLD_LEFT -> R.string.menu_gesture_hold_left
    GestureId.HOLD_RIGHT -> R.string.menu_gesture_hold_right
    GestureId.HOLD_UP -> R.string.menu_gesture_hold_up
    GestureId.HOLD_DOWN -> R.string.menu_gesture_hold_down
    else -> R.string.menu_gesture_tap
}

private fun requestWriteSettings(context: Context) {
    if (MenuTargets.canWriteSettings(context)) return
    try {
        val intent = MenuTargets.writeSettingsIntent(context)
        if (context !is android.app.Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        Toast.makeText(
            context,
            context.getString(R.string.menu_permission_write_settings_toast),
            Toast.LENGTH_LONG,
        ).show()
    } catch (throwable: Throwable) {
        LocalLog.error(MENU_FEATURE_ID, "openWriteSettings", throwable)
        try {
            val fallback = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
            if (context !is android.app.Activity) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallback)
        } catch (fallbackError: Throwable) {
            LocalLog.error(MENU_FEATURE_ID, "openWriteSettingsFallback", fallbackError)
            Toast.makeText(
                context,
                context.getString(R.string.menu_toast_write_settings_needed),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}
