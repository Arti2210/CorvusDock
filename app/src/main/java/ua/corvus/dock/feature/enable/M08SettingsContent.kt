package ua.corvus.dock.feature.enable

import android.app.StatusBarManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ua.corvus.dock.R
import ua.corvus.dock.core.PlatformCompat

@Composable
fun M08SettingsContent(
    serviceEnabled: Boolean? = null,
    onOpenAccessibility: (() -> Unit)? = null,
    onAfterFullDisable: () -> Unit = {},
) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(M08Controller.isEnabled(context)) }

    DisposableEffect(context) {
        val preferences = context.applicationContext.getSharedPreferences(
            M08Controller.PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == M08Controller.KEY_ENABLED) {
                enabled = M08Controller.isEnabled(context)
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (serviceEnabled != null) {
            Text(
                text = stringResource(
                    if (serviceEnabled) R.string.m08_service_on else R.string.m08_service_off,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = if (serviceEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondary
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.m08_switch_label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.m08_switch_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { next ->
                    enabled = next
                    M08Controller.setEnabled(context, next)
                },
            )
        }

        if (PlatformCompat.supportsRequestAddTile(Build.VERSION.SDK_INT)) {
            Button(
                onClick = { requestAddTile(context) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.m08_add_tile_button))
            }
        } else {
            Text(
                text = stringResource(R.string.m08_add_tile_manual_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        OutlinedButton(
            onClick = {
                val result = M08Controller.fullDisable(context)
                val messageRes = when (result) {
                    M08FullDisableResult.VIA_SERVICE,
                    M08FullDisableResult.VIA_SECURE_SETTINGS,
                    -> R.string.m08_toast_service_disabled

                    M08FullDisableResult.OPENED_ACCESSIBILITY_SETTINGS,
                    -> R.string.m08_toast_open_accessibility

                    M08FullDisableResult.FAILED -> R.string.m08_toast_disable_failed
                }
                Toast.makeText(
                    context,
                    context.resources.getString(messageRes),
                    Toast.LENGTH_SHORT,
                ).show()
                onAfterFullDisable()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.m08_full_disable_button))
        }

        Text(
            text = stringResource(R.string.m08_full_disable_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (serviceEnabled == false && onOpenAccessibility != null) {
            OutlinedButton(
                onClick = onOpenAccessibility,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(stringResource(R.string.m08_open_accessibility))
            }
        }
    }
}

private fun requestAddTile(context: Context) {
    M08Controller.requestAddTile(context) { result ->
        val messageRes = when (result) {
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.m08_toast_tile_added
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                R.string.m08_toast_tile_already

            StatusBarManager.TILE_ADD_REQUEST_ERROR_NO_STATUS_BAR_SERVICE,
            StatusBarManager.TILE_ADD_REQUEST_ERROR_BAD_COMPONENT,
            -> R.string.m08_toast_tile_unsupported

            else -> R.string.m08_toast_tile_failed
        }
        Toast.makeText(
            context,
            context.resources.getString(messageRes),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
