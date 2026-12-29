package ua.corvus.dock.feature.clearbg

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog

class ClearCalibrationOverlay(
    private val context: Context,
    private val onPoint: (Float, Float) -> Unit,
    private val onCancel: () -> Unit,
) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var added = false

    fun show(): Boolean {
        if (added) return true
        val manager = windowManager ?: return false
        val root = buildView()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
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
        }
        return try {
            manager.addView(root, params)
            view = root
            added = true
            true
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "overlay.show", throwable)
            false
        }
    }

    fun dismiss() {
        val current = view
        view = null
        if (!added) return
        added = false
        if (current != null) {
            try {
                windowManager?.removeViewImmediate(current)
            } catch (throwable: Throwable) {
                LocalLog.error(TAG, "overlay.dismiss", throwable)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildView(): View {
        val root = object : FrameLayout(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    performClick()
                    onPoint(event.rawX, event.rawY)
                    return true
                }
                return true
            }

            override fun performClick(): Boolean {
                super.performClick()
                return true
            }
        }
        root.setBackgroundColor(Color.argb(96, 0, 0, 0))
        root.isClickable = true

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.argb(230, 14, 16, 22))
                cornerRadius = dp(16).toFloat()
            }
            isClickable = true
            setOnClickListener { }
        }
        val hint = TextView(context).apply {
            text = context.getString(R.string.clearbg_calibration_overlay_hint)
            setTextColor(Color.rgb(233, 234, 242))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
        }
        val cancel = Button(context).apply {
            text = context.getString(R.string.clearbg_cancel)
            setOnClickListener { onCancel() }
        }
        header.addView(hint)
        header.addView(
            cancel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) },
        )
        val headerParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP,
        ).apply {
            marginStart = dp(16)
            marginEnd = dp(16)
            topMargin = dp(24)
        }
        root.addView(header, headerParams)
        return root
    }

    private fun dp(value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }

    private companion object {
        const val TAG = "clearbg"
    }
}
