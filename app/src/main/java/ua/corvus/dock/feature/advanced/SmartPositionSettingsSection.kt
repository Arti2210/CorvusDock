package ua.corvus.dock.feature.advanced

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ua.corvus.dock.R
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge

@Composable
internal fun SmartPositionSettingsSection(
    settings: AdvancedSettings,
    onUpdate: AdvancedUpdate,
) {
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    val selected = settings.smartPosition.selectedPackages.sorted()

    Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (selected.isEmpty()) {
            Text(
                text = stringResource(R.string.advanced_smart_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        for (packageName in selected) {
            val appPosition = settings.smartPosition.positions[packageName] ?: AppPosition()
            val appLabel = remember(context, packageName) {
                resolveAppLabel(context, packageName)
            }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                onUpdate { current ->
                                    current.copy(
                                        smartPosition = SmartPositionModel.unselectPackage(
                                            current.smartPosition,
                                            packageName,
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_smart_remove_app))
                        }
                    }
                    AnchorEditor(
                        title = stringResource(R.string.advanced_smart_portrait),
                        anchor = appPosition.portrait,
                        onAnchorChange = { anchor ->
                            onUpdate { current ->
                                current.copy(
                                    smartPosition = SmartPositionModel.remember(
                                        settings = current.smartPosition,
                                        packageName = packageName,
                                        anchor = anchor,
                                        landscape = false,
                                    ),
                                )
                            }
                        },
                    )
                    AnchorEditor(
                        title = stringResource(R.string.advanced_smart_landscape),
                        anchor = appPosition.landscape,
                        onAnchorChange = { anchor ->
                            onUpdate { current ->
                                current.copy(
                                    smartPosition = SmartPositionModel.remember(
                                        settings = current.smartPosition,
                                        packageName = packageName,
                                        anchor = anchor,
                                        landscape = true,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
        OutlinedButton(
            onClick = { showPicker = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.advanced_smart_add_app))
        }
    }

    if (showPicker) {
        AppPickerDialog(
            selected = settings.smartPosition.selectedPackages,
            onDismiss = { showPicker = false },
            onPick = { packageName ->
                onUpdate { current ->
                    current.copy(
                        smartPosition = SmartPositionModel.selectPackage(
                            current.smartPosition,
                            packageName,
                        ),
                    )
                }
                showPicker = false
            },
        )
    }
}

@Composable
private fun AnchorEditor(
    title: String,
    anchor: DockAnchor,
    onAnchorChange: (DockAnchor) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val edgeLabel = stringResource(edgeLabelRes(anchor.edge))
        OutlinedButton(
            onClick = {
                val edges = DockEdge.entries.filter { it != DockEdge.FREE }
                val currentIndex = edges.indexOf(anchor.edge).coerceAtLeast(0)
                val next = edges[(currentIndex + 1) % edges.size]
                onAnchorChange(anchor.copy(edge = next))
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.advanced_smart_edge, edgeLabel))
        }
        Text(
            text = stringResource(
                R.string.advanced_smart_fraction,
                (anchor.fraction.coerceIn(0f, 1f) * 100f).roundToInt(),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = anchor.fraction.coerceIn(0f, 1f),
            onValueChange = { fraction ->
                onAnchorChange(anchor.copy(fraction = fraction))
            },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AppPickerDialog(
    selected: Set<String>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps = remember(context, selected) {
        loadLaunchableApps(context).filter { it.packageName !in selected }
    }
    val filtered = apps.filter { app ->
        query.isBlank() ||
            app.label.contains(query, ignoreCase = true) ||
            app.packageName.contains(query, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.advanced_smart_add_app)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.advanced_smart_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.advanced_smart_no_apps),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    for (app in filtered) {
                        TextButton(
                            onClick = { onPick(app.packageName) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.advanced_dialog_close))
            }
        },
    )
}

private data class InstalledApp(
    val packageName: String,
    val label: String,
)

private fun loadLaunchableApps(context: Context): List<InstalledApp> {
    return runCatching {
        val packageManager = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val packageName = activityInfo.packageName ?: return@mapNotNull null
                val label = activityInfo.applicationInfo?.let { appInfo ->
                    runCatching { packageManager.getApplicationLabel(appInfo).toString() }
                        .getOrDefault(packageName)
                } ?: packageName
                InstalledApp(packageName = packageName, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }.getOrDefault(emptyList())
}

private fun resolveAppLabel(context: Context, packageName: String): String {
    return runCatching {
        val packageManager = context.packageManager
        val appInfo = packageManager.getApplicationInfo(packageName, 0)
        packageManager.getApplicationLabel(appInfo).toString()
    }.getOrDefault(packageName)
}

internal fun edgeLabelRes(edge: DockEdge): Int = when (edge) {
    DockEdge.LEFT -> R.string.advanced_edge_left
    DockEdge.RIGHT -> R.string.advanced_edge_right
    DockEdge.TOP -> R.string.advanced_edge_top
    DockEdge.BOTTOM -> R.string.advanced_edge_bottom
    DockEdge.FREE -> R.string.advanced_edge_free
}
