package ua.corvus.dock.feature.menu

enum class MenuSettingsTarget {
    WRITE_SETTINGS,
    DISPLAY_SETTINGS,
}

enum class MenuTargetDecision {
    TOGGLE,
    OPEN_SETTINGS;

    companion object {
        fun forWritePermission(canWriteSettings: Boolean): MenuTargetDecision {
            return if (canWriteSettings) TOGGLE else OPEN_SETTINGS
        }

        fun afterWriteResult(succeeded: Boolean): MenuTargetDecision {
            return if (succeeded) TOGGLE else OPEN_SETTINGS
        }
    }
}

object MenuSettingsFallback {
    val ORDER: List<MenuSettingsTarget> = listOf(
        MenuSettingsTarget.WRITE_SETTINGS,
        MenuSettingsTarget.DISPLAY_SETTINGS,
    )
}
