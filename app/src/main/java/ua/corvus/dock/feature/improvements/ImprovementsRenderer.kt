package ua.corvus.dock.feature.improvements

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Region
import android.graphics.RegionIterator
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockRenderState
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.overlay.CircleTouchRegion

class ImprovementsRenderer(
    private val context: Context,
    private val actions: Map<GestureId, ActionId>,
    fallbackDensity: Float,
    private val delegateProvider: () -> DockRenderer?,
) : DockRenderer {
    override val ownerId: String = ImprovementsFeature.FEATURE_ID

    private val delegate: DockRenderer? by lazy(LazyThreadSafetyMode.NONE) {
        try {
            delegateProvider()
        } catch (throwable: Throwable) {
            LocalLog.error(ownerId, "renderer.base", throwable)
            null
        }
    }

    private var viewWidth = 0
    private var viewHeight = 0
    private var viewDensity: Float = fallbackDensity
    private var viewRadius = 0f
    private var baseRegion: Region? = null

    private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        style = Paint.Style.FILL
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val hintTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        style = Paint.Style.FILL
    }

    override fun onSizeChanged(width: Int, height: Int, density: Float, radius: Float) {
        viewWidth = width
        viewHeight = height
        viewDensity = if (density > 0f) density else viewDensity
        viewRadius = radius
        baseRegion = null
        ImprovementsRuntime.whileDelegating {
            try {
                delegate?.onSizeChanged(width, height, density, radius)
            } catch (throwable: Throwable) {
                LocalLog.error(ownerId, "renderer.onSizeChanged", throwable)
            }
        }
    }

    override fun draw(canvas: Canvas, state: DockRenderState): Boolean {
        if (state.radius <= 0f || !state.radius.isFinite()) return false
        return ImprovementsRuntime.whileDelegating {
            val base = delegate
            if (base == null) return@whileDelegating false
            val handled = try {
                base.draw(canvas, state)
            } catch (throwable: Throwable) {
                LocalLog.error(ownerId, "renderer.draw.base", throwable)
                false
            }
            if (handled && state.alpha > MIN_ALPHA) {
                try {
                    drawDecorations(canvas, state)
                } catch (throwable: Throwable) {
                    LocalLog.error(ownerId, "renderer.draw.decorations", throwable)
                }
            }
            handled
        }
    }

    override fun touchableRegion(width: Int, height: Int, radius: Float): Region? {
        return ImprovementsRuntime.whileDelegating {
            val base = try {
                delegate?.touchableRegion(width, height, radius)
            } catch (throwable: Throwable) {
                LocalLog.error(ownerId, "renderer.touchableRegion.base", throwable)
                null
            }
            val current = ImprovementsRuntime.settings
            if (!TouchZoneModel.isEnabled(current)) return@whileDelegating base
            val extra = TouchZoneModel.extraPx(current.touchZoneExtraDp, viewDensity)
            if (extra <= 0f) return@whileDelegating base
            val source = base ?: defaultRegion(width, height, radius)
            try {
                expandRegion(source, extra.roundToInt().coerceAtLeast(1))
            } catch (throwable: Throwable) {
                LocalLog.error(ownerId, "renderer.touchableRegion.expand", throwable)
                source
            }
        }
    }

    override fun hitTest(
        x: Float,
        y: Float,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ): Boolean? {
        return ImprovementsRuntime.whileDelegating {
            val base = try {
                delegate?.hitTest(x, y, centerX, centerY, radius)
            } catch (throwable: Throwable) {
                LocalLog.error(ownerId, "renderer.hitTest.base", throwable)
                null
            }
            if (base == true) return@whileDelegating true
            val current = ImprovementsRuntime.settings
            if (!TouchZoneModel.isEnabled(current)) return@whileDelegating base
            val extra = TouchZoneModel.extraPx(current.touchZoneExtraDp, viewDensity)
            if (extra <= 0f) return@whileDelegating base
            val dx = x - centerX
            val dy = y - centerY
            val reach = radius + extra
            if (dx * dx + dy * dy <= reach * reach) true else base
        }
    }

    private fun drawDecorations(canvas: Canvas, state: DockRenderState) {
        val current = ImprovementsRuntime.settings
        val nightActive = NightModePolicy.isActive(
            current,
            ImprovementsRuntime.minuteOfDay(System.currentTimeMillis()),
            ImprovementsRuntime.nightGestureActive,
        )
        val palette = NightModePolicy.paletteFor(nightActive)
        val unit = if (state.unitScale > 0f) state.unitScale else state.radius / 100f
        canvas.save()
        try {
            if (palette != null) drawNightTint(canvas, state, palette)
            canvas.scale(state.scale, state.scale, state.centerX, state.centerY)
            if (current.timersEnabled) {
                val text = ImprovementsRuntime.circleTimerText(System.currentTimeMillis())
                if (text != null) drawTimerText(canvas, state, text, palette)
            }
            if (current.holdHintsEnabled && ImprovementsRuntime.holdHintsActive) {
                drawHoldHints(canvas, state, unit, palette)
            }
        } finally {
            canvas.restore()
        }
    }

    private fun drawNightTint(canvas: Canvas, state: DockRenderState, palette: NightPalette) {
        val strength = (1f - palette.brightness.coerceIn(0f, 1f)) * state.alpha.coerceIn(0f, 1f)
        val alpha = (strength * 255f).roundToInt().coerceIn(0, 255)
        if (alpha <= 0) return
        tintPaint.color = palette.bodyColor
        tintPaint.alpha = alpha
        canvas.save()
        try {
            val region = resolveBaseRegion()
            var clipped = false
            if (region != null) {
                try {
                    val clipPath = Path()
                    if (region.getBoundaryPath(clipPath)) {
                        canvas.clipPath(clipPath)
                        clipped = true
                    }
                } catch (throwable: Throwable) {
                    LocalLog.error(ownerId, "renderer.clip", throwable)
                }
            }
            canvas.scale(state.scale, state.scale, state.centerX, state.centerY)
            if (clipped) {
                val width = viewWidth.toFloat()
                val height = viewHeight.toFloat()
                canvas.drawRect(-width, -height, width * 2f, height * 2f, tintPaint)
            } else {
                canvas.drawCircle(state.centerX, state.centerY, state.radius, tintPaint)
            }
        } finally {
            canvas.restore()
        }
    }

    private fun drawTimerText(
        canvas: Canvas,
        state: DockRenderState,
        text: String,
        palette: NightPalette?,
    ) {
        val alpha = (255f * state.alpha.coerceIn(0f, 1f)).roundToInt()
        if (alpha <= 0) return
        backdropPaint.color = TIMER_BACKDROP_COLOR
        backdropPaint.alpha = ((130f * state.alpha.coerceIn(0f, 1f)).roundToInt())
        canvas.drawCircle(state.centerX, state.centerY, state.radius * 0.62f, backdropPaint)
        textPaint.color = palette?.symbolColor ?: DEFAULT_SYMBOL_COLOR
        textPaint.alpha = alpha
        textPaint.textSize = state.radius * if (text.length > 5) 0.34f else 0.42f
        val baseline = state.centerY - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, state.centerX, baseline, textPaint)
    }

    private fun drawHoldHints(
        canvas: Canvas,
        state: DockRenderState,
        unit: Float,
        palette: NightPalette?,
    ) {
        val markerRadius = (11f * unit).coerceAtLeast(2f)
        val strokeWidth = (3f * unit).coerceAtLeast(1f)
        val windowHalf = if (viewWidth > 0 && viewHeight > 0) {
            min(viewWidth, viewHeight) / 2f
        } else {
            state.radius * 1.30f
        }
        val distance = HoldHintGeometry.hintDistance(state.radius, markerRadius, windowHalf)
            ?: return
        val alpha = (255f * state.alpha.coerceIn(0f, 1f)).roundToInt()
        if (alpha <= 0) return
        for (hint in HoldHints.hints(actions)) {
            val point = HoldHintGeometry.pointAt(
                state.centerX,
                state.centerY,
                distance,
                hint.direction,
            )
            val centerHint = hint.direction == HintDirection.CENTER
            hintPaint.style = if (centerHint) Paint.Style.STROKE else Paint.Style.FILL
            hintPaint.color = palette?.rimColor ?: HINT_COLOR
            hintPaint.alpha = alpha
            hintPaint.strokeWidth = strokeWidth
            val marker = if (centerHint) markerRadius * 1.15f else markerRadius
            canvas.drawCircle(point.x, point.y, marker, hintPaint)
            val glyph = hintGlyph(hint.action)
            if (glyph.isNotEmpty()) {
                hintTextPaint.color = palette?.rimColor ?: HINT_COLOR
                hintTextPaint.alpha = if (centerHint) alpha else 0xFF
                hintTextPaint.textSize = marker * 1.25f
                if (!centerHint) {
                    hintTextPaint.color = HINT_GLYPH_COLOR
                    hintTextPaint.alpha = alpha
                }
                val metrics = hintTextPaint.fontMetrics
                val baseline = point.y - (metrics.ascent + metrics.descent) / 2f
                canvas.drawText(glyph, point.x, baseline, hintTextPaint)
            }
        }
    }

    private fun resolveBaseRegion(): Region? {
        baseRegion?.let { return it }
        val width = viewWidth
        val height = viewHeight
        val radius = viewRadius
        if (width <= 0 || height <= 0 || radius <= 0f) return null
        val region = ImprovementsRuntime.whileDelegating {
            val base = delegate
            if (base == null) {
                null
            } else {
                try {
                    base.touchableRegion(width, height, radius)
                } catch (throwable: Throwable) {
                    LocalLog.error(ownerId, "renderer.region.base", throwable)
                    null
                }
            }
        } ?: defaultRegion(width, height, radius)
        baseRegion = region
        return region
    }

    private fun defaultRegion(width: Int, height: Int, radius: Float): Region {
        val region = Region()
        for (band in CircleTouchRegion.bands(width, height, radius)) {
            region.union(Rect(band.left, band.top, band.right, band.bottom))
        }
        return region
    }

    private fun expandRegion(source: Region, shift: Int): Region {
        if (shift <= 0) return source
        val result = Region()
        val rect = Rect()
        val iterator = RegionIterator(source)
        while (iterator.next(rect)) {
            for (offsetX in intArrayOf(-shift, 0, shift)) {
                for (offsetY in intArrayOf(-shift, 0, shift)) {
                    result.union(
                        Rect(
                            rect.left + offsetX,
                            rect.top + offsetY,
                            rect.right + offsetX,
                            rect.bottom + offsetY,
                        ),
                    )
                }
            }
        }
        if (result.isEmpty) return source
        return result
    }

    private fun hintGlyph(action: ActionId): String {
        val label = try {
            context.getString(action.labelRes)
        } catch (throwable: Throwable) {
            return ""
        }
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.substring(0, 1).uppercase(Locale.getDefault())
    }

    private companion object {
        const val MIN_ALPHA = 0.001f
        const val HINT_GLYPH_COLOR = 0xFF07080C.toInt()
        const val DEFAULT_SYMBOL_COLOR = 0xFFE9EAF2.toInt()
        const val TIMER_BACKDROP_COLOR = 0xFF07080C.toInt()
        const val HINT_COLOR = 0xFFE9EAF2.toInt()
    }
}
