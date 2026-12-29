package ua.corvus.dock.feature.feedback

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository
import ua.corvus.dock.settings.FeedbackSettings
import kotlin.math.roundToInt

@Composable
fun FeedbackSettingsContent() {
    val context = LocalContext.current
    val repository = remember { DockSettingsRepository.get(context) }
    val scope = rememberCoroutineScope()
    val settings by repository.settings.collectAsState(initial = DockSettings())
    val feedback = settings.feedback
    val defaults = FeedbackSettings()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SwitchRow(
            title = stringResource(R.string.m12_haptics_enabled),
            checked = feedback.hapticsEnabled,
            onCheckedChange = { value ->
                scope.launch {
                    repository.updateFeedback { it.copy(hapticsEnabled = value) }
                }
            },
        )
        FeedbackSlider(
            title = stringResource(R.string.m12_tap_strength),
            valueLabel = "${feedback.tapStrength}%",
            value = feedback.tapStrength.toFloat(),
            range = FeedbackSettings.MIN_STRENGTH.toFloat()..FeedbackSettings.MAX_STRENGTH.toFloat(),
            onValueChange = { raw ->
                val value = raw.roundToInt().coerceIn(
                    FeedbackSettings.MIN_STRENGTH,
                    FeedbackSettings.MAX_STRENGTH,
                )
                scope.launch {
                    repository.updateFeedback { it.copy(tapStrength = value) }
                }
            },
            onDefault = {
                scope.launch {
                    repository.updateFeedback { it.copy(tapStrength = defaults.tapStrength) }
                }
            },
        )
        FeedbackSlider(
            title = stringResource(R.string.m12_tap_duration),
            valueLabel = "${feedback.tapDurationMs} ${stringResource(R.string.m12_ms)}",
            value = feedback.tapDurationMs.toFloat(),
            range = FeedbackSettings.MIN_DURATION_MS.toFloat()..FeedbackSettings.MAX_DURATION_MS.toFloat(),
            onValueChange = { raw ->
                val value = raw.roundToInt().coerceIn(
                    FeedbackSettings.MIN_DURATION_MS,
                    FeedbackSettings.MAX_DURATION_MS,
                )
                scope.launch {
                    repository.updateFeedback { it.copy(tapDurationMs = value) }
                }
            },
            onDefault = {
                scope.launch {
                    repository.updateFeedback { it.copy(tapDurationMs = defaults.tapDurationMs) }
                }
            },
        )
        FeedbackSlider(
            title = stringResource(R.string.m12_hold_strength),
            valueLabel = "${feedback.holdStrength}%",
            value = feedback.holdStrength.toFloat(),
            range = FeedbackSettings.MIN_STRENGTH.toFloat()..FeedbackSettings.MAX_STRENGTH.toFloat(),
            onValueChange = { raw ->
                val value = raw.roundToInt().coerceIn(
                    FeedbackSettings.MIN_STRENGTH,
                    FeedbackSettings.MAX_STRENGTH,
                )
                scope.launch {
                    repository.updateFeedback { it.copy(holdStrength = value) }
                }
            },
            onDefault = {
                scope.launch {
                    repository.updateFeedback { it.copy(holdStrength = defaults.holdStrength) }
                }
            },
        )
        FeedbackSlider(
            title = stringResource(R.string.m12_hold_duration),
            valueLabel = "${feedback.holdDurationMs} ${stringResource(R.string.m12_ms)}",
            value = feedback.holdDurationMs.toFloat(),
            range = FeedbackSettings.MIN_DURATION_MS.toFloat()..FeedbackSettings.MAX_DURATION_MS.toFloat(),
            onValueChange = { raw ->
                val value = raw.roundToInt().coerceIn(
                    FeedbackSettings.MIN_DURATION_MS,
                    FeedbackSettings.MAX_DURATION_MS,
                )
                scope.launch {
                    repository.updateFeedback { it.copy(holdDurationMs = value) }
                }
            },
            onDefault = {
                scope.launch {
                    repository.updateFeedback { it.copy(holdDurationMs = defaults.holdDurationMs) }
                }
            },
        )
        SwitchRow(
            title = stringResource(R.string.m12_sound_enabled),
            checked = feedback.soundEnabled,
            onCheckedChange = { value ->
                scope.launch {
                    repository.updateFeedback { it.copy(soundEnabled = value) }
                }
            },
        )
        FeedbackSlider(
            title = stringResource(R.string.m12_animation_speed),
            valueLabel = String.format(Locale.ROOT, "%.2f×", feedback.animationSpeed),
            value = feedback.animationSpeed,
            range = FeedbackSettings.MIN_ANIMATION_SPEED..FeedbackSettings.MAX_ANIMATION_SPEED,
            steps = 5,
            onValueChange = { raw ->
                val value = (raw * 4f).roundToInt() / 4f
                val normalized = value.coerceIn(
                    FeedbackSettings.MIN_ANIMATION_SPEED,
                    FeedbackSettings.MAX_ANIMATION_SPEED,
                )
                scope.launch {
                    repository.updateFeedback { it.copy(animationSpeed = normalized) }
                }
            },
            onDefault = {
                scope.launch {
                    repository.updateFeedback {
                        it.copy(animationSpeed = defaults.animationSpeed)
                    }
                }
            },
        )
        SwitchRow(
            title = stringResource(R.string.m12_respect_remove_animations),
            subtitle = stringResource(R.string.m12_respect_remove_animations_hint),
            checked = feedback.respectRemoveAnimations,
            onCheckedChange = { value ->
                scope.launch {
                    repository.updateFeedback { it.copy(respectRemoveAnimations = value) }
                }
            },
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.8f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FeedbackSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onDefault: () -> Unit,
    steps: Int = 0,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDefault,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.m12_default))
            }
        }
    }
}
