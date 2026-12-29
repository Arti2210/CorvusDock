package ua.corvus.dock.feature.advanced

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeRingModelTest {
    @Test
    fun normalizeLevel_handlesCommonAndInvalidValues() {
        assertEquals(50, ChargeRingModel.normalizeLevel(50, 100))
        assertEquals(100, ChargeRingModel.normalizeLevel(120, 100))
        assertEquals(0, ChargeRingModel.normalizeLevel(0, 100))
        assertEquals(0, ChargeRingModel.normalizeLevel(-5, 100))
        assertEquals(0, ChargeRingModel.normalizeLevel(50, 0))
        assertEquals(0, ChargeRingModel.normalizeLevel(50, -1))
        assertEquals(50, ChargeRingModel.normalizeLevel(1, 2))
        assertEquals(33, ChargeRingModel.normalizeLevel(1, 3))
    }

    @Test
    fun sweepDegrees_clampsToFullCircle() {
        assertEquals(0f, ChargeRingModel.sweepDegrees(-10), 0f)
        assertEquals(180f, ChargeRingModel.sweepDegrees(50), 0f)
        assertEquals(360f, ChargeRingModel.sweepDegrees(100), 0f)
        assertEquals(360f, ChargeRingModel.sweepDegrees(500), 0f)
    }

    @Test
    fun state_buildsAllFields() {
        val state = ChargeRingModel.state(level = 75, scale = 100, charging = true, enabled = true)
        assertEquals(75, state.levelPercent)
        assertEquals(270f, state.sweepDegrees, 0f)
        assertTrue(state.charging)
        assertTrue(state.enabled)
    }

    @Test
    fun state_disabledStillReportsLevel() {
        val state = ChargeRingModel.state(level = 20, scale = 100, charging = false, enabled = false)
        assertEquals(20, state.levelPercent)
        assertEquals(72f, state.sweepDegrees, 0f)
        assertFalse(state.charging)
        assertFalse(state.enabled)
    }

    @Test
    fun defaultState_isEmptyAndDisabled() {
        val state = ChargeRingState()
        assertEquals(0, state.levelPercent)
        assertEquals(0f, state.sweepDegrees, 0f)
        assertFalse(state.charging)
        assertFalse(state.enabled)
    }
}
