package ua.corvus.dock.feature.menu

import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog

class DockMenuOverlay(
    private val host: DockServiceHost,
    private val onAction: (ActionId) -> Unit,
    private val onClosed: () -> Unit = {},
) {
    private var view: DockMenuView? = null
    private var windowManager: WindowManager? = null
    private val session = MenuSession()
    private var shown = false

    fun isOpen(): Boolean = shown

    fun show(config: MenuConfig, splitScreenAvailable: Boolean): Boolean {
        if (shown) return true
        val wm = try {
            host.service.getSystemService(WindowManager::class.java)
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "getWindowManager", throwable)
            null
        } ?: return false

        val slots = MenuSlots.visibleSlots(config.slots, splitScreenAvailable)
        if (slots.isEmpty()) return false

        val metrics = wm.currentWindowMetrics
        val bounds = metrics.bounds
        val rawInsets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        val landscape = bounds.width() > bounds.height()
        val anchorSettings = if (landscape) {
            host.settings.position.landscape
        } else {
            host.settings.position.portrait
        }
        val edge = MenuGeometry.edgeFromId(anchorSettings.edge.id)
        val density = host.service.resources.displayMetrics.density
        val radiusPx = 108f * density
        val anchor = MenuGeometry.anchorFor(
            edge = edge,
            fraction = anchorSettings.fraction,
            left = rawInsets.left.toFloat(),
            top = rawInsets.top.toFloat(),
            right = (bounds.width() - rawInsets.right).toFloat(),
            bottom = (bounds.height() - rawInsets.bottom).toFloat(),
        )
        val points = MenuGeometry.fanPositions(
            edge = edge,
            anchorX = anchor.x,
            anchorY = anchor.y,
            radius = radiusPx,
            count = slots.size,
        )
        val menuView = DockMenuView(
            context = host.service,
            slots = slots,
            points = points,
            anchor = anchor,
            density = density,
            onSlot = { action ->
                close(MenuCloseReason.SLOT_INVOKED)
                onAction(action)
            },
            onOutsideTap = { close(MenuCloseReason.OUTSIDE_TAP) },
            onBack = { close(MenuCloseReason.BACK) },
        )
        val params = WindowManager.LayoutParams(
            bounds.width(),
            bounds.height(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            x = 0
            y = 0
        }
        return try {
            wm.addView(menuView, params)
            view = menuView
            windowManager = wm
            shown = true
            session.open(SystemClock.uptimeMillis())
            host.schedule(TAG_TIMEOUT, MenuSlots.DEFAULT_TIMEOUT_MS, Runnable {
                close(MenuCloseReason.TIMEOUT)
            })
            true
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "showMenu", throwable)
            false
        }
    }

    fun close(reason: MenuCloseReason) {
        if (!shown) return
        shown = false
        session.close(reason)
        host.cancelScheduled(TAG_TIMEOUT)
        val currentView = view
        view = null
        val wm = windowManager
        windowManager = null
        if (currentView != null && wm != null) {
            try {
                wm.removeView(currentView)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "removeMenu", throwable)
            }
        }
        onClosed()
    }

    private companion object {
        const val FEATURE_ID = "m10-menu"
        const val TAG_TIMEOUT = "m10.menu_timeout"
    }
}
