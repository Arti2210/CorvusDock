package ua.corvus.dock

import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.feature.size.SizeFeature

object Features {
    val all: List<DockFeature> = listOf(SizeFeature())
}
