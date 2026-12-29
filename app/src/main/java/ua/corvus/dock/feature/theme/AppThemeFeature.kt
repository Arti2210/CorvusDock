package ua.corvus.dock.feature.theme

import ua.corvus.dock.R
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.core.ThemeHook

class AppThemeFeature : DockFeature {
    override val id: String = "m06_theme"

    override val theme: ThemeHook = ThemeHook { context, settings ->
        AppThemeCatalog.palette(context, settings.themeId)
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "m06_theme",
                titleRes = R.string.m06_section_title,
            ) {
                ThemeAndLanguageSection()
            },
        )
    }
}
