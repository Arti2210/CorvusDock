package ua.corvus.dock.feature.size

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SizeModelTest {
    @Test
    fun sizeFromSlider_endpointsAndMiddle() {
        assertEquals(20, SizeModel.sizeFromSlider(0f))
        assertEquals(34, SizeModel.sizeFromSlider(0.5f))
        assertEquals(88, SizeModel.sizeFromSlider(1f))
    }

    @Test
    fun sizeFromSlider_piecewiseLinearFormula() {
        assertEquals(27, SizeModel.sizeFromSlider(0.25f))
        assertEquals(47, SizeModel.sizeFromSlider(0.62f))
        assertEquals(61, SizeModel.sizeFromSlider(0.75f))
    }

    @Test
    fun sizeFromSlider_clampsOutOfRangeAndNaN() {
        assertEquals(20, SizeModel.sizeFromSlider(-1f))
        assertEquals(88, SizeModel.sizeFromSlider(2f))
        assertEquals(34, SizeModel.sizeFromSlider(Float.NaN))
    }

    @Test
    fun sliderFromSize_endpointsAndMiddle() {
        assertEquals(0f, SizeModel.sliderFromSize(20f), 0.0001f)
        assertEquals(0.5f, SizeModel.sliderFromSize(34f), 0.0001f)
        assertEquals(1f, SizeModel.sliderFromSize(88f), 0.0001f)
    }

    @Test
    fun sliderFromSize_clampsOutOfRangeAndNaN() {
        assertEquals(0f, SizeModel.sliderFromSize(5f), 0.0001f)
        assertEquals(1f, SizeModel.sliderFromSize(500f), 0.0001f)
        assertEquals(0.5f, SizeModel.sliderFromSize(Float.NaN), 0.0001f)
    }

    @Test
    fun roundTripThroughBothFunctions() {
        for (size in SizeModel.MIN_DIAMETER_DP..SizeModel.MAX_DIAMETER_DP) {
            val slider = SizeModel.sliderFromSize(size.toFloat())
            assertEquals(size, SizeModel.sizeFromSlider(slider))
        }
        for (step in 0..100) {
            val slider = step / 100f
            val size = SizeModel.sizeFromSlider(slider)
            val back = SizeModel.sliderFromSize(size.toFloat())
            assertEquals(size, SizeModel.sizeFromSlider(back))
        }
    }

    @Test
    fun normalizedDiameter_roundsAndClamps() {
        assertEquals(20f, SizeModel.normalizedDiameter(12f), 0f)
        assertEquals(88f, SizeModel.normalizedDiameter(100f), 0f)
        assertEquals(43f, SizeModel.normalizedDiameter(42.6f), 0f)
        assertEquals(34f, SizeModel.normalizedDiameter(Float.NaN), 0f)
    }

    @Test
    fun margin_coversShadowAndPressScale() {
        for (size in SizeModel.MIN_DIAMETER_DP..SizeModel.MAX_DIAMETER_DP) {
            val diameter = size.toFloat()
            val radius = diameter / 2f
            val margin = SizeModel.marginForDiameter(diameter)
            assertTrue("margin >= 0.40R для $size dp", margin >= 0.40f * radius)
            assertTrue(
                "margin покриває тінь 1.4R з масштабом 1.06 для $size dp",
                radius + margin >= 1.4f * 1.06f * radius,
            )
        }
    }
}
