package ua.corvus.dock.feature.theme

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.core.AppPalette
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.PlatformCompat
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository

private const val TAG = "m06_theme"

@Composable
internal fun ThemeAndLanguageSection() {
    val context = LocalContext.current
    val repository = remember { DockSettingsRepository.get(context) }
    val settings by repository.settings.collectAsState(initial = DockSettings())
    val scope = rememberCoroutineScope()
    val selectedTheme = AppThemeCatalog.fromId(settings.themeId)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.m06_theme_group_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        for (theme in AppTheme.entries) {
            val selected = theme == selectedTheme
            val preview = AppThemeCatalog.palette(context, theme)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = {
                            scope.launch {
                                try {
                                    repository.setThemeId(theme.id)
                                } catch (throwable: Throwable) {
                                    LocalLog.error(TAG, "setThemeId", throwable)
                                }
                            }
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ThemeSwatch(preview)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(theme.labelRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(theme.descriptionRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RadioButton(selected = selected, onClick = null)
            }
        }

        if (PlatformCompat.supportsPerAppLocale(Build.VERSION.SDK_INT)) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.m06_language_group_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(
                        selected = true,
                        role = Role.RadioButton,
                        onClick = { applyUkrainianLocale(context) },
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.m06_language_ukrainian),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.m06_language_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RadioButton(selected = true, onClick = null)
            }
        }
    }
}

@Composable
private fun ThemeSwatch(palette: AppPalette) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color(palette.background))
            .border(1.dp, Color(palette.outline), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(Color(palette.primary)),
        )
    }
}

private fun applyUkrainianLocale(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        applyUkrainianLocaleApi33(context)
        return
    }
    showLanguageApplyFailed(context)
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun applyUkrainianLocaleApi33(context: Context) {
    try {
        val localeManager = context.getSystemService(LocaleManager::class.java)
        if (localeManager == null) {
            showLanguageApplyFailed(context)
            return
        }
        localeManager.applicationLocales = LocaleList.forLanguageTags("uk")
    } catch (throwable: Throwable) {
        LocalLog.error(TAG, "applyUkrainianLocale", throwable)
        showLanguageApplyFailed(context)
    }
}

private fun showLanguageApplyFailed(context: Context) {
    Toast.makeText(
        context,
        context.getString(R.string.m06_language_apply_failed),
        Toast.LENGTH_SHORT,
    ).show()
}
