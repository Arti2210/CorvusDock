package ua.corvus.dock.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ua.corvus.dock.R
import ua.corvus.dock.core.SettingsSearch
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureMode

private data class DrawerEntry(
    val id: String?,
    val title: String,
    val status: String,
    val meta: SettingsMenuMeta,
)

@Composable
internal fun SettingsDrawerContent(
    sections: List<SettingsSection>,
    selectedId: String?,
    settings: DockSettings,
    serviceEnabled: Boolean,
    statusOverrides: Map<String, SettingsMenuStatus>,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelect: (String?) -> Unit,
    motionMs: Int,
    modifier: Modifier = Modifier,
) {
    val homeTitle = stringResource(R.string.n02_home_title)
    val homeKeywords = stringResource(R.string.n02_home_keywords)
    val homeMatches = SettingsSearch.matches(query, homeTitle, listOf(homeKeywords))
    val displayGroups = ArrayList<Pair<SettingsMenuGroup, List<DrawerEntry>>>()
    for (group in SettingsMenuGroup.entries) {
        val entries = ArrayList<DrawerEntry>()
        if (group == SettingsMenuGroup.OVERVIEW && homeMatches) {
            entries += DrawerEntry(
                id = null,
                title = homeTitle,
                status = settingsMenuStatusText(
                    sectionId = null,
                    settings = settings,
                    serviceEnabled = serviceEnabled,
                    statusOverrides = statusOverrides,
                ),
                meta = SettingsMenuModel.homeMeta,
            )
        }
        for (section in sections) {
            if (SettingsMenuModel.metaFor(section.id).group != group) continue
            val title = stringResource(section.titleRes)
            val keywords = ArrayList<String>(section.keywordsRes.size)
            for (keywordRes in section.keywordsRes) {
                keywords += stringResource(keywordRes)
            }
            if (!SettingsSearch.matches(query, title, keywords)) continue
            entries += DrawerEntry(
                id = section.id,
                title = title,
                status = settingsMenuStatusText(
                    sectionId = section.id,
                    settings = settings,
                    serviceEnabled = serviceEnabled,
                    statusOverrides = statusOverrides,
                ),
                meta = SettingsMenuModel.metaFor(section.id),
            )
        }
        if (entries.isNotEmpty()) displayGroups += group to entries
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center,
            ) {
                DockViewContent(
                    settings = settings,
                    diameterOverrideDp = 26f,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        if (serviceEnabled) {
                            R.string.n02_status_service_on
                        } else {
                            R.string.n02_status_service_off
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.n02_drawer_search_hint)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_n02_search),
                    contentDescription = null,
                )
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(8.dp))

        if (displayGroups.isEmpty() && query.isNotBlank()) {
            Text(
                text = stringResource(R.string.settings_search_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
        }

        for ((group, entries) in displayGroups) {
            Text(
                text = stringResource(group.titleRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 6.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (entry in entries) {
                    DrawerItemRow(
                        entry = entry,
                        selected = entry.id == selectedId,
                        motionMs = motionMs,
                        onClick = { onSelect(entry.id) },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DrawerItemRow(
    entry: DrawerEntry,
    selected: Boolean,
    motionMs: Int,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val background by animateColorAsState(
        targetValue = if (selected) primary.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = tween(durationMillis = motionMs, easing = FastOutSlowInEasing),
        label = "drawerItemBackground",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) primary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(durationMillis = motionMs, easing = FastOutSlowInEasing),
        label = "drawerItemForeground",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) primary else Color.Transparent),
        )
        Spacer(Modifier.width(9.dp))
        Icon(
            painter = painterResource(entry.meta.iconRes),
            contentDescription = null,
            tint = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = foreground,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun settingsMenuStatusText(
    sectionId: String?,
    settings: DockSettings,
    serviceEnabled: Boolean,
    statusOverrides: Map<String, SettingsMenuStatus>,
): String {
    if (sectionId != null) {
        val override = statusOverrides[sectionId]
        if (override != null) {
            return stringResource(override.textRes, *override.args.toTypedArray())
        }
    }
    return when (sectionId) {
        null -> stringResource(
            if (serviceEnabled) R.string.n02_status_service_on else R.string.n02_status_service_off,
        )

        "size" -> stringResource(
            R.string.n02_status_size,
            settings.appearance.diameterDp.coerceIn(20f, 88f).roundToInt(),
        )

        "appearance" -> stringResource(
            R.string.n02_status_skin,
            stringResource(
                when (SkinId.fromId(settings.appearance.skinId)) {
                    SkinId.PUPIL -> R.string.skin_pupil
                    SkinId.FACETS -> R.string.skin_facets
                    SkinId.HUAWEI_CLASSIC -> R.string.skin_huawei_classic
                    SkinId.GLASS -> R.string.skin_glass
                    SkinId.TITAN -> R.string.skin_titan
                    SkinId.AMBER -> R.string.skin_amber
                    SkinId.TACTICAL -> R.string.skin_tactical
                    SkinId.ECLIPSE -> R.string.skin_eclipse
                    SkinId.RAVEN -> R.string.skin_raven
                    SkinId.CROW_WING, null -> R.string.skin_pero
                },
            ),
        )

        "m06_theme" -> stringResource(
            R.string.n02_status_theme,
            stringResource(
                when (settings.themeId) {
                    "light" -> R.string.m06_theme_light
                    "black" -> R.string.m06_theme_black
                    "amber" -> R.string.m06_theme_amber
                    "tactical" -> R.string.m06_theme_tactical
                    "wallpaper" -> R.string.m06_theme_wallpaper
                    "system" -> R.string.m06_theme_system
                    else -> R.string.m06_theme_crow_dark
                },
            ),
        )

        "m02-gestures" -> {
            val action = settings.actions[GestureId.TAP] ?: DefaultGestureActions.actionFor(GestureId.TAP)
            stringResource(
                R.string.n02_status_tap,
                stringResource(action.labelRes),
            )
        }

        "gestures" -> stringResource(
            R.string.n02_status_gesture_mode,
            stringResource(
                when (settings.gestures.mode) {
                    GestureMode.HUAWEI -> R.string.gestures_mode_value_huawei
                    GestureMode.GESTURES -> R.string.gestures_mode_value_gestures
                },
            ),
        )

        "permissions_wizard" -> stringResource(
            if (serviceEnabled) {
                R.string.n02_status_permissions_done
            } else {
                R.string.n02_status_permissions_todo
            },
        )

        "m12_feedback" -> stringResource(
            R.string.n02_status_feedback,
            stringResource(
                if (settings.feedback.hapticsEnabled) {
                    R.string.n02_status_enabled
                } else {
                    R.string.n02_status_disabled
                },
            ),
            stringResource(
                if (settings.feedback.soundEnabled) {
                    R.string.n02_status_enabled
                } else {
                    R.string.n02_status_disabled
                },
            ),
        )

        "m12_system" -> stringResource(R.string.n02_status_system)
        else -> stringResource(R.string.n02_status_open)
    }
}
