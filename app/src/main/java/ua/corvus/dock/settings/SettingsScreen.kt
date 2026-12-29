package ua.corvus.dock.settings

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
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

@Suppress("DEPRECATION")
@Composable
fun SettingsScreen(
    serviceEnabled: Boolean,
    settings: DockSettings,
    sections: List<SettingsSection>,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    initialSectionId: String? = null,
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var drawerQuery by rememberSaveable { mutableStateOf("") }
    var currentSectionId by rememberSaveable(initialSectionId) {
        mutableStateOf(initialSectionId)
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val initialStatus = SettingsMenuStatus(R.string.n02_status_open)
    val autoHideStatus by remember(context) {
        Features.autoHideMenuStatus(context)
    }.collectAsState(initial = initialStatus)
    val menuStatus by remember(context) {
        Features.menuSettingsStatus(context)
    }.collectAsState(initial = initialStatus)
    val positionStatus by remember(context) {
        Features.positionMenuStatus(context)
    }.collectAsState(initial = initialStatus)
    val m08Enabled = rememberM08Enabled(context)
    val calibrationStatus = remember(currentSectionId, drawerState.isOpen) {
        Features.clearBackgroundMenuStatus(context)
    }
    val statusOverrides = mapOf(
        "autohide" to autoHideStatus,
        "m10-menu" to menuStatus,
        "position" to positionStatus,
        "m08_enable" to SettingsMenuStatus(
            if (m08Enabled) R.string.n02_status_dock_on else R.string.n02_status_dock_off,
        ),
        "clearbg" to calibrationStatus,
    )

    val systemAnimationsDisabled = runCatching {
        AndroidSettings.Global.getFloat(
            context.contentResolver,
            AndroidSettings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
    val drawerMotionMs = N02Motion.durationMs(
        N02Motion.BASE_DRAWER_MS,
        settings.feedback,
        systemAnimationsDisabled,
    )
    val screenMotionMs = N02Motion.durationMs(
        N02Motion.BASE_SCREEN_MS,
        settings.feedback,
        systemAnimationsDisabled,
    )

    fun openDrawer() {
        scope.launch {
            if (!drawerState.isOpen) {
                drawerState.animateTo(
                    DrawerValue.Open,
                    tween<Float>(durationMillis = drawerMotionMs, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    fun closeDrawer() {
        scope.launch {
            if (!drawerState.isClosed) {
                drawerState.animateTo(
                    DrawerValue.Closed,
                    tween<Float>(durationMillis = drawerMotionMs, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    LaunchedEffect(drawerState.isOpen) {
        if (!drawerState.isOpen) drawerQuery = ""
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 320.dp),
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                SettingsDrawerContent(
                    sections = sections,
                    selectedId = currentSectionId,
                    settings = settings,
                    serviceEnabled = serviceEnabled,
                    statusOverrides = statusOverrides,
                    query = drawerQuery,
                    onQueryChange = { drawerQuery = it },
                    onSelect = { sectionId ->
                        currentSectionId = sectionId
                        searchQuery = ""
                        closeDrawer()
                    },
                    motionMs = drawerMotionMs,
                )
            }
        },
    ) {
        BackHandler(
            enabled = currentSectionId != null &&
                !drawerState.isOpen &&
                drawerState.targetValue == DrawerValue.Closed,
        ) {
            currentSectionId = null
        }

        AnimatedContent(
            targetState = currentSectionId,
            transitionSpec = {
                val slideSpec = tween<IntOffset>(
                    durationMillis = screenMotionMs,
                    easing = FastOutSlowInEasing,
                )
                val fadeSpec = tween<Float>(
                    durationMillis = screenMotionMs,
                    easing = FastOutSlowInEasing,
                )
                val goingBack = targetState == null
                val enterDirection = if (goingBack) -1 else 1
                val exitDirection = if (goingBack) 1 else -1
                (
                    slideInHorizontally(slideSpec) { fullWidth -> enterDirection * fullWidth / 10 } +
                        fadeIn(fadeSpec)
                    ) togetherWith (
                    slideOutHorizontally(slideSpec) { fullWidth -> exitDirection * fullWidth / 10 } +
                        fadeOut(fadeSpec)
                    )
            },
            modifier = Modifier.fillMaxSize(),
            label = "settingsScreenTransition",
        ) { sectionId ->
            val section = sectionId?.let { id -> sections.firstOrNull { it.id == id } }
            if (section == null) {
                MainSettingsContent(
                    serviceEnabled = serviceEnabled,
                    settings = settings,
                    sections = sections,
                    statusOverrides = statusOverrides,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    onOpenMenu = { openDrawer() },
                    onOpenSection = { id ->
                        searchQuery = ""
                        currentSectionId = id
                    },
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenAppDetails = onOpenAppDetails,
                )
            } else {
                SectionDetailContent(
                    section = section,
                    onBack = { currentSectionId = null },
                )
            }
        }
    }
}

@Composable
private fun MainSettingsContent(
    serviceEnabled: Boolean,
    settings: DockSettings,
    sections: List<SettingsSection>,
    statusOverrides: Map<String, SettingsMenuStatus>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenMenu: () -> Unit,
    onOpenSection: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconButton(
            onClick = onOpenMenu,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_n02_menu),
                contentDescription = stringResource(R.string.n02_menu_open),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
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
            onValueChange = onSearchQueryChange,
            label = { Text(stringResource(R.string.settings_search_label)) },
            placeholder = { Text(stringResource(R.string.settings_search_hint)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_n02_search),
                    contentDescription = null,
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        if (searchQuery.isNotBlank()) {
            SearchResults(
                sections = sections,
                statusOverrides = statusOverrides,
                settings = settings,
                serviceEnabled = serviceEnabled,
                query = searchQuery,
                onOpenSection = onOpenSection,
            )
        } else {
            for (section in SettingsMenuModel.primarySections(sections)) {
                key(section.id) {
                    SectionBlock(section = section)
                }
            }
        }
    }
}

@Composable
private fun SearchResults(
    sections: List<SettingsSection>,
    statusOverrides: Map<String, SettingsMenuStatus>,
    settings: DockSettings,
    serviceEnabled: Boolean,
    query: String,
    onOpenSection: (String) -> Unit,
) {
    val matches = ArrayList<Pair<SettingsSection, String>>()
    for (section in sections) {
        val title = stringResource(section.titleRes)
        val keywords = ArrayList<String>(section.keywordsRes.size)
        for (keywordRes in section.keywordsRes) {
            keywords += stringResource(keywordRes)
        }
        if (SettingsSearch.matches(query, title, keywords)) {
            matches += section to title
        }
    }
    Text(
        text = stringResource(R.string.n02_search_results),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    if (matches.isEmpty()) {
        Text(
            text = stringResource(R.string.settings_search_no_results),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        return
    }
    for ((section, title) in matches) {
        key(section.id) {
            val meta = SettingsMenuModel.metaFor(section.id)
            val status = settingsMenuStatusText(
                sectionId = section.id,
                settings = settings,
                serviceEnabled = serviceEnabled,
                statusOverrides = statusOverrides,
            )
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button) { onOpenSection(section.id) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(meta.iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionBlock(section: SettingsSection) {
    Text(
        text = stringResource(section.titleRes),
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

@Composable
private fun SectionDetailContent(
    section: SettingsSection,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_n02_back),
                    contentDescription = stringResource(R.string.n02_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = stringResource(section.titleRes),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
        }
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

@Composable
private fun DockPreview(settings: DockSettings) {
    val metrics: DockMetrics = FeatureHooks.metrics(Features.all, settings)
    val plateMinHeight = maxOf(metrics.windowDp, 88f + 2f * metrics.marginDp) + 24f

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
            DockViewContent(settings = settings)
        }
    }
}

@Composable
internal fun DockViewContent(
    settings: DockSettings,
    modifier: Modifier = Modifier,
    diameterOverrideDp: Float? = null,
) {
    val context = LocalContext.current
    val effectiveSettings = if (diameterOverrideDp != null) {
        settings.copy(
            appearance = settings.appearance.copy(diameterDp = diameterOverrideDp),
        )
    } else {
        settings
    }
    val metrics = FeatureHooks.metrics(Features.all, effectiveSettings)
    val feedback = FeatureHooks.feedbackConfig(Features.all, effectiveSettings)
    key(metrics.marginDp.dp) {
        AndroidView(
            modifier = modifier.size(metrics.windowDp.dp),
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
                    FeatureHooks.renderer(context, Features.all, effectiveSettings),
                )
            },
        )
    }
}

@Composable
private fun rememberM08Enabled(context: Context): Boolean {
    var enabled by remember(context) { mutableStateOf(Features.isDockEnabled(context)) }
    DisposableEffect(context) {
        val preferences = context.applicationContext.getSharedPreferences(
            Features.M08_PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == Features.M08_KEY_ENABLED) {
                enabled = Features.isDockEnabled(context)
            }
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    return enabled
}
