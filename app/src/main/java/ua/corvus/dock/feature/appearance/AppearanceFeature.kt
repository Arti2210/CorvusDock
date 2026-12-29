package ua.corvus.dock.feature.appearance

import android.content.Context
import ua.corvus.dock.R
import ua.corvus.dock.core.AppearanceHook
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockMetrics
import ua.corvus.dock.core.DockRenderer
import ua.corvus.dock.core.MetricsHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.settings.DockSettings

class AppearanceFeature : DockFeature {
    override val id: String = AppearanceModel.FEATURE_ID

    override val metrics: MetricsHook = MetricsHook { base, settings ->
        val requiredMargin = AppearanceModel.requiredMarginDp(
            settings.appearance,
            base.diameterDp,
        )
        if (
            !requiredMargin.isFinite() || requiredMargin <= 0f ||
            base.marginDp >= requiredMargin
        ) {
            base
        } else {
            DockMetrics(
                diameterDp = base.diameterDp,
                marginDp = requiredMargin,
            )
        }
    }

    override val appearance: AppearanceHook = object : AppearanceHook {
        override fun renderer(context: Context, settings: DockSettings): DockRenderer {
            return SkinRenderer(context.applicationContext, settings.appearance)
        }
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = AppearanceModel.FEATURE_ID,
                titleRes = R.string.settings_appearance_title,
                keywordsRes = listOf(R.string.appearance_keywords),
                content = { AppearanceSettingsContent() },
            ),
        )
    }
}
