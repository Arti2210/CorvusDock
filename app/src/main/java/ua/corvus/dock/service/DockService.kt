package ua.corvus.dock.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Gravity
import android.view.RoundedCorner
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ua.corvus.dock.Features
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockLayoutState
import ua.corvus.dock.core.DockMetrics
import ua.corvus.dock.core.DockOpacityConfig
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.DockWindowEvent
import ua.corvus.dock.core.FeatureHooks
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ScreenVisibilityPolicy
import ua.corvus.dock.core.VisibilityArbiter
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.HoldDirection
import ua.corvus.dock.overlay.DockPosition
import ua.corvus.dock.overlay.DockView
import ua.corvus.dock.overlay.Insets4
import ua.corvus.dock.overlay.Pos
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository

class DockService : AccessibilityService(), DockServiceHost {

    override val service: AccessibilityService get() = this

    override var settings: DockSettings = DockSettings()
        private set

    private lateinit var windowManager: WindowManager
    private var dockView: DockView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var windowAdded = false
    private var initialized = false
    private var receiverRegistered = false

    private val features: List<DockFeature> get() = Features.all

    private var metrics = DockMetrics.from(settings)
    private var windowSizePx = 0
    private var density = 1f
    private var displayW = 0
    private var displayH = 0
    private var insets = Insets4(0, 0, 0, 0)
    private var cornerRadiusPx = 0
    private var keyboardTopPx = 0
    private var opacityConfig = DockOpacityConfig()
    private var alphaMultiplier = 1f
    private var pos = Pos(0, 0)
    private var dragStartPos = Pos(0, 0)

    private var screenOn = true
    private var keyguardLocked = false
    private var alwaysOnDisplay = false
    private val visibilityReasons = LinkedHashSet<VisibilityReason>()
    private var lastVisibilityState: VisibilityState? = null
    private var lastReasons: Set<VisibilityReason> = emptySet()

