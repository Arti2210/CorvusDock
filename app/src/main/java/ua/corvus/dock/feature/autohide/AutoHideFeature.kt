package ua.corvus.dock.feature.autohide

import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.ActionHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection

class AutoHideFeature : DockFeature {
    override val id: String = "autohide"

    private val serviceHook = AutoHideServiceHook()

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> {
            return listOf(
                SettingsSection(
                    id = "autohide",
                    titleRes = R.string.autohide_settings_section,
                    keywordsRes = listOf(
                        R.string.autohide_keyword_fullscreen,
                        R.string.autohide_keyword_profiles,
                    ),
                    content = { AutoHideSettingsSection() },
                ),
            )
        }
    }

    override val service: ServiceHook get() = serviceHook

    override val actions: ActionHook = object : ActionHook {
        override fun execute(host: DockServiceHost, action: ActionId): Boolean {
            return serviceHook.interceptAction(host, action)
        }
    }
}
