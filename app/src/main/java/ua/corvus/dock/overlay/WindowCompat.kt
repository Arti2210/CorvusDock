package ua.corvus.dock.overlay

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.RoundedCorner
import android.view.Surface
import android.view.WindowInsets
import android.view.WindowManager
import androidx.annotation.RequiresApi
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.PlatformCompat

data class ScreenMetricsCompat(
    val widthPx: Int,
    val heightPx: Int,
    val insets: Insets4,
    val cornerRadiusPx: Int,
)

object WindowCompat {
    fun readScreenMetrics(
        context: Context,
        windowManager: WindowManager,
        includeSystemGestures: Boolean = true,
    ): ScreenMetricsCompat {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            readScreenMetricsApi30(context, windowManager, includeSystemGestures)
        } else {
            readScreenMetricsLegacy(context, windowManager)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readScreenMetricsApi30(
        context: Context,
        windowManager: WindowManager,
        includeSystemGestures: Boolean,
    ): ScreenMetricsCompat {
        return try {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            var types = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            if (includeSystemGestures) {
                types = types or
                    WindowInsets.Type.mandatorySystemGestures() or
                    WindowInsets.Type.systemGestures()
            }
            val rawInsets = metrics.windowInsets.getInsetsIgnoringVisibility(types)
            val cornerRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                readCornerRadiusApi31(metrics.windowInsets)
            } else {
                0
            }
            ScreenMetricsCompat(
                widthPx = bounds.width(),
                heightPx = bounds.height(),
                insets = Insets4(
                    rawInsets.left,
                    rawInsets.top,
                    rawInsets.right,
                    rawInsets.bottom,
                ),
                cornerRadiusPx = cornerRadius,
            )
        } catch (throwable: Throwable) {
            LocalLog.error("platform", "windowMetrics", throwable)
            readScreenMetricsLegacy(context, windowManager)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun readCornerRadiusApi31(windowInsets: WindowInsets): Int {
        return try {
            listOf(
                RoundedCorner.POSITION_TOP_LEFT,
                RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_LEFT,
                RoundedCorner.POSITION_BOTTOM_RIGHT,
            ).maxOfOrNull { position ->
                windowInsets.getRoundedCorner(position)?.radius ?: 0
            }?.coerceAtLeast(0) ?: 0
        } catch (throwable: Throwable) {
            LocalLog.error("platform", "cornerRadius", throwable)
            0
        }
    }

    @Suppress("DEPRECATION")
    private fun readScreenMetricsLegacy(
        context: Context,
        windowManager: WindowManager,
    ): ScreenMetricsCompat {
        return try {
            val display = windowManager.defaultDisplay
            val real = DisplayMetrics()
            display.getRealMetrics(real)
            val usable = DisplayMetrics()
            display.getMetrics(usable)
            val legacy = PlatformCompat.legacyInsets(
                widthPx = real.widthPixels,
                heightPx = real.heightPixels,
                usableWidthPx = usable.widthPixels,
                usableHeightPx = usable.heightPixels,
                statusBarHeightPx = dimenPx(context, "status_bar_height"),
                navBarOnLeft = display.rotation == Surface.ROTATION_270,
            )
            ScreenMetricsCompat(
                widthPx = real.widthPixels,
                heightPx = real.heightPixels,
                insets = Insets4(legacy.left, legacy.top, legacy.right, legacy.bottom),
                cornerRadiusPx = 0,
            )
        } catch (throwable: Throwable) {
            LocalLog.error("platform", "legacyWindowMetrics", throwable)
            val dm = context.resources.displayMetrics
            ScreenMetricsCompat(
                widthPx = dm.widthPixels,
                heightPx = dm.heightPixels,
                insets = Insets4(0, 0, 0, 0),
                cornerRadiusPx = 0,
            )
        }
    }

    fun readImeBottomPx(windowManager: WindowManager): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
        return try {
            readImeBottomPxApi30(windowManager)
        } catch (throwable: Throwable) {
            LocalLog.error("platform", "imeInsets", throwable)
            0
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readImeBottomPxApi30(windowManager: WindowManager): Int {
        val metrics = windowManager.currentWindowMetrics
        return metrics.windowInsets.getInsets(WindowInsets.Type.ime()).bottom
    }

    fun applyCutoutAndFit(params: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            applyCutoutAndFitApi30(params)
        } else {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun applyCutoutAndFitApi30(params: WindowManager.LayoutParams) {
        params.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        params.fitInsetsTypes = 0
    }

    private fun dimenPx(context: Context, name: String): Int {
        val resources = context.resources
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id == 0) 0 else resources.getDimensionPixelSize(id)
    }
}
