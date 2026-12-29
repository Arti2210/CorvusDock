package ua.corvus.dock.feature.permissions

import ua.corvus.dock.R
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection

class PermissionWizardFeature : DockFeature {
    override val id: String = "permissions"

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> {
            return listOf(
                SettingsSection(
                    id = "permissions_wizard",
                    titleRes = R.string.permissions_section_title,
                    content = { PermissionWizardSectionContent() },
                ),
            )
        }
    }
}
