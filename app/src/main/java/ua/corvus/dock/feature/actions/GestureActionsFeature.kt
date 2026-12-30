package ua.corvus.dock.feature.actions

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.onboarding.MainActivity
import ua.corvus.dock.settings.DockSettings

object ActionAvailability {
    var splitScreen by mutableStateOf(false)
}

class GestureActionsFeature : DockFeature {
    override val id: String = FEATURE_ID

    private val planner = DoubleTapPlanner()
    private var torch: TorchController? = null
    private var splitScreenAvailable = false

    override val actions: ActionHook = object : ActionHook {
        override fun execute(host: DockServiceHost, action: ActionId): Boolean {
            return executeAction(host, action)
        }

        override fun available(host: DockServiceHost): Set<ActionId> {
            return if (splitScreenAvailable) {
                ActionCatalog.moduleActions
            } else {
                ActionCatalog.moduleActions - ActionId.SPLIT_SCREEN
            }
        }
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> {
            return listOf(
                SettingsSection(
                    id = "m02-gestures",
                    titleRes = R.string.settings_section_gestures,
                ) {
                    GestureSettingsSection()
                },
            )
        }
    }

    override val service: ServiceHook = object : ServiceHook {
        override fun onServiceConnected(host: DockServiceHost) {
            cancelDeferred(host)
            torch = TorchController(host.service).also { it.register() }
            updateSystemActions(host)
        }

        override fun onServiceDestroyed(host: DockServiceHost) {
            cancelDeferred(host)
            torch?.unregister()
            torch = null
            splitScreenAvailable = false
            ActionAvailability.splitScreen = false
        }

        override fun onSystemActionsChanged(host: DockServiceHost) {
            updateSystemActions(host)
        }

        override fun onVisibilityChanged(
            host: DockServiceHost,
            state: VisibilityState,
            reasons: Set<VisibilityReason>,
        ) {
            if (state == VisibilityState.HIDDEN) cancelDeferred(host)
        }

        override fun onConfigurationChanged(host: DockServiceHost, newConfig: android.content.res.Configuration) {
            cancelDeferred(host)
        }

        override fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) {
            cancelDeferred(host)
        }

