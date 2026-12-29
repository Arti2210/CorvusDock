package ua.corvus.dock.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CircleTouchRegionTest {
    @Test
    fun bands_emptyForInvalidInput() {
        assertTrue(CircleTouchRegion.bands(0, 100, 40f).isEmpty())
        assertTrue(CircleTouchRegion.bands(100, 0, 40f).isEmpty())
        assertTrue(CircleTouchRegion.bands(100, 100, 0f).isEmpty())
        assertTrue(CircleTouchRegion.bands(100, 100, -5f).isEmpty())
    }

    @Test
    fun bands_coverCircleRowsWithinBounds() {
        val bands = CircleTouchRegion.bands(100, 100, 40f)

        assertEquals(80, bands.size)
        assertEquals(10, bands.first().top)
        assertEquals(90, bands.last().bottom)
        assertTrue(bands.all { it.left >= 0 && it.right <= 100 && it.right > it.left })
        assertEquals(TouchBand(10, 49, 90, 50), bands.first { it.top == 49 })
        assertEquals(TouchBand(10, 50, 90, 51), bands.first { it.top == 50 })
    }

    @Test
    fun bands_narrowNearEdgesAndWidestAtCenter() {
        val bands = CircleTouchRegion.bands(100, 100, 40f)
        val widths = bands.associate { it.top to (it.right - it.left) }

        assertTrue(widths.getValue(49) > widths.getValue(25))
        assertTrue(widths.getValue(49) > widths.getValue(75))
        assertTrue(widths.getValue(25) >= widths.getValue(10))
        assertTrue(bands.none { it.top < 10 || it.top >= 90 })
    }

    @Test
    fun bands_clampToWindowBounds() {
        val bands = CircleTouchRegion.bands(50, 50, 100f)

        assertEquals(50, bands.size)
        assertTrue(bands.all { it.left == 0 && it.right == 50 })
    }

    @Test
    fun bands_oddSizeCenterRowsAreSymmetric() {
        val bands = CircleTouchRegion.bands(51, 51, 20f)

        assertEquals(39, bands.size)
        assertEquals(6, bands.first().top)
        assertEquals(45, bands.last().bottom)
        assertTrue(bands.all { (it.left + it.right) == 51 })
    }
}
