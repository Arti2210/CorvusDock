package ua.corvus.dock.core

import android.content.Context
import android.content.res.Configuration
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.FeedbackSettings

object FeatureHooks {
    private fun each(
        features: List<DockFeature>,
        hook: String,
        block: (DockFeature) -> Unit,
    ) {
        for (feature in features) {
            try {
                block(feature)
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, hook, throwable)
            }
        }
    }

    private fun <T> collect(
        features: List<DockFeature>,
        hook: String,
        block: (DockFeature) -> T?,
    ): List<T> {
        val result = ArrayList<T>()
        for (feature in features) {
            try {
                val value = block(feature)
                if (value != null) result += value
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, hook, throwable)
            }
        }
        return result
    }

    fun metrics(features: List<DockFeature>, settings: DockSettings): DockMetrics {
        var current = DockMetrics.from(settings)
        each(features, "metrics") { feature ->
            val hook = feature.metrics ?: return@each
            val next = hook.metrics(current, settings)
            if (
                next.diameterDp.isFinite() && next.diameterDp > 0f &&
                next.marginDp.isFinite() && next.marginDp >= 0f
            ) {
                current = next
            } else {
                LocalLog.record(feature.id, "metrics: некоректні значення")
            }
        }
        return current
    }

    fun renderer(
        context: Context,
        features: List<DockFeature>,
        settings: DockSettings,
    ): DockRenderer? {
        for (feature in features) {
            val hook = feature.appearance ?: continue
            try {
                val renderer = hook.renderer(context, settings)
                if (renderer != null) return renderer
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, "appearance.renderer", throwable)
            }
        }
        return null
    }

    fun feedbackConfig(
        features: List<DockFeature>,
        settings: DockSettings,
    ): FeedbackSettings? {
        for (feature in features) {
            val hook = feature.feedback ?: continue
            try {
                val value = hook.config(settings)
                if (value != null) return value
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, "feedback.config", throwable)
            }
        }
        return null
    }

    fun notifyAppearanceSettings(features: List<DockFeature>, settings: DockSettings) {
        each(features, "appearance.onSettingsChanged") { feature ->
            feature.appearance?.onSettingsChanged(settings)
        }
    }

    fun uiPalette(
        context: Context,
        features: List<DockFeature>,
        settings: DockSettings,
    ): AppPalette {
        for (feature in features) {
            val hook = feature.theme ?: continue
            try {
                return hook.palette(context, settings)
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, "theme.palette", throwable)
            }
        }
        return AppPalette.default()
    }

    fun gestureRecognizer(
        features: List<DockFeature>,
        settings: DockSettings,
        density: Float,
    ): DockGestureRecognizer? {
        for (feature in features) {
            val hook = feature.gesture ?: continue
            try {
                val recognizer = hook.recognizer(settings, density)
                if (recognizer != null) return recognizer
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, "gesture.recognizer", throwable)
            }
        }
        return null
    }

    fun settingsSections(features: List<DockFeature>): List<SettingsSection> {
        return collect(features, "settings.sections") { feature ->
            feature.settings?.sections()
        }.flatten()
    }

    fun executeAction(
        features: List<DockFeature>,
        host: DockServiceHost,
        action: ActionId,
    ): Boolean {
        for (feature in features) {
            val hook = feature.actions ?: continue
            try {
                if (hook.execute(host, action)) return true
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, "actions.execute", throwable)
            }
        }
        return false
    }

    fun notifyServiceConnected(features: List<DockFeature>, host: DockServiceHost) {
        each(features, "service.onServiceConnected") { feature ->
            feature.service?.onServiceConnected(host)
        }
    }

    fun notifyServiceDestroyed(features: List<DockFeature>, host: DockServiceHost) {
        each(features, "service.onServiceDestroyed") { feature ->
            feature.service?.onServiceDestroyed(host)
        }
    }

    fun notifySystemActionsChanged(features: List<DockFeature>, host: DockServiceHost) {
        each(features, "service.onSystemActionsChanged") { feature ->
            feature.service?.onSystemActionsChanged(host)
        }
    }

    fun notifyWindowEvent(features: List<DockFeature>, host: DockServiceHost, event: DockWindowEvent) {
        each(features, "service.onWindowEvent") { feature ->
            feature.service?.onWindowEvent(host, event)
        }
    }

    fun notifyConfigurationChanged(
        features: List<DockFeature>,
        host: DockServiceHost,
        newConfig: Configuration,
    ) {
        each(features, "service.onConfigurationChanged") { feature ->
            feature.service?.onConfigurationChanged(host, newConfig)
        }
    }

    fun dispatchGesture(
        features: List<DockFeature>,
        host: DockServiceHost,
        event: GestureEvent,
    ): Boolean {
        var handled = false
        for (feature in features) {
            val hook = feature.service ?: continue
            try {
                if (hook.onGesture(host, event)) handled = true
            } catch (throwable: Throwable) {
                LocalLog.error(feature.id, "service.onGesture", throwable)
            }
        }
        return handled
    }

    fun notifyVisibilityChanged(
        features: List<DockFeature>,
        host: DockServiceHost,
        state: VisibilityState,
        reasons: Set<VisibilityReason>,
    ) {
        each(features, "service.onVisibilityChanged") { feature ->
            feature.service?.onVisibilityChanged(host, state, reasons)
        }
    }

    fun notifySettingsChanged(
        features: List<DockFeature>,
        host: DockServiceHost,
        settings: DockSettings,
    ) {
        each(features, "service.onSettingsChanged") { feature ->
            feature.service?.onSettingsChanged(host, settings)
        }
    }

    fun notifyKeyboardChanged(
        features: List<DockFeature>,
        host: DockServiceHost,
        keyboardTopPx: Int,
    ) {
        each(features, "service.onKeyboardChanged") { feature ->
            feature.service?.onKeyboardChanged(host, keyboardTopPx)
        }
    }
}
