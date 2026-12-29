package ua.corvus.dock

import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.feature.permissions.PermissionWizardFeature

object Features {
    val all: List<DockFeature> = listOf(PermissionWizardFeature())
}
