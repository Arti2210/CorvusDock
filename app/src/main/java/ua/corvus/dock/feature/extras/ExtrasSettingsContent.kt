package ua.corvus.dock.feature.extras

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog

internal typealias ExtrasUpdate = ((ExtrasSettings) -> ExtrasSettings) -> Unit

private const val EXTRAS_TAG = "m14-extras"

@Composable
fun ExtrasSettingsContent() {
    val context = LocalContext.current
    val repository = remember(context) {
        ExtrasSettingsRepository.get(context.applicationContext)
    }
    val settings by repository.settings.collectAsState(initial = ExtrasRuntimeState.settings)
    val scope = rememberCoroutineScope()

    LaunchedEffect(settings) {
        ExtrasRuntimeState.updateSettings(settings)
    }

    val update: ExtrasUpdate = { transform ->
        scope.launch {
            try {
                repository.update(transform)
            } catch (throwable: Throwable) {
                LocalLog.error(EXTRAS_TAG, "update", throwable)
            }
        }
        Unit
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.extras_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExtrasToggleRow(
            title = stringResource(R.string.extras_glove_title),
            description = stringResource(R.string.extras_glove_desc),
            checked = settings.toggles.gloveMode,
            onCheckedChange = { enabled ->
                update { current ->
                    current.copy(toggles = current.toggles.copy(gloveMode = enabled))
                }
            },
        )
        ExtrasToggleRow(
            title = stringResource(R.string.extras_ring_title),
            description = stringResource(R.string.extras_ring_desc),
            checked = settings.toggles.chargeRing,
            onCheckedChange = { enabled ->
                update { current ->
                    current.copy(toggles = current.toggles.copy(chargeRing = enabled))
                }
            },
        )
        if (settings.toggles.chargeRing) {
            ChargeRingPreview()
        }
        ExtrasToggleRow(
            title = stringResource(R.string.extras_macros_title),
            description = stringResource(R.string.extras_macros_desc),
            checked = settings.toggles.macros,
            onCheckedChange = { enabled ->
                update { current ->
                    current.copy(toggles = current.toggles.copy(macros = enabled))
                }
            },
        )
        if (settings.toggles.macros) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MacroSettingsSection(settings = settings, onUpdate = update)
                }
            }
        }
        ExtrasToggleRow(
            title = stringResource(R.string.extras_skins_title),
            description = stringResource(R.string.extras_skins_desc),
            checked = settings.toggles.customSkins,
            onCheckedChange = { enabled ->
                update { current ->
                    current.copy(toggles = current.toggles.copy(customSkins = enabled))
                }
            },
        )
        if (settings.toggles.customSkins) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CustomSkinSettingsSection(settings = settings, onUpdate = update)
            }
        }
        ExtrasToggleRow(
            title = stringResource(R.string.extras_smart_title),
            description = stringResource(R.string.extras_smart_desc),
            checked = settings.toggles.smartPosition,
            onCheckedChange = { enabled ->
                update { current ->
                    current.copy(toggles = current.toggles.copy(smartPosition = enabled))
                }
            },
        )
        if (settings.toggles.smartPosition) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SmartPositionSettingsSection(settings = settings, onUpdate = update)
            }
        }
    }
}

@Composable
private fun ExtrasToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun ChargeRingPreview() {
    val state by ExtrasRuntimeState.chargeRing.collectAsState()
    val ringDescription = stringResource(R.string.extras_ring_preview_desc)
    val levelText = stringResource(R.string.extras_ring_level, state.levelPercent)
    val statusText = stringResource(
        if (state.charging) {
            R.string.extras_ring_charging
        } else {
            R.string.extras_ring_discharging
        },
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .semantics { contentDescription = ringDescription },
        ) {
            val radius = minOf(size.width, size.height) * 0.36f
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokeWidth = radius * 0.14f
            drawCircle(
                color = Color(0xFF2A3152),
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth),
            )
            if (state.enabled && state.sweepDegrees > 0f) {
                drawArc(
                    color = Color(0xFF8E9AE0),
                    startAngle = ChargeRingModel.START_ANGLE,
                    sweepAngle = state.sweepDegrees,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = "$levelText · $statusText",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
