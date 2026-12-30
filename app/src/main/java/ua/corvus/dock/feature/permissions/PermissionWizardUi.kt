package ua.corvus.dock.feature.permissions

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import ua.corvus.dock.Features
import ua.corvus.dock.R
import ua.corvus.dock.core.DiagnosticsFacts
import ua.corvus.dock.core.DiagnosticsPermission
import ua.corvus.dock.core.DiagnosticsReport
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.PlatformCompat
import ua.corvus.dock.service.DockService

private val GrantedColor = Color(0xFF6FCF97)
private val MissingColor = Color(0xFFE57373)

private class PermissionController(
    val reader: PermissionStatusReader,
    val state: MutableState<PermissionFacts>,
) {
    val facts: PermissionFacts get() = state.value

    fun refresh() {
        state.value = reader.read()
    }
}

private class PermissionUiActions(
    val primary: (PermissionKey) -> Unit,
    val secondary: (PermissionKey) -> Unit,
)

@Composable
fun PermissionWizardSectionContent(
    quickStart: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val controller = rememberPermissionController()
    var showDiagnostics by remember { mutableStateOf(false) }
    var showRecentsHint by remember { mutableStateOf(false) }
    var showRestrictedHint by remember { mutableStateOf(false) }
    var showAdvancedProtectionHint by remember { mutableStateOf(false) }
    var showOemGuide by remember { mutableStateOf(false) }
    val oemGuide = remember {
        OemPermissionGuide.guideForDevice(Build.MANUFACTURER, Build.BRAND)
    }
    val actions = rememberPermissionActions(
        context = context,
        controller = controller,
        onShowRecentsHint = { showRecentsHint = true },
        onShowRestrictedHint = { showRestrictedHint = true },
    )

    val facts = controller.facts
    val progress = PermissionWizardPolicy.requiredProgress(facts)
    val nextStep = PermissionWizardPolicy.nextStep(facts)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val nextTitle = nextStep
                if (nextTitle == null) {
                    Text(
                        text = stringResource(R.string.permissions_all_steps_done),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (nextTitle.isOptional) {
                                R.string.permissions_next_optional_step
                            } else {
                                R.string.permissions_next_step
                            },
                            stringResource(nextTitle.titleRes()),
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(
                        R.string.permissions_progress,
                        progress.done,
                        progress.total,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (nextStep != null) {
                    Button(
                        onClick = { actions.primary(nextStep) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.permissions_action_fix))
                    }
                }
            }
        }

        if (AdvancedProtectionPolicy.shouldShowBanner(
                Build.VERSION.SDK_INT,
                facts.advancedProtection,
            )
        ) {
            AdvancedProtectionBanner(
                onOpenSettings = { AdvancedProtectionEffect.openSettings(context) },
                onShowInstruction = { showAdvancedProtectionHint = true },
            )
        }

        OutlinedButton(
            onClick = { showOemGuide = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(
                    R.string.permissions_oem_guide_button,
                    stringResource(oemGuide.nameRes),
                ),
            )
        }

        quickStart()

        for (key in PermissionWizardPolicy.wizardOrderForSdk(Build.VERSION.SDK_INT)) {
            val status = PermissionWizardPolicy.status(key, facts)
            PermissionRow(
                key = key,
                status = status,
                primaryLabel = primaryLabelRes(key, status),
                onPrimaryClick = { actions.primary(key) },
                secondaryLabel = secondaryLabelRes(key, status),
                onSecondaryClick = if (hasSecondary(key, status)) {
                    { actions.secondary(key) }
                } else {
                    null
                },
            )
        }

        OutlinedButton(
            onClick = { showDiagnostics = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.permissions_open_diagnostics))
        }
    }

    if (showDiagnostics) {
        DiagnosticsDialog(
            controller = controller,
            actions = actions,
            onDismiss = { showDiagnostics = false },
        )
    }

    if (showRecentsHint) {
        RecentsHintDialog(
            onDismiss = { showRecentsHint = false },
            onMarkDone = {
                controller.reader.setManualDone(PermissionKey.RECENTS_LOCK, true)
                controller.refresh()
                showRecentsHint = false
            },
        )
    }

    if (showRestrictedHint) {
        RestrictedSettingsHintDialog(
            onDismiss = { showRestrictedHint = false },
            onOpenAppDetails = {
                PermissionActions.openAppDetails(context)
                showRestrictedHint = false
            },
        )
    }

    if (showAdvancedProtectionHint) {
        AdvancedProtectionHintDialog(
            onDismiss = { showAdvancedProtectionHint = false },
            onOpenSettings = {
                AdvancedProtectionEffect.openSettings(context)
                showAdvancedProtectionHint = false
            },
        )
    }

    if (showOemGuide) {
        OemGuideDialog(
            guide = oemGuide,
            context = context,
            onDismiss = { showOemGuide = false },
        )
    }
}

