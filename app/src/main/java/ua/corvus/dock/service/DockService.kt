package ua.corvus.dock.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import kotlin.math.roundToInt
import ua.corvus.dock.R
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.overlay.DockPosition
import ua.corvus.dock.overlay.DockView
import ua.corvus.dock.overlay.Insets4
import ua.corvus.dock.overlay.Pos

class DockService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var dockView: DockView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var windowSizePx = 0
    private var density = 1f
    private var displayW = 0
    private var displayH = 0
    private var insets = Insets4(0, 0, 0, 0)
    private var pos = Pos(0, 0)
    private var dragStartPos = Pos(0, 0)

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WindowManager::class.java)
        if (dockView != null) return

        density = resources.displayMetrics.density
        updateMetrics()
        windowSizePx = dpToPx(TOTAL_SIZE_DP, density)
        pos = DockPosition.initial(displayW, displayH, windowSizePx, windowSizePx, insets)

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
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            x = pos.x
            y = pos.y
        }

        val view = createDockView()
        layoutParams = params
        dockView = view
        windowManager.addView(view, params)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::windowManager.isInitialized || dockView == null) return

        val oldDisplayW = displayW
        val oldDisplayH = displayH
        val oldWindowSize = windowSizePx
        val oldInsets = insets
        val oldDensity = density

        dockView?.cancelGesture()

        updateMetrics()
        density = newConfig.densityDpi / 160f
        windowSizePx = dpToPx(TOTAL_SIZE_DP, density)
        pos = DockPosition.remap(
            pos,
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

        val params = layoutParams ?: return
        params.width = windowSizePx
        params.height = windowSizePx
        params.x = pos.x
        params.y = pos.y
        val currentView = dockView ?: return
        if (oldDensity != density) {
            val newView = createDockView()
            dockView = newView
            runCatching { windowManager.removeView(currentView) }
            windowManager.addView(newView, params)
        } else {
            windowManager.updateViewLayout(currentView, params)
        }
    }

    private fun createDockView(): DockView {
        val view = DockView(this)
        view.onGestureEvent = { event -> handleGesture(event) }
        return view
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        removeDock()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeDock()
        super.onDestroy()
    }

    private fun handleGesture(event: GestureEvent) {
        when (event) {
            GestureEvent.Back -> performAction(GLOBAL_ACTION_BACK, R.string.action_back)
            GestureEvent.Home -> performAction(GLOBAL_ACTION_HOME, R.string.action_home)
            GestureEvent.Recents -> performAction(GLOBAL_ACTION_RECENTS, R.string.action_recents)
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
                val params = layoutParams ?: return
                val view = dockView ?: return
                params.x = pos.x
                params.y = pos.y
                windowManager.updateViewLayout(view, params)
            }
        }
    }

    private fun performAction(action: Int, actionNameRes: Int) {
        if (!performGlobalAction(action)) {
            Toast.makeText(
                this,
                getString(R.string.action_rejected, getString(actionNameRes)),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun updateMetrics() {
        val metrics = windowManager.currentWindowMetrics
        displayW = metrics.bounds.width()
        displayH = metrics.bounds.height()
        val rawInsets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or
                WindowInsets.Type.displayCutout() or
                WindowInsets.Type.mandatorySystemGestures(),
        )
        insets = Insets4(rawInsets.left, rawInsets.top, rawInsets.right, rawInsets.bottom)
    }

    private fun removeDock() {
        val view = dockView ?: return
        dockView = null
        runCatching {
            if (::windowManager.isInitialized) {
                windowManager.removeView(view)
            }
        }
    }

    private fun dpToPx(dp: Float, density: Float): Int = (dp * density).roundToInt()

    private companion object {
        const val TOTAL_SIZE_DP = 68f
    }
}
