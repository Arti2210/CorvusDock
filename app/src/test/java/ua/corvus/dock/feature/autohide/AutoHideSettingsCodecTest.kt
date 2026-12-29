package ua.corvus.dock.feature.autohide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId

class AutoHideSettingsCodecTest {
    @Test
    fun emptyConfig_returnsDefaults() {
        val settings = AutoHideSettingsCodec.decode(emptyMap())
        assertEquals(FullscreenPolicy.HALF_HIDE, settings.fullscreenPolicy)
        assertFalse(settings.hideInLandscape)
        assertTrue(settings.hideOnLockScreen)
        assertFalse(settings.hideOnHome)
        assertTrue(settings.profiles.isEmpty())
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val original = AutoHideSettings(
            fullscreenPolicy = FullscreenPolicy.HIDE,
            hideInLandscape = true,
            hideOnLockScreen = false,
            hideOnHome = true,
            profiles = mapOf(
                "com.example.bank" to AppProfile(
                    packageName = "com.example.bank",
                    mode = AppVisibilityMode.HIDE,
                    alpha = 0.5f,
                    gestureOverrides = mapOf(
                        GestureId.TAP to ActionId.NOTHING,
                        GestureId.HOLD_RELEASE to ActionId.BACK,
                    ),
                ),
                "com.example.game" to AppProfile(
                    packageName = "com.example.game",
                    mode = AppVisibilityMode.TRANSPARENT,
                    alpha = 0.25f,
                ),
            ),
        )
        val encoded = AutoHideSettingsCodec.encode(original)
        assertEquals(
            AutoHideSettingsCodec.SCHEMA_VERSION,
            encoded[AutoHideSettingsCodec.KEY_SCHEMA],
        )
        val decoded = AutoHideSettingsCodec.decode(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun brokenValues_fallBackToDefaults() {
        val raw = mapOf(
            AutoHideSettingsCodec.KEY_FULLSCREEN to "unknown",
            AutoHideSettingsCodec.KEY_LANDSCAPE to "true",
            AutoHideSettingsCodec.KEY_LOCKSCREEN to 42,
            AutoHideSettingsCodec.KEY_HOME to null,
        )
        val settings = AutoHideSettingsCodec.decode(raw)
        assertEquals(FullscreenPolicy.DEFAULT, settings.fullscreenPolicy)
        assertFalse(settings.hideInLandscape)
        assertTrue(settings.hideOnLockScreen)
        assertFalse(settings.hideOnHome)
    }

    @Test
    fun profileBrokenModeAndAlphaFallBack() {
        val base = AutoHideSettingsCodec.PROFILE_PREFIX + "com.example.app"
        val raw = mapOf(
            base + AutoHideSettingsCodec.SUFFIX_MODE to "bad_mode",
            base + AutoHideSettingsCodec.SUFFIX_ALPHA to 99f,
            base + AutoHideSettingsCodec.SUFFIX_GESTURE_PREFIX + GestureId.TAP.id to
                "not_an_action",
        )
        val profile = AutoHideSettingsCodec.decode(raw)
            .profileFor("com.example.app")
        assertEquals(AppVisibilityMode.DEFAULT, profile?.mode)
        assertEquals(AppProfile.MAX_ALPHA, profile?.alpha ?: 0f, 0f)
        assertTrue(profile?.gestureOverrides?.isEmpty() == true)
    }

    @Test
    fun profileNonFiniteAlphaAndInvalidPackageIgnored() {
        val base = AutoHideSettingsCodec.PROFILE_PREFIX + "com.example.app"
        val invalidBase = AutoHideSettingsCodec.PROFILE_PREFIX + "com.example bad"
        val raw = mapOf(
            base + AutoHideSettingsCodec.SUFFIX_MODE to AppVisibilityMode.TRANSPARENT.id,
            base + AutoHideSettingsCodec.SUFFIX_ALPHA to Float.NaN,
            invalidBase + AutoHideSettingsCodec.SUFFIX_MODE to AppVisibilityMode.HIDE.id,
        )
        val settings = AutoHideSettingsCodec.decode(raw)
        val profile = settings.profileFor("com.example.app")
        assertEquals(AppVisibilityMode.TRANSPARENT, profile?.mode)
        assertEquals(
            AppProfile.DEFAULT_TRANSPARENT_ALPHA,
            profile?.alpha ?: 0f,
            0f,
        )
        assertFalse(settings.profiles.containsKey("com.example bad"))
    }

    @Test
    fun encodeSortsPackagesDeterministically() {
        val settings = AutoHideSettings(
            profiles = mapOf(
                "com.example.zeta" to AppProfile("com.example.zeta"),
                "com.example.alpha" to AppProfile("com.example.alpha"),
            ),
        )
        val keys = AutoHideSettingsCodec.encode(settings).keys.toList()
        val alphaIndex = keys.indexOf(
            AutoHideSettingsCodec.PROFILE_PREFIX + "com.example.alpha" +
                AutoHideSettingsCodec.SUFFIX_MODE,
        )
        val zetaIndex = keys.indexOf(
            AutoHideSettingsCodec.PROFILE_PREFIX + "com.example.zeta" +
                AutoHideSettingsCodec.SUFFIX_MODE,
        )
        assertTrue(alphaIndex >= 0)
        assertTrue(zetaIndex > alphaIndex)
    }
}
