package ua.corvus.dock.feature.extras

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

class ExtrasFeature : DockFeature {
    override val id: String = FEATURE_ID

    private val serviceHook = ExtrasServiceHook()

    override val metrics: MetricsHook = MetricsHook { base, _ ->
        if (!ExtrasRuntimeState.settings.toggles.gloveMode) {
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
            return ExtrasCompositeRenderer(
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
            val extras = ExtrasRuntimeState.settings
            val glove = extras.toggles.gloveMode
            val macros = extras.toggles.macros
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
                    macros && hasMacro(extras, gesture) -> ActionId.BACK
                    else -> settings.actions[gesture] ?: DefaultGestureActions.actionFor(gesture)
                }
            }
            val recognizer = ExtrasGestureRecognizer(
                timings = timings,
                mode = settings.gestures.mode,
                density = density,
                flickMaxDurationMs = GloveModePolicy.flickMaxDurationMs(glove),
                actionFor = actionFor,
            )
            return ExtrasGestureAdapter(recognizer) { gesture ->
                macros && serviceHook.handleRecognizedGesture(gesture)
            }
        }
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "m14_extras",
                titleRes = R.string.extras_section_title,
                content = { ExtrasSettingsContent() },
            ),
        )
    }

    override val service: ServiceHook get() = serviceHook

    private fun hasMacro(settings: ExtrasSettings, gesture: GestureId): Boolean {
        val steps = settings.macros[gesture] ?: return false
        return MacroModel.isValid(steps)
    }

    private companion object {
        const val FEATURE_ID = "m14-extras"
    }
}
