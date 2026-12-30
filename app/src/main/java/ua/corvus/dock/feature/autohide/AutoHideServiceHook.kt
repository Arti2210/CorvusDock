package ua.corvus.dock.feature.autohide

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.DockWindowEvent
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.HoldDirection
import ua.corvus.dock.overlay.WindowCompat
import ua.corvus.dock.settings.DockSettings

class AutoHideServiceHook : ServiceHook {
    private data class WindowInspection(
        val packageName: String?,
        val fullscreen: Boolean?,
        val systemOverlay: Boolean,
    )

    private var currentHost: DockServiceHost? = null
    private var scope: CoroutineScope? = null
    private var settings = AutoHideSettings()
    private var settingsLoaded = false
    private var homePackages: Set<String> = emptySet()
    private var state = ForegroundState()
    private var receiver: BroadcastReceiver? = null
    private var pendingActionOverride: ActionId? = null
    private var executingOverride = false

    override fun onServiceConnected(host: DockServiceHost) {
        currentHost = host
        try {
            homePackages = resolveHomePackages(host.service)
            val locked = readKeyguard(host.service)
            val landscape = host.service.resources.configuration.orientation ==
                Configuration.ORIENTATION_LANDSCAPE
            state = ForegroundState(
                isLandscape = landscape,
                isLocked = locked,
            )
            refreshWindowState(host)
            registerScreenReceiver(host.service.applicationContext)
            val repository = AutoHideSettingsRepository.get(host.service)
            val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            scope = newScope
            newScope.launch {
                try {
                    repository.settings.collect { updated ->
                        settings = updated
                        settingsLoaded = true
                        val activeHost = currentHost ?: return@collect
                        applyReasons(activeHost)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (throwable: Throwable) {
                    LocalLog.error(ID, "settings", throwable)
                }
            }
            applyReasons(host)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "onServiceConnected", throwable)
        }
    }

    override fun onServiceDestroyed(host: DockServiceHost) {
        scope?.cancel()
        scope = null
        unregisterScreenReceiver(host.service.applicationContext)
        currentHost = null
        settings = AutoHideSettings()
        settingsLoaded = false
        homePackages = emptySet()
        state = ForegroundState()
        pendingActionOverride = null
        executingOverride = false
    }

    override fun onWindowEvent(host: DockServiceHost, event: DockWindowEvent) {
        if (
            event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }
        try {
            val fallbackPackage = event.packageName?.trim()?.takeIf { it.isNotEmpty() }
                ?: state.packageName
            val inspection = inspectWindows(host.service, fallbackPackage)
            state = ForegroundStateReducer.onWindowEvent(
                state = state,
                packageName = inspection.packageName,
                fullscreen = inspection.fullscreen,
                systemOverlay = inspection.systemOverlay,
            )
            state = ForegroundStateReducer.onLockChanged(
                state,
                readKeyguard(host.service),
            )
            applyReasons(host)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "onWindowEvent", throwable)
        }
    }

