package ua.corvus.dock.feature.extras

import ua.corvus.dock.R
import ua.corvus.dock.core.AppearanceHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.settings.DockSettings

class ExtrasFeature : DockFeature {
    override val id: String = "extras"

    override val appearance: AppearanceHook = object : AppearanceHook {
        override fun renderer(settings: DockSettings): DockRenderer? {
            val extras = ExtrasRuntime.settings
            if (!extras.holdHintsEnabled && !extras.nightEnabled && !extras.timersEnabled) {
                return null
            }
            return ExtrasRenderer(settings.actions)
        }
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = id,
                titleRes = R.string.extras_section_title,
                content = { ExtrasSettingsContent() },
            ),
        )
    }

    override val service = ExtrasServiceHook()
}
