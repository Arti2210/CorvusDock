package ua.corvus.dock.feature.feedback

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.settings.DockSettingsRepository

@Composable
fun SystemSettingsContent() {
    val context = LocalContext.current
    val repository = remember { DockSettingsRepository.get(context) }
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    val logRevision by LocalLog.changes.collectAsState()
    val logEntries = remember(logRevision) {
        LocalLog.snapshot().takeLast(MAX_LOG_ROWS).reversed()
    }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val packageInfo = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    }
    val versionName = packageInfo?.versionName ?: "?"
    val versionCode = packageInfo?.longVersionCode ?: 0L

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val success = runCatching {
                val export = SettingsJsonExport(settings = repository.exportRaw())
                val text = SettingsJsonCodec.encode(export)
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Не відкрито потік запису")
                    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
            }.isSuccess
            if (!success) LocalLog.record("M12", "Помилка експорту JSON")
            showToast(
                context,
                if (success) R.string.m12_export_success else R.string.m12_export_failed,
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = runCatching {
                val text = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("Не відкрито потік читання")
                    stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                SettingsJsonCodec.decode(text)
            }.getOrNull()
            if (decoded == null) {
                LocalLog.record("M12", "Некоректний файл імпорту JSON")
                showToast(context, R.string.m12_import_invalid)
                return@launch
            }
            val success = runCatching { repository.importRaw(decoded.settings) }.isSuccess
            if (!success) LocalLog.record("M12", "Помилка імпорту JSON")
            showToast(
                context,
                if (success) R.string.m12_import_success else R.string.m12_import_failed,
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.m12_version, versionName, versionCode),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Button(
            onClick = { exportLauncher.launch("corvusdock-settings.json") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.m12_export_json))
        }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.m12_import_json))
        }
        OutlinedButton(
            onClick = { confirmReset = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.m12_reset_settings))
        }
        Text(
            text = stringResource(R.string.m12_log_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (logEntries.isEmpty()) {
            Text(
                text = stringResource(R.string.m12_log_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        } else {
            Text(
                text = stringResource(R.string.m12_log_hint, MAX_LOG_ROWS),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            for (entry in logEntries) {
                Text(
                    text = "${timeFormat.format(Date(entry.timestampMs))}  " +
                        "${entry.source}: ${entry.message}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        TextButton(
            onClick = { LocalLog.clear() },
            modifier = Modifier.heightIn(min = 48.dp),
            enabled = logEntries.isNotEmpty(),
        ) {
            Text(stringResource(R.string.m12_log_clear))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.m12_reset_confirm_title)) },
            text = { Text(stringResource(R.string.m12_reset_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        scope.launch {
                            val success = runCatching { ua.corvus.dock.Features.resetAll(context) }.isSuccess
                            if (!success) LocalLog.record("M12", "Помилка скидання")
                            showToast(
                                context,
                                if (success) {
                                    R.string.m12_reset_done
                                } else {
                                    R.string.m12_reset_failed
                                },
                            )
                        }
                    },
                ) {
                    Text(stringResource(R.string.m12_reset_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text(stringResource(R.string.m12_cancel))
                }
            },
        )
    }
}

private fun showToast(context: Context, messageRes: Int) {
    Toast.makeText(context, context.getString(messageRes), Toast.LENGTH_SHORT).show()
}

private const val MAX_LOG_ROWS = 30
