package ua.corvus.dock.feature.enable

enum class ServiceAlertState {
    UNKNOWN,
    DISABLED,
    ENABLED,
}

enum class ServiceAlertAction {
    NONE,
    SHOW,
    CANCEL,
}

object ServiceAlertPolicy {
    const val KEY_LAST_ACCESSIBILITY_ENABLED = "corvus.m08.last_accessibility_enabled"

    fun stateFor(enabled: Boolean): ServiceAlertState =
        if (enabled) ServiceAlertState.ENABLED else ServiceAlertState.DISABLED

    fun parsePersisted(raw: String?): ServiceAlertState = when (raw) {
        "true" -> ServiceAlertState.ENABLED
        "false" -> ServiceAlertState.DISABLED
        else -> ServiceAlertState.UNKNOWN
    }

    fun serialize(state: ServiceAlertState): String = when (state) {
        ServiceAlertState.ENABLED -> "true"
        ServiceAlertState.DISABLED -> "false"
        ServiceAlertState.UNKNOWN -> "unknown"
    }

    fun decide(
        previous: ServiceAlertState,
        currentEnabled: Boolean,
        notificationsAllowed: Boolean = true,
    ): ServiceAlertAction = when {
        previous == ServiceAlertState.ENABLED && !currentEnabled ->
            if (notificationsAllowed) ServiceAlertAction.SHOW else ServiceAlertAction.NONE
        previous == ServiceAlertState.DISABLED && currentEnabled ->
            ServiceAlertAction.CANCEL
        else -> ServiceAlertAction.NONE
    }
}