@Composable
private fun rememberPermissionController(): PermissionController {
    val context = LocalContext.current
    val reader = remember(context) { PermissionStatusReader(context) }
    val controller = remember(reader) {
        PermissionController(reader, mutableStateOf(reader.read()))
    }
    val lifecycleOwner = remember(context) {
        context.findActivity() as? LifecycleOwner
    }
    DisposableEffect(lifecycleOwner) {
        if (lifecycleOwner == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START) {
                    controller.refresh()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }
    return controller
}

@Composable
private fun rememberPermissionActions(
    context: Context,
    controller: PermissionController,
    onShowRecentsHint: () -> Unit,
    onShowRestrictedHint: () -> Unit,
): PermissionUiActions {
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        controller.refresh()
    }
    return PermissionUiActions(
        primary = { key ->
            when (key) {
                PermissionKey.ACCESSIBILITY -> PermissionActions.openAccessibilitySettings(context)
                PermissionKey.RESTRICTED_SETTINGS -> PermissionActions.openAppDetails(context)
                PermissionKey.BATTERY_OPTIMIZATION -> PermissionActions.openBatteryOptimization(context)
                PermissionKey.AUTOSTART -> PermissionActions.openAutostart(context)
                PermissionKey.BACKGROUND_WINDOWS -> PermissionActions.openBackgroundWindows(context)
                PermissionKey.RECENTS_LOCK -> onShowRecentsHint()
                PermissionKey.POST_NOTIFICATIONS -> {
                    if (!PlatformCompat.requiresNotificationPermission(Build.VERSION.SDK_INT)) {
                        PermissionActions.openNotificationSettings(context)
                    } else if (controller.facts.postNotificationsGranted) {
                        PermissionActions.openNotificationSettings(context)
                    } else {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                PermissionKey.VIBRATE -> PermissionActions.openAppDetails(context)
                PermissionKey.WRITE_SETTINGS -> PermissionActions.openWriteSettings(context)
                PermissionKey.WRITE_SECURE_SETTINGS ->
                    PermissionActions.copyWriteSecureSettingsCommand(context)
            }
        },
        secondary = { key ->
            when (key) {
                PermissionKey.AUTOSTART,
                PermissionKey.BACKGROUND_WINDOWS,
                PermissionKey.RECENTS_LOCK,
                -> {
                    val done = PermissionWizardPolicy.isComplete(key, controller.facts)
                    controller.reader.setManualDone(key, !done)
                    controller.refresh()
                }

                PermissionKey.POST_NOTIFICATIONS -> {
                    PermissionActions.openNotificationSettings(context)
                }

                PermissionKey.RESTRICTED_SETTINGS -> onShowRestrictedHint()
                PermissionKey.WRITE_SECURE_SETTINGS ->
                    PermissionActions.openDeveloperOptions(context)

                else -> Unit
            }
        },
    )
}

@Composable
private fun PermissionRow(
    key: PermissionKey,
    status: PermissionStatus,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String?,
    onSecondaryClick: (() -> Unit)?,
) {
    val granted = status == PermissionStatus.GRANTED
    val statusColor = if (granted) GrantedColor else MissingColor
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onPrimaryClick)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(key.titleRes()),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = statusLabel(key, status),
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                )
            }
        }
        Text(
            text = stringResource(key.descriptionRes()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (key == PermissionKey.WRITE_SECURE_SETTINGS) {
            Text(
                text = PermissionWizardPolicy.adbGrantCommand(context.packageName),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
            )
            val adbWarningRes = remember {
                OemPermissionGuide.guideForDevice(Build.MANUFACTURER, Build.BRAND).adbWarningRes
            }
            if (adbWarningRes != null) {
                Text(
                    text = stringResource(adbWarningRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onPrimaryClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(primaryLabel)
            }
            if (secondaryLabel != null && onSecondaryClick != null) {
                OutlinedButton(
                    onClick = onSecondaryClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsDialog(
    controller: PermissionController,
    actions: PermissionUiActions,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val facts = controller.facts
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.permissions_diagnostics_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.permissions_diagnostics_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.permissions_action_close))
                    }
                }
                OutlinedButton(
                    onClick = {
                        val reportFacts = buildDiagnosticsFacts(context, facts)
                        val report = DiagnosticsReport.build(reportFacts, LocalLog.snapshot())
                        shareDiagnostics(context, report)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.permissions_diagnostics_share))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (key in PermissionWizardPolicy.wizardOrderForSdk(Build.VERSION.SDK_INT)) {
                        DiagnosticRow(
                            key = key,
                            status = PermissionWizardPolicy.status(key, facts),
                            actions = actions,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    key: PermissionKey,
    status: PermissionStatus,
    actions: PermissionUiActions,
) {
    val granted = status == PermissionStatus.GRANTED
    val statusColor = if (granted) GrantedColor else MissingColor
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(key.titleRes()),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = statusLabel(key, status),
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                )
            }
        }
        OutlinedButton(
            onClick = { actions.primary(key) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(
                    if (granted) {
                        R.string.permissions_action_open
                    } else {
                        R.string.permissions_action_fix
                    },
                ),
            )
        }
        if (key.isManual) {
            OutlinedButton(
                onClick = { actions.secondary(key) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (granted) {
                            R.string.permissions_action_undo
                        } else {
                            R.string.permissions_action_mark_done
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun AdvancedProtectionBanner(
    onOpenSettings: () -> Unit,
    onShowInstruction: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.permissions_advanced_protection_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = stringResource(R.string.permissions_advanced_protection_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_advanced_protection_action))
            }
            OutlinedButton(
                onClick = onShowInstruction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_action_instruction))
            }
        }
    }
}

@Composable
private fun AdvancedProtectionHintDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.permissions_advanced_protection_title)) },
        text = { Text(stringResource(R.string.permissions_advanced_protection_steps)) },
        confirmButton = {
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_advanced_protection_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_action_close))
            }
        },
    )
}

