package ua.corvus.dock.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class N02MotionTest {
    @Test
    fun defaultSpeedKeepsBaseDuration() {
        assertEquals(280, N02Motion.durationMs(280, FeedbackSettings(), false))
    }

    @Test
    fun fasterAnimationShortensDuration() {
        val feedback = FeedbackSettings(animationSpeed = 2f)
        assertEquals(110, N02Motion.durationMs(220, feedback, false))
    }

    @Test
    fun slowerAnimationLengthensDuration() {
        val feedback = FeedbackSettings(animationSpeed = 0.5f)
        assertEquals(560, N02Motion.durationMs(280, feedback, false))
    }

    @Test
    fun respectRemoveAnimationsMakesTransitionsInstant() {
        val feedback = FeedbackSettings(respectRemoveAnimations = true)
        assertEquals(0, N02Motion.durationMs(280, feedback, true))
    }

    @Test
    fun removeAnimationsIgnoredWhenSettingDisabled() {
        val feedback = FeedbackSettings(respectRemoveAnimations = false)
        assertEquals(280, N02Motion.durationMs(280, feedback, true))
    }

    @Test
    fun invalidSpeedFallsBackToDefault() {
        val feedback = FeedbackSettings(animationSpeed = Float.NaN)
        assertEquals(220, N02Motion.durationMs(220, feedback, false))
    }
}
