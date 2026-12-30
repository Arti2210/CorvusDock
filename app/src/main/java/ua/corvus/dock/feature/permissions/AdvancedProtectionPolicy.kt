package ua.corvus.dock.feature.permissions

enum class OnboardingHint {
    RESTRICTED_SETTINGS,
    PLAY_PROTECT,
    ADVANCED_PROTECTION,
    OEM_ADB_DEBUGGING,
}

data class AdvancedProtectionState(
    val isEnabled: Boolean?,
    val showBanner: Boolean,
    val hint: OnboardingHint?,
)

object AdvancedProtectionPolicy {
    const val MIN_SDK = 36

    fun isEnabled(sdkInt: Int, reported: Boolean?): Boolean? {
        return if (sdkInt >= MIN_SDK) reported else null
    }

    fun shouldShowBanner(sdkInt: Int, reported: Boolean?): Boolean {
        return sdkInt >= MIN_SDK && reported == true
    }

    fun onboardingHint(sdkInt: Int, reported: Boolean?): OnboardingHint? {
        return if (sdkInt >= MIN_SDK && reported == true) {
            OnboardingHint.ADVANCED_PROTECTION
        } else {
            null
        }
    }

    fun state(sdkInt: Int, reported: Boolean?): AdvancedProtectionState {
        return AdvancedProtectionState(
            isEnabled = isEnabled(sdkInt, reported),
            showBanner = shouldShowBanner(sdkInt, reported),
            hint = onboardingHint(sdkInt, reported),
        )
    }

    fun restrictedSettingsHints(): List<OnboardingHint> {
        return listOf(OnboardingHint.RESTRICTED_SETTINGS, OnboardingHint.PLAY_PROTECT)
    }
}