@Composable
private fun RestrictedSettingsHintDialog(
    onDismiss: () -> Unit,
    onOpenAppDetails: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.permissions_restricted_hint_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.permissions_restricted_step_open_app))
                Text(stringResource(R.string.permissions_restricted_step_menu))
                Text(stringResource(R.string.permissions_restricted_step_allow))
                Text(stringResource(R.string.permissions_restricted_hint_sideload))
                Text(stringResource(R.string.permissions_restricted_hint_play_protect))
            }
        },
        confirmButton = {
            TextButton(
                onClick = onOpenAppDetails,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_action_app_details))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_action_close))
            }
        },
    )
}

@Composable
private fun OemGuideDialog(
    guide: OemGuide,
    context: Context,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.permissions_oem_guide_title,
                            stringResource(guide.nameRes),
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.permissions_action_close))
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OemFlowSection(
                        titleRes = R.string.permissions_oem_guide_battery_title,
                        flow = guide.battery,
                        onOpen = { PermissionActions.openBatteryOptimization(context) },
                    )
                    OemFlowSection(
                        titleRes = R.string.permissions_oem_guide_autostart_title,
                        flow = guide.autostart,
                        onOpen = { PermissionActions.openAutostart(context) },
                    )
                    OemFlowSection(
                        titleRes = R.string.permissions_oem_guide_background_title,
                        flow = guide.background,
                        onOpen = { PermissionActions.openBackgroundWindows(context) },
                    )
                    val adbWarningRes = guide.adbWarningRes
                    if (adbWarningRes != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.permissions_oem_guide_adb_title,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                for (stepRes in OemPermissionGuide.adbSteps(guide)) {
                                    Text(
                                        text = "• " + stringResource(stepRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                OutlinedButton(
                                    onClick = { PermissionActions.openDeveloperOptions(context) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.permissions_action_developer_options,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OemFlowSection(
    titleRes: Int,
    flow: OemFlowGuide,
    onOpen: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            for (stepRes in flow.stepsRes) {
                Text(
                    text = "• " + stringResource(stepRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_action_open))
            }
        }
    }
}

@Composable
private fun RecentsHintDialog(
    onDismiss: () -> Unit,
    onMarkDone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.permissions_recents_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RecentsLockIllustration()
                Text(stringResource(R.string.permissions_recents_dialog_desc))
            }
        },
        confirmButton = {
            TextButton(
                onClick = onMarkDone,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_action_mark_done))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.permissions_action_close))
            }
        },
    )
}

