package ua.corvus.dock.core

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Region
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.overlay.Insets4
import ua.corvus.dock.overlay.Pos
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.FeedbackSettings

data class DockLayoutState(
    val position: Pos = Pos(0, 0),
    val displayWidth: Int = 0,
    val displayHeight: Int = 0,
    val windowSizePx: Int = 0,
    val dockMarginPx: Int = 0,
    val density: Float = 1f,
    val insets: Insets4 = Insets4(0, 0, 0, 0),
    val cornerRadiusPx: Int = 0,
    val keyboardTopPx: Int = 0,
    val landscape: Boolean = false,
    val screenOn: Boolean = true,
)

data class DockOpacityConfig(
    val idleOpacity: Float = DEFAULT_IDLE_OPACITY,
    val activeOpacity: Float = DEFAULT_ACTIVE_OPACITY,
    val fadeDelayMs: Long = DEFAULT_FADE_DELAY_MS,
) {
    companion object {
        const val DEFAULT_IDLE_OPACITY = 0.2f
        const val DEFAULT_ACTIVE_OPACITY = 1f
        const val DEFAULT_FADE_DELAY_MS = 15_000L
    }
}

enum class FeedbackCue {
    TAP,
    HOLD,
}

interface FeedbackHook {
    fun config(settings: DockSettings): FeedbackSettings? = settings.feedback

    fun cue(context: Context, feedback: FeedbackSettings, cue: FeedbackCue) = Unit
}

interface DockFeature {
    val id: String
    val metrics: MetricsHook? get() = null
    val appearance: AppearanceHook? get() = null
    val actions: ActionHook? get() = null
    val settings: SettingsHook? get() = null
    val theme: ThemeHook? get() = null
    val gesture: GestureRecognitionHook? get() = null
    val service: ServiceHook? get() = null
    val feedback: FeedbackHook? get() = null
}

data class DockMetrics(
    val diameterDp: Float,
    val marginDp: Float,
) {
    val windowDp: Float get() = diameterDp + 2f * marginDp

    companion object {
        const val DEFAULT_MARGIN_DP = 6f

        fun from(settings: DockSettings): DockMetrics {
            return DockMetrics(
                diameterDp = settings.appearance.diameterDp,
                marginDp = DEFAULT_MARGIN_DP,
            )
        }
    }
}

fun interface MetricsHook {
    fun metrics(base: DockMetrics, settings: DockSettings): DockMetrics
}

class DockRenderState {
    var centerX: Float = 0f
    var centerY: Float = 0f
    var radius: Float = 0f
    var unitScale: Float = 0f
    var alpha: Float = 0f
    var scale: Float = 1f
    var crescentRotation: Float = 0f
    var pressed: Boolean = false
    var dragging: Boolean = false
}

interface DockRenderer {
    val ownerId: String

    fun onSizeChanged(width: Int, height: Int, density: Float, radius: Float) = Unit

    fun draw(canvas: Canvas, state: DockRenderState): Boolean

    fun touchableRegion(width: Int, height: Int, radius: Float): Region? = null

    fun hitTest(x: Float, y: Float, centerX: Float, centerY: Float, radius: Float): Boolean? = null
}

interface AppearanceHook {
    fun renderer(settings: DockSettings): DockRenderer? = null

    fun renderer(context: Context, settings: DockSettings): DockRenderer? = renderer(settings)

    fun onSettingsChanged(settings: DockSettings) = Unit
}

interface ActionHook {
    fun execute(host: DockServiceHost, action: ActionId): Boolean

    fun available(host: DockServiceHost): Set<ActionId>? = null
}

data class SettingsSection(
    val id: String,
    @StringRes val titleRes: Int,
    val keywordsRes: List<Int> = emptyList(),
    val content: @Composable () -> Unit,
)

interface SettingsHook {
    fun sections(): List<SettingsSection>
}

data class DockWindowEvent(
    val eventType: Int,
    val packageName: String?,
)

interface DockServiceHost {
    val service: AccessibilityService
    val settings: DockSettings

    fun setVisibilityReason(reason: VisibilityReason, active: Boolean)

    fun schedule(tag: String, delayMs: Long, task: Runnable)

    fun cancelScheduled(tag: String)

    fun cancelAllScheduled()

    fun showToast(@StringRes messageRes: Int, vararg args: Any)

    fun dispatchAction(action: ActionId): Boolean

    fun layoutState(): DockLayoutState {
        val config = service.resources.configuration
        return DockLayoutState(
            density = service.resources.displayMetrics.density,
            landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE,
        )
    }

    fun setDockPosition(position: Pos) = Unit

    fun setDockOpacityConfig(config: DockOpacityConfig) = Unit

    fun setDockAlphaMultiplier(alpha: Float) = Unit

    fun invalidateDock() = Unit
}

interface ServiceHook {
    fun onServiceConnected(host: DockServiceHost) = Unit

    fun onServiceDestroyed(host: DockServiceHost) = Unit

    fun onSystemActionsChanged(host: DockServiceHost) = Unit

    fun onWindowEvent(host: DockServiceHost, event: DockWindowEvent) = Unit

    fun onConfigurationChanged(host: DockServiceHost, newConfig: Configuration) = Unit

    fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean = false

    fun onVisibilityChanged(
        host: DockServiceHost,
        state: VisibilityState,
        reasons: Set<VisibilityReason>,
    ) = Unit

    fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) = Unit

    fun onKeyboardChanged(host: DockServiceHost, keyboardTopPx: Int) = Unit
}
