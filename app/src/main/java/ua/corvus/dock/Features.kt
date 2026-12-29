package ua.corvus.dock

import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.feature.clearbg.ClearBackgroundFeature

object Features {
    val all: List<DockFeature> = listOf(ClearBackgroundFeature())
}