    private val handler = Handler(Looper.getMainLooper())
    private val scheduled = HashMap<String, Runnable>()
    private var settingsScope: CoroutineScope? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!initialized) return
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    applyScreenPolicyReasons()
                }

                Intent.ACTION_SCREEN_ON -> {
                    screenOn = true
                    keyguardLocked = readKeyguardLocked()
                    applyScreenPolicyReasons()
                }

                Intent.ACTION_USER_PRESENT -> {
                    screenOn = true
                    keyguardLocked = false
                    applyScreenPolicyReasons()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (initialized) {
            syncWindowVisibility()
            return
        }

        windowManager = getSystemService(WindowManager::class.java)
        density = resources.displayMetrics.density
        val powerManager = getSystemService(PowerManager::class.java)
        screenOn = powerManager?.isInteractive ?: true
        keyguardLocked = readKeyguardLocked()

        initialized = true
        registerScreenReceiver()
        updateMetrics()
        updateKeyboardTop()
        metrics = FeatureHooks.metrics(features, settings)
        windowSizePx = windowPx(metrics)
        pos = DockPosition.initial(displayW, displayH, windowSizePx, windowSizePx, insets)
        layoutParams = buildLayoutParams()

        val repository = DockSettingsRepository.get(this)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        settingsScope = scope
        scope.launch {
            repository.settings.collect { newSettings ->
                onSettingsUpdated(newSettings)
            }
        }

        applyScreenPolicyReasons()
        FeatureHooks.notifyServiceConnected(features, this)
        syncWindowVisibility(forceNotify = true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !initialized) return
        updateKeyboardTop()
        FeatureHooks.notifyWindowEvent(
            features,
            this,
            DockWindowEvent(
                eventType = event.eventType,
                packageName = event.packageName?.toString(),
            ),
        )
    }

    override fun onInterrupt() = Unit

    override fun onSystemActionsChanged() {
        super.onSystemActionsChanged()
        if (!initialized) return
        FeatureHooks.notifySystemActionsChanged(features, this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!initialized) return

        val oldDisplayW = displayW
        val oldDisplayH = displayH
        val oldWindowSize = windowSizePx
        val oldInsets = insets
        val oldDensity = density
        val oldPos = pos

        dockView?.cancelGesture()
        updateMetrics()
        updateKeyboardTop()
        val newDensity = newConfig.densityDpi / 160f
        val densityChanged = newDensity != oldDensity
        density = newDensity

        metrics = FeatureHooks.metrics(features, settings)
        windowSizePx = windowPx(metrics)
        pos = DockPosition.remap(
            oldPos,
            oldDisplayW,
            oldDisplayH,
            oldWindowSize,
            oldWindowSize,
            oldInsets,
            displayW,
            displayH,
            windowSizePx,
            windowSizePx,
            insets,
        )

        val params = layoutParams ?: buildLayoutParams()
        params.width = windowSizePx
        params.height = windowSizePx
        params.x = pos.x
        params.y = pos.y

        if (densityChanged) {
            detachDock()
            dockView = null
            syncWindowVisibility()
        } else {
            applyGestureRecognizer(dockView)
            applyLayout()
        }

        FeatureHooks.notifyConfigurationChanged(features, this, newConfig)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanupService()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanupService()
        super.onDestroy()
    }

    override fun setVisibilityReason(reason: VisibilityReason, active: Boolean) {
        if (!initialized) return
        val changed = if (active) {
            visibilityReasons.add(reason)
        } else {
            visibilityReasons.remove(reason)
        }
        if (changed) syncWindowVisibility()
    }

    override fun schedule(tag: String, delayMs: Long, task: Runnable) {
        scheduled.remove(tag)?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            scheduled.remove(tag)
            try {
                task.run()
            } catch (throwable: Throwable) {
                LocalLog.error(tag, "schedule", throwable)
            }
        }
        scheduled[tag] = runnable
        handler.postDelayed(runnable, delayMs.coerceAtLeast(0L))
    }

    override fun cancelScheduled(tag: String) {
        scheduled.remove(tag)?.let { handler.removeCallbacks(it) }
    }

    override fun cancelAllScheduled() {
        for (runnable in scheduled.values) handler.removeCallbacks(runnable)
        scheduled.clear()
    }

    override fun showToast(messageRes: Int, vararg args: Any) {
        Toast.makeText(this, getString(messageRes, *args), Toast.LENGTH_SHORT).show()
    }

    override fun dispatchAction(action: ActionId): Boolean {
        if (action == ActionId.NOTHING) return true
        if (FeatureHooks.executeAction(features, this, action)) return true

        val globalAction = when (action) {
            ActionId.BACK -> GLOBAL_ACTION_BACK
            ActionId.HOME -> GLOBAL_ACTION_HOME
            ActionId.RECENTS -> GLOBAL_ACTION_RECENTS
            else -> null
        }
        if (globalAction == null) {
            showToast(R.string.action_rejected, getString(action.labelRes))
            return false
        }

        val performed = try {
            performGlobalAction(globalAction)
        } catch (throwable: Throwable) {
            LocalLog.error("service", "performGlobalAction", throwable)
            false
        }
        if (!performed) {
            showToast(R.string.action_rejected, getString(action.labelRes))
        }
        return performed
    }

    override fun layoutState(): DockLayoutState {
        return DockLayoutState(
            position = pos,
            displayWidth = displayW,
            displayHeight = displayH,
            windowSizePx = windowSizePx,
            dockMarginPx = (metrics.marginDp * density).roundToInt(),
            density = density,
            insets = insets,
            cornerRadiusPx = cornerRadiusPx,
            keyboardTopPx = keyboardTopPx,
            landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            screenOn = screenOn,
        )
    }

    override fun setDockPosition(position: Pos) {
        if (!initialized) return
        pos = position
        applyLayout()
    }

    override fun setDockOpacityConfig(config: DockOpacityConfig) {
        opacityConfig = config
        applyOpacityConfig(dockView)
    }

    override fun setDockAlphaMultiplier(alpha: Float) {
        val normalized = if (alpha.isFinite()) alpha.coerceIn(0f, 1f) else 1f
        if (normalized == alphaMultiplier) return
        alphaMultiplier = normalized
        applyOpacityConfig(dockView)
    }

    private fun applyOpacityConfig(view: DockView?) {
        if (view == null) return
        view.setOpacityConfig(
            idle = (opacityConfig.idleOpacity * alphaMultiplier).coerceIn(0f, 1f),
            active = (opacityConfig.activeOpacity * alphaMultiplier).coerceIn(0f, 1f),
            delayMs = opacityConfig.fadeDelayMs,
        )
    }

    override fun invalidateDock() {
        if (!initialized) return
        val oldWindow = windowSizePx
        metrics = FeatureHooks.metrics(features, settings)
        val newWindow = windowPx(metrics)
        if (newWindow != oldWindow) {
            val centerX = pos.x + oldWindow / 2
            val centerY = pos.y + oldWindow / 2
            windowSizePx = newWindow
            pos = DockPosition.clamp(
                Pos(centerX - newWindow / 2, centerY - newWindow / 2),
                displayW,
                displayH,
                newWindow,
                newWindow,
                insets,
            )
            applyLayout()
        }
        dockView?.setShadowMarginDp(metrics.marginDp)
        dockView?.updatePresentation(FeatureHooks.renderer(this, features, settings))
    }

    private fun onSettingsUpdated(newSettings: DockSettings) {
        if (!initialized) {
            settings = newSettings
            return
        }
        val oldWindow = windowSizePx
        settings = newSettings

        FeatureHooks.notifyAppearanceSettings(features, settings)

        metrics = FeatureHooks.metrics(features, settings)
        val newWindow = windowPx(metrics)
        if (newWindow != oldWindow) {
            val centerX = pos.x + oldWindow / 2
            val centerY = pos.y + oldWindow / 2
            windowSizePx = newWindow
            pos = DockPosition.clamp(
                Pos(centerX - newWindow / 2, centerY - newWindow / 2),
                displayW,
                displayH,
                newWindow,
                newWindow,
                insets,
            )
        }

        dockView?.setShadowMarginDp(metrics.marginDp)
        applyGestureRecognizer(dockView)
        applyLayout()
        FeatureHooks.notifySettingsChanged(features, this, settings)
        applyFeedbackConfig(dockView)
        dockView?.updatePresentation(FeatureHooks.renderer(this, features, settings))
    }

    private fun handleGesture(event: GestureEvent) {
        if (FeatureHooks.dispatchGesture(features, this, event)) return
        when (event) {
            GestureEvent.Tap -> dispatchAction(ActionId.BACK)
            GestureEvent.HoldRelease -> dispatchAction(ActionId.HOME)
            is GestureEvent.HoldSwipe -> when (event.direction) {
                HoldDirection.LEFT, HoldDirection.RIGHT -> dispatchAction(ActionId.RECENTS)
                HoldDirection.UP, HoldDirection.DOWN -> Unit
            }

            is GestureEvent.Recognized -> {
                val action = settings.actions[event.gesture]
                    ?: DefaultGestureActions.actionFor(event.gesture)
                dispatchAction(action)
            }

            GestureEvent.HoldStarted, GestureEvent.DragEnd -> Unit
            GestureEvent.DragStart -> {
                dragStartPos = pos
            }

            is GestureEvent.DragBy -> {
                val target = Pos(
                    dragStartPos.x + event.dx.roundToInt(),
                    dragStartPos.y + event.dy.roundToInt(),
                )
                pos = DockPosition.clamp(
                    target,
                    displayW,
                    displayH,
                    windowSizePx,
                    windowSizePx,
                    insets,
                )
                applyLayout()
            }
        }
    }

    private fun applyScreenPolicyReasons() {
        val active = ScreenVisibilityPolicy.reasons(screenOn, keyguardLocked, alwaysOnDisplay)
        var changed = false
        for (reason in SCREEN_REASONS) {
            val next = reason in active
            val previous = if (next) visibilityReasons.add(reason) else visibilityReasons.remove(reason)
            if (next != previous) changed = true
        }
        if (changed) syncWindowVisibility()
    }

    private fun syncWindowVisibility(forceNotify: Boolean = false) {
        if (!initialized) return
        val state = VisibilityArbiter.state(visibilityReasons)
        val reasonsSnapshot = visibilityReasons.toSet()

        if (state == VisibilityState.HIDDEN) {
            detachDock()
        } else {
            attachDock()
        }

        if (forceNotify || state != lastVisibilityState || reasonsSnapshot != lastReasons) {
            lastVisibilityState = state
            lastReasons = reasonsSnapshot
            FeatureHooks.notifyVisibilityChanged(features, this, state, reasonsSnapshot)
        }
    }

    private fun attachDock() {
        if (windowAdded || !initialized) return
        val params = layoutParams ?: buildLayoutParams()
        params.x = pos.x
        params.y = pos.y
        params.width = windowSizePx
        params.height = windowSizePx

        val view = dockView ?: createDockView().also { dockView = it }
        try {
            windowManager.addView(view, params)
            windowAdded = true
        } catch (throwable: Throwable) {
            LocalLog.error("service", "addView", throwable)
            windowAdded = false
        }
    }

    private fun detachDock() {
        val view = dockView ?: return
        view.cancelGesture()
        if (!windowAdded) return
        view.clearTouchableRegion()
        try {
            windowManager.removeView(view)
        } catch (throwable: Throwable) {
            LocalLog.error("service", "removeView", throwable)
        } finally {
            windowAdded = false
        }
    }

    private fun applyLayout() {
        val params = layoutParams ?: return
        params.width = windowSizePx
        params.height = windowSizePx
        params.x = pos.x
        params.y = pos.y
        val view = dockView
        if (windowAdded && view != null) {
            try {
                windowManager.updateViewLayout(view, params)
            } catch (throwable: Throwable) {
                LocalLog.error("service", "updateViewLayout", throwable)
            }
        }
    }

    private fun createDockView(): DockView {
        val view = DockView(
            context = this,
            applyTouchableRegion = true,
            shadowMarginDp = metrics.marginDp,
        )
        view.onGestureEvent = { event -> handleGesture(event) }
        applyGestureRecognizer(view)
        applyOpacityConfig(view)
        applyFeedbackConfig(view)
        view.updatePresentation(FeatureHooks.renderer(this, features, settings))
        return view
    }

    private fun applyGestureRecognizer(view: DockView?) {
        if (view == null) return
        val recognizer = FeatureHooks.gestureRecognizer(features, settings, density)
        view.setGestureRecognizer(recognizer)
    }

    private fun applyFeedbackConfig(view: DockView?) {
        if (view == null) return
        val config = FeatureHooks.feedbackConfig(features, settings)
        view.externalHaptics = config != null
        view.setAnimationTuning(
            speed = config?.animationSpeed ?: 1f,
            respectSystem = config?.respectRemoveAnimations ?: false,
        )
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val params = WindowManager.LayoutParams(
            windowSizePx,
            windowSizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            x = pos.x
            y = pos.y
        }
        layoutParams = params
        return params
    }

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_EXPORTED)
            receiverRegistered = true
        } catch (throwable: Throwable) {
            LocalLog.error("service", "registerReceiver", throwable)
        }
    }

    private fun unregisterScreenReceiver() {
        if (!receiverRegistered) return
        try {
            unregisterReceiver(screenReceiver)
        } catch (throwable: Throwable) {
            LocalLog.error("service", "unregisterReceiver", throwable)
        } finally {
            receiverRegistered = false
        }
    }

    private fun readKeyguardLocked(): Boolean = runCatching {
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false
    }.getOrDefault(false)

    private fun cleanupService() {
        if (!initialized) return
        FeatureHooks.notifyServiceDestroyed(features, this)
        settingsScope?.cancel()
        settingsScope = null
        cancelAllScheduled()
        unregisterScreenReceiver()
        detachDock()
        dockView = null
        layoutParams = null
        visibilityReasons.clear()
        lastVisibilityState = null
        lastReasons = emptySet()
        windowAdded = false
        initialized = false
    }

    private fun windowPx(metrics: DockMetrics): Int {
        return (metrics.windowDp * density).roundToInt().coerceAtLeast(1)
    }

    private fun updateMetrics() {
        val currentMetrics = windowManager.currentWindowMetrics
        displayW = currentMetrics.bounds.width()
        displayH = currentMetrics.bounds.height()
        val rawInsets = currentMetrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or
                WindowInsets.Type.displayCutout() or
                WindowInsets.Type.mandatorySystemGestures() or
                WindowInsets.Type.systemGestures(),
        )
        insets = Insets4(rawInsets.left, rawInsets.top, rawInsets.right, rawInsets.bottom)
        cornerRadiusPx = readCornerRadius(currentMetrics.windowInsets)
    }

    private fun readCornerRadius(insets: WindowInsets): Int {
        return try {
            listOf(
                RoundedCorner.POSITION_TOP_LEFT,
                RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_LEFT,
                RoundedCorner.POSITION_BOTTOM_RIGHT,
            ).maxOfOrNull { position ->
                insets.getRoundedCorner(position)?.radius ?: 0
            }?.coerceAtLeast(0) ?: 0
        } catch (throwable: Throwable) {
            LocalLog.error("service", "cornerRadius", throwable)
            0
        }
    }

    private fun updateKeyboardTop() {
        if (!initialized) return
        val next = readKeyboardTop()
        if (next == keyboardTopPx) return
        keyboardTopPx = next
        FeatureHooks.notifyKeyboardChanged(features, this, keyboardTopPx)
    }

    private fun readKeyboardTop(): Int {
        val fromInsets = try {
            val metrics = windowManager.currentWindowMetrics
            val ime = metrics.windowInsets.getInsets(WindowInsets.Type.ime())
            if (ime.bottom > 0) (displayH - ime.bottom).coerceAtLeast(0) else 0
        } catch (throwable: Throwable) {
            LocalLog.error("service", "imeInsets", throwable)
            0
        }
        if (fromInsets > 0) return fromInsets
        return try {
            val imeWindow = windows?.firstOrNull { window ->
                window.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD
            } ?: return 0
            val bounds = Rect()
            imeWindow.getBoundsInScreen(bounds)
            if (bounds.height() <= 0) 0 else bounds.top.coerceIn(0, displayH)
        } catch (throwable: Throwable) {
            LocalLog.error("service", "imeWindow", throwable)
            0
        }
    }

    private companion object {
        val SCREEN_REASONS = listOf(
            VisibilityReason.SCREEN_OFF,
            VisibilityReason.KEYGUARD_LOCKED,
            VisibilityReason.ALWAYS_ON_DISPLAY,
        )
    }
}