    override fun onConfigurationChanged(host: DockServiceHost, newConfig: Configuration) {
        try {
            val landscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
            state = ForegroundStateReducer.onConfiguration(state, landscape)
            refreshWindowState(host)
            applyReasons(host)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "onConfigurationChanged", throwable)
        }
    }

    override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
        val gesture = gestureFor(event) ?: return false
        val override = AutoHideResolver.profileAction(settings, state.packageName, gesture)
        if (override == null) {
            pendingActionOverride = null
            return false
        }
        val defaultAction = host.settings.actions[gesture]
            ?: DefaultGestureActions.actionFor(gesture)
        if (defaultAction == ActionId.NOTHING) {
            pendingActionOverride = null
            dispatchOverride(host, override)
        } else {
            pendingActionOverride = override
        }
        return false
    }

    fun interceptAction(host: DockServiceHost, action: ActionId): Boolean {
        if (executingOverride) return false
        val target = pendingActionOverride ?: return false
        pendingActionOverride = null
        if (target == action) return false
        executingOverride = true
        return try {
            host.dispatchAction(target)
            true
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "profileAction", throwable)
            true
        } finally {
            executingOverride = false
        }
    }

    override fun onVisibilityChanged(
        host: DockServiceHost,
        state: VisibilityState,
        reasons: Set<VisibilityReason>,
    ) = Unit

    override fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) = Unit

    private fun dispatchOverride(host: DockServiceHost, action: ActionId) {
        if (executingOverride) return
        executingOverride = true
        try {
            host.dispatchAction(action)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "dispatchOverride", throwable)
        } finally {
            executingOverride = false
        }
    }

    private fun applyReasons(host: DockServiceHost) {
        if (currentHost !== host) return
        val desired = AutoHideResolver.reasons(settings, state.signals(homePackages))
        for (reason in AutoHideResolver.MANAGED_REASONS) {
            if (reason == VisibilityReason.KEYGUARD_LOCKED && !settingsLoaded) continue
            host.setVisibilityReason(reason, reason in desired)
        }
        host.setDockAlphaMultiplier(AutoHideResolver.alphaFor(settings, state.packageName))
    }

    private fun refreshWindowState(host: DockServiceHost) {
        val inspection = inspectWindows(host.service, state.packageName)
        state = ForegroundStateReducer.onWindowEvent(
            state = state,
            packageName = inspection.packageName,
            fullscreen = inspection.fullscreen,
            systemOverlay = inspection.systemOverlay,
        )
        state = ForegroundStateReducer.onLockChanged(
            state,
            readKeyguard(host.service),
        )
    }

    private fun inspectWindows(
        service: AccessibilityService,
        fallbackPackage: String?,
    ): WindowInspection {
        val windows = try {
            service.windows
        } catch (throwable: Throwable) {
            null
        }
        if (windows.isNullOrEmpty()) {
            return WindowInspection(
                packageName = fallbackPackage?.takeIf { it.isNotBlank() },
                fullscreen = null,
                systemOverlay = false,
            )
        }
        val active = windows.firstOrNull { it.isActive }
        val activeType = active?.type
        val systemOverlay = activeType != null &&
            activeType != AccessibilityWindowInfo.TYPE_APPLICATION
        val activePackage = active?.let { readWindowPackage(it) }
        if (systemOverlay) {
            return WindowInspection(
                packageName = activePackage,
                fullscreen = false,
                systemOverlay = true,
            )
        }
        val candidate = active?.takeIf {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION
        } ?: windows.firstOrNull {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isActive
        } ?: windows.firstOrNull {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION
        }
        val (displayWidth, displayHeight) = displaySize(service)
        val fullscreen = candidate != null &&
            isFullscreenApplication(windows, candidate, displayWidth, displayHeight)
        val packageName = activePackage
            ?: fallbackPackage?.takeIf { it.isNotBlank() }
        return WindowInspection(
            packageName = packageName,
            fullscreen = fullscreen,
            systemOverlay = false,
        )
    }

    private fun isFullscreenApplication(
        windows: List<AccessibilityWindowInfo>,
        appWindow: AccessibilityWindowInfo,
        displayWidth: Int,
        displayHeight: Int,
    ): Boolean {
        if (displayWidth <= 0 || displayHeight <= 0) return false
        val bounds = Rect()
        val read = try {
            appWindow.getBoundsInScreen(bounds)
            true
        } catch (throwable: Throwable) {
            false
        }
        if (!read) return false
        if (bounds.width() < displayWidth || bounds.height() < displayHeight) return false
        return !isStatusBarVisible(windows, displayWidth, displayHeight)
    }

    private fun isStatusBarVisible(
        windows: List<AccessibilityWindowInfo>,
        displayWidth: Int,
        displayHeight: Int,
    ): Boolean {
        for (window in windows) {
            if (window.type != AccessibilityWindowInfo.TYPE_SYSTEM) continue
            val bounds = Rect()
            val read = try {
                window.getBoundsInScreen(bounds)
                true
            } catch (throwable: Throwable) {
                false
            }
            if (!read) continue
            if (bounds.width() <= 0 || bounds.height() <= 0) continue
            if (
                bounds.top <= 0 &&
                bounds.width() >= displayWidth / 2 &&
                bounds.height() < displayHeight / 4
            ) {
                return true
            }
        }
        return false
    }

    private fun displaySize(service: AccessibilityService): Pair<Int, Int> {
        val metrics = try {
            val windowManager = service.getSystemService(WindowManager::class.java)
            if (windowManager != null) {
                WindowCompat.readScreenMetrics(service, windowManager)
            } else {
                null
            }
        } catch (throwable: Throwable) {
            null
        }
        if (metrics != null && metrics.widthPx > 0 && metrics.heightPx > 0) {
            return metrics.widthPx to metrics.heightPx
        }
        val displayMetrics = service.resources.displayMetrics
        return displayMetrics.widthPixels to displayMetrics.heightPixels
    }

    private fun readWindowPackage(window: AccessibilityWindowInfo): String? = try {
        window.root?.packageName?.toString()?.takeIf { it.isNotBlank() }
    } catch (throwable: Throwable) {
        null
    }

    private fun registerScreenReceiver(context: Context) {
        if (receiver != null) return
        val newReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val host = currentHost ?: return
                val action = intent?.action
                host.schedule(TAG_LOCK_REFRESH, 0L, Runnable {
                    val active = currentHost ?: return@Runnable
                    val locked = if (action == Intent.ACTION_USER_PRESENT) {
                        false
                    } else {
                        readKeyguard(active.service)
                    }
                    state = ForegroundStateReducer.onLockChanged(state, locked)
                    applyReasons(active)
                })
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            ContextCompat.registerReceiver(
                context,
                newReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            receiver = newReceiver
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "registerReceiver", throwable)
        }
    }

    private fun unregisterScreenReceiver(context: Context) {
        val active = receiver ?: return
        try {
            context.unregisterReceiver(active)
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "unregisterReceiver", throwable)
        } finally {
            receiver = null
        }
    }

    private fun readKeyguard(service: AccessibilityService): Boolean = try {
        service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false
    } catch (throwable: Throwable) {
        false
    }

    private fun resolveHomePackages(service: AccessibilityService): Set<String> {
        return try {
            val context = service.applicationContext
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val packageManager = context.packageManager
            val result = LinkedHashSet<String>()
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo
                ?.packageName
                ?.let { result += it }
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .forEach { info ->
                    info.activityInfo?.packageName?.let { result += it }
                }
            result
        } catch (throwable: Throwable) {
            LocalLog.error(ID, "resolveHomePackages", throwable)
            emptySet()
        }
    }

    private fun gestureFor(event: GestureEvent): GestureId? {
        return when (event) {
            is GestureEvent.Recognized -> event.gesture
            GestureEvent.Tap -> GestureId.TAP
            GestureEvent.HoldRelease -> GestureId.HOLD_RELEASE
            is GestureEvent.HoldSwipe -> when (event.direction) {
                HoldDirection.LEFT -> GestureId.HOLD_LEFT
                HoldDirection.RIGHT -> GestureId.HOLD_RIGHT
                HoldDirection.UP -> GestureId.HOLD_UP
                HoldDirection.DOWN -> GestureId.HOLD_DOWN
            }

            GestureEvent.HoldStarted,
            GestureEvent.DragStart,
            GestureEvent.DragEnd,
            is GestureEvent.DragBy -> null
        }
    }

    private companion object {
        const val ID = "autohide"
        const val TAG_LOCK_REFRESH = "m11.lock_refresh"
    }
}
