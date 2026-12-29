package ua.corvus.dock.feature.enable

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.corvus.dock.Features
import ua.corvus.dock.R
import ua.corvus.dock.core.FeatureHooks
import ua.corvus.dock.settings.CorvusDockTheme
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository
import ua.corvus.dock.settings.SettingsNavigation

class DockTilePreferencesActivity : ComponentActivity() {
    private val serviceEnabled = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val settings by DockSettingsRepository
                .get(applicationContext)
                .settings
                .collectAsState(initial = DockSettings())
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
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.m08_preferences_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        M08SettingsContent(
                            serviceEnabled = serviceEnabled.value,
                            onOpenAccessibility = {
                                SettingsNavigation.launch(
                                    this@DockTilePreferencesActivity,
                                    SettingsNavigation.accessibilitySettingsIntent(),
                                    R.string.m08_screen_accessibility_settings,
                                )
                            },
                            onAfterFullDisable = {
                                refreshServiceState()
                                window.decorView.postDelayed(
                                    { refreshServiceState() },
                                    600L,
                                )
                            },
                        )
                        OutlinedButton(
                            onClick = { finish() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Text(stringResource(R.string.m08_close))
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshServiceState()
    }

    private fun refreshServiceState() {
        serviceEnabled.value = M08Controller.isAccessibilityEnabled(this)
    }
}
