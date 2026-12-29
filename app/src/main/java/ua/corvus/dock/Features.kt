package ua.corvus.dock

import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.feature.enable.M08Feature

object Features {
    val all: List<DockFeature> = listOf(M08Feature())
}
