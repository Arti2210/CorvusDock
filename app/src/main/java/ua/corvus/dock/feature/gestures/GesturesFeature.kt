package ua.corvus.dock.feature.gestures

import ua.corvus.dock.R
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockGestureRecognizer
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.GestureRecognitionHook
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureEvent

class GesturesFeature : DockFeature {
    override val id: String = "gestures"

    private var gestureRecognizerCache: DockGestureRecognizer? = null
    private var gestureRecognizerCacheKey: List<Any?>? = null

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "gestures",
                titleRes = R.string.gestures_section_title,
                content = { GesturesSettingsContent() },
            ),
        )
    }

    override val gesture: GestureRecognitionHook = object : GestureRecognitionHook {
        override fun recognizer(
            settings: ua.corvus.dock.settings.DockSettings,
            density: Float,
        ): DockGestureRecognizer? {
            val key = listOf(settings.gestures, settings.actions, density)
            val cached = gestureRecognizerCache
            if (cached != null && gestureRecognizerCacheKey == key) {
                return cached
            }
            val recognizer = ServiceGestureRecognizer(
                GestureRecognizer(
                    timings = settings.gestures.timings,
                    mode = settings.gestures.mode,
                    density = density,
                    actionFor = { gesture ->
                        GestureActionRouter.actionFor(gesture, settings.actions)
                    },
                ),
            )
            gestureRecognizerCache = recognizer
            gestureRecognizerCacheKey = key
            return recognizer
        }
    }

    override val service: ServiceHook = object : ServiceHook {
        override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
            if (event !is GestureEvent.Recognized) return false
            return try {
                val action = host.settings.actions[event.gesture]
                    ?: DefaultGestureActions.actionFor(event.gesture)
                host.dispatchAction(action)
                true
            } catch (throwable: Throwable) {
                LocalLog.error(id, "onGesture", throwable)
                false
            }
        }
    }
}
