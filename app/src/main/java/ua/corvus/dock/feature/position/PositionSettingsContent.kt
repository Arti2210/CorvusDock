package ua.corvus.dock.feature.position

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import kotlin.math.roundToLong
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge
import ua.corvus.dock.settings.DockSettingsRepository
import ua.corvus.dock.settings.PositionSettings

private const val FEATURE_ID = "position"

@Composable
fun PositionSettingsContent() {
    val context = LocalContext.current
    val behaviorRepository = remember(context) {
        PositionBehaviorRepository.get(context.applicationContext)
    }
    val coreRepository = remember(context) {
        DockSettingsRepository.get(context.applicationContext)
    }
    val savedBehavior by behaviorRepository.settings.collectAsState(
        initial = PositionBehaviorSettings(),
    )
    val scope = rememberCoroutineScope()

    var draft by remember { mutableStateOf(savedBehavior) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(savedBehavior) {
        if (!dragging) {
            draft = savedBehavior
        }
    }

    fun persist(next: PositionBehaviorSettings) {
        val normalized = next.normalized()
        draft = normalized
        scope.launch {
            try {
                behaviorRepository.save(normalized)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "save", throwable)
            }
        }
    }

    fun returnToCenter() {
        val centered = DockAnchor(edge = DockEdge.FREE, fraction = 0f)
        val position = PositionSettings(portrait = centered, landscape = centered)
        persist(
            draft.copy(
                freePortrait = FreePosition(0.5f, 0.5f),
                freeLandscape = FreePosition(0.5f, 0.5f),
            ),
        )
        scope.launch {
            try {
                coreRepository.setPosition(position)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "returnToCenter", throwable)
            }
        }
    }

    fun showDock() {
        sendShowDock(context)
    }

    fun resetAll() {
        persist(PositionBehaviorSettings())
        scope.launch {
            try {
                coreRepository.setPosition(PositionSettings())
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "resetPosition", throwable)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.position_snap_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SnapChoice(
                label = stringResource(R.string.position_snap_left_right),
                selected = draft.snapMode == SnapMode.LEFT_RIGHT,
                onClick = { persist(draft.copy(snapMode = SnapMode.LEFT_RIGHT)) },
                modifier = Modifier.weight(1f),
            )
            SnapChoice(
                label = stringResource(R.string.position_snap_four_edges),
                selected = draft.snapMode == SnapMode.FOUR_EDGES,
                onClick = { persist(draft.copy(snapMode = SnapMode.FOUR_EDGES)) },
                modifier = Modifier.weight(1f),
            )
            SnapChoice(
                label = stringResource(R.string.position_snap_free),
                selected = draft.snapMode == SnapMode.FREE,
                onClick = { persist(draft.copy(snapMode = SnapMode.FREE)) },
                modifier = Modifier.weight(1f),
            )
        }

        LabeledSlider(
            label = stringResource(R.string.position_edge_inset_label),
            valueText = stringResource(
                R.string.position_edge_inset_value,
                draft.edgeInsetDp,
            ),
            value = draft.edgeInsetDp,
            valueRange = PositionBehaviorSettings.MIN_EDGE_INSET_DP..
                PositionBehaviorSettings.MAX_EDGE_INSET_DP,
            onValueChange = {
                dragging = true
                persist(draft.copy(edgeInsetDp = it))
            },
            onValueChangeFinished = { dragging = false },
        )
        LabeledSlider(
            label = stringResource(R.string.position_idle_opacity_label),
            valueText = stringResource(
                R.string.position_idle_opacity_value,
                draft.idleOpacity,
            ),
            value = draft.idleOpacity,
            valueRange = PositionBehaviorSettings.MIN_OPACITY..
                PositionBehaviorSettings.MAX_OPACITY,
            onValueChange = {
                dragging = true
                persist(draft.copy(idleOpacity = it))
            },
            onValueChangeFinished = { dragging = false },
        )
        LabeledSlider(
            label = stringResource(R.string.position_active_opacity_label),
            valueText = stringResource(
                R.string.position_active_opacity_value,
                draft.activeOpacity,
            ),
            value = draft.activeOpacity,
            valueRange = PositionBehaviorSettings.MIN_OPACITY..
                PositionBehaviorSettings.MAX_OPACITY,
            onValueChange = {
                dragging = true
                persist(draft.copy(activeOpacity = it))
            },
            onValueChangeFinished = { dragging = false },
        )
        LabeledSlider(
            label = stringResource(R.string.position_fade_delay_label),
            valueText = stringResource(
                R.string.position_fade_delay_value,
                draft.fadeDelayMs / 1000f,
            ),
            value = draft.fadeDelayMs / 1000f,
            valueRange = PositionBehaviorSettings.MIN_FADE_DELAY_MS / 1000f..
                PositionBehaviorSettings.MAX_FADE_DELAY_MS / 1000f,
            onValueChange = {
                dragging = true
                persist(draft.copy(fadeDelayMs = (it * 1000f).roundToLong()))
            },
            onValueChangeFinished = { dragging = false },
        )

        SwitchRow(
            label = stringResource(R.string.position_half_hide_switch),
            hint = stringResource(R.string.position_half_hide_hint),
            checked = draft.halfHideEnabled,
            onCheckedChange = { persist(draft.copy(halfHideEnabled = it)) },
        )
        if (draft.halfHideEnabled) {
            LabeledSlider(
                label = stringResource(R.string.position_half_hide_delay_label),
                valueText = stringResource(
                    R.string.position_half_hide_delay_value,
                    draft.halfHideDelayMs / 1000f,
                ),
                value = draft.halfHideDelayMs / 1000f,
                valueRange = PositionBehaviorSettings.MIN_HALF_HIDE_DELAY_MS / 1000f..
                    PositionBehaviorSettings.MAX_HALF_HIDE_DELAY_MS / 1000f,
                onValueChange = {
                    dragging = true
                    persist(draft.copy(halfHideDelayMs = (it * 1000f).roundToLong()))
                },
                onValueChangeFinished = { dragging = false },
            )
        }

        SwitchRow(
            label = stringResource(R.string.position_avoid_keyboard_switch),
            hint = null,
            checked = draft.avoidKeyboard,
            onCheckedChange = { persist(draft.copy(avoidKeyboard = it)) },
        )
        SwitchRow(
            label = stringResource(R.string.position_lock_switch),
            hint = stringResource(R.string.position_lock_hint),
            checked = draft.positionLocked,
            onCheckedChange = { persist(draft.copy(positionLocked = it)) },
        )
        SwitchRow(
            label = stringResource(R.string.position_drag_hide_switch),
            hint = stringResource(R.string.position_drag_hide_hint),
            checked = draft.dragHideEnabled,
            onCheckedChange = { persist(draft.copy(dragHideEnabled = it)) },
        )
        SwitchRow(
            label = stringResource(R.string.position_burn_in_switch),
            hint = stringResource(R.string.position_burn_in_hint),
            checked = draft.burnInProtection,
            onCheckedChange = { persist(draft.copy(burnInProtection = it)) },
        )

        OutlinedButton(
            onClick = { returnToCenter() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.position_center_button))
        }
        OutlinedButton(
            onClick = { showDock() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.position_show_button))
        }
        Text(
            text = stringResource(R.string.position_show_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        OutlinedButton(
            onClick = { resetAll() },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.position_reset_button))
        }
    }
}

private fun sendShowDock(context: Context) {
    try {
        val intent = Intent(PositionFeature.ACTION_SHOW_DOCK)
            .setPackage(context.packageName)
        context.sendBroadcast(intent)
    } catch (throwable: Throwable) {
        LocalLog.error(FEATURE_ID, "showDock", throwable)
    }
}

@Composable
private fun SnapChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
        ) {
            Text(label)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
        ) {
            Text(label)
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    hint: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
