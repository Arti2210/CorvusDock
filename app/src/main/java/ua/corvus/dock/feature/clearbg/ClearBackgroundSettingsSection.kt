package ua.corvus.dock.feature.clearbg

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ua.corvus.dock.R

@Composable
internal fun ClearBackgroundSettingsSection(feature: ClearBackgroundFeature) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        feature.ensureCalibration(context)
    }
    val calibration = feature.calibration()
    val portraitStatus = stringResource(
        if (calibration.portrait != null) {
            R.string.clearbg_calibration_set
        } else {
            R.string.clearbg_calibration_unset
        },
    )
    val landscapeStatus = stringResource(
        if (calibration.landscape != null) {
            R.string.clearbg_calibration_set
        } else {
            R.string.clearbg_calibration_unset
        },
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(
                R.string.clearbg_calibration_status,
                portraitStatus,
                landscapeStatus,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.clearbg_calibration_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Button(
            onClick = { feature.beginCalibration(context, expectedLandscape = false) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.clearbg_calibrate_portrait))
        }
        Button(
            onClick = { feature.beginCalibration(context, expectedLandscape = true) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.clearbg_calibrate_landscape))
        }
        OutlinedButton(
            onClick = { feature.resetCalibration(context) },
            enabled = calibration.portrait != null || calibration.landscape != null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.clearbg_reset_calibration))
        }
    }
}
