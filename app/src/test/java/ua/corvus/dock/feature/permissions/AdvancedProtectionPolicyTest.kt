package ua.corvus.dock.feature.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedProtectionPolicyTest {
    @Test
    fun belowApi36NeverReportsEnabledOrBanner() {
        for (reported in listOf(true, false, null)) {
            assertNull(AdvancedProtectionPolicy.isEnabled(35, reported))
            assertFalse(AdvancedProtectionPolicy.shouldShowBanner(35, reported))
            assertNull(AdvancedProtectionPolicy.onboardingHint(35, reported))
            val state = AdvancedProtectionPolicy.state(35, reported)
            assertNull(state.isEnabled)
            assertFalse(state.showBanner)
            assertNull(state.hint)
        }
    }

    @Test
    fun api36EnabledShowsBannerAndHint() {
        assertTrue(AdvancedProtectionPolicy.isEnabled(36, true) == true)
        assertTrue(AdvancedProtectionPolicy.shouldShowBanner(36, true))
        assertEquals(
            OnboardingHint.ADVANCED_PROTECTION,
            AdvancedProtectionPolicy.onboardingHint(36, true),
        )
        val state = AdvancedProtectionPolicy.state(36, true)
        assertEquals(true, state.isEnabled)
        assertTrue(state.showBanner)
        assertEquals(OnboardingHint.ADVANCED_PROTECTION, state.hint)
    }

    @Test
    fun api36DisabledDoesNotShowBannerOrHint() {
        assertEquals(false, AdvancedProtectionPolicy.isEnabled(36, false))
        assertFalse(AdvancedProtectionPolicy.shouldShowBanner(36, false))
        assertNull(AdvancedProtectionPolicy.onboardingHint(36, false))
        val state = AdvancedProtectionPolicy.state(36, false)
        assertEquals(false, state.isEnabled)
        assertFalse(state.showBanner)
        assertNull(state.hint)
    }

    @Test
    fun api36NullIsUnknownAndDoesNotShowBanner() {
        assertNull(AdvancedProtectionPolicy.isEnabled(36, null))
        assertFalse(AdvancedProtectionPolicy.shouldShowBanner(36, null))
        assertNull(AdvancedProtectionPolicy.onboardingHint(36, null))
        val state = AdvancedProtectionPolicy.state(36, null)
        assertNull(state.isEnabled)
        assertFalse(state.showBanner)
        assertNull(state.hint)
    }

    @Test
    fun higherApisKeepSameRules() {
        assertEquals(true, AdvancedProtectionPolicy.isEnabled(37, true))
        assertTrue(AdvancedProtectionPolicy.shouldShowBanner(37, true))
        assertFalse(AdvancedProtectionPolicy.shouldShowBanner(37, false))
        assertNull(AdvancedProtectionPolicy.isEnabled(37, null))
    }

    @Test
    fun restrictedSettingsHintsCoverSideloadAndPlayProtect() {
        assertEquals(
            listOf(OnboardingHint.RESTRICTED_SETTINGS, OnboardingHint.PLAY_PROTECT),
            AdvancedProtectionPolicy.restrictedSettingsHints(),
        )
    }
}
