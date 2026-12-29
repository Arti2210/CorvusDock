package ua.corvus.dock.overlay

import android.animation.Animator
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
import android.util.AttributeSet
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
import ua.corvus.dock.gesture.GestureClassifier
import ua.corvus.dock.gesture.GestureEvent

class DockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    var onGestureEvent: ((GestureEvent) -> Unit)? = null

    private val classifier = GestureClassifier(ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val shadowMarginPx = SHADOW_MARGIN_DP * resources.displayMetrics.density
    private var activePointerId = INVALID_POINTER_ID

    private var centerX = 0f
    private var centerY = 0f
    private var circleRadius = 0f
    private var unitScale = 0f
    private var crescentRotation = 0f

    private var alphaValue = IDLE_ALPHA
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

    private val holdRunnable = Runnable {
        if (activePointerId == INVALID_POINTER_ID) return@Runnable
        val events = classifier.onHoldTimeout()
        if (events.isNotEmpty()) {
            processEvents(events, hapticOnHold = true)
        }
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
    }

    override fun onDraw(canvas: Canvas) {
        if (circleRadius <= 0f) return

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
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cancelIdleAnimations()
                removeCallbacks(holdRunnable)
                val index = event.actionIndex
                activePointerId = event.getPointerId(index)
                updateCrescentDirection(event.getX(index), event.getY(index))
                processEvents(
                    classifier.onDown(event.getRawX(index), event.getRawY(index), event.eventTime),
                    hapticOnHold = true,
                )
                isPressed = true
                alphaValue = 1f
                scaleValue = 0.92f
                invalidate()
                postDelayed(holdRunnable, classifier.holdMs)
            }

            MotionEvent.ACTION_MOVE -> {
                if (activePointerId == INVALID_POINTER_ID) return true
                val index = event.findPointerIndex(activePointerId)
                if (index >= 0) {
                    updateCrescentDirection(event.getX(index), event.getY(index))
                    processEvents(
                        classifier.onMove(
                            event.getRawX(index),
                            event.getRawY(index),
                            event.eventTime,
                        ),
                        hapticOnHold = true,
                    )
                }
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                if (event.getPointerId(index) == activePointerId) {
                    removeCallbacks(holdRunnable)
                    val events = classifier.onUp(event.eventTime)
                    processEvents(events, hapticOnHold = true)
                    if (events.contains(GestureEvent.Back)) performClick()
                    finishTouch()
                }
            }

            MotionEvent.ACTION_UP -> {
                if (activePointerId != INVALID_POINTER_ID) {
                    removeCallbacks(holdRunnable)
                    val events = classifier.onUp(event.eventTime)
                    processEvents(events, hapticOnHold = true)
                    if (events.contains(GestureEvent.Back)) performClick()
                    finishTouch()
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(holdRunnable)
                processEvents(classifier.onCancel(), hapticOnHold = true)
                if (activePointerId != INVALID_POINTER_ID) {
                    finishTouch()
                }
            }
        }
        return true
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
        super.onDetachedFromWindow()
        cancelAllPending()
    }

    fun cancelGesture() {
        cancelAllPending()
    }

    private fun updateTouchableRegion() {
        if (width <= 0 || height <= 0) return
        val radius = min(width.toFloat(), height.toFloat()) / 2f - shadowMarginPx
        val region = Region()
        for (band in CircleTouchRegion.bands(width, height, radius)) {
            region.union(Rect(band.left, band.top, band.right, band.bottom))
        }
        rootSurfaceControl?.setTouchableRegion(region)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) {
            cancelAllPending()
        }
    }

    private fun processEvents(events: List<GestureEvent>, hapticOnHold: Boolean) {
        for (event in events) {
            when (event) {
                GestureEvent.HoldStarted -> {
                    removeCallbacks(holdRunnable)
                    if (hapticOnHold) {
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                    if (isPressed) {
                        scaleValue = 0.92f
                        invalidate()
                    }
                }

                GestureEvent.DragStart -> {
                    removeCallbacks(holdRunnable)
                    scaleValue = 1.06f
                    alphaValue = 1f
                    invalidate()
                }

                GestureEvent.Back, GestureEvent.Home, GestureEvent.Recents, GestureEvent.DragEnd, is GestureEvent.DragBy -> Unit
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
        startScaleReturn()
        scheduleFade()
    }

    private fun startScaleReturn() {
        scaleAnimator?.cancel()
        scaleAnimator = null
        val from = scaleValue
        if (from == 1f) return
        scaleAnimator = ValueAnimator.ofFloat(from, 1f).apply {
            duration = SCALE_RETURN_MS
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
        postDelayed(fadeRunnable, FADE_DELAY_MS)
    }

    private fun startFadeToIdle() {
        fadeAnimator?.cancel()
        fadeAnimator = null
        val fromAlpha = alphaValue
        val fromScale = scaleValue
        if (fromAlpha == IDLE_ALPHA && fromScale == 1f) {
            invalidate()
            return
        }
        fadeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = FADE_MS
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedValue as Float
                alphaValue = fromAlpha + (IDLE_ALPHA - fromAlpha) * fraction
                scaleValue = fromScale + (1f - fromScale) * fraction
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    alphaValue = IDLE_ALPHA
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
        removeCallbacks(holdRunnable)
        removeCallbacks(fadeRunnable)
        scaleAnimator?.cancel()
        scaleAnimator = null
        fadeAnimator?.cancel()
        fadeAnimator = null
        classifier.reset()
        activePointerId = INVALID_POINTER_ID
        isPressed = false
        alphaValue = IDLE_ALPHA
        scaleValue = 1f
        invalidate()
    }

    private companion object {
        const val INVALID_POINTER_ID = -1
        const val SHADOW_MARGIN_DP = 6f
        const val IDLE_ALPHA = 0.55f
        const val FADE_DELAY_MS = 2000L
        const val FADE_MS = 420L
        const val SCALE_RETURN_MS = 160L
        const val BASE_ARC_CENTER_DEG = 235f
        const val BARB_COUNT = 17
    }
}
