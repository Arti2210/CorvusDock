package ua.corvus.dock.feature.permissions

import ua.corvus.dock.core.PlatformCompat

enum class PermissionKey {
    ACCESSIBILITY,
    RESTRICTED_SETTINGS,
    BATTERY_OPTIMIZATION,
    AUTOSTART,
    BACKGROUND_WINDOWS,
    RECENTS_LOCK,
    POST_NOTIFICATIONS,
    VIBRATE,
    WRITE_SETTINGS,
    WRITE_SECURE_SETTINGS,
    ;

    val isManual: Boolean
        get() = this == AUTOSTART || this == BACKGROUND_WINDOWS || this == RECENTS_LOCK

    val isOptional: Boolean
        get() = this == POST_NOTIFICATIONS ||
            this == WRITE_SETTINGS ||
            this == WRITE_SECURE_SETTINGS
}

enum class PermissionStatus {
    GRANTED,
    MISSING,
}

data class PermissionFacts(
    val accessibilityEnabled: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val postNotificationsGranted: Boolean = false,
    val vibrateGranted: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val writeSecureSettingsGranted: Boolean = false,
    val manualDone: Set<PermissionKey> = emptySet(),
    val advancedProtection: Boolean? = null,
)

data class WizardProgress(
    val done: Int,
    val total: Int,
)

object PermissionWizardPolicy {
    val wizardOrder: List<PermissionKey> = PermissionKey.entries

    fun status(key: PermissionKey, facts: PermissionFacts): PermissionStatus {
        val granted = when (key) {
            PermissionKey.ACCESSIBILITY -> facts.accessibilityEnabled
            PermissionKey.RESTRICTED_SETTINGS -> facts.accessibilityEnabled
            PermissionKey.BATTERY_OPTIMIZATION -> facts.batteryUnrestricted
            PermissionKey.AUTOSTART,
            PermissionKey.BACKGROUND_WINDOWS,
            PermissionKey.RECENTS_LOCK,
            -> key in facts.manualDone

            PermissionKey.POST_NOTIFICATIONS -> facts.postNotificationsGranted
            PermissionKey.VIBRATE -> facts.vibrateGranted
            PermissionKey.WRITE_SETTINGS -> facts.writeSettingsGranted
            PermissionKey.WRITE_SECURE_SETTINGS -> facts.writeSecureSettingsGranted
        }
        return if (granted) PermissionStatus.GRANTED else PermissionStatus.MISSING
    }

    fun isComplete(key: PermissionKey, facts: PermissionFacts): Boolean {
        return status(key, facts) == PermissionStatus.GRANTED
    }

    fun nextStep(facts: PermissionFacts): PermissionKey? {
        if (!facts.accessibilityEnabled) {
            return PermissionKey.RESTRICTED_SETTINGS.takeIf { !isComplete(it, facts) }
        }
        val required = wizardOrder.firstOrNull { key ->
            !key.isOptional && !isComplete(key, facts)
        }
        if (required != null) return required
        return wizardOrder.firstOrNull { key ->
            key.isOptional && !isComplete(key, facts)
        }
    }

    fun wizardOrderForSdk(sdkInt: Int): List<PermissionKey> {
        return if (PlatformCompat.notificationsGrantedByDefault(sdkInt)) {
            wizardOrder.filterNot { it == PermissionKey.POST_NOTIFICATIONS }
        } else {
            wizardOrder
        }
    }

    fun requiredProgress(facts: PermissionFacts): WizardProgress {
        val required = wizardOrder.filterNot { it.isOptional }
        val done = required.count { isComplete(it, facts) }
        return WizardProgress(done = done, total = required.size)
    }

    fun adbGrantCommand(packageName: String): String {
        return "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
    }
}
