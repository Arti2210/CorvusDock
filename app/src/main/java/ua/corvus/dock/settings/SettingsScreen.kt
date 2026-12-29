package ua.corvus.dock.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ua.corvus.dock.Features
import ua.corvus.dock.R
import ua.corvus.dock.core.AppPalette
import ua.corvus.dock.core.DockMetrics
import ua.corvus.dock.core.FeatureHooks
import ua.corvus.dock.core.SettingsSearch
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.overlay.DockView

@Composable
fun CorvusDockTheme(
    palette: AppPalette = AppPalette.default(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = palette.toColorScheme(),
        content = content,
    )
}

private fun AppPalette.toColorScheme(): ColorScheme {
    val primaryColor = Color(primary)
    val onPrimaryColor = Color(onPrimary)
    val secondaryColor = Color(secondary)
    val onSecondaryColor = Color(onSecondary)
    val backgroundColor = Color(background)
    val onBackgroundColor = Color(onBackground)
    val surfaceColor = Color(surface)
    val onSurfaceColor = Color(onSurface)
    val surfaceVariantColor = Color(surfaceVariant)
    val onSurfaceVariantColor = Color(onSurfaceVariant)
    val outlineColor = Color(outline)
    return if (dark) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = onPrimaryColor,
            secondary = secondaryColor,
            onSecondary = onSecondaryColor,
            background = backgroundColor,
            onBackground = onBackgroundColor,
            surface = surfaceColor,
            onSurface = onSurfaceColor,
            surfaceVariant = surfaceVariantColor,
            onSurfaceVariant = onSurfaceVariantColor,
            outline = outlineColor,
        )
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = onPrimaryColor,
            secondary = secondaryColor,
            onSecondary = onSecondaryColor,
            background = backgroundColor,
            onBackground = onBackgroundColor,
            surface = surfaceColor,
            onSurface = onSurfaceColor,
            surfaceVariant = surfaceVariantColor,
            onSurfaceVariant = onSurfaceVariantColor,
            outline = outlineColor,
        )
    }
}

@Composable
fun SettingsScreen(
    serviceEnabled: Boolean,
    settings: DockSettings,
    sections: List<SettingsSection>,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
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
                if (serviceEnabled) {
                    R.string.service_status_enabled
                } else {
                    R.string.service_status_disabled
                },
            ),
            style = MaterialTheme.typography.titleMedium,
            color = if (serviceEnabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.secondary
            },
        )
        if (!serviceEnabled) {
            Text(
                text = stringResource(R.string.settings_service_disabled_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Button(
                onClick = onOpenAccessibilitySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.enable_service_button))
            }
            OutlinedButton(
                onClick = onOpenAppDetails,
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
        }

        Text(
            text = stringResource(R.string.settings_section_main),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        DockPreview(settings = settings)

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text(stringResource(R.string.settings_search_label)) },
            placeholder = { Text(stringResource(R.string.settings_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        var anySectionVisible = false
        for (section in sections) {
            val title = stringResource(section.titleRes)
            val keywords = ArrayList<String>(section.keywordsRes.size)
            for (keywordRes in section.keywordsRes) {
                keywords += stringResource(keywordRes)
            }
            if (!SettingsSearch.matches(searchQuery, title, keywords)) continue
            anySectionVisible = true
            key(section.id) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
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
                        section.content()
                    }
                }
            }
        }
        if (!anySectionVisible && searchQuery.isNotBlank()) {
            Text(
                text = stringResource(R.string.settings_search_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun DockPreview(settings: DockSettings) {
    val context = LocalContext.current
    val metrics = FeatureHooks.metrics(Features.all, settings)
    val feedback = FeatureHooks.feedbackConfig(Features.all, settings)
    val windowDp = metrics.windowDp
    val plateMinHeight = maxOf(windowDp, 88f + 2f * metrics.marginDp) + 24f

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = plateMinHeight.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = plateMinHeight.dp),
            contentAlignment = Alignment.Center,
        ) {
            key(metrics.marginDp.dp) {
                AndroidView(
                    modifier = Modifier.size(windowDp.dp),
                    factory = { viewContext ->
                        DockView(
                            context = viewContext,
                            applyTouchableRegion = false,
                            shadowMarginDp = metrics.marginDp,
                        ).apply {
                            onGestureEvent = null
                        }
                    },
                    update = { view ->
                        view.setShadowMarginDp(metrics.marginDp)
                        view.setAnimationTuning(
                            speed = feedback?.animationSpeed ?: 1f,
                            respectSystem = feedback?.respectRemoveAnimations ?: false,
                        )
                        view.updatePresentation(
                            FeatureHooks.renderer(context, Features.all, settings),
                        )
                    },
                )
            }
        }
    }
}
