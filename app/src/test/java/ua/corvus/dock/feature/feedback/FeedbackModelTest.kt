package ua.corvus.dock.feature.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.settings.FeedbackSettings
import ua.corvus.dock.settings.SettingsCodec
import ua.corvus.dock.settings.SettingsKeys

class FeedbackModelTest {
    @Test
    fun jsonRoundTripKeepsPrimitiveValues() {
        val original = SettingsJsonExport(
            settings = linkedMapOf(
                "text" to "Привіт \"світ\"\n\\test",
                "int" to 42,
                "float" to 0.6,
                "long" to 9_000_000_000L,
                "flag" to true,
                "nothing" to null,
            ),
        )
        val encoded = SettingsJsonCodec.encode(original)
        val decoded = SettingsJsonCodec.decode(encoded)
        assertEquals(original.formatVersion, decoded?.formatVersion)
        assertEquals(original.settings, decoded?.settings)
    }

    @Test
    fun jsonRejectsInvalidPayloads() {
        assertNull(SettingsJsonCodec.decode(""))
        assertNull(SettingsJsonCodec.decode("{broken"))
        assertNull(SettingsJsonCodec.decode("[]"))
        assertNull(SettingsJsonCodec.decode("""{"format":"other","formatVersion":1,"settings":{}}"""))
        assertNull(SettingsJsonCodec.decode("""{"format":"corvusdock.settings","formatVersion":99,"settings":{}}"""))
    }

    @Test
    fun feedbackCodecDefaultsAndRoundTrip() {
        val defaults = SettingsCodec.decode(emptyMap()).feedback
        assertEquals(FeedbackSettings(), defaults)
        assertTrue(defaults.hapticsEnabled)
        assertFalse(defaults.soundEnabled)
        assertTrue(defaults.respectRemoveAnimations)
        assertEquals(1f, defaults.animationSpeed)

        val custom = FeedbackSettings(
            hapticsEnabled = false,
            tapStrength = 25,
            tapDurationMs = 10,
            holdStrength = 90,
            holdDurationMs = 50,
            soundEnabled = true,
            animationSpeed = 1.5f,
            respectRemoveAnimations = false,
        )
        val encoded = SettingsCodec.encode(
            ua.corvus.dock.settings.DockSettings(feedback = custom),
        )
        assertEquals(custom, SettingsCodec.decode(encoded).feedback)
    }

    @Test
    fun feedbackCodecClampsAndRejectsBrokenValues() {
        val raw = mapOf(
            SettingsKeys.FEEDBACK_HAPTICS_ENABLED to "так",
            SettingsKeys.FEEDBACK_TAP_STRENGTH to 500,
            SettingsKeys.FEEDBACK_TAP_DURATION_MS to 33.5f,
            SettingsKeys.FEEDBACK_HOLD_STRENGTH to 0,
            SettingsKeys.FEEDBACK_HOLD_DURATION_MS to -10,
            SettingsKeys.FEEDBACK_ANIMATION_SPEED to Float.NaN,
            SettingsKeys.FEEDBACK_RESPECT_REMOVE_ANIMATIONS to 1,
        )
        val feedback = SettingsCodec.decode(raw).feedback
        assertTrue(feedback.hapticsEnabled)
        assertEquals(FeedbackSettings.MAX_STRENGTH, feedback.tapStrength)
        assertEquals(FeedbackSettings.DEFAULT_TAP_DURATION_MS, feedback.tapDurationMs)
        assertEquals(FeedbackSettings.MIN_STRENGTH, feedback.holdStrength)
        assertEquals(FeedbackSettings.MIN_DURATION_MS, feedback.holdDurationMs)
        assertEquals(FeedbackSettings.DEFAULT_ANIMATION_SPEED, feedback.animationSpeed)
        assertTrue(feedback.respectRemoveAnimations)
    }

    @Test
    fun tuningConvertsStrengthAndSpeed() {
        assertEquals(255, FeedbackTuning.amplitudeForStrength(100))
        assertEquals(128, FeedbackTuning.amplitudeForStrength(50))
        assertEquals(3, FeedbackTuning.amplitudeForStrength(1))
        assertEquals(255, FeedbackTuning.amplitudeForStrength(500))
        assertEquals(3, FeedbackTuning.amplitudeForStrength(-5))

        assertEquals(50L, FeedbackTuning.scaledDuration(100L, 2f))
        assertEquals(200L, FeedbackTuning.scaledDuration(100L, 0.5f))
        assertEquals(100L, FeedbackTuning.scaledDuration(100L, 0f))
        assertEquals(100L, FeedbackTuning.scaledDuration(100L, Float.NaN))
        assertEquals(1L, FeedbackTuning.scaledDuration(1L, 2f))

        assertFalse(FeedbackTuning.animationsActive(true, false))
        assertTrue(FeedbackTuning.animationsActive(false, false))
        assertTrue(FeedbackTuning.animationsActive(true, true))
    }
}
