package ua.corvus.dock.feature.size

import ua.corvus.dock.R
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockMetrics
import ua.corvus.dock.core.MetricsHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection

class SizeFeature : DockFeature {
    override val id: String = "size"

    override val metrics: MetricsHook = MetricsHook { _, settings ->
        val diameter = SizeModel.normalizedDiameter(settings.appearance.diameterDp)
        DockMetrics(
            diameterDp = diameter,
            marginDp = SizeModel.marginForDiameter(diameter),
        )
    }

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "size",
                titleRes = R.string.settings_size_title,
                content = { SizeSettingsContent() },
            ),
        )
    }
}
