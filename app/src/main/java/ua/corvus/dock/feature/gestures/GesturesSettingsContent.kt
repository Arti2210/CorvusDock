package ua.corvus.dock.feature.gestures

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureMode
import ua.corvus.dock.gesture.GesturePreferences
import ua.corvus.dock.gesture.GestureTimings
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository

private const val FEATURE_ID = "gestures"

@Composable
fun GesturesSettingsContent() {
    val context = LocalContext.current
    val repository = remember(context) {
        DockSettingsRepository.get(context.applicationContext)
    }
    val settings by repository.settings.collectAsState(initial = DockSettings())
    val scope = rememberCoroutineScope()

    val savedPreferences = settings.gestures
    var draft by remember { mutableStateOf(savedPreferences) }
    var dragging by remember { mutableStateOf(false) }
    var lastSignal by remember { mutableStateOf<GestureSignal?>(null) }

    LaunchedEffect(savedPreferences) {
        if (!dragging) {
            draft = savedPreferences
        }
    }

    fun persistPreferences(next: GesturePreferences) {
        val normalized = next.normalized()
        draft = normalized
        scope.launch {
            try {
                repository.setGestureSettings(normalized)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "savePreferences", throwable)
            }
        }
    }

    fun saveActions(actions: Map<GestureId, ActionId>) {
        scope.launch {
            try {
                repository.setGestureActions(actions)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "saveActions", throwable)
            }
        }
    }

    val modeDescription = stringResource(R.string.gestures_mode_switch_description)
    val timings = draft.timings
    val density = context.resources.displayMetrics.density

    val recognizer = remember(draft, settings.actions, density) {
        GestureRecognizer(
            timings = draft.timings,
            mode = draft.mode,
            density = density,
            actionFor = { gesture ->
                GestureActionRouter.actionFor(gesture, settings.actions)
            },
        )
    }

    LaunchedEffect(recognizer) {
        lastSignal = null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.gestures_mode_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.gestures_mode_current,
                        stringResource(modeLabelRes(draft.mode)),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Switch(
                checked = draft.mode == GestureMode.GESTURES,
                onCheckedChange = { gesturesEnabled ->
                    val nextMode = if (gesturesEnabled) {
                        GestureMode.GESTURES
                    } else {
                        GestureMode.HUAWEI
                    }
                    persistPreferences(draft.copy(mode = nextMode))
                },
                modifier = Modifier.semantics { contentDescription = modeDescription },
            )
        }

        Text(
            text = stringResource(
                if (draft.mode == GestureMode.HUAWEI) {
                    R.string.gestures_mode_hint_huawei
                } else {
                    R.string.gestures_mode_hint_gestures
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(
            onClick = { saveActions(GesturePresets.huawei()) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.gestures_preset_huawei))
        }

        OutlinedButton(
            onClick = { saveActions(GesturePresets.standard()) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.gestures_preset_standard))
        }

        Text(
            text = stringResource(R.string.gestures_timings_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        TimingSlider(
            label = stringResource(R.string.gestures_slop_label),
            valueText = stringResource(R.string.gestures_slop_value, timings.slopDp),
            value = timings.slopDp,
            range = GestureTimings.SLOP_MIN_DP..GestureTimings.SLOP_MAX_DP,
            onValueChange = { value ->
                dragging = true
                draft = draft.copy(
                    timings = draft.timings.copy(
                        slopDp = value.coerceIn(
                            GestureTimings.SLOP_MIN_DP,
                            GestureTimings.SLOP_MAX_DP,
                        ),
                    ),
                )
            },
            onValueChangeFinished = {
                dragging = false
                persistPreferences(draft)
            },
        )

        TimingSlider(
            label = stringResource(R.string.gestures_hold_label),
            valueText = stringResource(R.string.gestures_hold_value, timings.holdMs),
            value = timings.holdMs.toFloat(),
            range = GestureTimings.HOLD_MIN_MS.toFloat()..GestureTimings.HOLD_MAX_MS.toFloat(),
            onValueChange = { value ->
                dragging = true
                draft = draft.copy(
                    timings = draft.timings.copy(
                        holdMs = value.roundToInt().coerceIn(
                            GestureTimings.HOLD_MIN_MS,
                            GestureTimings.HOLD_MAX_MS,
                        ),
                    ),
                )
            },
            onValueChangeFinished = {
                dragging = false
                persistPreferences(draft)
            },
        )

        TimingSlider(
            label = stringResource(R.string.gestures_double_tap_label),
            valueText = stringResource(R.string.gestures_double_tap_value, timings.doubleTapMs),
            value = timings.doubleTapMs.toFloat(),
            range = GestureTimings.DOUBLE_TAP_MIN_MS.toFloat()..GestureTimings.DOUBLE_TAP_MAX_MS.toFloat(),
            onValueChange = { value ->
                dragging = true
                draft = draft.copy(
                    timings = draft.timings.copy(
                        doubleTapMs = value.roundToInt().coerceIn(
                            GestureTimings.DOUBLE_TAP_MIN_MS,
                            GestureTimings.DOUBLE_TAP_MAX_MS,
                        ),
                    ),
                )
            },
            onValueChangeFinished = {
                dragging = false
                persistPreferences(draft)
            },
        )

        TimingSlider(
            label = stringResource(R.string.gestures_flick_label),
            valueText = stringResource(R.string.gestures_flick_value, timings.flickSensitivity),
            value = timings.flickSensitivity,
            range = GestureTimings.FLICK_SENSITIVITY_MIN..GestureTimings.FLICK_SENSITIVITY_MAX,
            onValueChange = { value ->
                dragging = true
                draft = draft.copy(
                    timings = draft.timings.copy(
                        flickSensitivity = value.coerceIn(
                            GestureTimings.FLICK_SENSITIVITY_MIN,
                            GestureTimings.FLICK_SENSITIVITY_MAX,
                        ),
                    ),
                )
            },
            onValueChangeFinished = {
                dragging = false
                persistPreferences(draft)
            },
        )

        TimingSlider(
            label = stringResource(R.string.gestures_long_swipe_label),
            valueText = stringResource(R.string.gestures_long_swipe_value, timings.longSwipeFactor),
            value = timings.longSwipeFactor,
            range = GestureTimings.LONG_SWIPE_FACTOR_MIN..GestureTimings.LONG_SWIPE_FACTOR_MAX,
            onValueChange = { value ->
                dragging = true
                draft = draft.copy(
                    timings = draft.timings.copy(
                        longSwipeFactor = value.coerceIn(
                            GestureTimings.LONG_SWIPE_FACTOR_MIN,
                            GestureTimings.LONG_SWIPE_FACTOR_MAX,
                        ),
                    ),
                )
            },
            onValueChangeFinished = {
                dragging = false
                persistPreferences(draft)
            },
        )

        Text(
            text = stringResource(R.string.gestures_trainer_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.gestures_trainer_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    GestureTrainerPadView(viewContext, recognizer) { signal ->
                        lastSignal = signal
                    }
                },
                update = { view -> view.updateRecognizer(recognizer) },
            )
        }

        val signal = lastSignal
        if (signal == null) {
            Text(
                text = stringResource(R.string.gestures_trainer_idle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = stringResource(
                    R.string.gestures_trainer_gesture,
                    stringResource(signalLabelRes(signal)),
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (signal is GestureSignal.Recognized) {
                val action = GestureActionRouter.actionFor(signal.gesture, settings.actions)
                Text(
                    text = stringResource(
                        R.string.gestures_trainer_action,
                        stringResource(action.labelRes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun TimingSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = label },
        )
    }
}
