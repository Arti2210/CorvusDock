package ua.corvus.dock.onboarding

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.corvus.dock.R
import ua.corvus.dock.service.DockService

class MainActivity : ComponentActivity() {

    private val serviceEnabled = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            CorvusDockTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(
                                if (serviceEnabled.value) {
                                    R.string.service_status_enabled
                                } else {
                                    R.string.service_status_disabled
                                },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (serviceEnabled.value) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                        )
                        Button(
                            onClick = {
                                launchIntent(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                                    R.string.screen_accessibility_settings,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.enable_service_button))
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", packageName, null),
                                )
                                launchIntent(intent, R.string.screen_app_details)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Text(stringResource(R.string.app_details_button))
                        }
                        Text(
                            text = stringResource(R.string.restricted_settings_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = stringResource(R.string.gestures_title),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                GestureRow(
                                    labelRes = R.string.gesture_tap_label,
                                    actionRes = R.string.gesture_tap_action,
                                )
                                GestureRow(
                                    labelRes = R.string.gesture_hold_label,
                                    actionRes = R.string.gesture_hold_action,
                                )
                                GestureRow(
                                    labelRes = R.string.gesture_hold_side_label,
                                    actionRes = R.string.gesture_hold_side_action,
                                )
                                GestureRow(
                                    labelRes = R.string.gesture_drag_label,
                                    actionRes = R.string.gesture_drag_action,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        serviceEnabled.value = isServiceEnabled()
    }

    private fun isServiceEnabled(): Boolean = runCatching {
        val manager = getSystemService(AccessibilityManager::class.java)
        manager != null && manager.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK,
        ).any { info ->
            val serviceInfo = info.resolveInfo?.serviceInfo
            serviceInfo != null &&
                serviceInfo.packageName == packageName &&
                serviceInfo.name == DockService::class.java.name
        }
    }.getOrDefault(false)

    private fun launchIntent(intent: Intent, screenNameRes: Int) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                this,
                getString(R.string.toast_intent_failed, getString(screenNameRes)),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
}

@Composable
private fun CorvusDockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CorvusDockColors,
        content = content,
    )
}

private val CorvusDockColors = darkColorScheme(
    primary = Color(0xFF8E9AE0),
    onPrimary = Color(0xFF0E1016),
    secondary = Color(0xFFA98BD8),
    onSecondary = Color(0xFF0E1016),
    background = Color(0xFF0E1016),
    onBackground = Color(0xFFE9EAF2),
    surface = Color(0xFF171A24),
    onSurface = Color(0xFFE9EAF2),
    surfaceVariant = Color(0xFF171A24),
    onSurfaceVariant = Color(0xFFE9EAF2),
)

@Composable
private fun GestureRow(labelRes: Int, actionRes: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(actionRes),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
