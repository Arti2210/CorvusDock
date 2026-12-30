package ua.corvus.dock.overlay

import android.animation.Animator
import android.annotation.SuppressLint
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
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
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import ua.corvus.dock.R
import ua.corvus.dock.core.DockGestureRecognizer
import ua.corvus.dock.core.DockMetrics
import ua.corvus.dock.core.DockOpacityConfig
import ua.corvus.dock.core.DockRenderState
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.core.LegacyDockGestureRecognizer
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.PlatformCompat
import ua.corvus.dock.gesture.GestureClassifier
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.GestureId

@SuppressLint("ViewConstructor")
class DockView(
    context: Context,
    val applyTouchableRegion: Boolean,
    shadowMarginDp: Float = DockMetrics.DEFAULT_MARGIN_DP,
) : View(context) {

    var onGestureEvent: ((GestureEvent) -> Unit)? = null
    var externalHaptics: Boolean = false

    private var renderer: DockRenderer? = null
    private var animationSpeed = 1f
    private var respectRemoveAnimations = false
    private var isDragging = false
    private val renderState = DockRenderState()

    private val defaultRecognizer: DockGestureRecognizer = LegacyDockGestureRecognizer(
        GestureClassifier(ViewConfiguration.get(context).scaledTouchSlop.toFloat()),
    )
    private var recognizer: DockGestureRecognizer = defaultRecognizer
    private var shadowMarginPx = shadowMarginDp * resources.displayMetrics.density
    private var activePointerId = INVALID_POINTER_ID
    private var gestureTouchableBounds: Rect? = null

    private var centerX = 0f
    private var centerY = 0f
    private var circleRadius = 0f
    private var unitScale = 0f
    private var crescentRotation = 0f

    private var idleAlpha = IDLE_ALPHA
    private var activeAlpha = ACTIVE_ALPHA
    private var fadeDelayMs = FADE_DELAY_MS
    private var alphaValue = idleAlpha
    private var scaleValue = 1f
    private var isPressed = false

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF3B4A8C.toInt()
    }
    private val crescentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val barbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF6B7BD0.toInt()
    }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF07080C.toInt()
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFE9EAF2.toInt()
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xFFAEB8E8.toInt()
    }

    private val shadowCenter = FloatArray(2)
    private val crescentOval = RectF()
    private val highlightOval = RectF()
    private val barbsPath = Path()

    private var scaleAnimator: ValueAnimator? = null
    private var fadeAnimator: ValueAnimator? = null

    private val tickRunnable = Runnable {
        if (!isAttachedToWindow) return@Runnable
        val events = recognizer.advance(SystemClock.uptimeMillis())
        if (events.isNotEmpty()) {
            processEvents(events, hapticOnHold = true)
        }
        scheduleNextTick()
    }

    private val fadeRunnable = Runnable {
        if (activePointerId == INVALID_POINTER_ID && isAttachedToWindow && windowVisibility == VISIBLE) {
            startFadeToIdle()
        }
    }

    init {
        contentDescription = context.getString(R.string.dock_content_description)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateGeometry(w, h)
    }

    fun setGestureRecognizer(newRecognizer: DockGestureRecognizer?) {
        val target = newRecognizer ?: defaultRecognizer
        if (target === recognizer) return
        cancelAllPending()
        recognizer = target
    }

    fun setShadowMarginDp(marginDp: Float) {
        if (!marginDp.isFinite() || marginDp < 0f) return
        val newMarginPx = marginDp * resources.displayMetrics.density
        if (newMarginPx == shadowMarginPx) return
        shadowMarginPx = newMarginPx
        if (width > 0 && height > 0) {
            updateGeometry(width, height)
        }
    }

    private fun updateGeometry(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return

        centerX = w / 2f
        centerY = h / 2f
        circleRadius = min(w.toFloat(), h.toFloat()) / 2f - shadowMarginPx
        updateTouchableRegion()
        if (circleRadius <= 0f) return
        unitScale = circleRadius / 100f

        shadowCenter[0] = centerX
        shadowCenter[1] = centerY + 12f * unitScale
        shadowPaint.shader = RadialGradient(
            shadowCenter[0],
            shadowCenter[1],
            128f * unitScale,
            intArrayOf(Color.argb(140, 0, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0.72f, 1f),
            Shader.TileMode.CLAMP,
        )

        bodyPaint.shader = RadialGradient(
            centerX - 24f * unitScale,
            centerY - 36f * unitScale,
            150f * unitScale,
            intArrayOf(0xFF232838.toInt(), 0xFF0E1016.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )

        ringPaint.strokeWidth = 3f * unitScale

        crescentPaint.strokeWidth = 13f * unitScale
        crescentPaint.shader = LinearGradient(
            centerX - circleRadius,
            centerY - circleRadius,
            centerX + circleRadius,
            centerY + circleRadius,
            intArrayOf(0xFF5B74E0.toInt(), 0xFF8A5FC4.toInt(), 0x008A5FC4),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        val crescentRadius = 93f * unitScale
        crescentOval.set(
            centerX - crescentRadius,
            centerY - crescentRadius,
            centerX + crescentRadius,
            centerY + crescentRadius,
        )

        barbPaint.strokeWidth = 2f * unitScale
        barbsPath.reset()
        for (i in 0 until BARB_COUNT) {
            val angle = Math.toRadians(150.0 + i * 10.5)
            val angleEnd = angle + 0.17
            val startX = centerX + 84f * unitScale * cos(angle).toFloat()
            val startY = centerY + 84f * unitScale * sin(angle).toFloat()
            val endX = centerX + 66f * unitScale * cos(angleEnd).toFloat()
            val endY = centerY + 66f * unitScale * sin(angleEnd).toFloat()
            barbsPath.moveTo(startX, startY)
            barbsPath.lineTo(endX, endY)
        }

        highlightPaint.strokeWidth = 5f * unitScale
        val highlightRadius = 78f * unitScale
        highlightOval.set(
            centerX - highlightRadius,
            centerY - highlightRadius,
            centerX + highlightRadius,
            centerY + highlightRadius,
        )

        notifyRendererSize()
    }

    fun setAnimationTuning(speed: Float, respectSystem: Boolean) {
        animationSpeed = if (speed.isFinite() && speed > 0f) speed else 1f
        respectRemoveAnimations = respectSystem
    }

    fun setOpacityConfig(idle: Float, active: Float, delayMs: Long) {
        if (!idle.isFinite() || !active.isFinite()) return
        idleAlpha = idle.coerceIn(0f, 1f)
        activeAlpha = active.coerceIn(0f, 1f)
        fadeDelayMs = delayMs.coerceAtLeast(0L)
        if (activePointerId == INVALID_POINTER_ID) {
            fadeAnimator?.cancel()
            fadeAnimator = null
            alphaValue = idleAlpha
            invalidate()
        }
        if (isAttachedToWindow && activePointerId == INVALID_POINTER_ID) {
            scheduleFade()
        }
    }

    private fun animationsAllowed(): Boolean {
        return !(respectRemoveAnimations && !ValueAnimator.areAnimatorsEnabled())
    }

    private fun scaledDuration(baseMs: Long): Long {
        return (baseMs / animationSpeed).toLong().coerceAtLeast(1L)
    }

    fun updatePresentation(renderer: DockRenderer?) {
        this.renderer = renderer
        notifyRendererSize()
        updateTouchableRegion()
        invalidate()
    }

    private fun notifyRendererSize() {
        if (width <= 0 || height <= 0 || circleRadius <= 0f) return
        val active = renderer ?: return
        try {
            active.onSizeChanged(
                width = width,
                height = height,
                density = resources.displayMetrics.density,
                radius = circleRadius,
            )
        } catch (throwable: Throwable) {
            LocalLog.error(active.ownerId, "renderer.onSizeChanged", throwable)
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (circleRadius <= 0f) return

        val state = renderState
        state.centerX = centerX
        state.centerY = centerY
        state.radius = circleRadius
        state.unitScale = unitScale
        state.alpha = alphaValue
        state.scale = scaleValue
        state.crescentRotation = crescentRotation
        state.pressed = isPressed
        state.dragging = isDragging
        val activeRenderer = renderer
        if (activeRenderer != null) {
            val saveCount = canvas.save()
            val handled = try {
                activeRenderer.draw(canvas, state)
            } catch (throwable: Throwable) {
                LocalLog.error(activeRenderer.ownerId, "renderer.draw", throwable)
                false
            } finally {
                canvas.restoreToCount(saveCount)
            }
            if (handled) return
        }

        shadowPaint.alpha = (255f * alphaValue).roundToInt()
        bodyPaint.alpha = (255f * alphaValue).roundToInt()
        ringPaint.alpha = (89f * alphaValue).roundToInt()
        crescentPaint.alpha = (255f * alphaValue).roundToInt()
        barbPaint.alpha = (71f * alphaValue).roundToInt()
        centerPaint.alpha = (255f * alphaValue).roundToInt()
        dotPaint.alpha = (255f * alphaValue).roundToInt()
        highlightPaint.alpha = (115f * alphaValue).roundToInt()

        canvas.save()
        canvas.scale(scaleValue, scaleValue, centerX, centerY)

        canvas.drawCircle(shadowCenter[0], shadowCenter[1], 128f * unitScale, shadowPaint)
        canvas.drawCircle(centerX, centerY, circleRadius, bodyPaint)
        canvas.drawCircle(centerX, centerY, 95f * unitScale, ringPaint)

        canvas.save()
        canvas.rotate(crescentRotation, centerX, centerY)
        canvas.drawArc(crescentOval, 140f, 190f, false, crescentPaint)
        canvas.drawPath(barbsPath, barbPaint)
        canvas.restore()

        canvas.drawCircle(centerX, centerY, 46f * unitScale, centerPaint)
        canvas.drawCircle(centerX, centerY, 14f * unitScale, dotPaint)
        canvas.drawArc(highlightOval, 205f, 50f, false, highlightPaint)

        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (
            PlatformCompat.requiresShapeHitTest(applyTouchableRegion, Build.VERSION.SDK_INT) &&
            event.actionMasked == MotionEvent.ACTION_DOWN &&
            !isInsideDockShape(event.x, event.y)
        ) {
            return false
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelIdleAnimations()
                removeCallbacks(tickRunnable)
                val index = event.actionIndex
                activePointerId = event.getPointerId(index)
                updateCrescentDirection(event.getX(index), event.getY(index))
                processEvents(
                    recognizer.onDown(
                        activePointerId,
                        event.getRawX(index),
                        event.getRawY(index),
                        event.eventTime,
                    ),
                    hapticOnHold = true,
                )
                isPressed = true
                isDragging = false
                alphaValue = activeAlpha
                scaleValue = 0.92f
                invalidate()
                scheduleNextTick()
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                processEvents(
                    recognizer.onDown(
                        pointerId,
                        event.getRawX(index),
                        event.getRawY(index),
                        event.eventTime,
                    ),
                    hapticOnHold = true,
                )
                scheduleNextTick()
            }

            MotionEvent.ACTION_MOVE -> {
                if (activePointerId == INVALID_POINTER_ID) return true
                val index = event.findPointerIndex(activePointerId)
                if (index >= 0) {
                    updateCrescentDirection(event.getX(index), event.getY(index))
                    processEvents(
                        recognizer.onMove(
                            activePointerId,
                            event.getRawX(index),
                            event.getRawY(index),
                            event.eventTime,
                        ),
                        hapticOnHold = true,
                    )
                    scheduleNextTick()
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                val events = recognizer.onUp(pointerId, event.eventTime)
                processEvents(events, hapticOnHold = true)
                if (pointerId == activePointerId && event.pointerCount <= 1) {
                    finishTouch()
                }
                scheduleNextTick()
            }

            MotionEvent.ACTION_UP -> {
                val index = event.actionIndex
                val pointerId = event.getPointerId(index)
                val events = recognizer.onUp(pointerId, event.eventTime)
                processEvents(events, hapticOnHold = true)
                finishTouch()
                scheduleNextTick()
            }

            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(tickRunnable)
                processEvents(recognizer.cancel(), hapticOnHold = true)
                finishTouch()
                scheduleNextTick()
            }
        }
        return true
    }

    private fun scheduleNextTick() {
        removeCallbacks(tickRunnable)
        val deadline = recognizer.nextDeadlineMs() ?: return
        val delay = (deadline - SystemClock.uptimeMillis()).coerceAtLeast(0L)
        postDelayed(tickRunnable, delay)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateTouchableRegion()
    }

    override fun onDetachedFromWindow() {
        clearGestureExclusion()
        super.onDetachedFromWindow()
        cancelAllPending()
    }

    fun cancelGesture() {
        cancelAllPending()
    }

    private fun updateTouchableRegion() {
        if (!applyTouchableRegion) return
        if (width <= 0 || height <= 0) {
            gestureTouchableBounds = null
            clearGestureExclusion()
            return
        }
        val radius = min(width.toFloat(), height.toFloat()) / 2f - shadowMarginPx
        val active = renderer
        val customRegion = try {
            active?.touchableRegion(width, height, radius)
        } catch (throwable: Throwable) {
            LocalLog.error(active?.ownerId ?: "dock", "renderer.touchableRegion", throwable)
            null
        }
        val region = customRegion ?: Region().apply {
            for (band in CircleTouchRegion.bands(width, height, radius)) {
                union(Rect(band.left, band.top, band.right, band.bottom))
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            rootSurfaceControl?.setTouchableRegion(region)
        }
        gestureTouchableBounds = if (region.isEmpty) null else Rect(region.bounds)
        applyGestureExclusion()
    }

    fun clearTouchableRegion() {
        if (!applyTouchableRegion) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            rootSurfaceControl?.setTouchableRegion(Region())
        }
        gestureTouchableBounds = null
        clearGestureExclusion()
    }

    private fun applyGestureExclusion() {
        if (!applyTouchableRegion) return
        if (!isAttachedToWindow) return
        val visible = windowVisibility == VISIBLE && isShown
        val bounds = if (visible) gestureTouchableBounds else null
        val rects = GestureExclusionMath.rects(
            viewWidth = width,
            viewHeight = height,
            density = resources.displayMetrics.density,
            touchable = bounds?.let {
                ExclusionRect(it.left, it.top, it.right, it.bottom)
            },
            visible = visible,
        )
        try {
            setSystemGestureExclusionRects(
                rects.map { Rect(it.left, it.top, it.right, it.bottom) },
            )
        } catch (throwable: Throwable) {
            LocalLog.error("dock", "setSystemGestureExclusionRects", throwable)
        }
    }

    private fun clearGestureExclusion() {
        if (!applyTouchableRegion) return
        try {
            setSystemGestureExclusionRects(emptyList())
        } catch (throwable: Throwable) {
            LocalLog.error("dock", "setSystemGestureExclusionRects", throwable)
        }
    }

    private fun isInsideDockShape(x: Float, y: Float): Boolean {
        if (circleRadius <= 0f) return false
        val active = renderer
        if (active != null) {
            val result = try {
                active.hitTest(x, y, centerX, centerY, circleRadius)
            } catch (throwable: Throwable) {
                LocalLog.error(active.ownerId, "renderer.hitTest", throwable)
                null
            }
            if (result != null) return result
        }
        return isInsideCircle(x, y)
    }

    private fun isInsideCircle(x: Float, y: Float): Boolean {
        if (circleRadius <= 0f) return false
        val dx = x - centerX
        val dy = y - centerY
        return dx * dx + dy * dy <= circleRadius * circleRadius
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) {
            cancelAllPending()
        }
        applyGestureExclusion()
    }

    private fun processEvents(events: List<GestureEvent>, hapticOnHold: Boolean) {
        for (event in events) {
            when (event) {
                GestureEvent.HoldStarted -> {
                    removeCallbacks(tickRunnable)
                    if (hapticOnHold && !externalHaptics) {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                    if (isPressed) {
                        scaleValue = 0.92f
                        invalidate()
                    }
                }

                GestureEvent.DragStart -> {
                    removeCallbacks(tickRunnable)
                    isDragging = true
                    scaleValue = 1.06f
                    alphaValue = activeAlpha
                    invalidate()
                }

                GestureEvent.DragEnd -> {
                    isDragging = false
                    invalidate()
                }

                GestureEvent.Tap -> performClick()

                is GestureEvent.Recognized -> {
                    if (event.gesture == GestureId.TAP) performClick()
                }

                GestureEvent.HoldRelease, is GestureEvent.HoldSwipe, is GestureEvent.DragBy -> Unit
            }
            onGestureEvent?.invoke(event)
        }
    }

    private fun updateCrescentDirection(x: Float, y: Float) {
        if (centerX <= 0f || centerY <= 0f) return
        val angle = Math.toDegrees(atan2((y - centerY).toDouble(), (x - centerX).toDouble())).toFloat()
        val rotation = angle - BASE_ARC_CENTER_DEG
        if (rotation != crescentRotation) {
            crescentRotation = rotation
            invalidate()
        }
    }

    private fun finishTouch() {
        activePointerId = INVALID_POINTER_ID
        isPressed = false
        isDragging = false
        startScaleReturn()
        scheduleFade()
    }

    private fun startScaleReturn() {
        scaleAnimator?.cancel()
        scaleAnimator = null
        val from = scaleValue
        if (from == 1f) return
        if (!animationsAllowed()) {
            scaleValue = 1f
            invalidate()
            return
        }
        scaleAnimator = ValueAnimator.ofFloat(from, 1f).apply {
            duration = scaledDuration(SCALE_RETURN_MS)
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animation ->
                scaleValue = animation.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    scaleAnimator = null
                }
            })
            start()
        }
    }

    private fun scheduleFade() {
        removeCallbacks(fadeRunnable)
        postDelayed(fadeRunnable, fadeDelayMs)
    }

    private fun startFadeToIdle() {
        fadeAnimator?.cancel()
        fadeAnimator = null
        val fromAlpha = alphaValue
        val fromScale = scaleValue
        if (fromAlpha == idleAlpha && fromScale == 1f) {
            invalidate()
            return
        }
        if (!animationsAllowed()) {
            alphaValue = idleAlpha
            scaleValue = 1f
            invalidate()
            return
        }
        fadeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = scaledDuration(FADE_MS)
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedValue as Float
                alphaValue = fromAlpha + (idleAlpha - fromAlpha) * fraction
                scaleValue = fromScale + (1f - fromScale) * fraction
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    alphaValue = idleAlpha
                    scaleValue = 1f
                    fadeAnimator = null
                    invalidate()
                }
            })
            start()
        }
    }

    private fun cancelIdleAnimations() {
        removeCallbacks(fadeRunnable)
        scaleAnimator?.cancel()
        scaleAnimator = null
        fadeAnimator?.cancel()
        fadeAnimator = null
    }

    private fun cancelAllPending() {
        removeCallbacks(tickRunnable)
        removeCallbacks(fadeRunnable)
        scaleAnimator?.cancel()
        scaleAnimator = null
        fadeAnimator?.cancel()
        fadeAnimator = null
        val canceledEvents = recognizer.cancel()
        if (canceledEvents.isNotEmpty()) {
            processEvents(canceledEvents, hapticOnHold = false)
        }
        activePointerId = INVALID_POINTER_ID
        isPressed = false
        isDragging = false
        alphaValue = idleAlpha
        scaleValue = 1f
        invalidate()
    }

    private companion object {
        const val INVALID_POINTER_ID = -1
        const val IDLE_ALPHA = DockOpacityConfig.DEFAULT_IDLE_OPACITY
        const val ACTIVE_ALPHA = DockOpacityConfig.DEFAULT_ACTIVE_OPACITY
        const val FADE_DELAY_MS = DockOpacityConfig.DEFAULT_FADE_DELAY_MS
        const val FADE_MS = 420L
        const val SCALE_RETURN_MS = 160L
        const val BASE_ARC_CENTER_DEG = 235f
        const val BARB_COUNT = 17
    }
}
