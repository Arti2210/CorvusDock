package ua.corvus.dock.feature.extras

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.roundToInt
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockRenderState
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.gesture.GestureId

class ExtrasRenderer(
    private val actions: Map<GestureId, ActionId>,
) : DockRenderer {
    override val ownerId: String = "extras"

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val symbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun draw(canvas: Canvas, state: DockRenderState): Boolean {
        val radius = state.radius
        if (radius <= 0f) return false
        val extras = ExtrasRuntime.settings
        val nightActive = NightModePolicy.isActive(
            extras,
            ExtrasRuntime.minuteOfDay(System.currentTimeMillis()),
            ExtrasRuntime.nightGestureActive,
        )
        val palette = NightModePolicy.paletteFor(nightActive)
        val alpha = (255f * state.alpha.coerceIn(0f, 1f)).roundToInt()
        val unit = if (state.unitScale > 0f) state.unitScale else radius / 100f
        val bodyAlpha = if (palette != null) {
            (alpha * palette.brightness).roundToInt().coerceIn(0, 255)
        } else {
            alpha
        }

        canvas.save()
        canvas.scale(state.scale, state.scale, state.centerX, state.centerY)

        bodyPaint.color = palette?.bodyColor ?: DEFAULT_BODY_COLOR
        bodyPaint.alpha = bodyAlpha
        canvas.drawCircle(state.centerX, state.centerY, radius, bodyPaint)

        rimPaint.color = palette?.rimColor ?: DEFAULT_RIM_COLOR
        rimPaint.alpha = bodyAlpha
        rimPaint.strokeWidth = (7f * unit).coerceAtLeast(1f)
        canvas.drawCircle(state.centerX, state.centerY, radius * 0.9f, rimPaint)

        if (palette == null && state.alpha > 0f) {
            highlightPaint.color = DEFAULT_HIGHLIGHT_COLOR
            highlightPaint.alpha = (115f * state.alpha.coerceIn(0f, 1f)).roundToInt()
            canvas.drawCircle(
                state.centerX - radius * 0.34f,
                state.centerY - radius * 0.38f,
                (radius * 0.18f).coerceAtLeast(1f),
                highlightPaint,
            )
        }

        val timerText = if (extras.timersEnabled) {
            ExtrasRuntime.circleTimerText(System.currentTimeMillis())
        } else {
            null
        }
        if (timerText != null) {
            textPaint.color = palette?.symbolColor ?: DEFAULT_SYMBOL_COLOR
            textPaint.alpha = alpha
            textPaint.textSize = radius * if (timerText.length > 5) 0.34f else 0.42f
            val baseline = state.centerY - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(timerText, state.centerX, baseline, textPaint)
        } else {
            symbolPaint.color = palette?.symbolColor ?: DEFAULT_SYMBOL_COLOR
            symbolPaint.alpha = alpha
            canvas.drawCircle(
                state.centerX,
                state.centerY,
                (radius * 0.16f).coerceAtLeast(1f),
                symbolPaint,
            )
        }

        if (extras.holdHintsEnabled && state.pressed) {
            drawHoldHints(canvas, state, unit, alpha, palette)
        }
        canvas.restore()
        return true
    }

    private fun drawHoldHints(
        canvas: Canvas,
        state: DockRenderState,
        unit: Float,
        alpha: Int,
        palette: NightPalette?,
    ) {
        val markerRadius = (11f * unit).coerceAtLeast(2f)
        val strokeWidth = (3f * unit).coerceAtLeast(1f)
        for (hint in HoldHints.hints(actions)) {
            val point = HoldHintGeometry.point(
                state.centerX,
                state.centerY,
                state.radius,
                hint.direction,
            )
            val centerHint = hint.direction == HintDirection.CENTER
            hintPaint.style = if (centerHint) Paint.Style.STROKE else Paint.Style.FILL
            hintPaint.color = palette?.rimColor ?: HINT_COLOR
            hintPaint.alpha = alpha
            hintPaint.strokeWidth = strokeWidth
            canvas.drawCircle(point.x, point.y, if (centerHint) markerRadius * 1.15f else markerRadius, hintPaint)
        }
    }

    private companion object {
        const val DEFAULT_BODY_COLOR = 0xFF0E1016.toInt()
        const val DEFAULT_RIM_COLOR = 0xFF3B4A8C.toInt()
        const val DEFAULT_HIGHLIGHT_COLOR = 0xFFAEB8E8.toInt()
        const val DEFAULT_SYMBOL_COLOR = 0xFFE9EAF2.toInt()
        const val HINT_COLOR = 0xFFE9EAF2.toInt()
    }
}
