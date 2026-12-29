package ua.corvus.dock.feature.advanced

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Region
import ua.corvus.dock.core.DockRenderState
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.settings.AppearanceSettings

class AdvancedCompositeRenderer(
    private val context: Context,
    private val appearance: AppearanceSettings,
    private val delegateProvider: () -> DockRenderer?,
) : DockRenderer {
    override val ownerId: String = "m14-advanced"

    private val delegate: DockRenderer? by lazy { delegateProvider() }
    private var cachedSkin: CustomSkin? = null
    private var cachedSkinRenderer: AdvancedSkinRenderer? = null
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val ringRect = RectF()

    override fun onSizeChanged(width: Int, height: Int, density: Float, radius: Float) {
        delegate?.onSizeChanged(width, height, density, radius)
        cachedSkinRenderer?.onSizeChanged(width, height, density, radius)
    }

    override fun draw(canvas: Canvas, state: DockRenderState): Boolean {
        val skin = AdvancedRuntimeState.settings.activeCustomSkin()
        if (skin != null) {
            return customRenderer(skin).draw(canvas, state)
        }
        val base = delegate ?: return false
        val drew = base.draw(canvas, state)
        if (drew) drawChargeRing(canvas, state)
        return drew
    }

    override fun touchableRegion(width: Int, height: Int, radius: Float): Region? {
        val skin = AdvancedRuntimeState.settings.activeCustomSkin()
        if (skin != null) return customRenderer(skin).touchableRegion(width, height, radius)
        return delegate?.touchableRegion(width, height, radius)
    }

    override fun hitTest(
        x: Float,
        y: Float,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ): Boolean? {
        val skin = AdvancedRuntimeState.settings.activeCustomSkin()
        if (skin != null) return customRenderer(skin).hitTest(x, y, centerX, centerY, radius)
        return delegate?.hitTest(x, y, centerX, centerY, radius)
    }

    private fun customRenderer(skin: CustomSkin): AdvancedSkinRenderer {
        val normalized = CustomSkinModel.normalize(skin)
        val current = cachedSkinRenderer
        if (current != null && cachedSkin == normalized) return current
        val created = AdvancedSkinRenderer(context, appearance, normalized)
        cachedSkin = normalized
        cachedSkinRenderer = created
        return created
    }

    private fun drawChargeRing(canvas: Canvas, state: DockRenderState) {
        if (!AdvancedRuntimeState.settings.toggles.chargeRing) return
        val ring = AdvancedRuntimeState.chargeRing.value
        if (!ring.enabled) return
        if (state.radius <= 0f || !state.radius.isFinite()) return
        val fade = (
            state.alpha.coerceIn(0f, 1f) *
                appearance.opacity.coerceIn(0.2f, 1f)
            ).coerceIn(0f, 1f)
        if (fade <= 0.001f) return
        canvas.save()
        try {
            canvas.scale(state.scale, state.scale, state.centerX, state.centerY)
            val radius = state.radius * 1.08f
            val stroke = (state.radius * 0.08f).coerceAtLeast(1f)
            ringPaint.strokeWidth = stroke
            ringPaint.color = withAlpha(appearance.accentColor, 0.22f * fade)
            canvas.drawCircle(state.centerX, state.centerY, radius, ringPaint)
            if (ring.sweepDegrees > 0f) {
                ringRect.set(
                    state.centerX - radius,
                    state.centerY - radius,
                    state.centerX + radius,
                    state.centerY + radius,
                )
                ringPaint.color = withAlpha(appearance.accentColor, 0.95f * fade)
                ringPaint.strokeCap = Paint.Cap.ROUND
                canvas.drawArc(
                    ringRect,
                    ChargeRingModel.START_ANGLE,
                    ring.sweepDegrees,
                    false,
                    ringPaint,
                )
            }
        } finally {
            canvas.restore()
        }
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
