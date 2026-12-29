package ua.corvus.dock.feature.position

import android.content.res.Configuration
import ua.corvus.dock.R
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.settings.DockSettings

class PositionFeature : DockFeature {
    override val id: String = "position"

    private val controller = PositionBehaviorController()

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = id,
                titleRes = R.string.position_section_title,
                content = { PositionSettingsContent() },
            ),
        )
    }

    override val service: ServiceHook = object : ServiceHook {
        override fun onServiceConnected(host: DockServiceHost) {
            controller.onServiceConnected(host)
        }

        override fun onServiceDestroyed(host: DockServiceHost) {
            controller.onServiceDestroyed(host)
        }

        override fun onConfigurationChanged(host: DockServiceHost, newConfig: Configuration) {
            controller.onConfigurationChanged(host)
        }

        override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
            return controller.onGesture(host, event)
        }

        override fun onVisibilityChanged(
            host: DockServiceHost,
            state: VisibilityState,
            reasons: Set<VisibilityReason>,
        ) {
            controller.onVisibilityChanged(host, state, reasons)
        }

        override fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) {
            controller.onSettingsChanged(host, settings)
        }

        override fun onKeyboardChanged(host: DockServiceHost, keyboardTopPx: Int) {
            controller.onKeyboardChanged(host, keyboardTopPx)
        }
    }

    companion object {
        const val ACTION_SHOW_DOCK = "ua.corvus.dock.action.M04_SHOW_DOCK"
    }
}
