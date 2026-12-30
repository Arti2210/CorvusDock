package ua.corvus.dock.feature.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import ua.corvus.dock.core.DockRenderState
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.settings.AppearanceSettings
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind
import ua.corvus.dock.settings.SkinId

private data class ResolvedPalette(
    val primary: Int,
    val accent: Int,
    val dark: Int,
    val light: Int,
)

private object CustomBitmapCache {
    private const val MAX_EDGE_PX = 512
    private var cachedUri: String? = null
    private var cachedBitmap: Bitmap? = null

    @Synchronized
    fun get(context: Context, rawUri: String?): Bitmap? {
        val uriText = rawUri?.takeIf { it.isNotBlank() } ?: return null
        if (uriText == cachedUri) return cachedBitmap
        val bitmap = load(context, Uri.parse(uriText))
        cachedUri = uriText
        cachedBitmap = bitmap
        return bitmap
    }

    private fun load(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsOk = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
        }.isSuccess
        if (!boundsOk || bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > MAX_EDGE_PX ||
            bounds.outHeight / sampleSize > MAX_EDGE_PX
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return runCatching {
            resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            }
        }.getOrNull()
    }
}

class SkinRenderer(
    private val context: Context,
    appearance: AppearanceSettings,
) : DockRenderer {
    override val ownerId: String = AppearanceModel.FEATURE_ID

    private val style: AppearanceSettings = AppearanceModel.normalize(appearance)
    private val palette: ResolvedPalette = resolvePalette()
    private val customBitmap: Bitmap? = CustomBitmapCache.get(context, this@SkinRenderer.style.customEmblemUri)
    private val shapePath = Path()
    private val tacticalStipple: Path by lazy(LazyThreadSafetyMode.NONE) {
        Path().apply {
            var y = -96f
            while (y <= 96f) {
                var x = -96f
                val offset = if ((y / 10f).roundToInt() % 2 == 0) 0f else 5f
                while (x <= 96f) {
                    addCircle(x + offset, y, 0.9f, Path.Direction.CW)
                    x += 10f
                }
                y += 10f
            }
        }
    }
    private var viewWidth = 0
    private var viewHeight = 0

    init {
        buildShapePath(shapePath, this@SkinRenderer.style.shape, 100f)
    }

    override fun onSizeChanged(width: Int, height: Int, density: Float, radius: Float) {
        viewWidth = width
        viewHeight = height
    }

    override fun touchableRegion(width: Int, height: Int, radius: Float): Region {
        val region = Region()
        for (band in DockShapeGeometry.bands(this@SkinRenderer.style.shape, width, height, radius)) {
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
    ): Boolean = DockShapeGeometry.contains(this@SkinRenderer.style.shape, x, y, centerX, centerY, radius)

    override fun draw(canvas: Canvas, state: DockRenderState): Boolean {
        if (state.radius <= 0f || !state.radius.isFinite()) return false
        val fade = (
            state.alpha.coerceIn(0f, 1f) *
                this@SkinRenderer.style.opacity.coerceIn(AppearanceModel.MIN_OPACITY, 1f)
            ).coerceIn(0f, 1f)
        if (fade <= 0.001f) return true

        canvas.save()
        try {
            canvas.scale(state.scale, state.scale, state.centerX, state.centerY)
            canvas.translate(state.centerX, state.centerY)
            val unit = state.radius / 100f
            canvas.scale(unit, unit)

            drawShadow(canvas, state, fade)
            val skin = SkinId.fromId(this@SkinRenderer.style.skinId) ?: SkinId.CROW_WING
            val clipToShape =
                this@SkinRenderer.style.shape != DockShape.CIRCLE && skin != SkinId.ECLIPSE
            if (clipToShape) {
                canvas.save()
                canvas.clipPath(shapePath)
            }
            try {
                when (skin) {
                    SkinId.CROW_WING -> drawCrowWing(canvas, state, fade)
                    SkinId.PUPIL -> drawPupil(canvas, fade)
                    SkinId.FACETS -> drawFacets(canvas, fade)
                    SkinId.HUAWEI_CLASSIC -> drawHuaweiClassic(canvas, fade)
                    SkinId.GLASS -> drawGlass(canvas, fade)
                    SkinId.TITAN -> drawTitan(canvas, fade)
                    SkinId.AMBER -> drawAmber(canvas, fade)
                    SkinId.TACTICAL -> drawTactical(canvas, fade)
                    SkinId.ECLIPSE -> drawEclipse(canvas, fade)
                    SkinId.RAVEN -> drawRaven(canvas, fade)
                }
            } finally {
                if (clipToShape) canvas.restore()
            }
        } finally {
            canvas.restore()
        }
        return true
    }

    private fun resolvePalette(): ResolvedPalette {
        val fallbackPrimary = this@SkinRenderer.style.primaryColor
        val fallbackAccent = this@SkinRenderer.style.accentColor
        if (!this@SkinRenderer.style.useMaterialYou) {
            return ResolvedPalette(
                primary = fallbackPrimary,
                accent = fallbackAccent,
                dark = ColorMath.mix(fallbackPrimary, 0xFF000000.toInt(), 0.55f),
                light = ColorMath.mix(fallbackAccent, 0xFFFFFFFF.toInt(), 0.35f),
            )
        }
        val systemPrimary = readSystemColor(android.R.color.system_accent1_600, fallbackPrimary)
        val systemAccent = readSystemColor(android.R.color.system_accent2_600, fallbackAccent)
        val systemSecondary = readSystemColor(android.R.color.system_accent2_200, systemAccent)
        return ResolvedPalette(
            primary = systemPrimary,
            accent = systemAccent,
            dark = ColorMath.mix(systemPrimary, 0xFF000000.toInt(), 0.55f),
            light = ColorMath.mix(systemSecondary, 0xFFFFFFFF.toInt(), 0.35f),
        )
    }

    private fun readSystemColor(resId: Int, fallback: Int): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fallback
        return runCatching { context.getColor(resId) }.getOrDefault(fallback)
    }

    private fun buildShapePath(path: Path, shape: DockShape, radius: Float) {
        path.reset()
        path.fillType = Path.FillType.WINDING
        when (shape) {
            DockShape.CIRCLE -> path.addCircle(0f, 0f, radius, Path.Direction.CW)
            DockShape.SQUIRCLE -> {
                val samples = 96
                val exponent = 2.0 / DockShapeGeometry.SQUIRCLE_EXPONENT
                for (index in 0 until samples) {
                    val angle = Math.toRadians(index * 360.0 / samples)
                    val cosine = cos(angle)
                    val sine = sin(angle)
                    val x = (sign(cosine) * abs(cosine).pow(exponent) * radius).toFloat()
                    val y = (sign(sine) * abs(sine).pow(exponent) * radius).toFloat()
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            DockShape.HEXAGON -> {
                for (index in 0 until 6) {
                    val angle = Math.toRadians(index * 60.0)
                    val x = radius * cos(angle).toFloat()
                    val y = radius * sin(angle).toFloat()
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            DockShape.CAPSULE -> {
                val capRadius = radius * DockShapeGeometry.CAPSULE_RADIUS_FACTOR
                path.addRoundRect(
                    RectF(-radius, -capRadius, radius, capRadius),
                    capRadius,
                    capRadius,
                    Path.Direction.CW,
                )
            }
        }
    }

    private fun scaledShapePath(scale: Float): Path {
        val result = Path()
        result.addPath(shapePath)
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        result.transform(matrix)
        return result
    }

    private fun faded(color: Int, factor: Float, fade: Float): Int {
        val alpha = ((color ushr 24) and 0xFF) / 255f
        return ColorMath.withAlpha(color, (alpha * factor.coerceIn(0f, 1f) * fade).coerceIn(0f, 1f))
    }

    private fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    private fun drawShadow(canvas: Canvas, state: DockRenderState, fade: Float) {
        val strength = this@SkinRenderer.style.shadowStrength
        if (strength <= 0.01f) return
        val shrink = if (state.pressed) 0.84f else 1f
        var shadowRadius = AppearanceModel.shadowRadiusUnits(style) * shrink
        var shadowOffset = AppearanceModel.shadowOffsetUnits(style) *
            (if (state.pressed) 0.55f else 1f)
        if (viewWidth > 0 && viewHeight > 0 && state.radius > 0f && state.scale > 0f) {
            val windowRadius = min(viewWidth.toFloat(), viewHeight.toFloat()) / 2f
            val maxExtent = (windowRadius / (state.radius * state.scale)) * 100f - 0.5f
            val extent = shadowRadius + max(0f, shadowOffset)
            if (maxExtent > 1f && extent > maxExtent) {
                val ratio = maxExtent / extent
                shadowRadius *= ratio
                shadowOffset *= ratio
            }
        }
        val factor = (strength * 1.1f).coerceIn(0f, 0.9f)
        val alpha = faded(0xFF000000.toInt(), factor, fade)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                0f,
                shadowOffset,
                shadowRadius,
                intArrayOf(alpha, faded(0xFF000000.toInt(), 0f, fade)),
                floatArrayOf(0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val path = Path()
        path.addPath(shapePath)
        val matrix = Matrix()
        val scale = shadowRadius / 100f
        matrix.setScale(scale, scale)
        matrix.postTranslate(0f, shadowOffset)
        path.transform(matrix)
        canvas.drawPath(path, paint)
    }

    private fun drawBodyGradient(canvas: Canvas, topColor: Int, bottomColor: Int, fade: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                -24f,
                -36f,
                135f + 40f * this@SkinRenderer.style.depth,
                intArrayOf(faded(topColor, 1f, fade), faded(bottomColor, 1f, fade)),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, paint)
    }

    private fun drawCrowWing(canvas: Canvas, state: DockRenderState, fade: Float) {
        val bodyTop = ColorMath.mix(palette.primary, palette.light, 0.15f)
        drawBodyGradient(canvas, bodyTop, palette.primary, fade)

        val bevelWidth = 2.2f + 2.6f * this@SkinRenderer.style.bevel
        canvas.drawPath(
            scaledShapePath(0.96f),
            strokePaint(faded(palette.accent, 0.18f + 0.35f * this@SkinRenderer.style.bevel, fade), bevelWidth),
        )

        canvas.save()
        canvas.rotate(state.crescentRotation)
        val crescentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 13f
            shader = LinearGradient(
                -100f,
                -100f,
                100f,
                100f,
                intArrayOf(
                    faded(0xFF5B74E0.toInt(), 1f, fade),
                    faded(palette.accent, 1f, fade),
                    faded(palette.accent, 0f, fade),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val arcOval = RectF(-93f, -93f, 93f, 93f)
        canvas.drawArc(arcOval, 140f, 190f, false, crescentPaint)

        val barbPaint = strokePaint(
            faded(palette.accent, 0.16f + 0.24f * this@SkinRenderer.style.bevel, fade),
            2f,
        )
        val barbs = Path()
        for (index in 0 until 17) {
            val angle = Math.toRadians(150.0 + index * 10.5)
            val endAngle = angle + 0.17
            barbs.moveTo(
                (84f * cos(angle)).toFloat(),
                (84f * sin(angle)).toFloat(),
            )
            barbs.lineTo(
                (66f * cos(endAngle)).toFloat(),
                (66f * sin(endAngle)).toFloat(),
            )
        }
        canvas.drawPath(barbs, barbPaint)
        canvas.restore()

        val depthRadius = 40f + 12f * this@SkinRenderer.style.depth
        canvas.drawCircle(0f, 0f, depthRadius, fillPaint(faded(palette.dark, 1f, fade)))
        drawEmblem(canvas, fade)
        val highlightPaint = strokePaint(
            faded(0xFFAEB8E8.toInt(), 0.25f + 0.45f * this@SkinRenderer.style.highlight, fade),
            3f + 4f * this@SkinRenderer.style.highlight,
        )
        canvas.drawArc(RectF(-78f, -78f, 78f, 78f), 205f, 50f, false, highlightPaint)
    }

    private fun drawPupil(canvas: Canvas, fade: Float) {
        drawBodyGradient(
            canvas,
            ColorMath.mix(palette.primary, palette.accent, 0.25f),
            ColorMath.mix(palette.primary, 0xFF000000.toInt(), 0.65f),
            fade,
        )
        canvas.drawPath(
            scaledShapePath(0.97f),
            strokePaint(faded(palette.accent, 0.35f, fade), 3f + 2f * this@SkinRenderer.style.bevel),
        )
        val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                0f,
                36f,
                120f,
                intArrayOf(
                    faded(palette.accent, 0.95f, fade),
                    faded(ColorMath.mix(palette.primary, palette.accent, 0.35f), 1f, fade),
                    faded(palette.dark, 1f, fade),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(0f, 0f, 68f, irisPaint)
        canvas.drawCircle(0f, 0f, 68f, strokePaint(faded(0xFF000000.toInt(), 0.8f, fade), 5f))
        canvas.drawCircle(
            0f,
            0f,
            44f,
            strokePaint(faded(palette.accent, 0.7f, fade), 3f),
        )
        canvas.drawCircle(0f, 0f, 20f, fillPaint(faded(palette.dark, 1f, fade)))
        canvas.drawCircle(
            -15f,
            -18f,
            9f,
            fillPaint(faded(0xFFE9EAF2.toInt(), 0.5f + 0.5f * this@SkinRenderer.style.highlight, fade)),
        )
        drawEmblem(canvas, fade)
    }

    private fun drawFacets(canvas: Canvas, fade: Float) {
        drawBodyGradient(
            canvas,
            ColorMath.mix(palette.primary, palette.accent, 0.15f),
            palette.primary,
            fade,
        )
        val count = 7
        val outer = ArrayList<Pair<Float, Float>>()
        val inner = ArrayList<Pair<Float, Float>>()
        for (index in 0 until count) {
            val outerAngle = Math.toRadians(-90.0 + index * 360.0 / count)
            val innerAngle = Math.toRadians(-64.0 + index * 360.0 / count)
            outer += (98f * cos(outerAngle)).toFloat() to (98f * sin(outerAngle)).toFloat()
            inner += (52f * cos(innerAngle)).toFloat() to (52f * sin(innerAngle)).toFloat()
        }
        val shades = listOf(
            ColorMath.mix(palette.primary, palette.accent, 0.18f),
            ColorMath.mix(palette.primary, palette.dark, 0.35f),
            palette.primary,
            palette.dark,
            ColorMath.mix(palette.primary, palette.dark, 0.2f),
            ColorMath.mix(palette.primary, palette.accent, 0.35f),
            ColorMath.mix(palette.primary, palette.accent, 0.65f),
        )
        for (index in 0 until count) {
            val next = (index + 1) % count
            drawTriangle(
                canvas,
                outer[index],
                outer[next],
                inner[index],
                faded(shades[(index + 4) % count], 1f, fade),
                fade,
            )
            drawTriangle(
                canvas,
                outer[next],
                inner[next],
                inner[index],
                faded(shades[(index + 2) % count], 1f, fade),
                fade,
            )
        }
        val innerPath = Path()
        for (index in inner.indices) {
            val point = inner[index]
            if (index == 0) innerPath.moveTo(point.first, point.second) else innerPath.lineTo(point.first, point.second)
        }
        innerPath.close()
        canvas.drawPath(innerPath, fillPaint(faded(palette.dark, 1f, fade)))
        canvas.drawPath(innerPath, strokePaint(faded(palette.accent, 0.55f, fade), 1f + 2f * this@SkinRenderer.style.bevel))
        canvas.drawPath(
            shapePath,
            strokePaint(faded(palette.accent, 0.2f, fade), 1.5f + 2f * this@SkinRenderer.style.bevel),
        )
        drawEmblem(canvas, fade)
    }

    private fun drawTriangle(
        canvas: Canvas,
        first: Pair<Float, Float>,
        second: Pair<Float, Float>,
        third: Pair<Float, Float>,
        color: Int,
        fade: Float,
    ) {
        val path = Path()
        path.moveTo(first.first, first.second)
        path.lineTo(second.first, second.second)
        path.lineTo(third.first, third.second)
        path.close()
        canvas.drawPath(path, fillPaint(color))
        canvas.drawPath(path, strokePaint(faded(palette.accent, 0.22f, fade), 1f))
    }

    private fun drawHuaweiClassic(canvas: Canvas, fade: Float) {
        val innerPath = scaledShapePath(0.58f)
        canvas.drawPath(innerPath, fillPaint(faded(palette.accent, 0.16f, fade)))

        val donut = Path()
        donut.fillType = Path.FillType.EVEN_ODD
        donut.addPath(shapePath)
        donut.addPath(innerPath)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                -100f,
                -100f,
                85f,
                100f,
                intArrayOf(
                    faded(0xFFFFFFFF.toInt(), 1f, fade),
                    faded(palette.primary, 1f, fade),
                    faded(palette.accent, 1f, fade),
                ),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(donut, ringPaint)
        canvas.drawPath(
            scaledShapePath(0.94f),
            strokePaint(faded(0xFFFFFFFF.toInt(), 0.35f, fade), 1.5f),
        )
        canvas.drawPath(innerPath, strokePaint(faded(palette.accent, 0.55f, fade), 2f + this@SkinRenderer.style.bevel))
        val innerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                0f,
                -10f,
                60f,
                intArrayOf(
                    faded(palette.accent, 0f, fade),
                    faded(palette.accent, 0.06f, fade),
                    faded(palette.accent, 0.3f, fade),
                ),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(0f, 0f, 60f, innerGlow)
        canvas.drawArc(
            RectF(-79f, -79f, 79f, 79f),
            198f,
            54f,
            false,
            strokePaint(faded(0xFFFFFFFF.toInt(), 0.6f + 0.3f * this@SkinRenderer.style.highlight, fade), 4f + 3f * this@SkinRenderer.style.highlight),
        )
        canvas.drawArc(
            RectF(-79f, -79f, 79f, 79f),
            28f,
            44f,
            false,
            strokePaint(faded(palette.accent, 0.45f, fade), 3f + 3f * this@SkinRenderer.style.highlight),
        )
        canvas.drawPath(shapePath, strokePaint(faded(0xFFC9CED9.toInt(), 0.6f, fade), 1.5f))
        drawEmblem(canvas, fade)
    }

    private fun drawGlass(canvas: Canvas, fade: Float) {
        canvas.save()
        canvas.clipPath(shapePath)
        canvas.rotate(-30f)

        val stripes = listOf(
            Triple(-160f, 40f, palette.accent),
            Triple(-120f, 36f, 0xFF6C4AD0.toInt()),
            Triple(-84f, 46f, 0xFFD94E8A.toInt()),
            Triple(-38f, 30f, 0xFFF0A030.toInt()),
            Triple(-8f, 46f, 0xFF2FBFA0.toInt()),
            Triple(38f, 28f, 0xFF4B7CF0.toInt()),
            Triple(66f, 52f, 0xFF8A5FC4.toInt()),
            Triple(118f, 44f, 0xFFE0568A.toInt()),
        )
        for ((x, width, color) in stripes) {
            canvas.drawRect(x, -30f, x + width, 130f, fillPaint(faded(color, 0.82f, fade)))
        }
        val veil = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                -48f,
                -72f,
                190f,
                intArrayOf(
                    faded(0xFFFFFFFF.toInt(), 0.38f, fade),
                    faded(0xFFFFFFFF.toInt(), 0.26f, fade),
                    faded(0xFFFFFFFF.toInt(), 0.18f, fade),
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, veil)
        canvas.drawArc(
            RectF(-93f, -93f, 93f, 93f),
            105f,
            45f,
            false,
            strokePaint(faded(0xFFFFFFFF.toInt(), 0.7f * (0.4f + 0.6f * this@SkinRenderer.style.highlight), fade), 3f),
        )
        canvas.restore()

        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f + 6f * this@SkinRenderer.style.bevel
            shader = LinearGradient(
                -100f,
                -100f,
                100f,
                100f,
                intArrayOf(
                    faded(0xFFFFFFFF.toInt(), 0.95f, fade),
                    faded(0xFFFFFFFF.toInt(), 0.28f, fade),
                    faded(0xFFFFFFFF.toInt(), 0.9f, fade),
                    faded(0xFFFFFFFF.toInt(), 0.25f, fade),
                    faded(0xFFFFFFFF.toInt(), 0.8f, fade),
                ),
                floatArrayOf(0f, 0.3f, 0.55f, 0.8f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, edgePaint)
        canvas.drawPath(
            scaledShapePath(0.895f),
            strokePaint(faded(0xFFFFFFFF.toInt(), 0.22f, fade), 1.5f),
        )
        canvas.drawArc(
            RectF(-74f, -74f, 74f, 74f),
            203f,
            44f,
            false,
            strokePaint(faded(0xFFFFFFFF.toInt(), 0.2f + 0.7f * this@SkinRenderer.style.highlight, fade), 5f + 8f * this@SkinRenderer.style.highlight),
        )
        canvas.drawArc(
            RectF(-80f, -80f, 80f, 80f),
            30f,
            34f,
            false,
            strokePaint(faded(0xFFFFFFFF.toInt(), 0.32f + 0.25f * this@SkinRenderer.style.highlight, fade), 7f),
        )
        drawEmblem(canvas, fade)
    }

    private fun drawTitan(canvas: Canvas, fade: Float) {
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                -100f,
                -100f,
                90f,
                100f,
                intArrayOf(
                    faded(ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.2f), 1f, fade),
                    faded(palette.primary, 1f, fade),
                    faded(ColorMath.mix(palette.primary, palette.accent, 0.65f), 1f, fade),
                    faded(palette.accent, 1f, fade),
                ),
                floatArrayOf(0f, 0.35f, 0.7f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, bodyPaint)

        canvas.save()
        canvas.clipPath(shapePath)
        val lightRing = ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.75f)
        val darkRing = palette.dark
        for (index in 0 until 26) {
            val ringRadius = 6f + index * 3.6f
            val useLight = index % 2 == 0
            val factor = if (useLight) {
                0.09f + 0.13f * ((index * 7) % 5) / 4f
            } else {
                0.12f + 0.12f * ((index * 3) % 4) / 3f
            }
            canvas.drawCircle(
                0f,
                0f,
                ringRadius,
                strokePaint(faded(if (useLight) lightRing else darkRing, factor, fade), 0.9f),
            )
        }
        val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                -72f,
                -86f,
                0f,
                0f,
                intArrayOf(
                    faded(0xFFFFFFFF.toInt(), 0.72f * (0.4f + 0.6f * this@SkinRenderer.style.highlight), fade),
                    faded(0xFFFFFFFF.toInt(), 0.2f, fade),
                    faded(0xFFFFFFFF.toInt(), 0f, fade),
                ),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(sectorPath(118f, 203f, 48f), glintPaint)
        val glintPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                76f,
                86f,
                0f,
                0f,
                intArrayOf(
                    faded(0xFFFFFFFF.toInt(), 0.6f * (0.4f + 0.6f * this@SkinRenderer.style.highlight), fade),
                    faded(0xFFFFFFFF.toInt(), 0.16f, fade),
                    faded(0xFFFFFFFF.toInt(), 0f, fade),
                ),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(sectorPath(118f, 30f, 38f), glintPaint2)
        canvas.restore()

        canvas.drawPath(
            shapePath,
            strokePaint(faded(ColorMath.mix(palette.dark, 0xFF000000.toInt(), 0.3f), 0.85f, fade), 2.5f),
        )
        canvas.drawPath(
            scaledShapePath(0.94f),
            strokePaint(faded(ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.5f), 0.35f, fade), 1.2f),
        )
        drawEmblem(canvas, fade)
    }

    private fun sectorPath(radius: Float, startDegrees: Float, sweepDegrees: Float): Path {
        val path = Path()
        path.moveTo(0f, 0f)
        path.arcTo(RectF(-radius, -radius, radius, radius), startDegrees, sweepDegrees, false)
        path.close()
        return path
    }

    private fun drawAmber(canvas: Canvas, fade: Float) {
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                0f,
                6f,
                82f,
                intArrayOf(
                    faded(ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.55f), 1f, fade),
                    faded(ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.3f), 1f, fade),
                    faded(palette.primary, 1f, fade),
                    faded(ColorMath.mix(palette.primary, palette.accent, 0.55f), 1f, fade),
                    faded(palette.accent, 1f, fade),
                ),
                floatArrayOf(0f, 0.22f, 0.5f, 0.78f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, bodyPaint)

        canvas.save()
        canvas.clipPath(shapePath)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                0f,
                8f,
                72f,
                intArrayOf(
                    faded(0xFFFFF3C2.toInt(), 0.9f, fade),
                    faded(0xFFFFC84D.toInt(), 0.4f, fade),
                    faded(0xFFFFB020.toInt(), 0f, fade),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val glowOval = RectF(-72f, -54f, 72f, 70f)
        canvas.drawOval(glowOval, glow)
        canvas.drawOval(
            RectF(-34f, -18f, 34f, 38f),
            fillPaint(faded(0xFFFFE39A.toInt(), 0.22f, fade)),
        )
        canvas.drawArc(
            RectF(-78f, -74f, 78f, 82f),
            20f,
            140f,
            false,
            strokePaint(faded(0xFFFFE4A6.toInt(), 0.22f * (0.4f + 0.6f * this@SkinRenderer.style.highlight), fade), 2.5f),
        )
        canvas.drawArc(
            RectF(-66f, -62f, 66f, 70f),
            195f,
            150f,
            false,
            strokePaint(faded(palette.accent, 0.35f, fade), 3f),
        )
        canvas.drawArc(
            RectF(-78f, -78f, 78f, 78f),
            206f,
            40f,
            false,
            strokePaint(faded(0xFFFFF6DC.toInt(), 0.2f + 0.5f * this@SkinRenderer.style.highlight, fade), 4f + 7f * this@SkinRenderer.style.highlight),
        )
        canvas.drawArc(
            RectF(-82f, -82f, 82f, 82f),
            28f,
            28f,
            false,
            strokePaint(faded(0xFFFFE0A0.toInt(), 0.25f, fade), 5f),
        )
        canvas.restore()

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f + 5f * this@SkinRenderer.style.bevel
            shader = LinearGradient(
                -100f,
                -100f,
                100f,
                100f,
                intArrayOf(
                    faded(ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.25f), 1f, fade),
                    faded(palette.accent, 1f, fade),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, rimPaint)
        canvas.drawPath(
            scaledShapePath(0.955f),
            strokePaint(faded(0xFFFFD98C.toInt(), 0.3f, fade), 1.3f),
        )
        drawEmblem(canvas, fade)
    }

    private fun drawTactical(canvas: Canvas, fade: Float) {
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                -16f,
                -32f,
                158f,
                intArrayOf(
                    faded(ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.22f), 1f, fade),
                    faded(palette.primary, 1f, fade),
                    faded(ColorMath.mix(palette.primary, palette.dark, 0.45f), 1f, fade),
                    faded(ColorMath.mix(palette.primary, palette.accent, 0.7f), 1f, fade),
                ),
                floatArrayOf(0f, 0.35f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, bodyPaint)

        canvas.save()
        canvas.clipPath(shapePath)
        val stipple = fillPaint(faded(palette.dark, 0.32f, fade))
        canvas.drawPath(tacticalStipple, stipple)

        val notchPaint = strokePaint(faded(palette.accent, 0.85f, fade), 3.5f)
        val sparkPaint = strokePaint(faded(ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.4f), 0.22f, fade), 1.5f)
        for (index in 0 until 24) {
            val angle = Math.toRadians(-90.0 + index * 15.0 + 7.5)
            canvas.drawLine(
                (80f * cos(angle)).toFloat(),
                (80f * sin(angle)).toFloat(),
                (94f * cos(angle)).toFloat(),
                (94f * sin(angle)).toFloat(),
                notchPaint,
            )
            val tickAngle = Math.toRadians(-90.0 + index * 15.0)
            canvas.drawLine(
                (86f * cos(tickAngle)).toFloat(),
                (86f * sin(tickAngle)).toFloat(),
                (99f * cos(tickAngle)).toFloat(),
                (99f * sin(tickAngle)).toFloat(),
                sparkPaint,
            )
        }
        val lightOlive = ColorMath.mix(palette.primary, 0xFFFFFFFF.toInt(), 0.35f)
        canvas.drawCircle(0f, 0f, 72f, strokePaint(faded(palette.accent, 0.7f, fade), 2.5f))
        canvas.drawCircle(0f, 0f, 70f, strokePaint(faded(lightOlive, 0.25f, fade), 1.2f))
        canvas.drawCircle(0f, 0f, 32f, strokePaint(faded(lightOlive, 0.55f, fade), 2f + 2f * this@SkinRenderer.style.bevel))
        canvas.drawLine(
            0f,
            -44f - 6f * this@SkinRenderer.style.highlight,
            0f,
            -20f,
            strokePaint(faded(ColorMath.mix(lightOlive, 0xFFFFFFFF.toInt(), 0.25f), 0.8f, fade), 3.5f),
        )
        canvas.restore()

        canvas.drawPath(
            shapePath,
            strokePaint(faded(palette.accent, 0.8f, fade), 1.2f + this@SkinRenderer.style.bevel),
        )
        drawEmblem(canvas, fade)
    }

    private fun drawEclipse(canvas: Canvas, fade: Float) {
        val glowFactor = 0.35f + 0.45f * this@SkinRenderer.style.highlight
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                0f,
                0f,
                107f,
                intArrayOf(
                    faded(palette.accent, 0.5f * glowFactor, fade),
                    faded(palette.accent, 0.22f * glowFactor, fade),
                    faded(palette.accent, 0f, fade),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.save()
        canvas.translate(-4f, 5f)
        canvas.drawPath(scaledShapePath(1.07f), glowPaint)
        canvas.restore()

        val crownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                -101f,
                -101f,
                101f,
                101f,
                intArrayOf(
                    faded(0xFFE9EAF2.toInt(), 1f, fade),
                    faded(palette.accent, 1f, fade),
                    faded(ColorMath.mix(palette.accent, palette.dark, 0.45f), 1f, fade),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.save()
        canvas.translate(-3f, 4f)
        canvas.drawPath(scaledShapePath(1.015f), crownPaint)
        canvas.restore()

        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                -24f,
                -40f,
                175f,
                intArrayOf(
                    faded(ColorMath.mix(palette.primary, palette.accent, 0.14f), 1f, fade),
                    faded(palette.primary, 1f, fade),
                    faded(ColorMath.mix(palette.primary, 0xFF000000.toInt(), 0.45f), 1f, fade),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, darkPaint)
        canvas.drawPath(
            shapePath,
            strokePaint(
                faded(ColorMath.mix(palette.primary, palette.accent, 0.12f), 0.9f, fade),
                1.4f + 0.6f * this@SkinRenderer.style.bevel,
            ),
        )
        drawEmblem(canvas, fade)
    }

    private fun drawRaven(canvas: Canvas, fade: Float) {
        drawBodyGradient(
            canvas,
            ColorMath.mix(palette.primary, palette.accent, 0.18f),
            ColorMath.mix(palette.primary, 0xFF000000.toInt(), 0.6f),
            fade,
        )
        canvas.save()
        canvas.clipPath(shapePath)
        canvas.drawArc(
            RectF(-84f, -84f, 84f, 84f),
            198f,
            50f,
            false,
            strokePaint(faded(ColorMath.mix(palette.accent, 0xFFFFFFFF.toInt(), 0.2f), 0.16f, fade), 12f),
        )
        canvas.drawArc(
            RectF(-92f, -92f, 92f, 92f),
            20f,
            50f,
            false,
            strokePaint(faded(0xFF000000.toInt(), 0.4f, fade), 10f),
        )
        canvas.restore()

        val points = listOf(
            230f to 160f, 220f to 141f, 196f to 126f, 172f to 118f, 154f to 103f,
            130f to 99f, 108f to 110f, 93f to 133f, 86f to 164f, 80f to 208f,
            101f to 193f, 99f to 222f, 119f to 200f, 126f to 224f, 141f to 196f,
            152f to 180f, 163f to 165f, 192f to 159f, 220f to 155f,
        )
        val bird = Path()
        for ((index, point) in points.withIndex()) {
            val x = point.first - 150f
            val y = point.second - 150f
            if (index == 0) bird.moveTo(x, y) else bird.lineTo(x, y)
        }
        bird.close()
        val birdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f,
                -80f,
                0f,
                80f,
                intArrayOf(
                    faded(ColorMath.mix(palette.accent, 0xFFFFFFFF.toInt(), 0.35f), 1f, fade),
                    faded(palette.accent, 1f, fade),
                    faded(ColorMath.mix(palette.accent, palette.dark, 0.55f), 1f, fade),
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.save()
        canvas.clipPath(shapePath)
        canvas.drawPath(bird, birdPaint)
        canvas.drawPath(
            bird,
            strokePaint(
                faded(ColorMath.mix(palette.accent, 0xFFFFFFFF.toInt(), 0.55f), 0.85f, fade),
                2f + this@SkinRenderer.style.bevel,
            ),
        )
        canvas.drawLine(
            68f,
            -1f,
            14f,
            -5f,
            strokePaint(faded(palette.dark, 0.9f, fade), 2.5f),
        )
        canvas.drawCircle(-2f, -21f, 7f, fillPaint(faded(palette.dark, 1f, fade)))
        canvas.drawCircle(
            0f,
            -23f,
            3.4f,
            fillPaint(faded(0xFFF7F8FC.toInt(), 0.5f + 0.5f * this@SkinRenderer.style.highlight, fade)),
        )
        canvas.restore()

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f + 2f * this@SkinRenderer.style.bevel
            shader = LinearGradient(
                -100f,
                -100f,
                100f,
                100f,
                intArrayOf(
                    faded(ColorMath.mix(palette.accent, 0xFFFFFFFF.toInt(), 0.25f), 1f, fade),
                    faded(palette.accent, 1f, fade),
                ),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(shapePath, ringPaint)
        drawEmblem(canvas, fade, skipCrow = true)
    }

    private fun drawEmblem(canvas: Canvas, fade: Float, skipCrow: Boolean = false) {
        val kind = this@SkinRenderer.style.emblem
        if (kind == EmblemKind.NONE) return
        if (skipCrow && kind == EmblemKind.CROW) return
        val size = 4f + 20f * this@SkinRenderer.style.emblemSize
        val color = faded(this@SkinRenderer.style.emblemColor, 1f, fade)
        when (kind) {
            EmblemKind.DOT -> canvas.drawCircle(0f, 0f, size, fillPaint(color))
            EmblemKind.RING -> canvas.drawCircle(0f, 0f, size * 0.78f, strokePaint(color, size * 0.32f))
            EmblemKind.CROW -> drawCrowEmblem(canvas, size, color)
            EmblemKind.CUSTOM_IMAGE -> {
                val bitmap = customBitmap
                if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
                    drawCustomEmblem(canvas, bitmap, size * 1.4f, fade)
                } else {
                    canvas.drawCircle(0f, 0f, size, fillPaint(color))
                }
            }

            EmblemKind.NONE -> Unit
        }
    }

    private fun drawCrowEmblem(canvas: Canvas, radius: Float, color: Int) {
        val points = listOf(
            230f to 160f, 220f to 141f, 196f to 126f, 172f to 118f, 154f to 103f,
            130f to 99f, 108f to 110f, 93f to 133f, 86f to 164f, 80f to 208f,
            101f to 193f, 99f to 222f, 119f to 200f, 126f to 224f, 141f to 196f,
            152f to 180f, 163f to 165f, 192f to 159f, 220f to 155f,
        )
        val scale = radius / 72f
        val path = Path()
        for ((index, point) in points.withIndex()) {
            val x = (point.first - 150f) * scale
            val y = (point.second - 150f) * scale
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, fillPaint(color))
    }

    private fun drawCustomEmblem(canvas: Canvas, bitmap: Bitmap, radius: Float, fade: Float) {
        canvas.save()
        val clip = Path()
        clip.addCircle(0f, 0f, radius, Path.Direction.CW)
        canvas.clipPath(clip)
        val scale = maxOf((2f * radius) / bitmap.width, (2f * radius) / bitmap.height)
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        matrix.postTranslate(
            -bitmap.width * scale / 2f,
            -bitmap.height * scale / 2f,
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (255f * fade).roundToInt().coerceIn(0, 255)
        }
        canvas.drawBitmap(bitmap, matrix, paint)
        canvas.restore()
    }
}
