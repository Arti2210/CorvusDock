package ua.corvus.dock.feature.size

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository

private const val FEATURE_ID = "size"

@Composable
fun SizeSettingsContent() {
    val context = LocalContext.current
    val repository = remember(context) {
        DockSettingsRepository.get(context.applicationContext)
    }
    val settings by repository.settings.collectAsState(initial = DockSettings())
    val scope = rememberCoroutineScope()

    val savedDiameter = SizeModel.normalizedDiameter(settings.appearance.diameterDp)
    val savedDiameterInt = savedDiameter.toInt()
    var sliderValue by remember { mutableStateOf(SizeModel.sliderFromSize(savedDiameter)) }
    var dragging by remember { mutableStateOf(false) }
    var lastSent by remember { mutableStateOf(savedDiameterInt) }

    LaunchedEffect(savedDiameterInt, dragging) {
        if (!dragging) {
            sliderValue = SizeModel.sliderFromSize(savedDiameter)
            lastSent = savedDiameterInt
        }
    }

    val shownDiameter = if (dragging) {
        SizeModel.sizeFromSlider(sliderValue)
    } else {
        savedDiameterInt
    }
    val sliderDescription = stringResource(R.string.size_slider_description)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.size_slider_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.size_value, shownDiameter),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = sliderValue,
            onValueChange = { value ->
                dragging = true
                sliderValue = value
                val newSize = SizeModel.sizeFromSlider(value)
                if (newSize != lastSent) {
                    lastSent = newSize
                    scope.launch {
                        try {
                            repository.setDiameterDp(newSize.toFloat())
                        } catch (throwable: Throwable) {
                            LocalLog.error(FEATURE_ID, "setDiameterDp", throwable)
                        }
                    }
                }
            },
            onValueChangeFinished = {
                dragging = false
            },
            valueRange = 0f..1f,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics { contentDescription = sliderDescription },
        )
        OutlinedButton(
            onClick = {
                dragging = false
                lastSent = SizeModel.DEFAULT_DIAMETER_DP
                scope.launch {
                    try {
                        repository.setDiameterDp(SizeModel.DEFAULT_DIAMETER_DP.toFloat())
                    } catch (throwable: Throwable) {
                        LocalLog.error(FEATURE_ID, "setDiameterDp", throwable)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.size_default_button))
        }
    }
}
