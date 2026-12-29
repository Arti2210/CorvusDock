package ua.corvus.dock.feature.menu

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId

@SuppressLint("ViewConstructor")
class DockMenuView(
    context: Context,
    private val slots: List<ActionId>,
    private val points: List<MenuPoint>,
    anchor: MenuPoint,
    density: Float,
    private val onSlot: (ActionId) -> Unit,
    private val onOutsideTap: () -> Unit,
    private val onBack: () -> Unit,
) : View(context) {

    private val density = density
    private val slotRadius = 24f * density
    private val panelRect = RectF()
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCC171A24.toInt()
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = 0xFF8E9AE0.toInt()
    }
    private val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF3B4A8C.toInt()
    }
    private val slotPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6B4E9E.toInt()
    }
    private val slotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = 0xFFAEB8E8.toInt()
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE9EAF2.toInt()
        textAlign = Paint.Align.CENTER
        textSize = 9f * density
    }

    private var pressedIndex = -1

    init {
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true
        contentDescription = context.getString(R.string.menu_overlay_description)
        val padding = slotRadius + 10f * density
        panelRect.set(anchor.x, anchor.y, anchor.x, anchor.y)
        for (point in points) {
            panelRect.union(
                point.x - padding,
                point.y - padding,
                point.x + padding,
                point.y + padding,
            )
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            MeasureSpec.getSize(heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val corner = 20f * density
        canvas.drawRoundRect(panelRect, corner, corner, panelPaint)
        canvas.drawRoundRect(panelRect, corner, corner, borderPaint)
        for (index in points.indices) {
            val point = points[index]
            val fill = if (index == pressedIndex) slotPressedPaint else slotPaint
            canvas.drawCircle(point.x, point.y, slotRadius, fill)
            canvas.drawCircle(point.x, point.y, slotRadius, slotBorderPaint)
            val label = try {
                context.getString(slots[index].labelRes)
            } catch (_: Throwable) {
                slots[index].id
            }
            drawLabel(canvas, label, point.x, point.y)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedIndex = hitSlot(event.x, event.y)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val next = hitSlot(event.x, event.y)
                if (next != pressedIndex) {
                    pressedIndex = next
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val hit = hitSlot(event.x, event.y)
                val insidePanel = panelRect.contains(event.x, event.y)
                pressedIndex = -1
                invalidate()
                performClick()
                when {
                    hit >= 0 -> onSlot(slots[hit])
                    !insidePanel -> onOutsideTap()
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                pressedIndex = -1
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            onBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun hitSlot(x: Float, y: Float): Int {
        val maxDistance = slotRadius * 1.15f
        val maxDistanceSq = maxDistance * maxDistance
        for (index in points.indices) {
            val dx = x - points[index].x
            val dy = y - points[index].y
            if (dx * dx + dy * dy <= maxDistanceSq) return index
        }
        return -1
    }

    private fun drawLabel(canvas: Canvas, label: String, centerX: Float, centerY: Float) {
        val words = label.split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return
        val lines = when {
            words.size <= 2 -> listOf(label)
            else -> {
                val middle = (words.size + 1) / 2
                listOf(
                    words.take(middle).joinToString(" "),
                    words.drop(middle).joinToString(" "),
                )
            }
        }
        val maxWidth = slotRadius * 1.7f
        val originalSize = textPaint.textSize
        val widest = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f
        if (widest > maxWidth && widest > 0f) {
            textPaint.textSize = (originalSize * maxWidth / widest)
                .coerceAtLeast(6f * density)
        }
        val lineHeight = textPaint.textSize + 1.5f * density
        val startY = centerY - (lines.size - 1) * lineHeight / 2f +
            textPaint.textSize / 3f
        for ((index, line) in lines.withIndex()) {
            canvas.drawText(line, centerX, startY + index * lineHeight, textPaint)
        }
        textPaint.textSize = originalSize
    }
}