@Composable
private fun RecentsLockIllustration() {
    val cardColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    val accent = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surface
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp),
    ) {
        val gap = 8.dp.toPx()
        val cardWidth = (size.width - gap * 2f) / 3f
        val cardHeight = size.height * 0.72f
        val top = size.height * 0.14f
        for (index in 0..2) {
            drawRoundRect(
                color = cardColor,
                topLeft = Offset(index * (cardWidth + gap), top),
                size = Size(cardWidth, cardHeight),
                cornerRadius = CornerRadius(12.dp.toPx()),
            )
        }
        val centerX = cardWidth + gap + cardWidth / 2f
        val centerY = top + 22.dp.toPx()
        drawCircle(
            color = accent,
            radius = 14.dp.toPx(),
            center = Offset(centerX, centerY),
        )
        drawCircle(
            color = background,
            radius = 6.dp.toPx(),
            center = Offset(centerX, centerY),
        )
    }
}

@Composable
private fun statusLabel(key: PermissionKey, status: PermissionStatus): String {
    return when {
        status == PermissionStatus.GRANTED && key.isManual ->
            stringResource(R.string.permissions_status_done)

        status == PermissionStatus.GRANTED ->
            stringResource(R.string.permissions_status_granted)

        key.isManual ->
            stringResource(R.string.permissions_status_not_marked)

        else -> stringResource(R.string.permissions_status_missing)
    }
}

@Composable
private fun primaryLabelRes(
    key: PermissionKey,
    status: PermissionStatus,
): String {
    return when (key) {
        PermissionKey.ACCESSIBILITY -> stringResource(R.string.permissions_action_open)
        PermissionKey.RESTRICTED_SETTINGS -> stringResource(R.string.permissions_action_app_details)
        PermissionKey.BATTERY_OPTIMIZATION -> stringResource(R.string.permissions_action_open)
        PermissionKey.AUTOSTART -> stringResource(R.string.permissions_action_open)
        PermissionKey.BACKGROUND_WINDOWS -> stringResource(R.string.permissions_action_open)
        PermissionKey.RECENTS_LOCK -> stringResource(R.string.permissions_action_instruction)
        PermissionKey.POST_NOTIFICATIONS -> stringResource(
            if (status == PermissionStatus.GRANTED) {
                R.string.permissions_action_settings
            } else {
                R.string.permissions_action_grant
            },
        )

        PermissionKey.VIBRATE -> stringResource(R.string.permissions_action_app_details)
        PermissionKey.WRITE_SETTINGS -> stringResource(R.string.permissions_action_open)
        PermissionKey.WRITE_SECURE_SETTINGS ->
            stringResource(R.string.permissions_action_copy_adb)
    }
}

@Composable
private fun secondaryLabelRes(key: PermissionKey, status: PermissionStatus): String? {
    return when {
        key.isManual && status == PermissionStatus.GRANTED ->
            stringResource(R.string.permissions_action_undo)

        key.isManual -> stringResource(R.string.permissions_action_mark_done)
        key == PermissionKey.POST_NOTIFICATIONS && status == PermissionStatus.MISSING ->
            stringResource(R.string.permissions_action_settings)

        key == PermissionKey.RESTRICTED_SETTINGS ->
            stringResource(R.string.permissions_action_instruction)

        key == PermissionKey.WRITE_SECURE_SETTINGS ->
            stringResource(R.string.permissions_action_developer_options)

        else -> null
    }
}

private fun hasSecondary(key: PermissionKey, status: PermissionStatus): Boolean {
    return key.isManual ||
        key == PermissionKey.RESTRICTED_SETTINGS ||
        key == PermissionKey.WRITE_SECURE_SETTINGS ||
        (key == PermissionKey.POST_NOTIFICATIONS && status == PermissionStatus.MISSING)
}

