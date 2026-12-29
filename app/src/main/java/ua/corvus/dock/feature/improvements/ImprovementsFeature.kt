package ua.corvus.dock.feature.improvements

import android.content.Context
import ua.corvus.dock.Features
import ua.corvus.dock.R
import ua.corvus.dock.core.AppearanceHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockMetrics
import ua.corvus.dock.core.MetricsHook
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.core.FeatureHooks
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.settings.DockSettings

class ImprovementsFeature : DockFeature {
    override val id: String = FEATURE_ID

    override val metrics: MetricsHook = MetricsHook { base, _ ->
        val current = ImprovementsRuntime.settings
        if (!TouchZoneModel.isEnabled(current)) {
            base
        } else {
            val extra = TouchZoneModel.clampExtraDp(current.touchZoneExtraDp)
            if (!extra.isFinite() || extra <= 0f) base
            else DockMetrics(
                diameterDp = base.diameterDp,
                marginDp = base.marginDp + extra,
            )
        }
    }

    override val appearance: AppearanceHook = object : AppearanceHook {
        override fun renderer(context: Context, settings: DockSettings): DockRenderer? {
            val current = ImprovementsRuntime.settings
            val decorated = current.holdHintsEnabled ||
                current.nightEnabled ||
                current.timersEnabled ||
                TouchZoneModel.isEnabled(current)
            if (!decorated) return null
            if (ImprovementsRuntime.delegating) return null
            val appContext = context.applicationContext
            val density = context.resources.displayMetrics.density
            return ImprovementsRenderer(appContext, settings.actions, density) {
                FeatureHooks.renderer(
                    appContext,
                    Features.all.filter { feature -> feature.id != FEATURE_ID },
                    settings,
                )
            }
        }
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = id,
                titleRes = R.string.improvements_section_title,
                keywordsRes = listOf(R.string.improvements_keywords),
                content = { ImprovementsSettingsContent() },
            ),
        )
    }

    override val service = ImprovementsServiceHook()

    companion object {
        const val FEATURE_ID = "m13-improvements"
    }
}
