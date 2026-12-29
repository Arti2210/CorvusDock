package ua.corvus.dock.feature.enable

import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.ActionHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection

class M08Feature : DockFeature {
    override val id: String = "m08"

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "m08_enable",
                titleRes = R.string.m08_section_title,
                content = { M08SettingsContent() },
            ),
        )
    }

    override val service: ServiceHook = object : ServiceHook {
        override fun onServiceConnected(host: DockServiceHost) {
            M08Controller.onServiceConnected(host)
        }

        override fun onServiceDestroyed(host: DockServiceHost) {
            M08Controller.onServiceDestroyed(host)
        }
    }

    override val actions: ActionHook = object : ActionHook {
        override fun execute(host: DockServiceHost, action: ActionId): Boolean {
            if (action != ActionId.DISABLE_SELF) return false
            return try {
                host.service.disableSelf()
                true
            } catch (throwable: Throwable) {
                LocalLog.error("m08", "disableSelf", throwable)
                false
            }
        }
    }
}