        override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
            return when (event) {
                GestureEvent.Tap -> {
                    handleTap(host)
                    true
                }

                GestureEvent.HoldStarted -> {
                    flushDeferred(host)
                    false
                }

                GestureEvent.DragStart -> {
                    flushDeferred(host)
                    false
                }

                GestureEvent.DragEnd, is GestureEvent.DragBy -> false

                GestureEvent.HoldRelease -> {
                    flushDeferred(host)
                    executeGesture(host, GestureId.HOLD_RELEASE)
                    true
                }

                is GestureEvent.HoldSwipe -> {
                    flushDeferred(host)
                    executeGesture(host, GestureMappings.gestureFor(event.direction))
                    true
                }

                is GestureEvent.Recognized -> false
            }
        }
    }

    private fun handleTap(host: DockServiceHost) {
        val doubleTapEnabled = actionFor(host.settings, GestureId.DOUBLE_TAP) != ActionId.NOTHING
        val decision = planner.onTap(SystemClock.uptimeMillis(), doubleTapEnabled)
        if (decision.cancelPending) host.cancelScheduled(TAG_DEFERRED_TAP)
        decision.emit?.let { executeGesture(host, it) }
        if (decision.schedulePending) {
            host.schedule(TAG_DEFERRED_TAP, planner.windowMs, Runnable {
                val gesture = planner.onTimeout() ?: return@Runnable
                executeGesture(host, gesture)
            })
        }
    }

    private fun flushDeferred(host: DockServiceHost) {
        val gesture = planner.onOtherGesture() ?: return
        host.cancelScheduled(TAG_DEFERRED_TAP)
        executeGesture(host, gesture)
    }

    private fun cancelDeferred(host: DockServiceHost) {
        host.cancelScheduled(TAG_DEFERRED_TAP)
        planner.cancel()
    }

    private fun executeGesture(host: DockServiceHost, gesture: GestureId) {
        val action = actionFor(host.settings, gesture)
        host.dispatchAction(action)
    }

    private fun actionFor(settings: DockSettings, gesture: GestureId): ActionId {
        return settings.actions[gesture] ?: DefaultGestureActions.actionFor(gesture)
    }

    private fun updateSystemActions(host: DockServiceHost) {
        splitScreenAvailable = detectSplitScreen(host.service)
        ActionAvailability.splitScreen = splitScreenAvailable
    }

    private fun detectSplitScreen(service: AccessibilityService): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return try {
            service.getSystemActions().any { action ->
                action.id == AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
            }
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "splitScreen", throwable)
            false
        }
    }

    private fun executeAction(host: DockServiceHost, action: ActionId): Boolean {
        if (action !in ActionCatalog.moduleActions) return false
        when (action) {
            ActionId.NOTHING -> Unit
            ActionId.BACK, ActionId.HOME, ActionId.RECENTS,
            ActionId.NOTIFICATIONS, ActionId.QUICK_SETTINGS,
            ActionId.POWER_MENU, ActionId.LOCK_SCREEN -> {
                val global = globalActionFor(action) ?: return false
                performGlobal(host, global, action)
            }

            ActionId.BACK_TWICE -> {
                performTwice(host, AccessibilityService.GLOBAL_ACTION_BACK, action, TAG_BACK_TWICE, GestureMappings.BACK_TWICE_DELAY_MS)
            }

            ActionId.PREVIOUS_APP -> {
                performTwice(host, AccessibilityService.GLOBAL_ACTION_RECENTS, action, TAG_PREVIOUS_APP, GestureMappings.PREVIOUS_APP_DELAY_MS)
            }

            ActionId.SPLIT_SCREEN -> {
                if (!splitScreenAvailable) {
                    toastRejected(host, action)
                } else {
                    performGlobal(host, AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN, action)
                }
            }

            ActionId.SCREENSHOT -> performScreenshot(host)
            ActionId.PLAY_PAUSE -> sendMediaKey(host, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, action)
            ActionId.NEXT_TRACK -> sendMediaKey(host, KeyEvent.KEYCODE_MEDIA_NEXT, action)
            ActionId.PREVIOUS_TRACK -> sendMediaKey(host, KeyEvent.KEYCODE_MEDIA_PREVIOUS, action)
            ActionId.VOLUME_PANEL -> showVolumePanel(host, action)
            ActionId.TORCH -> toggleTorch(host, action)
            ActionId.HIDE_10S -> hideForTenSeconds(host)
            ActionId.OPEN_SETTINGS -> openSettings(host, action)
            else -> return false
        }
        return true
    }

    private fun globalActionFor(action: ActionId): Int? = when (action) {
        ActionId.BACK -> AccessibilityService.GLOBAL_ACTION_BACK
        ActionId.HOME -> AccessibilityService.GLOBAL_ACTION_HOME
        ActionId.RECENTS -> AccessibilityService.GLOBAL_ACTION_RECENTS
        ActionId.NOTIFICATIONS -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
        ActionId.QUICK_SETTINGS -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
        ActionId.POWER_MENU -> AccessibilityService.GLOBAL_ACTION_POWER_DIALOG
        ActionId.LOCK_SCREEN -> AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
        else -> null
    }

    private fun performGlobal(host: DockServiceHost, globalAction: Int, action: ActionId): Boolean {
        val performed = try {
            host.service.performGlobalAction(globalAction)
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "performGlobalAction", throwable)
            false
        }
        if (!performed) toastRejected(host, action)
        return performed
    }

    private fun performTwice(
        host: DockServiceHost,
        globalAction: Int,
        action: ActionId,
        tag: String,
        delayMs: Long,
    ) {
        if (!performGlobal(host, globalAction, action)) return
        host.schedule(tag, delayMs, Runnable {
            performGlobal(host, globalAction, action)
        })
    }

    private fun performScreenshot(host: DockServiceHost) {
        host.setVisibilityReason(VisibilityReason.SCREENSHOT, true)
        host.schedule(TAG_SCREENSHOT, GestureMappings.SCREENSHOT_HIDE_DELAY_MS, Runnable {
            try {
                performGlobal(
                    host,
                    AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT,
                    ActionId.SCREENSHOT,
                )
            } finally {
                host.setVisibilityReason(VisibilityReason.SCREENSHOT, false)
            }
        })
    }

    private fun sendMediaKey(host: DockServiceHost, keyCode: Int, action: ActionId) {
        val succeeded = try {
            val audioManager = host.service.getSystemService(AudioManager::class.java)
            if (audioManager == null) {
                false
            } else {
                val now = SystemClock.uptimeMillis()
                audioManager.dispatchMediaKeyEvent(
                    KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0),
                )
                audioManager.dispatchMediaKeyEvent(
                    KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0),
                )
                true
            }
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "mediaKey", throwable)
            false
        }
        if (!succeeded) toastRejected(host, action)
    }

    private fun showVolumePanel(host: DockServiceHost, action: ActionId) {
        val succeeded = try {
            val audioManager = host.service.getSystemService(AudioManager::class.java)
            if (audioManager == null) {
                false
            } else {
                audioManager.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
                true
            }
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "volumePanel", throwable)
            false
        }
        if (!succeeded) toastRejected(host, action)
    }

    private fun toggleTorch(host: DockServiceHost, action: ActionId) {
        val controller = torch ?: TorchController(host.service).also {
            it.register()
            torch = it
        }
        if (!controller.toggle()) toastRejected(host, action)
    }

    private fun hideForTenSeconds(host: DockServiceHost) {
        host.setVisibilityReason(VisibilityReason.TEMPORARY_HIDE, true)
        host.schedule(TAG_TEMP_HIDE, GestureMappings.HIDE_10S_MS, Runnable {
            host.setVisibilityReason(VisibilityReason.TEMPORARY_HIDE, false)
        })
    }

    private fun openSettings(host: DockServiceHost, action: ActionId) {
        try {
            val intent = Intent(host.service, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            host.service.startActivity(intent)
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "openSettings", throwable)
            toastRejected(host, action)
        }
    }

    private fun toastRejected(host: DockServiceHost, action: ActionId) {
        val label = try {
            host.service.getString(action.labelRes)
        } catch (_: Throwable) {
            action.id
        }
        host.showToast(R.string.action_rejected, label)
    }

    private companion object {
        const val FEATURE_ID = "m02-actions"
        const val TAG_DEFERRED_TAP = "m02.deferred_tap"
        const val TAG_BACK_TWICE = "m02.back_twice"
        const val TAG_PREVIOUS_APP = "m02.previous_app"
        const val TAG_SCREENSHOT = "m02.screenshot"
        const val TAG_TEMP_HIDE = "m02.temp_hide"
    }
}
