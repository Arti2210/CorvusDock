package ua.corvus.dock

import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.feature.feedback.FeedbackSystemFeature

object Features {
    val all: List<DockFeature> = listOf(FeedbackSystemFeature())
}
