package ua.corvus.dock.feature.position

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ua.corvus.dock.core.DockLayoutState
import ua.corvus.dock.core.DockOpacityConfig
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.overlay.Pos
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository
import ua.corvus.dock.settings.PositionSettings

class PositionBehaviorController {
    private var host: DockServiceHost? = null
    private var scope: CoroutineScope? = null
    private var behavior = PositionBehaviorSettings()
    private var hadBehavior = false
    private var visibility = VisibilityState.VISIBLE
    private var reasons: Set<VisibilityReason> = emptySet()
    private var basePosition: Pos? = null
    private var dragging = false
    private var dragOrigin = Pos(0, 0)
    private var dragCurrent = Pos(0, 0)
    private var active = false
    private var springRunning = false
    private var springTarget: Pos? = null
    private var springVx = 0f
    private var springVy = 0f
    private var burnOffsetDpX = 0f
    private var burnOffsetDpY = 0f
    private var idleStartMs = 0L
    private var hideTarget: HideTargetOverlay? = null
    private var receiver: BroadcastReceiver? = null

    fun onServiceConnected(host: DockServiceHost) {
        this.host = host
        val context = host.service.applicationContext
        val job = SupervisorJob()
        val newScope = CoroutineScope(job + Dispatchers.Main.immediate)
        scope = newScope
        registerCommandReceiver(host, context)
        val repo = PositionBehaviorRepository.get(context)
        newScope.launch {
            repo.settings.collect { next ->
                if (this@PositionBehaviorController.host !== host) return@collect
                onBehaviorChanged(host, next)
            }
        }
        val state = host.layoutState()
        visibility = VisibilityState.VISIBLE
        reasons = emptySet()
        basePosition = computeBasePosition(host, state)
        applyVisual(host, animate = false)
        host.setDockOpacityConfig(opacityConfig())
        resetIdleTimers(host, schedule = true)
    }

    fun onServiceDestroyed(host: DockServiceHost) {
        if (this.host !== host) return
        cancelAll(host)
        dismissHideTarget()
        unregisterCommandReceiver(host)
        scope?.cancel()
        scope = null
        this.host = null
        hadBehavior = false
        basePosition = null
        visibility = VisibilityState.VISIBLE
        reasons = emptySet()
        dragging = false
        active = false
    }

    fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) {
        if (this.host !== host) return
        val state = host.layoutState()
        if (!dragging) {
            basePosition = computeBasePosition(host, state, settings)
            applyVisual(host, animate = true)
        }
        host.setDockOpacityConfig(opacityConfig())
        resetIdleTimers(host, schedule = true)
    }

    fun onConfigurationChanged(host: DockServiceHost) {
        if (this.host !== host) return
        cancelSpring(host)
        if (dragging) finishDragWithoutSave(host)
        active = false
        val state = host.layoutState()
        basePosition = computeBasePosition(host, state)
        applyVisual(host, animate = false)
        host.setDockOpacityConfig(opacityConfig())
        resetIdleTimers(host, schedule = true)
    }

    fun onKeyboardChanged(host: DockServiceHost, keyboardTopPx: Int) {
        if (this.host !== host) return
        if (dragging) {
            if (keyboardTopPx > 0) {
                cancelIdleHalfHide(host)
            } else {
                resetIdleTimers(host, schedule = true)
            }
            return
        }
        applyVisual(host, animate = true)
        if (keyboardTopPx > 0) {
            cancelIdleHalfHide(host)
        } else {
            resetIdleTimers(host, schedule = true)
        }
    }

    fun onVisibilityChanged(
        host: DockServiceHost,
        state: VisibilityState,
        reasons: Set<VisibilityReason>,
    ) {
        if (this.host !== host) return
        this.visibility = state
        this.reasons = reasons
        if (state == VisibilityState.HIDDEN) {
            cancelAll(host)
            dismissHideTarget()
            dragging = false
            active = false
            burnOffsetDpX = 0f
            burnOffsetDpY = 0f
            if (VisibilityReason.IDLE_HALF_HIDE in reasons) {
                host.setVisibilityReason(VisibilityReason.IDLE_HALF_HIDE, false)
            }
            if (reasons.any { it.state == VisibilityState.HIDDEN }) {
                cancelIdleTimers(host)
            }
            return
        }
        if (VisibilityReason.IDLE_HALF_HIDE in reasons) {
            cancelIdleTimers(host)
        } else {
            resetIdleTimers(host, schedule = true)
        }
        val layout = host.layoutState()
        basePosition = computeBasePosition(host, layout)
        applyVisual(host, animate = true)
    }

    fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
        if (this.host !== host) return false
        val state = host.layoutState()
        if (visibility == VisibilityState.HIDDEN) {
            return when (event) {
                GestureEvent.DragStart, is GestureEvent.DragBy, GestureEvent.DragEnd -> true
                else -> false
            }
        }
        return when (event) {
            GestureEvent.Tap -> {
                wakeFromHalfHide(host)
                resetBurn(host, animate = false)
                resetIdleTimers(host, schedule = true)
                false
            }

            GestureEvent.HoldStarted -> {
                wakeFromHalfHide(host)
                active = true
                resetBurn(host, animate = false)
                cancelIdleTimers(host)
                false
            }

            GestureEvent.HoldRelease -> {
                active = false
                resetIdleTimers(host, schedule = true)
                false
            }

            is GestureEvent.HoldSwipe -> {
                wakeFromHalfHide(host)
                resetBurn(host, animate = false)
                active = false
                resetIdleTimers(host, schedule = true)
                false
            }

            is GestureEvent.Recognized -> {
                wakeFromHalfHide(host)
                active = false
                resetBurn(host, animate = false)
                resetIdleTimers(host, schedule = true)
                false
            }

            GestureEvent.DragStart -> startDrag(host, state)
            is GestureEvent.DragBy -> dragBy(host, state, event)
            GestureEvent.DragEnd -> endDrag(host, state)
        }
    }

    private fun startDrag(host: DockServiceHost, state: DockLayoutState): Boolean {
        if (behavior.positionLocked) {
            cancelSpring(host)
            wakeFromHalfHide(host)
            return true
        }
        active = true
        dragging = true
        cancelIdleTimers(host)
        resetBurn(host, animate = false)
        cancelSpring(host)
        wakeFromHalfHide(host)
        val origin = visualBasePosition(host, state)
        basePosition = origin
        dragOrigin = origin
        dragCurrent = origin
        if (origin != state.position) {
            host.setDockPosition(origin)
        }
        if (behavior.dragHideEnabled) {
            val overlay = HideTargetOverlay(host.service)
            if (overlay.show(host)) {
                hideTarget = overlay
            }
        }
        return true
    }

    private fun dragBy(
        host: DockServiceHost,
        state: DockLayoutState,
        event: GestureEvent.DragBy,
    ): Boolean {
        if (!dragging) return true
        if (behavior.positionLocked) return true
        val viewport = viewport(state)
        val windowPx = state.windowSizePx
        if (windowPx <= 0 || state.displayWidth <= 0 || state.displayHeight <= 0) return true
        val insetPx = dpToPx(state, behavior.edgeInsetDp)
        val next = PositionGeometry.applyDrag(
            start = dragOrigin,
            dx = event.dx,
            dy = event.dy,
            viewport = viewport,
            windowW = windowPx,
            windowH = windowPx,
            edgeInsetPx = insetPx,
            positionLocked = false,
        )
        dragCurrent = next
        host.setDockPosition(next)
        val overlay = hideTarget
        if (overlay != null) {
            overlay.setHighlighted(
                PositionGeometry.isOverHideTarget(
                    next,
                    viewport,
                    windowPx,
                    windowPx,
                    insetPx,
                ),
            )
        }
        return true
    }

    private fun endDrag(host: DockServiceHost, state: DockLayoutState): Boolean {
        if (!dragging) return true
        val current = state.position
        val viewport = viewport(state)
        val windowPx = state.windowSizePx
        val insetPx = dpToPx(state, behavior.edgeInsetDp)
        val wasOverTarget = behavior.dragHideEnabled &&
            windowPx > 0 &&
            PositionGeometry.isOverHideTarget(current, viewport, windowPx, windowPx, insetPx)
        dragging = false
        active = false
        dismissHideTarget()
        if (windowPx <= 0 || state.displayWidth <= 0 || state.displayHeight <= 0) {
            basePosition = computeBasePosition(host, state)
            resetIdleTimers(host, schedule = true)
            return true
        }
        if (wasOverTarget) {
            persistPosition(host, state, current, viewport, windowPx, insetPx)
            cancelIdleTimers(host)
            host.setVisibilityReason(VisibilityReason.USER_DISABLED, true)
            return true
        }
        val saved = persistPosition(host, state, current, viewport, windowPx, insetPx)
        basePosition = saved
        applyVisual(host, animate = true)
        resetIdleTimers(host, schedule = true)
        return true
    }

    private fun finishDragWithoutSave(host: DockServiceHost) {
        dragging = false
        active = false
        dismissHideTarget()
        cancelSpring(host)
    }

    private fun persistPosition(
        host: DockServiceHost,
        state: DockLayoutState,
        current: Pos,
        viewport: PositionViewport,
        windowPx: Int,
        insetPx: Int,
    ): Pos {
        val currentLandscape = state.landscape
        if (behavior.snapMode == SnapMode.FREE) {
            val free = PositionGeometry.freeFraction(current, viewport, windowPx, windowPx, insetPx)
            val updated = behavior.withFreeFor(currentLandscape, free)
            updateBehavior(host, updated)
            val anchor = DockAnchor(DockEdge.FREE, 0f)
            saveAnchor(host, currentLandscape, anchor)
            return PositionGeometry.freePosition(
                free,
                viewport,
                windowPx,
                windowPx,
                insetPx,
            )
        }
        val snap = PositionGeometry.snap(
            current,
            viewport,
            windowPx,
            windowPx,
            insetPx,
            behavior.snapMode,
        )
        saveAnchor(host, currentLandscape, snap.anchor)
        return snap.position
    }

    private fun onBehaviorChanged(host: DockServiceHost, nextRaw: PositionBehaviorSettings) {
        val previous = behavior
        val next = nextRaw.normalized()
        behavior = next
        val first = !hadBehavior
        hadBehavior = true
        host.setDockOpacityConfig(opacityConfig())
        if (!next.halfHideEnabled && VisibilityReason.IDLE_HALF_HIDE in reasons) {
            host.setVisibilityReason(VisibilityReason.IDLE_HALF_HIDE, false)
        }
        if (first) {
            basePosition = computeBasePosition(host, host.layoutState())
            applyVisual(host, animate = false)
            resetIdleTimers(host, schedule = true)
            return
        }
        val state = host.layoutState()
        val viewport = viewport(state)
        val windowPx = state.windowSizePx
        val insetPx = dpToPx(state, next.edgeInsetDp)
        if (
            next.snapMode != previous.snapMode &&
            !dragging &&
            windowPx > 0 &&
            state.displayWidth > 0 &&
            state.displayHeight > 0
        ) {
            if (next.snapMode == SnapMode.FREE) {
                val freePos = PositionGeometry.freeFraction(
                    state.position,
                    viewport,
                    windowPx,
                    windowPx,
                    insetPx,
                )
                val updated = next.withFreeFor(state.landscape, freePos)
                updateBehavior(host, updated)
                saveAnchor(host, state.landscape, DockAnchor(DockEdge.FREE, 0f))
                basePosition = PositionGeometry.freePosition(
                    freePos,
                    viewport,
                    windowPx,
                    windowPx,
                    insetPx,
                )
                applyVisual(host, animate = true)
            } else {
                val snap = PositionGeometry.snap(
                    state.position,
                    viewport,
                    windowPx,
                    windowPx,
                    insetPx,
                    next.snapMode,
                )
                saveAnchor(host, state.landscape, snap.anchor)
                basePosition = snap.position
                applyVisual(host, animate = true)
            }
        } else if (!dragging) {
            basePosition = computeBasePosition(host, state)
            applyVisual(host, animate = true)
        }
        resetIdleTimers(host, schedule = true)
    }

    private fun visualBasePosition(host: DockServiceHost, state: DockLayoutState): Pos {
        val base = basePosition ?: computeBasePosition(host, state)
        val viewport = viewport(state)
        val windowPx = state.windowSizePx
        if (windowPx <= 0 || state.displayWidth <= 0 || state.displayHeight <= 0) {
            return base
        }
        val insetPx = dpToPx(state, behavior.edgeInsetDp)
        val adjusted = PositionGeometry.keyboardAdjustment(
            basePosition = base,
            keyboardTopPx = state.keyboardTopPx,
            viewport = viewport,
            windowW = windowPx,
            windowH = windowPx,
            edgeInsetPx = insetPx,
            avoidKeyboard = behavior.avoidKeyboard,
        )
        return PositionGeometry.clamp(
            adjusted.visualPosition,
            viewport,
            windowPx,
            windowPx,
            insetPx,
        )
    }

    private fun computeBasePosition(
        host: DockServiceHost,
        state: DockLayoutState,
        settings: DockSettings = host.settings,
    ): Pos {
        val viewport = viewport(state)
        val windowPx = state.windowSizePx
        if (windowPx <= 0 || state.displayWidth <= 0 || state.displayHeight <= 0) {
            return state.position
        }
        val insetPx = dpToPx(state, behavior.edgeInsetDp)
        val anchor = anchorForOrientation(settings.position, state.landscape)
        return when {
            behavior.snapMode == SnapMode.FREE -> {
                val free = behavior.freeFor(state.landscape)
                val freePos = PositionGeometry.freePosition(
                    free,
                    viewport,
                    windowPx,
                    windowPx,
                    insetPx,
                )
                PositionGeometry.placeAtAnchor(
                    anchor = DockAnchor(DockEdge.FREE, 0f),
                    viewport = viewport,
                    windowW = windowPx,
                    windowH = windowPx,
                    edgeInsetPx = insetPx,
                    freePosition = freePos,
                )
            }

            anchor.edge == DockEdge.FREE -> {
                PositionGeometry.placeAtAnchor(
                    anchor = DockAnchor(DockEdge.FREE, 0f),
                    viewport = viewport,
                    windowW = windowPx,
                    windowH = windowPx,
                    edgeInsetPx = insetPx,
                    freePosition = PositionGeometry.center(viewport, windowPx, windowPx, insetPx),
                )
            }

            else -> PositionGeometry.placeAtAnchor(
                anchor = anchor,
                viewport = viewport,
                windowW = windowPx,
                windowH = windowPx,
                edgeInsetPx = insetPx,
            )
        }
    }

    private fun targetPosition(host: DockServiceHost, state: DockLayoutState): Pos {
        val base = basePosition ?: computeBasePosition(host, state).also { basePosition = it }
        val windowPx = state.windowSizePx
        if (windowPx <= 0) return base
        val viewport = viewport(state)
        val insetPx = dpToPx(state, behavior.edgeInsetDp)
        val edgeTuck = EdgeTuck.fromWindow(windowPx, state.dockMarginPx)
        val tuckedBase = PositionGeometry.tuckToEdge(
            position = base,
            viewport = viewport,
            windowW = windowPx,
            windowH = windowPx,
            edgeInsetPx = insetPx,
            edgeTuck = edgeTuck,
        )
        if (visibility == VisibilityState.HALF_HIDDEN) {
            val anchor = anchorForOrientation(host.settings.position, state.landscape)
            val edge = when {
                behavior.snapMode == SnapMode.FREE -> DockEdge.FREE
                anchor.edge == DockEdge.FREE -> DockEdge.FREE
                else -> anchor.edge
            }
            val offset = PositionGeometry.halfHideOffset(edge, windowPx, windowPx)
            return Pos(tuckedBase.x + offset.x, tuckedBase.y + offset.y)
        }
        val adjusted = PositionGeometry.keyboardAdjustment(
            basePosition = base,
            keyboardTopPx = state.keyboardTopPx,
            viewport = viewport,
            windowW = windowPx,
            windowH = windowPx,
            edgeInsetPx = insetPx,
            avoidKeyboard = behavior.avoidKeyboard,
        )
        val clamped = PositionGeometry.clamp(
            adjusted.visualPosition,
            viewport,
            windowPx,
            windowPx,
            insetPx,
        )
        val tucked = PositionGeometry.tuckToEdge(
            position = clamped,
            viewport = viewport,
            windowW = windowPx,
            windowH = windowPx,
            edgeInsetPx = insetPx,
            edgeTuck = edgeTuck,
        )
        val burnX = (burnOffsetDpX * state.density).roundToInt()
        val burnY = (burnOffsetDpY * state.density).roundToInt()
        val bounds = PositionGeometry.safeBounds(viewport, windowPx, windowPx, insetPx)
        val withBurnY = (tucked.y + burnY).coerceIn(bounds.minY, bounds.maxY)
        return when {
            clamped.x == bounds.minX && tucked.x < bounds.minX && insetPx == 0 &&
                viewport.insets.left <= 0 ->
                Pos(maxOf(tucked.x + burnX, tucked.x), withBurnY)

            clamped.x == bounds.maxX && tucked.x > bounds.maxX && insetPx == 0 &&
                viewport.insets.right <= 0 ->
                Pos(minOf(tucked.x + burnX, tucked.x), withBurnY)

            else -> PositionGeometry.clamp(
                Pos(tucked.x + burnX, withBurnY),
                viewport,
                windowPx,
                windowPx,
                insetPx,
            )
        }
    }

    private fun applyVisual(host: DockServiceHost, animate: Boolean) {
        val state = host.layoutState()
        if (visibility == VisibilityState.HIDDEN) return
        if (dragging) return
        val target = targetPosition(host, state)
        val systemAnimations = try {
            ValueAnimator.areAnimatorsEnabled()
        } catch (throwable: Throwable) {
            false
        }
        val canAnimate = animate &&
            PositionPolicy.shouldAnimateMotion(state.screenOn, visibility, systemAnimations)
        if (!canAnimate) {
            cancelSpring(host)
            host.setDockPosition(target)
            return
        }
        springTo(host, target)
    }

    private fun springTo(host: DockServiceHost, target: Pos) {
        springTarget = target
        if (springRunning) return
        springRunning = true
        springVx = 0f
        springVy = 0f
        stepSpring(host)
    }

    private fun stepSpring(host: DockServiceHost) {
        if (!springRunning || this.host !== host) return
        if (dragging) {
            cancelSpring(host)
            return
        }
        val state = host.layoutState()
        val target = springTarget ?: run {
            springRunning = false
            return
        }
        val current = state.position
        val next = PositionSpring.step(
            state = SpringPoint(
                x = current.x.toFloat(),
                y = current.y.toFloat(),
                velocityX = springVx,
                velocityY = springVy,
            ),
            targetX = target.x.toFloat(),
            targetY = target.y.toFloat(),
            dtMs = FRAME_MS,
        )
        springVx = next.velocityX
        springVy = next.velocityY
        val settled = PositionSpring.isSettled(
            next,
            target.x.toFloat(),
            target.y.toFloat(),
        )
        if (settled) {
            springRunning = false
            springVx = 0f
            springVy = 0f
            host.setDockPosition(target)
            return
        }
        host.setDockPosition(Pos(next.x.roundToInt(), next.y.roundToInt()))
        host.schedule(TAG_SPRING, FRAME_MS, Runnable { stepSpring(host) })
    }

    private fun cancelSpring(host: DockServiceHost) {
        springRunning = false
        springTarget = null
        springVx = 0f
        springVy = 0f
        host.cancelScheduled(TAG_SPRING)
    }

    private fun resetIdleTimers(host: DockServiceHost, schedule: Boolean) {
        cancelIdleTimers(host)
        if (!schedule) return
        val state = host.layoutState()
        if (!PositionPolicy.shouldRunIdleTimers(state.screenOn, visibility)) return
        if (VisibilityReason.IDLE_HALF_HIDE in reasons) return
        if (dragging || active || state.keyboardTopPx > 0) return
        idleStartMs = SystemClock.elapsedRealtime()
        if (behavior.halfHideEnabled) {
            host.schedule(
                TAG_HALF_HIDE,
                behavior.halfHideDelayMs,
                Runnable { onHalfHideTimer(host) },
            )
        }
        if (behavior.burnInProtection) {
            host.schedule(
                TAG_BURN_IN,
                BURN_IN_INTERVAL_MS,
                Runnable { onBurnInTimer(host) },
            )
        }
    }

    private fun cancelIdleTimers(host: DockServiceHost) {
        host.cancelScheduled(TAG_HALF_HIDE)
        host.cancelScheduled(TAG_BURN_IN)
    }

    private fun cancelIdleHalfHide(host: DockServiceHost) {
        host.cancelScheduled(TAG_HALF_HIDE)
        if (VisibilityReason.IDLE_HALF_HIDE in reasons) {
            host.setVisibilityReason(VisibilityReason.IDLE_HALF_HIDE, false)
        }
    }

    private fun cancelAll(host: DockServiceHost) {
        cancelSpring(host)
        cancelIdleTimers(host)
    }

    private fun onHalfHideTimer(host: DockServiceHost) {
        if (this.host !== host) return
        val state = host.layoutState()
        val elapsed = SystemClock.elapsedRealtime() - idleStartMs
        val shouldHide = PositionPolicy.shouldStartHalfHide(
            enabled = behavior.halfHideEnabled,
            screenOn = state.screenOn,
            visibility = visibility,
            active = active,
            dragging = dragging,
            keyboardVisible = state.keyboardTopPx > 0,
            idleElapsedMs = elapsed,
            delayMs = behavior.halfHideDelayMs,
        )
        if (!shouldHide) {
            resetIdleTimers(host, schedule = true)
            return
        }
        resetBurn(host, animate = false)
        host.setVisibilityReason(VisibilityReason.IDLE_HALF_HIDE, true)
    }

    private fun onBurnInTimer(host: DockServiceHost) {
        if (this.host !== host) return
        val state = host.layoutState()
        val allowed = PositionPolicy.burnInAllowed(
            enabled = behavior.burnInProtection,
            screenOn = state.screenOn,
            visibility = visibility,
            active = active,
            dragging = dragging,
        )
        if (!allowed) return
        val elapsed = SystemClock.elapsedRealtime() - idleStartMs
        val offset = PositionPolicy.burnInOffsetDp(
            elapsedMs = elapsed,
            enabled = true,
            intervalMs = BURN_IN_INTERVAL_MS,
        )
        burnOffsetDpX = offset.dxDp
        burnOffsetDpY = offset.dyDp
        applyVisual(host, animate = false)
        if (behavior.burnInProtection) {
            host.schedule(
                TAG_BURN_IN,
                BURN_IN_INTERVAL_MS,
                Runnable { onBurnInTimer(host) },
            )
        }
    }

    private fun resetBurn(host: DockServiceHost, animate: Boolean) {
        if (burnOffsetDpX == 0f && burnOffsetDpY == 0f) return
        burnOffsetDpX = 0f
        burnOffsetDpY = 0f
        applyVisual(host, animate = animate)
    }

    private fun wakeFromHalfHide(host: DockServiceHost) {
        if (VisibilityReason.IDLE_HALF_HIDE in reasons) {
            host.setVisibilityReason(VisibilityReason.IDLE_HALF_HIDE, false)
        }
    }

    private fun saveAnchor(host: DockServiceHost, isLandscape: Boolean, anchor: DockAnchor) {
        val current = host.settings.position
        val updated = if (isLandscape) {
            PositionSettings(portrait = current.portrait, landscape = anchor)
        } else {
            PositionSettings(portrait = anchor, landscape = current.landscape)
        }
        val repo = DockSettingsRepository.get(host.service.applicationContext)
        val activeScope = scope ?: return
        activeScope.launch {
            try {
                repo.setPosition(updated)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "saveAnchor", throwable)
            }
        }
    }

    private fun updateBehavior(host: DockServiceHost, next: PositionBehaviorSettings) {
        val normalized = next.normalized()
        behavior = normalized
        val repo = PositionBehaviorRepository.get(host.service.applicationContext)
        val activeScope = scope ?: return
        activeScope.launch {
            try {
                repo.save(normalized)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "saveBehavior", throwable)
            }
        }
    }

    private fun opacityConfig(): DockOpacityConfig {
        val normalized = behavior.normalized()
        return DockOpacityConfig(
            idleOpacity = normalized.idleOpacity,
            activeOpacity = normalized.activeOpacity,
            fadeDelayMs = normalized.fadeDelayMs,
        )
    }

    private fun viewport(state: DockLayoutState): PositionViewport {
        return PositionViewport(
            width = state.displayWidth,
            height = state.displayHeight,
            insets = state.insets,
            cornerRadiusPx = state.cornerRadiusPx,
        )
    }

    private fun dpToPx(state: DockLayoutState, dp: Float): Int {
        val density = state.density.takeIf { it.isFinite() && it > 0f } ?: 1f
        return (dp.coerceAtLeast(0f) * density).roundToInt()
    }

    private fun registerCommandReceiver(host: DockServiceHost, context: Context) {
        unregisterCommandReceiver(host)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == PositionFeature.ACTION_SHOW_DOCK) {
                    restoreFromHide(host)
                }
            }
        }
        try {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(PositionFeature.ACTION_SHOW_DOCK),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            this.receiver = receiver
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "registerReceiver", throwable)
        }
    }

    private fun unregisterCommandReceiver(host: DockServiceHost?) {
        val current = receiver ?: return
        receiver = null
        val context = host?.service?.applicationContext ?: return
        try {
            context.unregisterReceiver(current)
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "unregisterReceiver", throwable)
        }
    }

    private fun restoreFromHide(host: DockServiceHost) {
        if (this.host !== host) return
        host.setVisibilityReason(VisibilityReason.USER_DISABLED, false)
        host.setVisibilityReason(VisibilityReason.IDLE_HALF_HIDE, false)
        val state = host.layoutState()
        basePosition = computeBasePosition(host, state)
        applyVisual(host, animate = true)
        resetIdleTimers(host, schedule = true)
    }

    private fun dismissHideTarget() {
        hideTarget?.dismiss()
        hideTarget = null
    }

    private fun anchorForOrientation(settings: PositionSettings, isLandscape: Boolean): DockAnchor {
        return if (isLandscape) settings.landscape else settings.portrait
    }

    private companion object {
        const val FEATURE_ID = "position"
        const val TAG_SPRING = "m04.spring"
        const val TAG_HALF_HIDE = "m04.half_hide"
        const val TAG_BURN_IN = "m04.burn_in"
        const val FRAME_MS = 16L
        const val BURN_IN_INTERVAL_MS = 180_000L
    }
}
