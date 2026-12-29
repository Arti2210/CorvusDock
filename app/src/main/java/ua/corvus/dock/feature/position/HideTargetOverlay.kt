package ua.corvus.dock.feature.position

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlin.math.roundToInt
import ua.corvus.dock.R
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog

class HideTargetOverlay(context: Context) : View(context) {
    private var highlighted = false
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 15f * resources.configuration.fontScale * resources.displayMetrics.density
        isFakeBoldText = true
    }
    private val rect = RectF()
    private val label = context.getString(R.string.position_hide_target)
    private var viewWidth = 0
    private var viewHeight = 0

    fun show(host: DockServiceHost): Boolean {
        val state = host.layoutState()
        if (state.displayWidth <= 0 || state.displayHeight <= 0) return false
        val density = state.density.coerceAtLeast(0.1f)
        viewWidth = (132f * density).roundToInt()
        viewHeight = (52f * density).roundToInt()
        val x = ((state.displayWidth - viewWidth) / 2).coerceAtLeast(0)
        val y = (
            state.displayHeight - state.insets.bottom - viewHeight -
                (24f * density).roundToInt()
            ).coerceAtLeast(0)
        val params = WindowManager.LayoutParams(
            viewWidth,
            viewHeight,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        }
        return try {
            val windowManager = context.getSystemService(WindowManager::class.java)
                ?: return false
            windowManager.addView(this, params)
            true
        } catch (throwable: Throwable) {
            LocalLog.error("m04-position", "hideTarget.show", throwable)
            false
        }
    }

    fun setHighlighted(value: Boolean) {
        if (highlighted == value) return
        highlighted = value
        invalidate()
    }

    fun dismiss() {
        try {
            val windowManager = context.getSystemService(WindowManager::class.java)
            windowManager?.removeView(this)
        } catch (throwable: Throwable) {
            LocalLog.error("m04-position", "hideTarget.dismiss", throwable)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        viewWidth = w
        viewHeight = h
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val margin = 3f * resources.displayMetrics.density
        rect.set(margin, margin, viewWidth - margin, viewHeight - margin)
        val radius = rect.height() / 2f
        backgroundPaint.color = if (highlighted) {
            0xFF3B4A8C.toInt()
        } else {
            0xCC1A1D28.toInt()
        }
        canvas.drawRoundRect(rect, radius, radius, backgroundPaint)
        val baseline = (viewHeight / 2f) - (textPaint.ascent() + textPaint.descent()) / 2f
        canvas.drawText(label, viewWidth / 2f, baseline, textPaint)
    }
}
