package ua.corvus.dock.feature.menu

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.ActionHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState

class DockMenuFeature : DockFeature {
    override val id: String = "m10-menu"

    private val executor = MenuActionExecutor()
    private var overlay: DockMenuOverlay? = null
    private var splitScreenAvailable = false
    private var config = MenuConfig()
    private var scope: CoroutineScope? = null

    override val actions: ActionHook = object : ActionHook {
        override fun execute(host: DockServiceHost, action: ActionId): Boolean {
            if (action !in MenuActionPolicy.MODULE_ACTIONS) return false
            return when (action) {
                ActionId.LAUNCH_APP -> {
                    executor.launchApp(host, config)
                    true
                }

                ActionId.SHORTCUT -> {
                    executor.launchShortcut(host, config)
                    true
                }

                ActionId.BRIGHTNESS -> {
                    executor.cycleBrightness(host)
                    true
                }

                ActionId.ROTATION -> {
                    executor.toggleRotation(host)
                    true
                }

                ActionId.SPLIT_SCREEN -> {
                    refreshSplitScreen(host)
                    executor.toggleSplitScreen(host, splitScreenAvailable)
                    true
                }

                ActionId.DOCK_MENU -> openMenu(host)
                else -> false
            }
        }

        override fun available(host: DockServiceHost): Set<ActionId> {
            refreshSplitScreen(host)
            return MenuActionPolicy.availableActions(splitScreenAvailable)
        }
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "m10-menu",
                titleRes = R.string.menu_section_title,
                keywordsRes = listOf(R.string.menu_keywords),
                content = { MenuSettingsContent() },
            ),
        )
    }

    override val service: ServiceHook = object : ServiceHook {
        override fun onServiceConnected(host: DockServiceHost) {
            refreshSplitScreen(host)
            scope?.cancel()
            val repository = MenuSettingsRepository.get(host.service)
            val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            scope = newScope
            newScope.launch {
                try {
                    repository.config.collect { stored -> config = stored }
                } catch (throwable: Throwable) {
                    LocalLog.error(id, "collectMenuConfig", throwable)
                }
            }
        }

        override fun onServiceDestroyed(host: DockServiceHost) {
            closeMenu(MenuCloseReason.SERVICE_DESTROYED)
            scope?.cancel()
            scope = null
            splitScreenAvailable = false
            MenuRuntimeState.splitScreenAvailable = false
        }

        override fun onSystemActionsChanged(host: DockServiceHost) {
            refreshSplitScreen(host)
        }

        override fun onVisibilityChanged(
            host: DockServiceHost,
            state: VisibilityState,
            reasons: Set<VisibilityReason>,
        ) {
            if (state == VisibilityState.HIDDEN) closeMenu(MenuCloseReason.HIDDEN)
        }

        override fun onConfigurationChanged(
            host: DockServiceHost,
            newConfig: android.content.res.Configuration,
        ) {
            closeMenu(MenuCloseReason.CONFIGURATION_CHANGED)
        }
    }

    private fun refreshSplitScreen(host: DockServiceHost) {
        splitScreenAvailable = executor.hasSplitScreen(host.service)
        MenuRuntimeState.splitScreenAvailable = splitScreenAvailable
    }

    private fun openMenu(host: DockServiceHost): Boolean {
        closeMenu(MenuCloseReason.HIDDEN)
        refreshSplitScreen(host)
        val menu = DockMenuOverlay(
            host = host,
            onAction = { action -> host.dispatchAction(action) },
            onClosed = { overlay = null },
        )
        val shown = menu.show(config, splitScreenAvailable)
        if (shown) {
            overlay = menu
        } else {
            LocalLog.record(id, "openMenu: не вдалося показати меню")
        }
        return shown
    }

    private fun closeMenu(reason: MenuCloseReason) {
        val current = overlay
        overlay = null
        current?.close(reason)
    }
}
