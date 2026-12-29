package ua.corvus.dock

import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.feature.actions.GestureActionsFeature
import ua.corvus.dock.feature.appearance.AppearanceFeature
import ua.corvus.dock.feature.autohide.AutoHideFeature
import ua.corvus.dock.feature.clearbg.ClearBackgroundFeature
import ua.corvus.dock.feature.enable.M08Feature
import ua.corvus.dock.feature.advanced.AdvancedFeature
import ua.corvus.dock.feature.feedback.FeedbackSystemFeature
import ua.corvus.dock.feature.gestures.GesturesFeature
import ua.corvus.dock.feature.improvements.ImprovementsFeature
import ua.corvus.dock.feature.menu.DockMenuFeature
import ua.corvus.dock.feature.permissions.PermissionWizardFeature
import ua.corvus.dock.feature.position.PositionFeature
import ua.corvus.dock.feature.size.SizeFeature
import ua.corvus.dock.feature.theme.AppThemeFeature

object Features {
    val all: List<DockFeature> = listOf(
        ImprovementsFeature(),
        SizeFeature(),
        AdvancedFeature(),
        AppearanceFeature(),
        AutoHideFeature(),
        GestureActionsFeature(),
        GesturesFeature(),
        AppThemeFeature(),
        PermissionWizardFeature(),
        M08Feature(),
        ClearBackgroundFeature(),
        FeedbackSystemFeature(),
        PositionFeature(),
        DockMenuFeature(),
    )
}
