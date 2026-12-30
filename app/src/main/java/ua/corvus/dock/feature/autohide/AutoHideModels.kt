package ua.corvus.dock.feature.autohide

import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.gesture.GestureId

enum class FullscreenPolicy(
    val id: String,
    val reason: VisibilityReason?,
) {
    SHOW("show", null),
    HALF_HIDE("half_hide", VisibilityReason.FULLSCREEN_HALF),
    HIDE("hide", VisibilityReason.FULLSCREEN_HIDE),
    ;

    companion object {
        val DEFAULT = HALF_HIDE

        fun fromId(rawId: String?): FullscreenPolicy? =
            entries.firstOrNull { it.id == rawId }
    }
}

enum class AppVisibilityMode(
    val id: String,
    val reason: VisibilityReason?,
) {
    HIDE("hide", VisibilityReason.SELECTED_APP_HIDE),
    HALF_HIDE("half_hide", VisibilityReason.SELECTED_APP_HALF),
    TRANSPARENT("transparent", null),
    ;

    companion object {
        val DEFAULT = HIDE

        fun fromId(rawId: String?): AppVisibilityMode? =
            entries.firstOrNull { it.id == rawId }
    }
}

data class AppProfile(
    val packageName: String,
    val mode: AppVisibilityMode = AppVisibilityMode.DEFAULT,
    val alpha: Float = DEFAULT_TRANSPARENT_ALPHA,
    val gestureOverrides: Map<GestureId, ActionId> = emptyMap(),
) {
    fun normalized(): AppProfile {
        val safeAlpha = if (alpha.isFinite()) {
            alpha.coerceIn(MIN_ALPHA, MAX_ALPHA)
        } else {
            DEFAULT_TRANSPARENT_ALPHA
        }
        return copy(
            packageName = packageName.trim(),
            alpha = safeAlpha,
            gestureOverrides = LinkedHashMap(gestureOverrides),
        )
    }

    fun alphaForMode(): Float {
        return if (mode == AppVisibilityMode.TRANSPARENT) alpha else 1f
    }

    fun visibilityReason(): VisibilityReason? = mode.reason

    companion object {
        const val MIN_ALPHA = 0.15f
        const val MAX_ALPHA = 1f
        const val DEFAULT_TRANSPARENT_ALPHA = 0.35f
    }
}

data class AutoHideSettings(
    val fullscreenPolicy: FullscreenPolicy = FullscreenPolicy.DEFAULT,
    val hideInLandscape: Boolean = false,
    val hideOnLockScreen: Boolean = true,
    val hideOnHome: Boolean = false,
    val profiles: Map<String, AppProfile> = emptyMap(),
) {
    fun normalized(): AutoHideSettings {
        val cleanProfiles = LinkedHashMap<String, AppProfile>()
        for ((key, profile) in profiles) {
            val packageName = profile.packageName.trim().ifBlank { key.trim() }
            if (!isValidPackageName(packageName)) continue
            cleanProfiles[packageName] = profile.copy(packageName = packageName).normalized()
        }
        return copy(profiles = cleanProfiles)
    }

    fun profileFor(packageName: String?): AppProfile? {
        val key = packageName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return profiles[key]
    }

    fun withProfile(profile: AppProfile): AutoHideSettings {
        val normalized = profile.normalized()
        if (!isValidPackageName(normalized.packageName)) return this
        val next = LinkedHashMap(profiles)
        next[normalized.packageName] = normalized
        return copy(profiles = next)
    }

    fun withoutProfile(packageName: String): AutoHideSettings {
        val next = LinkedHashMap(profiles)
        next.remove(packageName)
        return copy(profiles = next)
    }

    companion object {
        fun isValidPackageName(value: String): Boolean {
            return value.isNotEmpty() &&
                value.length <= 255 &&
                value.none { it.isWhitespace() }
        }
    }
}

fun profileOverrideActions(splitScreenAvailable: Boolean): List<ActionId> {
    return ActionId.entries.filter { action ->
        action != ActionId.SPLIT_SCREEN || splitScreenAvailable
    }
}

data class AutoHideSignals(
    val foregroundPackage: String? = null,
    val isFullscreen: Boolean = false,
    val isLandscape: Boolean = false,
    val isLocked: Boolean = false,
    val isHome: Boolean = false,
)

data class ForegroundState(
    val packageName: String? = null,
    val isFullscreen: Boolean = false,
    val isLandscape: Boolean = false,
    val isLocked: Boolean = false,
) {
    fun signals(homePackages: Set<String>): AutoHideSignals {
        val pkg = packageName?.takeIf { it.isNotBlank() }
        return AutoHideSignals(
            foregroundPackage = pkg,
            isFullscreen = isFullscreen,
            isLandscape = isLandscape,
            isLocked = isLocked,
            isHome = pkg != null && pkg in homePackages,
        )
    }
}

object ForegroundStateReducer {
    fun onWindowEvent(
        state: ForegroundState,
        packageName: String?,
        fullscreen: Boolean? = null,
        systemOverlay: Boolean = false,
    ): ForegroundState {
        val trimmed = packageName?.trim().orEmpty()
        if (systemOverlay) {
            return state.copy(
                packageName = trimmed.ifEmpty { null },
                isFullscreen = false,
            )
        }
        val nextPackage = if (trimmed.isEmpty()) state.packageName else trimmed
        val packageChanged = trimmed.isNotEmpty() && trimmed != state.packageName
        val nextFullscreen = fullscreen ?: if (packageChanged) false else state.isFullscreen
        return state.copy(
            packageName = nextPackage,
            isFullscreen = nextFullscreen,
        )
    }

    fun onConfiguration(state: ForegroundState, isLandscape: Boolean): ForegroundState {
        return state.copy(isLandscape = isLandscape)
    }

    fun onLockChanged(state: ForegroundState, isLocked: Boolean): ForegroundState {
        return state.copy(isLocked = isLocked)
    }
}
