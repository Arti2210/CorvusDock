package ua.corvus.dock.feature.autohide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.gesture.GestureId

class AutoHideModelsTest {
    @Test
    fun fullscreenPolicy_unknownFallsBackToDefault() {
        assertEquals(FullscreenPolicy.HALF_HIDE, FullscreenPolicy.DEFAULT)
        assertEquals(FullscreenPolicy.HIDE, FullscreenPolicy.fromId("hide"))
        assertNull(FullscreenPolicy.fromId("невідомо"))
        assertNull(FullscreenPolicy.fromId(null))
    }

    @Test
    fun appVisibilityMode_mapsToReasons() {
        assertEquals(VisibilityReason.SELECTED_APP_HIDE, AppVisibilityMode.HIDE.reason)
        assertEquals(
            VisibilityReason.SELECTED_APP_HALF,
            AppVisibilityMode.HALF_HIDE.reason,
        )
        assertNull(AppVisibilityMode.TRANSPARENT.reason)
        assertNull(AppVisibilityMode.fromId("bad"))
    }

    @Test
    fun appProfile_normalizesAlphaAndPackageName() {
        val profile = AppProfile(
            packageName = "  com.example.bank  ",
            alpha = 5f,
            gestureOverrides = mapOf(GestureId.TAP to ActionId.HOME),
        ).normalized()
        assertEquals("com.example.bank", profile.packageName)
        assertEquals(AppProfile.MAX_ALPHA, profile.alpha, 0f)
        assertEquals(ActionId.HOME, profile.gestureOverrides[GestureId.TAP])

        val nanProfile = AppProfile(
            packageName = "com.example.camera",
            alpha = Float.NaN,
        ).normalized()
        assertEquals(
            AppProfile.DEFAULT_TRANSPARENT_ALPHA,
            nanProfile.alpha,
            0f,
        )

        val lowProfile = AppProfile(
            packageName = "com.example.game",
            alpha = 0.01f,
        ).normalized()
        assertEquals(AppProfile.MIN_ALPHA, lowProfile.alpha, 0f)
    }

    @Test
    fun appProfile_alphaForModeOnlyDimsTransparentMode() {
        val transparent = AppProfile(
            packageName = "com.example.app",
            mode = AppVisibilityMode.TRANSPARENT,
            alpha = 0.5f,
        )
        assertEquals(0.5f, transparent.alphaForMode(), 0f)
        val hidden = transparent.copy(mode = AppVisibilityMode.HIDE)
        assertEquals(1f, hidden.alphaForMode(), 0f)
    }

    @Test
    fun profileOverrideActionsHideSplitScreenWhenUnavailable() {
        val withoutSplit = profileOverrideActions(splitScreenAvailable = false)
        assertFalse(withoutSplit.contains(ActionId.SPLIT_SCREEN))
        assertTrue(withoutSplit.contains(ActionId.BACK))

        val withSplit = profileOverrideActions(splitScreenAvailable = true)
        assertTrue(withSplit.contains(ActionId.SPLIT_SCREEN))
    }

    @Test
    fun autoHideSettings_withAndWithoutProfile() {
        val settings = AutoHideSettings()
        assertTrue(settings.profiles.isEmpty())

        val withProfile = settings.withProfile(AppProfile("com.example.app"))
        assertTrue(withProfile.profiles.containsKey("com.example.app"))
        assertEquals(
            "com.example.app",
            withProfile.profileFor("com.example.app")?.packageName,
        )

        val ignored = settings.withProfile(AppProfile("   "))
        assertTrue(ignored.profiles.isEmpty())

        val removed = withProfile.withoutProfile("com.example.app")
        assertFalse(removed.profiles.containsKey("com.example.app"))
    }
}
