package ua.corvus.dock.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureExclusionMathTest {
    @Test
    fun rects_emptyWhenHidden() {
        val result = GestureExclusionMath.rects(
            viewWidth = 100,
            viewHeight = 100,
            density = 1f,
            touchable = ExclusionRect(10, 10, 90, 90),
            visible = false,
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun rects_emptyForInvalidInputs() {
        assertTrue(GestureExclusionMath.rects(0, 100, 1f, ExclusionRect(0, 0, 10, 10), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 0, 1f, ExclusionRect(0, 0, 10, 10), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(-5, 100, 1f, ExclusionRect(0, 0, 10, 10), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 100, 1f, null, true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 100, 0f, ExclusionRect(0, 0, 10, 10), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 100, -1f, ExclusionRect(0, 0, 10, 10), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 100, Float.NaN, ExclusionRect(0, 0, 10, 10), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 100, Float.POSITIVE_INFINITY, ExclusionRect(0, 0, 10, 10), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 100, 1f, ExclusionRect(50, 50, 50, 80), true).isEmpty())
        assertTrue(GestureExclusionMath.rects(100, 100, 1f, ExclusionRect(60, 10, 40, 80), true).isEmpty())
    }

    @Test
    fun rects_clampsTouchableToViewBounds() {
        val result = GestureExclusionMath.rects(
            viewWidth = 100,
            viewHeight = 100,
            density = 1f,
            touchable = ExclusionRect(-20, -10, 140, 130),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(0, 0, 100, 100)), result)
    }

    @Test
    fun rects_emptyWhenTouchableOutsideView() {
        val result = GestureExclusionMath.rects(
            viewWidth = 100,
            viewHeight = 100,
            density = 1f,
            touchable = ExclusionRect(-50, -50, -10, -10),
            visible = true,
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun rects_returnsSingleCircleBoundsWithinView() {
        val result = GestureExclusionMath.rects(
            viewWidth = 120,
            viewHeight = 120,
            density = 2f,
            touchable = ExclusionRect(18, 18, 102, 102),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(18, 18, 102, 102)), result)
    }

    @Test
    fun rects_clampsVerticalHeightTo200dpCentered() {
        val result = GestureExclusionMath.rects(
            viewWidth = 1000,
            viewHeight = 1000,
            density = 1f,
            touchable = ExclusionRect(10, 100, 90, 700),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(10, 300, 90, 500)), result)
        assertEquals(200, result.single().bottom - result.single().top)
        assertEquals(400, (result.single().top + result.single().bottom) / 2)
    }

    @Test
    fun rects_clamps200dpUsingDensity() {
        val result = GestureExclusionMath.rects(
            viewWidth = 1000,
            viewHeight = 1000,
            density = 2f,
            touchable = ExclusionRect(100, 100, 300, 900),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(100, 300, 300, 700)), result)
        assertEquals(400, result.single().bottom - result.single().top)
    }

    @Test
    fun rects_heightExactly200dpIsUnchanged() {
        val result = GestureExclusionMath.rects(
            viewWidth = 100,
            viewHeight = 1000,
            density = 1f,
            touchable = ExclusionRect(10, 100, 90, 300),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(10, 100, 90, 300)), result)
    }

    @Test
    fun rects_doesNotClampHorizontalSize() {
        val result = GestureExclusionMath.rects(
            viewWidth = 1000,
            viewHeight = 100,
            density = 1f,
            touchable = ExclusionRect(0, 10, 900, 90),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(0, 10, 900, 90)), result)
    }

    @Test
    fun rects_smallViewShorterThan200dpKeepsWholeBounds() {
        val result = GestureExclusionMath.rects(
            viewWidth = 80,
            viewHeight = 60,
            density = 3f,
            touchable = ExclusionRect(10, 5, 70, 55),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(10, 5, 70, 55)), result)
    }

    @Test
    fun rects_rotatedViewClampsToNewBounds() {
        val portrait = GestureExclusionMath.rects(
            viewWidth = 100,
            viewHeight = 200,
            density = 1f,
            touchable = ExclusionRect(10, 20, 90, 180),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(10, 20, 90, 180)), portrait)

        val landscape = GestureExclusionMath.rects(
            viewWidth = 200,
            viewHeight = 100,
            density = 1f,
            touchable = ExclusionRect(10, 20, 190, 180),
            visible = true,
        )
        assertEquals(listOf(ExclusionRect(10, 20, 190, 100)), landscape)
    }
}
