package ua.corvus.dock.onboarding

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import ua.corvus.dock.Features
import ua.corvus.dock.R
import ua.corvus.dock.core.FeatureHooks
import ua.corvus.dock.service.DockService
import ua.corvus.dock.settings.CorvusDockTheme
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository
import ua.corvus.dock.settings.SettingsNavigation
import ua.corvus.dock.settings.SettingsScreen

class MainActivity : ComponentActivity() {

    private val serviceEnabled = mutableStateOf(false)
    private val repository by lazy { DockSettingsRepository.get(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val settings by repository.settings.collectAsState(initial = DockSettings())
            val context = LocalContext.current
            val palette = FeatureHooks.uiPalette(context, Features.all, settings)
            LaunchedEffect(palette.dark) {
                val barStyle = if (palette.dark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }
            CorvusDockTheme(palette) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val sections = remember { FeatureHooks.settingsSections(Features.all) }
                    SettingsScreen(
                        serviceEnabled = serviceEnabled.value,
                        settings = settings,
                        sections = sections,
                        initialSectionId = intent?.getStringExtra(SettingsNavigation.EXTRA_INITIAL_SECTION),
                        onOpenAccessibilitySettings = {
                            launchIntent(
                                SettingsNavigation.accessibilitySettingsIntent(),
                                R.string.screen_accessibility_settings,
                            )
                        },
                        onOpenAppDetails = {
                            launchIntent(
                                SettingsNavigation.appDetailsIntent(packageName),
                                R.string.screen_app_details,
                            )
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        serviceEnabled.value = isServiceEnabled()
        ua.corvus.dock.feature.enable.M08Controller.syncAlert(this)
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

    private fun launchIntent(intent: android.content.Intent, screenNameRes: Int) {
        SettingsNavigation.launch(this, intent, screenNameRes)
    }
}
