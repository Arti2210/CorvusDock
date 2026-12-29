package ua.corvus.dock.feature.appearance

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.settings.DockShape

class DockShapeGeometryTest {
    @Test
    fun circleContainsOnlyWithinRadius() {
        val shape = DockShape.CIRCLE
        assertTrue(DockShapeGeometry.contains(shape, 50f, 50f, 50f, 50f, 40f))
        assertTrue(DockShapeGeometry.contains(shape, 90f, 50f, 50f, 50f, 40f))
        assertFalse(DockShapeGeometry.contains(shape, 91f, 50f, 50f, 50f, 40f))
        assertFalse(DockShapeGeometry.contains(shape, 80f, 80f, 50f, 50f, 40f))
        assertFalse(DockShapeGeometry.contains(shape, 50f, 50f, 50f, 50f, 0f))
    }

    @Test
    fun squircleHoldsCornersDifferentlyFromCircle() {
        val shape = DockShape.SQUIRCLE
        assertTrue(DockShapeGeometry.contains(shape, 50f, 50f, 50f, 50f, 40f))
        assertTrue(DockShapeGeometry.contains(shape, 80f, 80f, 50f, 50f, 40f))
        assertFalse(DockShapeGeometry.contains(shape, 86f, 86f, 50f, 50f, 40f))
        assertTrue(DockShapeGeometry.contains(shape, 90f, 50f, 50f, 50f, 40f))
    }

    @Test
    fun hexagonHasFlatTopEdges() {
        val shape = DockShape.HEXAGON
        assertTrue(DockShapeGeometry.contains(shape, 50f, 50f, 50f, 50f, 40f))
        assertTrue(DockShapeGeometry.contains(shape, 88f, 50f, 50f, 50f, 40f))
        assertTrue(DockShapeGeometry.contains(shape, 50f, 82f, 50f, 50f, 40f))
        assertFalse(DockShapeGeometry.contains(shape, 50f, 90f, 50f, 50f, 40f))
        assertFalse(DockShapeGeometry.contains(shape, 75f, 82f, 50f, 50f, 40f))
    }

    @Test
    fun capsuleIsPillShaped() {
        val shape = DockShape.CAPSULE
        assertTrue(DockShapeGeometry.contains(shape, 50f, 50f, 50f, 50f, 40f))
        assertTrue(DockShapeGeometry.contains(shape, 88f, 50f, 50f, 50f, 40f))
        assertTrue(DockShapeGeometry.contains(shape, 50f, 76f, 50f, 50f, 40f))
        assertFalse(DockShapeGeometry.contains(shape, 50f, 80f, 50f, 50f, 40f))
    }

    @Test
    fun bandsCoverCenterAndStayInsideWindow() {
        val width = 200
        val height = 200
        val radius = 80f
        for (shape in DockShape.entries) {
            val bands = DockShapeGeometry.bands(shape, width, height, radius)
            assertTrue("Немає смуг для $shape", bands.isNotEmpty())
            assertTrue(
                "Смуги мають лежати в межах вікна для $shape",
                bands.all {
                    it.left >= 0 && it.top >= 0 &&
                        it.right <= width && it.bottom <= height && it.right > it.left
                },
            )
            val centerBand = bands.firstOrNull { it.top <= 100 && it.bottom > 100 }
            assertTrue("Немає центральної смуги для $shape", centerBand != null)
            assertTrue(centerBand!!.left <= 100 && centerBand.right >= 100)
        }
    }

    @Test
    fun capsuleTouchAreaIsShorterVertically() {
        val circle = DockShapeGeometry.bands(DockShape.CIRCLE, 200, 200, 80f)
        val capsule = DockShapeGeometry.bands(DockShape.CAPSULE, 200, 200, 80f)
        val circleHeight = circle.maxOf { it.bottom } - circle.minOf { it.top }
        val capsuleHeight = capsule.maxOf { it.bottom } - capsule.minOf { it.top }
        assertTrue(capsuleHeight < circleHeight)
    }
}
