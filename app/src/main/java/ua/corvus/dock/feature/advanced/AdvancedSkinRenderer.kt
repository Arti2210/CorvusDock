package ua.corvus.dock.feature.advanced

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.content.Context
import ua.corvus.dock.core.DockRenderState
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.settings.AppearanceSettings
import ua.corvus.dock.settings.DockShape

class AdvancedSkinRenderer(
    context: Context,
    appearance: AppearanceSettings,
    private val customSkin: CustomSkin?,
) : DockRenderer {
    override val ownerId: String = "m14-advanced"

    private val style: AppearanceSettings = appearance
    private val shape: DockShape = customSkin?.shape ?: style.shape
    private val viewContext = context.applicationContext
    private val shapePath = AdvancedShapeGeometry.buildPath(shape, 100f)
    private val layerPaths = HashMap<Float, Path>()
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val arcRect = RectF()

    override fun onSizeChanged(width: Int, height: Int, density: Float, radius: Float) = Unit

    override fun draw(canvas: Canvas, state: DockRenderState): Boolean {
        if (state.radius <= 0f || !state.radius.isFinite()) return false
        val fade = (
            state.alpha.coerceIn(0f, 1f) *
                style.opacity.coerceIn(0.2f, 1f)
            ).coerceIn(0f, 1f)
        if (fade <= 0.001f) return true
        val unit = state.radius / 100f
        canvas.save()
        try {
            canvas.scale(state.scale, state.scale, state.centerX, state.centerY)
            canvas.translate(state.centerX, state.centerY)
            canvas.scale(unit, unit)

            drawShadow(canvas, fade)
            val skin = customSkin
            if (skin != null) {
                drawCustomSkin(canvas, skin, fade)
            } else {
                drawBase(canvas, fade)
            }
            if (AdvancedRuntimeState.settings.toggles.chargeRing) {
                drawChargeRing(canvas, fade)
            }
        } finally {
            canvas.restore()
        }
        return true
    }

    override fun touchableRegion(width: Int, height: Int, radius: Float): Region {
        val region = Region()
        for (band in AdvancedShapeGeometry.bands(shape, width, height, radius)) {
            region.union(Rect(band.left, band.top, band.right, band.bottom))
        }
        return region
    }

    override fun hitTest(
        x: Float,
        y: Float,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ): Boolean = AdvancedShapeGeometry.contains(shape, x, y, centerX, centerY, radius)

    private fun drawShadow(canvas: Canvas, fade: Float) {
        val radius = 128f
        shadowPaint.shader = RadialGradient(
            0f,
            12f,
            radius,
            intArrayOf(Color.argb((120f * fade).toInt(), 0, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(0f, 12f, radius, shadowPaint)
    }

    private fun drawBase(canvas: Canvas, fade: Float) {
        val primary = style.primaryColor
        val accent = style.accentColor
        fillPaint.shader = LinearGradient(
            0f,
            -100f,
            0f,
            100f,
            intArrayOf(
                ColorMathLighten(primary, 0.18f, fade),
                withAlpha(primary, fade),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(shapePath, fillPaint)
        strokePaint.color = withAlpha(accent, 0.75f * fade)
        strokePaint.strokeWidth = 3f
        canvas.drawPath(shapePath, strokePaint)
        drawEmblem(canvas, style.emblem, style.emblemColor, fade)
    }

    private fun drawCustomSkin(canvas: Canvas, skin: CustomSkin, fade: Float) {
        val normalized = CustomSkinModel.normalize(skin)
        for (layer in normalized.layers) {
            if (!layer.enabled) continue
            val radius = 100f * layer.scale
            val path = layerPaths.getOrPut(radius) {
                AdvancedShapeGeometry.buildPath(normalized.shape, radius)
            }
            when (layer.role) {
                LayerRole.SHADOW -> {
                    fillPaint.color = withAlpha(Color.BLACK, layer.alpha * 0.55f * fade)
                    canvas.drawPath(path, fillPaint)
                }

                LayerRole.BODY -> {
                    fillPaint.color = withAlpha(layer.color, layer.alpha * fade)
                    canvas.drawPath(path, fillPaint)
                }

                LayerRole.BEVEL -> {
                    strokePaint.color = withAlpha(layer.color, layer.alpha * fade)
                    strokePaint.strokeWidth = radius * 0.08f
                    canvas.drawPath(path, strokePaint)
                }

                LayerRole.INNER -> {
                    fillPaint.color = withAlpha(layer.color, layer.alpha * fade)
                    canvas.drawPath(path, fillPaint)
                }

                LayerRole.HIGHLIGHT -> {
                    fillPaint.color = withAlpha(layer.color, layer.alpha * fade)
                    canvas.drawCircle(-28f, -28f, 18f * layer.scale, fillPaint)
                }

                LayerRole.EMBLEM -> {
                    val emblemRadius = 100f * layer.scale
                    fillPaint.color = withAlpha(layer.color, layer.alpha * fade)
                    val emblemPath = AdvancedShapeGeometry.buildPath(normalized.shape, emblemRadius)
                    canvas.drawPath(emblemPath, fillPaint)
                }
            }
        }
        if (normalized.layers.none { it.enabled && it.role == LayerRole.EMBLEM }) {
            drawEmblem(canvas, normalized.emblem, style.emblemColor, fade)
        }
    }

    private fun drawEmblem(canvas: Canvas, emblem: ua.corvus.dock.settings.EmblemKind, color: Int, fade: Float) {
        when (emblem) {
            ua.corvus.dock.settings.EmblemKind.NONE -> Unit
            ua.corvus.dock.settings.EmblemKind.DOT -> {
                fillPaint.color = withAlpha(color, fade)
                canvas.drawCircle(0f, 0f, 14f, fillPaint)
            }

            ua.corvus.dock.settings.EmblemKind.RING -> {
                strokePaint.color = withAlpha(color, fade)
                strokePaint.strokeWidth = 8f
                canvas.drawCircle(0f, 0f, 24f, strokePaint)
            }

            ua.corvus.dock.settings.EmblemKind.CROW,
            ua.corvus.dock.settings.EmblemKind.CUSTOM_IMAGE -> {
                strokePaint.color = withAlpha(color, fade)
                strokePaint.strokeWidth = 6f
                canvas.drawArc(RectF(-28f, -28f, 28f, 28f), 200f, 140f, false, strokePaint)
            }
        }
    }

    private fun drawChargeRing(canvas: Canvas, fade: Float) {
        val ring = AdvancedRuntimeState.chargeRing.value
        if (!ring.enabled) return
        val radius = 108f
        arcRect.set(-radius, -radius, radius, radius)
        trackPaint.color = withAlpha(style.accentColor, 0.22f * fade)
        trackPaint.strokeWidth = 8f
        canvas.drawCircle(0f, 0f, radius, trackPaint)
        if (ring.sweepDegrees > 0f) {
            arcPaint.color = withAlpha(style.accentColor, 0.95f * fade)
            arcPaint.strokeWidth = 8f
            canvas.drawArc(
                arcRect,
                ChargeRingModel.START_ANGLE,
                ring.sweepDegrees,
                false,
                arcPaint,
            )
        }
    }

    private fun ColorMathLighten(color: Int, amount: Float, fade: Float): Int {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val lightened = Color.rgb(
            (r + (255 - r) * amount).toInt().coerceIn(0, 255),
            (g + (255 - g) * amount).toInt().coerceIn(0, 255),
            (b + (255 - b) * amount).toInt().coerceIn(0, 255),
        )
        return withAlpha(lightened, fade)
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val safeAlpha = (alpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return Color.argb(
            safeAlpha,
            Color.red(color),
            Color.green(color),
            Color.blue(color),
        )
    }
}
