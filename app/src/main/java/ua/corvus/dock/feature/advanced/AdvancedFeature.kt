package ua.corvus.dock.feature.advanced

import android.content.Context
import ua.corvus.dock.Features
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.AppearanceHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockGestureRecognizer
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.core.FeatureHooks
import ua.corvus.dock.core.GestureRecognitionHook
import ua.corvus.dock.core.MetricsHook
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.settings.DockSettings

class AdvancedFeature : DockFeature {
    override val id: String = FEATURE_ID

    private val serviceHook = AdvancedServiceHook()

    private var gestureRecognizerCache: DockGestureRecognizer? = null
    private var gestureRecognizerCacheKey: List<Any?>? = null
    private var gestureRecognizerCacheAdvanced: AdvancedSettings? = null

    override val metrics: MetricsHook = MetricsHook { base, _ ->
        if (!AdvancedRuntimeState.settings.toggles.gloveMode) {
            base
        } else {
            base.copy(
                diameterDp = GloveModePolicy.diameterDp(base.diameterDp, true),
                marginDp = GloveModePolicy.marginDp(
                    baseMarginDp = base.marginDp,
                    baseDiameterDp = base.diameterDp,
                    enabled = true,
                ),
            )
        }
    }

    override val appearance: AppearanceHook = object : AppearanceHook {
        override fun renderer(context: Context, settings: DockSettings): DockRenderer {
            val appContext = context.applicationContext
            return AdvancedCompositeRenderer(
                context = appContext,
                appearance = settings.appearance,
                delegateProvider = {
                    FeatureHooks.renderer(
                        appContext,
                        Features.all.filter { it.id != FEATURE_ID },
                        settings,
                    )
                },
            )
        }
    }

    override val gesture: GestureRecognitionHook = object : GestureRecognitionHook {
        override fun recognizer(settings: DockSettings, density: Float): DockGestureRecognizer? {
            val advanced = AdvancedRuntimeState.settings
            val key = listOf(settings.gestures, settings.actions, advanced, density)
            val cached = gestureRecognizerCache
            if (
                cached != null &&
                gestureRecognizerCacheKey == key &&
                gestureRecognizerCacheAdvanced == advanced
            ) {
                return cached
            }
            val glove = advanced.toggles.gloveMode
            val macros = advanced.toggles.macros
            if (!glove && !macros) return null
            val baseTimings = settings.gestures.timings.sanitized()
            val timings = if (glove) {
                GloveModePolicy.gestureTimings(baseTimings, true)
            } else {
                baseTimings
            }
            val actionFor: (GestureId) -> ActionId = { gesture ->
                when {
                    glove && gesture == GestureId.DOUBLE_TAP -> ActionId.NOTHING
                    macros && hasMacro(advanced, gesture) -> ActionId.BACK
                    else -> settings.actions[gesture] ?: DefaultGestureActions.actionFor(gesture)
                }
            }
            val recognizer = AdvancedGestureRecognizer(
                timings = timings,
                mode = settings.gestures.mode,
                density = density,
                flickMaxDurationMs = GloveModePolicy.flickMaxDurationMs(glove),
                actionFor = actionFor,
            )
            val adapter = AdvancedGestureAdapter(recognizer) { gesture ->
                macros && serviceHook.handleRecognizedGesture(gesture)
            }
            gestureRecognizerCache = adapter
            gestureRecognizerCacheKey = key
            gestureRecognizerCacheAdvanced = advanced
            return adapter
        }
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "m14_advanced",
                titleRes = R.string.advanced_section_title,
                content = { AdvancedSettingsContent() },
            ),
        )
    }

    override val service: ServiceHook get() = serviceHook

    private fun hasMacro(settings: AdvancedSettings, gesture: GestureId): Boolean {
        val steps = settings.macros[gesture] ?: return false
        return MacroModel.isValid(steps)
    }

    private companion object {
        const val FEATURE_ID = "m14-advanced"
    }
}
