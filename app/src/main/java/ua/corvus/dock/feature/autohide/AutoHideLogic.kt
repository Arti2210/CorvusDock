package ua.corvus.dock.feature.autohide

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.actions.ActionRegistry
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.gesture.GestureId

object AutoHideResolver {
    val MANAGED_REASONS: Set<VisibilityReason> = linkedSetOf(
        VisibilityReason.KEYGUARD_LOCKED,
        VisibilityReason.FULLSCREEN_HALF,
        VisibilityReason.FULLSCREEN_HIDE,
        VisibilityReason.LANDSCAPE_HIDE,
        VisibilityReason.SELECTED_APP_HALF,
        VisibilityReason.SELECTED_APP_HIDE,
        VisibilityReason.HOME_SCREEN_HIDE,
    )

    fun reasons(settings: AutoHideSettings, signals: AutoHideSignals): Set<VisibilityReason> {
        val result = LinkedHashSet<VisibilityReason>()
        if (signals.isLocked && settings.hideOnLockScreen) {
            result += VisibilityReason.KEYGUARD_LOCKED
        }
        if (signals.isLandscape && settings.hideInLandscape) {
            result += VisibilityReason.LANDSCAPE_HIDE
        }
        if (signals.isFullscreen) {
            settings.fullscreenPolicy.reason?.let { result += it }
        }
        val profile = settings.profileFor(signals.foregroundPackage)
        if (profile != null) {
            profile.visibilityReason()?.let { result += it }
        }
        if (signals.isHome && settings.hideOnHome) {
            result += VisibilityReason.HOME_SCREEN_HIDE
        }
        return result
    }

    fun profileAction(
        settings: AutoHideSettings,
        packageName: String?,
        gesture: GestureId,
    ): ActionId? {
        return settings.profileFor(packageName)?.gestureOverrides?.get(gesture)
    }

    fun alphaFor(settings: AutoHideSettings, packageName: String?): Float {
        return settings.profileFor(packageName)?.alphaForMode() ?: 1f
    }
}

object AutoHideSettingsCodec {
    const val SCHEMA_VERSION = 1
    const val KEY_SCHEMA = "corvus.autohide.schema"
    const val KEY_FULLSCREEN = "corvus.autohide.fullscreen_policy"
    const val KEY_LANDSCAPE = "corvus.autohide.hide_landscape"
    const val KEY_LOCKSCREEN = "corvus.autohide.hide_lockscreen"
    const val KEY_HOME = "corvus.autohide.hide_home"
    const val PROFILE_PREFIX = "corvus.autohide.app."
    const val SUFFIX_MODE = ".mode"
    const val SUFFIX_ALPHA = ".alpha"
    const val SUFFIX_GESTURE_PREFIX = ".gesture."

    fun encode(settings: AutoHideSettings): Map<String, Any?> {
        val clean = settings.normalized()
        val result = LinkedHashMap<String, Any?>()
        result[KEY_SCHEMA] = SCHEMA_VERSION
        result[KEY_FULLSCREEN] = clean.fullscreenPolicy.id
        result[KEY_LANDSCAPE] = clean.hideInLandscape
        result[KEY_LOCKSCREEN] = clean.hideOnLockScreen
        result[KEY_HOME] = clean.hideOnHome
        for (packageName in clean.profiles.keys.sorted()) {
            val profile = clean.profiles.getValue(packageName)
            val base = PROFILE_PREFIX + packageName
            result[base + SUFFIX_MODE] = profile.mode.id
            result[base + SUFFIX_ALPHA] = profile.alpha
            for (gesture in GestureId.entries) {
                val action = profile.gestureOverrides[gesture] ?: continue
                result[base + SUFFIX_GESTURE_PREFIX + gesture.id] = action.id
            }
        }
        return result
    }

    fun decode(raw: Map<String, Any?>): AutoHideSettings {
        val defaults = AutoHideSettings()
        val fullscreen = FullscreenPolicy.fromId(raw[KEY_FULLSCREEN] as? String)
            ?: defaults.fullscreenPolicy
        val hideLandscape = raw[KEY_LANDSCAPE] as? Boolean ?: defaults.hideInLandscape
        val hideLockScreen = raw[KEY_LOCKSCREEN] as? Boolean ?: defaults.hideOnLockScreen
        val hideHome = raw[KEY_HOME] as? Boolean ?: defaults.hideOnHome

        val packages = LinkedHashSet<String>()
        for (key in raw.keys) {
            if (!key.startsWith(PROFILE_PREFIX) || !key.endsWith(SUFFIX_MODE)) continue
            val packageName = key.removePrefix(PROFILE_PREFIX).removeSuffix(SUFFIX_MODE)
            if (isDecodablePackageName(packageName)) packages += packageName
        }

        val profiles = LinkedHashMap<String, AppProfile>()
        for (packageName in packages) {
            val base = PROFILE_PREFIX + packageName
            val mode = AppVisibilityMode.fromId(raw[base + SUFFIX_MODE] as? String)
                ?: AppVisibilityMode.DEFAULT
            val rawAlpha = (raw[base + SUFFIX_ALPHA] as? Number)?.toFloat()
            val alpha = rawAlpha
                ?.takeIf { it.isFinite() }
                ?.coerceIn(AppProfile.MIN_ALPHA, AppProfile.MAX_ALPHA)
                ?: AppProfile.DEFAULT_TRANSPARENT_ALPHA
            val overrides = LinkedHashMap<GestureId, ActionId>()
            for (gesture in GestureId.entries) {
                val actionId = raw[base + SUFFIX_GESTURE_PREFIX + gesture.id] as? String
                val action = ActionRegistry.byId(actionId) ?: continue
                overrides[gesture] = action
            }
            profiles[packageName] = AppProfile(
                packageName = packageName,
                mode = mode,
                alpha = alpha,
                gestureOverrides = overrides,
            )
        }

        return AutoHideSettings(
            fullscreenPolicy = fullscreen,
            hideInLandscape = hideLandscape,
            hideOnLockScreen = hideLockScreen,
            hideOnHome = hideHome,
            profiles = profiles,
        ).normalized()
    }

    private fun isDecodablePackageName(value: String): Boolean =
        AutoHideSettings.isValidPackageName(value)
}
