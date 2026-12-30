package ua.corvus.dock.feature.autohide

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.ActionAvailability
import ua.corvus.dock.gesture.GestureId

private data class LaunchableApp(
    val packageName: String,
    val label: String,
)

@Composable
fun AutoHideSettingsSection() {
    val context = LocalContext.current
    val repository = remember(context) {
        AutoHideSettingsRepository.get(context.applicationContext)
    }
    val settings by repository.settings.collectAsState(initial = AutoHideSettings())
    val scope = rememberCoroutineScope()
    val installedApps by produceState<List<LaunchableApp>>(
        initialValue = emptyList(),
        key1 = context,
    ) {
        value = withContext(Dispatchers.IO) {
            loadLaunchableApps(context)
        }
    }
    var query by remember { mutableStateOf("") }

    val update: ((AutoHideSettings) -> AutoHideSettings) -> Unit = { transform ->
        scope.launch {
            repository.update(transform)
        }
    }

    val fullscreenOptions = listOf(
        FullscreenPolicy.SHOW to stringResource(R.string.autohide_fullscreen_show),
        FullscreenPolicy.HALF_HIDE to stringResource(R.string.autohide_fullscreen_half_hide),
        FullscreenPolicy.HIDE to stringResource(R.string.autohide_fullscreen_hide),
    )
    val modeOptions = listOf(
        AppVisibilityMode.HIDE to stringResource(R.string.autohide_mode_hide),
        AppVisibilityMode.HALF_HIDE to stringResource(R.string.autohide_mode_half_hide),
        AppVisibilityMode.TRANSPARENT to stringResource(R.string.autohide_mode_transparent),
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.autohide_fullscreen_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        OptionSelector(
            options = fullscreenOptions,
            selected = settings.fullscreenPolicy,
            onSelect = { policy ->
                update { it.copy(fullscreenPolicy = policy) }
            },
        )
        ToggleRow(
            label = stringResource(R.string.autohide_landscape_title),
            checked = settings.hideInLandscape,
            onChange = { checked ->
                update { it.copy(hideInLandscape = checked) }
            },
        )
        ToggleRow(
            label = stringResource(R.string.autohide_lockscreen_title),
            checked = settings.hideOnLockScreen,
            onChange = { checked ->
                update { it.copy(hideOnLockScreen = checked) }
            },
        )
        ToggleRow(
            label = stringResource(R.string.autohide_home_title),
            checked = settings.hideOnHome,
            onChange = { checked ->
                update { it.copy(hideOnHome = checked) }
            },
        )

        Text(
            text = stringResource(R.string.autohide_selected_apps_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        val appLabels = remember(installedApps) {
            installedApps.associate { it.packageName to it.label }
        }
        val selectedProfiles = settings.profiles.values.sortedBy { profile ->
            (appLabels[profile.packageName] ?: profile.packageName).lowercase()
        }
        if (selectedProfiles.isEmpty()) {
            Text(
                text = stringResource(R.string.autohide_selected_apps_empty),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        for (profile in selectedProfiles) {
            key(profile.packageName) {
                AppProfileCard(
                    profile = profile,
                    label = appLabels[profile.packageName] ?: profile.packageName,
                    modeOptions = modeOptions,
                    onUpdate = { next ->
                        update { it.withProfile(next) }
                    },
                    onRemove = {
                        update { it.withoutProfile(profile.packageName) }
                    },
                )
            }
        }

        Text(
            text = stringResource(R.string.autohide_add_section_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.autohide_search_hint)) },
        )
        val trimmedQuery = query.trim()
        val available = installedApps.asSequence()
            .filter { app -> !settings.profiles.containsKey(app.packageName) }
            .filter { app ->
                trimmedQuery.isEmpty() ||
                    app.label.contains(trimmedQuery, ignoreCase = true) ||
                    app.packageName.contains(trimmedQuery, ignoreCase = true)
            }
            .take(30)
            .toList()
        if (available.isEmpty()) {
            Text(
                text = stringResource(R.string.autohide_no_matches),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        for (app in available) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedButton(
                    onClick = {
                        update {
                            it.withProfile(AppProfile(packageName = app.packageName))
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.autohide_add_button))
                }
            }
        }
    }
}

@Composable
private fun AppProfileCard(
    profile: AppProfile,
    label: String,
    modeOptions: List<Pair<AppVisibilityMode, String>>,
    onUpdate: (AppProfile) -> Unit,
    onRemove: () -> Unit,
) {
    var actionPickerGesture by remember { mutableStateOf<GestureId?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = profile.packageName,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text = stringResource(R.string.autohide_mode_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        OptionSelector(
            options = modeOptions,
            selected = profile.mode,
            onSelect = { mode ->
                onUpdate(profile.copy(mode = mode))
            },
        )
        if (profile.mode == AppVisibilityMode.TRANSPARENT) {
            Text(
                text = stringResource(
                    R.string.autohide_alpha_title,
                    (profile.alpha * 100f).roundToInt(),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Slider(
                value = profile.alpha,
                onValueChange = { value ->
                    onUpdate(profile.copy(alpha = value))
                },
                valueRange = AppProfile.MIN_ALPHA..AppProfile.MAX_ALPHA,
            )
        }

        Text(
            text = stringResource(R.string.autohide_gestures_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        for (gesture in GestureId.entries) {
            val override = profile.gestureOverrides[gesture]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = gestureLabel(gesture),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = { actionPickerGesture = gesture },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (override != null) {
                            stringResource(override.labelRes)
                        } else {
                            stringResource(R.string.autohide_gesture_default)
                        },
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onRemove,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.autohide_remove_button))
        }
    }

    val pickerGesture = actionPickerGesture
    if (pickerGesture != null) {
        AlertDialog(
            onDismissRequest = { actionPickerGesture = null },
            title = {
                Text(
                    stringResource(
                        R.string.autohide_action_picker_title,
                        gestureLabel(pickerGesture),
                    ),
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val current = profile.gestureOverrides[pickerGesture]
                    ProfileActionRow(
                        label = stringResource(R.string.autohide_gesture_default),
                        selected = current == null,
                        onClick = {
                            onUpdate(
                                profile.copy(
                                    gestureOverrides = profile.gestureOverrides - pickerGesture,
                                ),
                            )
                            actionPickerGesture = null
                        },
                    )
                    val splitScreenAvailable = ActionAvailability.splitScreen
                    val actions = remember(splitScreenAvailable) {
                        profileOverrideActions(splitScreenAvailable)
                    }
                    for (action in actions) {
                        ProfileActionRow(
                            label = stringResource(action.labelRes),
                            selected = current == action,
                            onClick = {
                                onUpdate(
                                    profile.copy(
                                        gestureOverrides = profile.gestureOverrides +
                                            (pickerGesture to action),
                                    ),
                                )
                                actionPickerGesture = null
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { actionPickerGesture = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.autohide_close_button))
                }
            },
        )
    }
}

@Composable
private fun ProfileActionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
    if (selected) {
        Button(onClick = onClick, modifier = modifier) {
            Text(label)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Text(label)
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
        )
    }
}

@Composable
private fun <T> OptionSelector(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((value, label) in options) {
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun gestureLabel(gesture: GestureId): String {
    return stringResource(
        when (gesture) {
            GestureId.TAP -> R.string.autohide_gesture_tap
            GestureId.DOUBLE_TAP -> R.string.autohide_gesture_double_tap
            GestureId.TRIPLE_TAP -> R.string.autohide_gesture_triple_tap
            GestureId.HOLD_RELEASE -> R.string.autohide_gesture_hold_release
            GestureId.HOLD_LEFT -> R.string.autohide_gesture_hold_left
            GestureId.HOLD_RIGHT -> R.string.autohide_gesture_hold_right
            GestureId.HOLD_UP -> R.string.autohide_gesture_hold_up
            GestureId.HOLD_DOWN -> R.string.autohide_gesture_hold_down
            GestureId.SWIPE_UP -> R.string.autohide_gesture_swipe_up
            GestureId.SWIPE_DOWN -> R.string.autohide_gesture_swipe_down
            GestureId.SWIPE_LEFT -> R.string.autohide_gesture_swipe_left
            GestureId.SWIPE_RIGHT -> R.string.autohide_gesture_swipe_right
            GestureId.LONG_SWIPE_UP -> R.string.autohide_gesture_long_swipe_up
            GestureId.LONG_SWIPE_DOWN -> R.string.autohide_gesture_long_swipe_down
            GestureId.LONG_SWIPE_LEFT -> R.string.autohide_gesture_long_swipe_left
            GestureId.LONG_SWIPE_RIGHT -> R.string.autohide_gesture_long_swipe_right
        },
    )
}

private fun loadLaunchableApps(context: Context): List<LaunchableApp> = try {
    val packageManager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    packageManager.queryIntentActivities(intent, 0)
        .mapNotNull { resolveInfo ->
            val packageName = resolveInfo.activityInfo?.packageName
                ?: return@mapNotNull null
            val label = resolveInfo.loadLabel(packageManager).toString()
                .takeIf { it.isNotBlank() }
                ?: packageName
            LaunchableApp(packageName = packageName, label = label)
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
} catch (throwable: Throwable) {
    emptyList()
}