@StringRes
private fun PermissionKey.titleRes(): Int = when (this) {
    PermissionKey.ACCESSIBILITY -> R.string.permissions_title_accessibility
    PermissionKey.RESTRICTED_SETTINGS -> R.string.permissions_title_restricted
    PermissionKey.BATTERY_OPTIMIZATION -> R.string.permissions_title_battery
    PermissionKey.AUTOSTART -> R.string.permissions_title_autostart
    PermissionKey.BACKGROUND_WINDOWS -> R.string.permissions_title_background
    PermissionKey.RECENTS_LOCK -> R.string.permissions_title_recents
    PermissionKey.POST_NOTIFICATIONS -> R.string.permissions_title_notifications
    PermissionKey.VIBRATE -> R.string.permissions_title_vibrate
    PermissionKey.WRITE_SETTINGS -> R.string.permissions_title_write_settings
    PermissionKey.WRITE_SECURE_SETTINGS -> R.string.permissions_title_write_secure
}

@StringRes
private fun PermissionKey.descriptionRes(): Int = when (this) {
    PermissionKey.ACCESSIBILITY -> R.string.permissions_desc_accessibility
    PermissionKey.RESTRICTED_SETTINGS -> R.string.permissions_desc_restricted
    PermissionKey.BATTERY_OPTIMIZATION -> R.string.permissions_desc_battery
    PermissionKey.AUTOSTART -> R.string.permissions_desc_autostart
    PermissionKey.BACKGROUND_WINDOWS -> R.string.permissions_desc_background
    PermissionKey.RECENTS_LOCK -> R.string.permissions_desc_recents
    PermissionKey.POST_NOTIFICATIONS -> R.string.permissions_desc_notifications
    PermissionKey.VIBRATE -> R.string.permissions_desc_vibrate
    PermissionKey.WRITE_SETTINGS -> R.string.permissions_desc_write_settings
    PermissionKey.WRITE_SECURE_SETTINGS -> R.string.permissions_desc_write_secure
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun buildDiagnosticsFacts(context: Context, facts: PermissionFacts): DiagnosticsFacts {
    val appContext = context.applicationContext ?: context
    @Suppress("DEPRECATION")
    val packageInfo = runCatching {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0)
    }.getOrNull()
    val notificationsEnabled = runCatching {
        appContext.getSystemService(NotificationManager::class.java)
            ?.areNotificationsEnabled() ?: false
    }.getOrDefault(false)
    val accessibilityEnabled = runCatching {
        isAccessibilityServiceEnabled(appContext)
    }.getOrDefault(false)
    val serviceToggleEnabled = runCatching {
        Features.isDockEnabled(appContext)
    }.getOrDefault(false)
    val permissions = PermissionWizardPolicy.wizardOrderForSdk(Build.VERSION.SDK_INT).map { key ->
        DiagnosticsPermission(
            title = context.getString(key.titleRes()),
            granted = PermissionWizardPolicy.isComplete(key, facts),
        )
    }
    return DiagnosticsFacts(
        manufacturer = Build.MANUFACTURER.orEmpty(),
        model = Build.MODEL.orEmpty(),
        sdkInt = Build.VERSION.SDK_INT,
        versionName = packageInfo?.versionName.orEmpty(),
        packageName = appContext.packageName,
        accessibilityEnabled = accessibilityEnabled,
        serviceToggleEnabled = serviceToggleEnabled,
        notificationsEnabled = notificationsEnabled,
        permissions = permissions,
    )
}

private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
    return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { info ->
            val serviceInfo = info.resolveInfo?.serviceInfo
            serviceInfo != null &&
                serviceInfo.packageName == context.packageName &&
                serviceInfo.name == DockService::class.java.name
        }
}

private fun shareDiagnostics(context: Context, report: String) {
    try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_SUBJECT,
                context.getString(R.string.permissions_diagnostics_share_subject),
            )
            putExtra(Intent.EXTRA_TEXT, report)
        }
        val chooser = Intent.createChooser(
            send,
            context.getString(R.string.permissions_diagnostics_share_title),
        )
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    } catch (throwable: Throwable) {
        LocalLog.error("diagnostics", "share", throwable)
        runCatching {
            Toast.makeText(
                context,
                R.string.permissions_intent_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}
