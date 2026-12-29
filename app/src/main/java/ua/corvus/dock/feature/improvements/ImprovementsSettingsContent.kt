package ua.corvus.dock.feature.improvements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog

private const val FEATURE_ID = "m13-improvements"

@Composable
fun ImprovementsSettingsContent() {
    val context = LocalContext.current
    val repository = remember(context) {
        ImprovementsRepository.get(context.applicationContext)
    }
    val timerRepository = remember(context) {
        TimerRepository.get(context.applicationContext)
    }
    val crashGuardStore = remember(context) {
        CrashGuardStore(context.applicationContext)
    }
    val settings by repository.settings.collectAsState(initial = ImprovementsRuntime.settings)
    val timers by timerRepository.timers.collectAsState(initial = ImprovementsRuntime.timers)
    val scope = rememberCoroutineScope()
    var guardState by remember { mutableStateOf(crashGuardStore.load()) }
    var stopCandidate by remember { mutableStateOf<DockTimer?>(null) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(settings) {
        guardState = crashGuardStore.load()
    }
    LaunchedEffect(settings.timersEnabled) {
        if (settings.timersEnabled) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    fun persist(next: ImprovementsSettings) {
        val normalized = next.normalized()
        scope.launch {
            try {
                repository.save(normalized)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "save", throwable)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SwitchRow(
            label = stringResource(R.string.improvements_hints_switch),
            hint = stringResource(R.string.improvements_hints_hint),
            checked = settings.holdHintsEnabled,
            onCheckedChange = { persist(settings.copy(holdHintsEnabled = it)) },
        )

        SwitchRow(
            label = stringResource(R.string.improvements_touch_switch),
            hint = stringResource(R.string.improvements_touch_hint),
            checked = settings.touchZoneEnabled,
            onCheckedChange = { persist(settings.copy(touchZoneEnabled = it)) },
        )
        if (settings.touchZoneEnabled) {
            LabeledSlider(
                label = stringResource(R.string.improvements_touch_slider_label),
                valueText = stringResource(
                    R.string.improvements_touch_slider_value,
                    settings.touchZoneExtraDp,
                ),
                value = settings.touchZoneExtraDp,
                valueRange = TouchZoneModel.MIN_EXTRA_DP..TouchZoneModel.MAX_EXTRA_DP,
                onValueChange = {
                    persist(settings.copy(touchZoneExtraDp = it))
                },
                onReset = {
                    persist(settings.copy(touchZoneExtraDp = ImprovementsSettings.DEFAULT_TOUCH_EXTRA_DP))
                },
            )
        }

        SwitchRow(
            label = stringResource(R.string.improvements_guard_switch),
            hint = stringResource(R.string.improvements_guard_hint),
            checked = settings.crashGuardEnabled,
            onCheckedChange = { persist(settings.copy(crashGuardEnabled = it)) },
        )
        if (CrashGuardPolicy.isDockBlocked(settings, guardState)) {
            Text(
                text = stringResource(R.string.improvements_guard_blocked),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            val reasonLines = remember(guardState) {
                CrashGuardFormatter.reasonLines(LocalLog.snapshot())
            }
            if (reasonLines.isEmpty()) {
                Text(
                    text = stringResource(R.string.improvements_guard_no_log),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                for (line in reasonLines) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    guardState = crashGuardStore.reset()
                    ImprovementsRuntime.crashGuardResetRequested = true
                    scope.launch {
                        try {
                            repository.requestCrashGuardReset()
                        } catch (throwable: Throwable) {
                            LocalLog.error(FEATURE_ID, "resetCrashGuard", throwable)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.improvements_guard_reset))
            }
        } else {
            Text(
                text = stringResource(R.string.improvements_guard_ok),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        SwitchRow(
            label = stringResource(R.string.improvements_timers_switch),
            hint = stringResource(R.string.improvements_timers_hint),
            checked = settings.timersEnabled,
            onCheckedChange = { persist(settings.copy(timersEnabled = it)) },
        )
        if (settings.timersEnabled) {
            LabeledSlider(
                label = stringResource(R.string.improvements_timers_interval_label),
                valueText = stringResource(
                    R.string.improvements_timers_interval_value,
                    settings.timerIntervalSec,
                ),
                value = settings.timerIntervalSec.toFloat(),
                valueRange = TimerLogic.MIN_INTERVAL_SEC.toFloat()..
                    TimerLogic.MAX_INTERVAL_SEC.toFloat(),
                onValueChange = {
                    persist(settings.copy(timerIntervalSec = it.roundToInt()))
                },
                onReset = {
                    persist(
                        settings.copy(
                            timerIntervalSec = ImprovementsSettings.DEFAULT_TIMER_INTERVAL_SEC,
                        ),
                    )
                },
            )
            if (timers.isEmpty()) {
                Text(
                    text = stringResource(R.string.improvements_timers_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            for (timer in timers.sortedBy { it.startedAtWallMs }) {
                val elapsed = TimerLogic.elapsedMs(timer, now)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = timer.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.improvements_timers_item_state,
                                TimerLogic.formatElapsed(elapsed),
                                stringResource(
                                    if (timer.running) {
                                        R.string.improvements_timers_running
                                    } else {
                                        R.string.improvements_timers_stopped
                                    },
                                ),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(
                                R.string.improvements_timers_started_at,
                                formatStartTime(timer.startedAtWallMs),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (timer.running) {
                        OutlinedButton(
                            onClick = { stopCandidate = timer },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Text(stringResource(R.string.improvements_timers_stop))
                        }
                    }
                }
            }
            Button(
                onClick = {
                    scope.launch {
                        try {
                            timerRepository.startTimer(
                                nowWallMs = System.currentTimeMillis(),
                                intervalSec = settings.timerIntervalSec,
                            )
                        } catch (throwable: Throwable) {
                            LocalLog.error(FEATURE_ID, "startTimer", throwable)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.improvements_timers_start))
            }
        }

        SwitchRow(
            label = stringResource(R.string.improvements_night_switch),
            hint = stringResource(R.string.improvements_night_hint),
            checked = settings.nightEnabled,
            onCheckedChange = { persist(settings.copy(nightEnabled = it)) },
        )
        if (settings.nightEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoiceButton(
                    label = stringResource(R.string.improvements_night_trigger_schedule),
                    selected = settings.nightTrigger == NightTrigger.SCHEDULE,
                    onClick = { persist(settings.copy(nightTrigger = NightTrigger.SCHEDULE)) },
                    modifier = Modifier.weight(1f),
                )
                ChoiceButton(
                    label = stringResource(R.string.improvements_night_trigger_gesture),
                    selected = settings.nightTrigger == NightTrigger.GESTURE,
                    onClick = { persist(settings.copy(nightTrigger = NightTrigger.GESTURE)) },
                    modifier = Modifier.weight(1f),
                )
            }
            if (settings.nightTrigger == NightTrigger.SCHEDULE) {
                LabeledSlider(
                    label = stringResource(R.string.improvements_night_start_label),
                    valueText = formatMinute(settings.nightStartMinute),
                    value = settings.nightStartMinute.toFloat(),
                    valueRange = 0f..(ImprovementsSettings.MINUTES_PER_DAY - 1).toFloat(),
                    onValueChange = {
                        persist(settings.copy(nightStartMinute = it.roundToInt()))
                    },
                    onReset = {
                        persist(
                            settings.copy(
                                nightStartMinute = ImprovementsSettings.DEFAULT_NIGHT_START_MINUTE,
                            ),
                        )
                    },
                )
                LabeledSlider(
                    label = stringResource(R.string.improvements_night_end_label),
                    valueText = formatMinute(settings.nightEndMinute),
                    value = settings.nightEndMinute.toFloat(),
                    valueRange = 0f..(ImprovementsSettings.MINUTES_PER_DAY - 1).toFloat(),
                    onValueChange = {
                        persist(settings.copy(nightEndMinute = it.roundToInt()))
                    },
                    onReset = {
                        persist(
                            settings.copy(
                                nightEndMinute = ImprovementsSettings.DEFAULT_NIGHT_END_MINUTE,
                            ),
                        )
                    },
                )
            }
        }
    }

    stopCandidate?.let { timer ->
        AlertDialog(
            onDismissRequest = { stopCandidate = null },
            title = { Text(stringResource(R.string.improvements_timers_stop_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.improvements_timers_stop_message,
                        timer.label,
                        TimerLogic.formatElapsed(TimerLogic.elapsedMs(timer, now)),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        stopCandidate = null
                        scope.launch {
                            try {
                                timerRepository.stopTimer(
                                    id = timer.id,
                                    confirmed = true,
                                    nowWallMs = System.currentTimeMillis(),
                                )
                            } catch (throwable: Throwable) {
                                LocalLog.error(FEATURE_ID, "stopTimer", throwable)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.improvements_timers_stop_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { stopCandidate = null }) {
                    Text(stringResource(R.string.improvements_timers_stop_cancel))
                }
            },
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onReset: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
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
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        )
        if (onReset != null) {
            TextButton(
                onClick = onReset,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.improvements_default))
            }
        }
    }
}

@Composable
private fun ChoiceButton(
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
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(label)
        }
    }
}

@Composable
private fun formatMinute(minuteOfDay: Int): String {
    val normalized = ImprovementsSettings.normalizeMinute(minuteOfDay)
    return stringResource(
        R.string.improvements_night_time_value,
        normalized / 60,
        normalized % 60,
    )
}

private fun formatStartTime(wallMs: Long): String {
    return SimpleDateFormat("HH:mm dd.MM", Locale.getDefault()).format(Date(wallMs))
}
