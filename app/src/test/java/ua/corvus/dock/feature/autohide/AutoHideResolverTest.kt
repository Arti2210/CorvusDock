package ua.corvus.dock.feature.autohide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.gesture.GestureId

class AutoHideResolverTest {
    @Test
    fun defaultSettings_withoutSignalsHaveNoM11Reasons() {
        assertTrue(
            AutoHideResolver.reasons(AutoHideSettings(), AutoHideSignals()).isEmpty(),
        )
    }

    @Test
    fun fullscreenPolicyMapsToArbiterReasons() {
        val half = AutoHideResolver.reasons(
            AutoHideSettings(fullscreenPolicy = FullscreenPolicy.HALF_HIDE),
            AutoHideSignals(isFullscreen = true),
        )
        assertEquals(setOf(VisibilityReason.FULLSCREEN_HALF), half)

        val hidden = AutoHideResolver.reasons(
            AutoHideSettings(fullscreenPolicy = FullscreenPolicy.HIDE),
            AutoHideSignals(isFullscreen = true),
        )
        assertEquals(setOf(VisibilityReason.FULLSCREEN_HIDE), hidden)

        val shown = AutoHideResolver.reasons(
            AutoHideSettings(fullscreenPolicy = FullscreenPolicy.SHOW),
            AutoHideSignals(isFullscreen = true),
        )
        assertTrue(shown.isEmpty())
    }

    @Test
    fun landscapeUsesHideOnlyWhenEnabled() {
        assertTrue(
            AutoHideResolver.reasons(
                AutoHideSettings(hideInLandscape = false),
                AutoHideSignals(isLandscape = true),
            ).isEmpty(),
        )
        assertEquals(
            setOf(VisibilityReason.LANDSCAPE_HIDE),
            AutoHideResolver.reasons(
                AutoHideSettings(hideInLandscape = true),
                AutoHideSignals(isLandscape = true),
            ),
        )
    }

    @Test
    fun lockScreenDefaultHiddenAndCanBeDisabledInResolver() {
        assertEquals(
            setOf(VisibilityReason.KEYGUARD_LOCKED),
            AutoHideResolver.reasons(
                AutoHideSettings(),
                AutoHideSignals(isLocked = true),
            ),
        )
        assertTrue(
            AutoHideResolver.reasons(
                AutoHideSettings(hideOnLockScreen = false),
                AutoHideSignals(isLocked = true),
            ).isEmpty(),
        )
    }

    @Test
    fun selectedAppModesMapToReasons() {
        val base = AutoHideSettings()
        val hide = base.withProfile(
            AppProfile("com.example.bank", mode = AppVisibilityMode.HIDE),
        )
        assertEquals(
            setOf(VisibilityReason.SELECTED_APP_HIDE),
            AutoHideResolver.reasons(
                hide,
                AutoHideSignals(foregroundPackage = "com.example.bank"),
            ),
        )

        val half = base.withProfile(
            AppProfile("com.example.camera", mode = AppVisibilityMode.HALF_HIDE),
        )
        assertEquals(
            setOf(VisibilityReason.SELECTED_APP_HALF),
            AutoHideResolver.reasons(
                half,
                AutoHideSignals(foregroundPackage = "com.example.camera"),
            ),
        )

        val transparent = base.withProfile(
            AppProfile(
                "com.example.game",
                mode = AppVisibilityMode.TRANSPARENT,
                alpha = 0.4f,
            ),
        )
        assertTrue(
            AutoHideResolver.reasons(
                transparent,
                AutoHideSignals(foregroundPackage = "com.example.game"),
            ).isEmpty(),
        )
        assertEquals(
            0.4f,
            AutoHideResolver.alphaFor(transparent, "com.example.game"),
            0f,
        )
        assertEquals(
            1f,
            AutoHideResolver.alphaFor(transparent, "com.example.other"),
            0f,
        )
    }

    @Test
    fun homeHideOnlyWhenEnabledAndHomeSignal() {
        assertTrue(
            AutoHideResolver.reasons(
                AutoHideSettings(hideOnHome = false),
                AutoHideSignals(foregroundPackage = "com.example.home", isHome = true),
            ).isEmpty(),
        )
        assertEquals(
            setOf(VisibilityReason.HOME_SCREEN_HIDE),
            AutoHideResolver.reasons(
                AutoHideSettings(hideOnHome = true),
                AutoHideSignals(foregroundPackage = "com.example.home", isHome = true),
            ),
        )
    }

    @Test
    fun combinedSignalsAddAllRelevantReasons() {
        val settings = AutoHideSettings(
            fullscreenPolicy = FullscreenPolicy.HIDE,
            hideInLandscape = true,
            hideOnHome = true,
        ).withProfile(
            AppProfile(
                "com.example.game",
                mode = AppVisibilityMode.HALF_HIDE,
                alpha = 0.6f,
            ),
        )
        val reasons = AutoHideResolver.reasons(
            settings,
            AutoHideSignals(
                foregroundPackage = "com.example.game",
                isFullscreen = true,
                isLandscape = true,
                isLocked = true,
                isHome = true,
            ),
        )
        assertEquals(
            setOf(
                VisibilityReason.KEYGUARD_LOCKED,
                VisibilityReason.LANDSCAPE_HIDE,
                VisibilityReason.FULLSCREEN_HIDE,
                VisibilityReason.SELECTED_APP_HALF,
                VisibilityReason.HOME_SCREEN_HIDE,
            ),
            reasons,
        )
    }

    @Test
    fun profileGestureOverridesOnlyApplyToSelectedPackage() {
        val settings = AutoHideSettings().withProfile(
            AppProfile(
                "com.example.bank",
                gestureOverrides = mapOf(
                    GestureId.TAP to ActionId.NOTHING,
                    GestureId.HOLD_RELEASE to ActionId.BACK,
                ),
            ),
        )
        assertEquals(
            ActionId.NOTHING,
            AutoHideResolver.profileAction(settings, "com.example.bank", GestureId.TAP),
        )
        assertEquals(
            ActionId.BACK,
            AutoHideResolver.profileAction(
                settings,
                "com.example.bank",
                GestureId.HOLD_RELEASE,
            ),
        )
        assertNull(
            AutoHideResolver.profileAction(
                settings,
                "com.example.bank",
                GestureId.HOLD_LEFT,
            ),
        )
        assertNull(
            AutoHideResolver.profileAction(settings, "com.example.other", GestureId.TAP),
        )
        assertNull(AutoHideResolver.profileAction(settings, null, GestureId.TAP))
    }
}
