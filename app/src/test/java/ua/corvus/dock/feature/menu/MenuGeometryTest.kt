package ua.corvus.dock.feature.menu

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuGeometryTest {
    private val left = 0f
    private val top = 0f
    private val right = 1000f
    private val bottom = 2000f

    @Test
    fun edgeFromIdFallsBackToRight() {
        assertEquals(MenuEdge.LEFT, MenuGeometry.edgeFromId("left"))
        assertEquals(MenuEdge.TOP, MenuGeometry.edgeFromId("top"))
        assertEquals(MenuEdge.BOTTOM, MenuGeometry.edgeFromId("bottom"))
        assertEquals(MenuEdge.RIGHT, MenuGeometry.edgeFromId("right"))
        assertEquals(MenuEdge.RIGHT, MenuGeometry.edgeFromId("free"))
        assertEquals(MenuEdge.RIGHT, MenuGeometry.edgeFromId(null))
    }

    @Test
    fun anchorFollowsEdgeAndClampsFraction() {
        assertEquals(MenuPoint(0f, 1000f), MenuGeometry.anchorFor(MenuEdge.LEFT, 0.5f, left, top, right, bottom))
        assertEquals(MenuPoint(1000f, 1000f), MenuGeometry.anchorFor(MenuEdge.RIGHT, 0.5f, left, top, right, bottom))
        assertEquals(MenuPoint(500f, 0f), MenuGeometry.anchorFor(MenuEdge.TOP, 0.5f, left, top, right, bottom))
        assertEquals(MenuPoint(500f, 2000f), MenuGeometry.anchorFor(MenuEdge.BOTTOM, 0.5f, left, top, right, bottom))
        assertEquals(MenuPoint(0f, 0f), MenuGeometry.anchorFor(MenuEdge.LEFT, -1f, left, top, right, bottom))
        assertEquals(MenuPoint(1000f, 2000f), MenuGeometry.anchorFor(MenuEdge.BOTTOM, 2f, left, top, right, bottom))
    }

    @Test
    fun fanOpensInwardFromEveryEdge() {
        val radius = 120f
        val anchor = MenuPoint(500f, 1000f)

        val fromLeft = MenuGeometry.fanPositions(MenuEdge.LEFT, anchor.x, anchor.y, radius, 5)
        val fromRight = MenuGeometry.fanPositions(MenuEdge.RIGHT, anchor.x, anchor.y, radius, 5)
        val fromTop = MenuGeometry.fanPositions(MenuEdge.TOP, anchor.x, anchor.y, radius, 5)
        val fromBottom = MenuGeometry.fanPositions(MenuEdge.BOTTOM, anchor.x, anchor.y, radius, 5)

        assertEquals(5, fromLeft.size)
        assertTrue(fromLeft.all { it.x > anchor.x })
        assertTrue(fromRight.all { it.x < anchor.x })
        assertTrue(fromTop.all { it.y > anchor.y })
        assertTrue(fromBottom.all { it.y < anchor.y })

        for (points in listOf(fromLeft, fromRight, fromTop, fromBottom)) {
            for (point in points) {
                val distance = hypot(point.x - anchor.x, point.y - anchor.y)
                assertEquals(radius, distance, 0.05f)
            }
        }
    }

    @Test
    fun singleSlotFanIsCentered() {
        val anchor = MenuPoint(100f, 100f)
        val points = MenuGeometry.fanPositions(MenuEdge.LEFT, anchor.x, anchor.y, 50f, 1)
        assertEquals(1, points.size)
        assertEquals(150f, points[0].x, 0.05f)
        assertEquals(100f, points[0].y, 0.05f)
    }

    @Test
    fun emptyFanHasNoPoints() {
        assertTrue(MenuGeometry.fanPositions(MenuEdge.RIGHT, 0f, 0f, 10f, 0).isEmpty())
    }
}
