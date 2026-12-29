package ua.corvus.dock.feature.position

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.overlay.Insets4
import ua.corvus.dock.overlay.Pos
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge
import ua.corvus.dock.settings.PositionSettings

class PositionGeometryTest {
    private val portrait = PositionViewport(
        width = 1080,
        height = 2400,
        insets = Insets4(left = 40, top = 100, right = 30, bottom = 80),
    )
    private val landscape = PositionViewport(
        width = 2400,
        height = 1080,
        insets = Insets4(left = 80, top = 40, right = 100, bottom = 30),
    )
    private val windowW = 200
    private val windowH = 200

    @Test
    fun placeAtAnchor_allEdgesAndInset() {
        assertEquals(
            Pos(40, 605),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.LEFT, 0.25f),
                portrait, windowW, windowH, 0,
            ),
        )
        assertEquals(
            Pos(850, 1312),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.RIGHT, 0.6f),
                portrait, windowW, windowH, 0,
            ),
        )
        assertEquals(
            Pos(445, 100),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.TOP, 0.5f),
                portrait, windowW, windowH, 0,
            ),
        )
        assertEquals(
            Pos(850, 2120),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.BOTTOM, 1f),
                portrait, windowW, windowH, 0,
            ),
        )
        assertEquals(
            Pos(838, 1310),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.RIGHT, 0.6f),
                portrait, windowW, windowH, 12,
            ),
        )
    }

    @Test
    fun placeAtAnchor_freeUsesClampedFreePositionOrCenter() {
        assertEquals(
            Pos(445, 1110),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.FREE, 0f),
                portrait, windowW, windowH, 0,
            ),
        )
        assertEquals(
            Pos(850, 2120),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.FREE, 0f),
                portrait, windowW, windowH, 0,
                freePosition = Pos(5000, 5000),
            ),
        )
    }

    @Test
    fun center_returnsMiddleOfSafeArea() {
        assertEquals(
            Pos(445, 1110),
            PositionGeometry.center(portrait, windowW, windowH, 0),
        )
    }

    @Test
    fun anchorFromPosition_usesEdgeAxisOnly() {
        val right = PositionGeometry.anchorFromPosition(
            DockEdge.RIGHT,
            Pos(850, 1312),
            portrait, windowW, windowH, 0,
        )
        assertEquals(DockEdge.RIGHT, right.edge)
        assertEquals(0.6f, right.fraction, 0.001f)

        val bottom = PositionGeometry.anchorFromPosition(
            DockEdge.BOTTOM,
            Pos(445, 2000),
            portrait, windowW, windowH, 0,
        )
        assertEquals(DockEdge.BOTTOM, bottom.edge)
        assertEquals(0.5f, bottom.fraction, 0.001f)

        val free = PositionGeometry.anchorFromPosition(
            DockEdge.FREE,
            Pos(445, 2000),
            portrait, windowW, windowH, 0,
        )
        assertEquals(DockAnchor(DockEdge.FREE, 0f), free)
    }

    @Test
    fun snap_leftRightModeSnapsOnlyToSideEdges() {
        val snapped = PositionGeometry.snap(
            Pos(800, 1300),
            portrait, windowW, windowH, 0,
            SnapMode.LEFT_RIGHT,
        )
        assertEquals(DockEdge.RIGHT, snapped.anchor.edge)
        assertEquals(0.594f, snapped.anchor.fraction, 0.002f)
        assertEquals(Pos(850, 1300), snapped.position)

        val topish = PositionGeometry.snap(
            Pos(400, 150),
            portrait, windowW, windowH, 0,
            SnapMode.LEFT_RIGHT,
        )
        assertEquals(DockEdge.LEFT, topish.anchor.edge)
        assertEquals(Pos(40, 150), topish.position)
    }

    @Test
    fun snap_fourEdgesCanChooseTopAndBottom() {
        val top = PositionGeometry.snap(
            Pos(400, 150),
            portrait, windowW, windowH, 0,
            SnapMode.FOUR_EDGES,
        )
        assertEquals(DockEdge.TOP, top.anchor.edge)
        assertEquals(Pos(400, 100), top.position)

        val bottom = PositionGeometry.snap(
            Pos(700, 2100),
            portrait, windowW, windowH, 0,
            SnapMode.FOUR_EDGES,
        )
        assertEquals(DockEdge.BOTTOM, bottom.anchor.edge)
        assertEquals(Pos(700, 2120), bottom.position)
    }

    @Test
    fun snap_freeDoesNotMoveToEdge() {
        val snapped = PositionGeometry.snap(
            Pos(500, 777),
            portrait, windowW, windowH, 0,
            SnapMode.FREE,
        )
        assertEquals(DockEdge.FREE, snapped.anchor.edge)
        assertEquals(0f, snapped.anchor.fraction, 0f)
        assertEquals(Pos(500, 777), snapped.position)
    }

    @Test
    fun applyDrag_respectsLockAndClamps() {
        val start = Pos(500, 800)
        assertEquals(
            Pos(850, 300),
            PositionGeometry.applyDrag(
                start, 1000f, -500f, portrait, windowW, windowH, 0,
                positionLocked = false,
            ),
        )
        assertEquals(
            start,
            PositionGeometry.applyDrag(
                start, 1000f, -500f, portrait, windowW, windowH, 0,
                positionLocked = true,
            ),
        )
    }

    @Test
    fun keyboardAdjustment_liftsButKeepsSavedBase() {
        val base = Pos(850, 2120)
        val lifted = PositionGeometry.keyboardAdjustment(
            base, keyboardTopPx = 1600, portrait, windowW, windowH, 0,
            avoidKeyboard = true,
        )
        assertTrue(lifted.lifted)
        assertEquals(base, lifted.basePosition)
        assertEquals(Pos(850, 1400), lifted.visualPosition)

        val closed = PositionGeometry.keyboardAdjustment(
            base, keyboardTopPx = 0, portrait, windowW, windowH, 0,
            avoidKeyboard = true,
        )
        assertFalse(closed.lifted)
        assertEquals(base, closed.basePosition)
        assertEquals(base, closed.visualPosition)

        val disabled = PositionGeometry.keyboardAdjustment(
            base, keyboardTopPx = 1600, portrait, windowW, windowH, 0,
            avoidKeyboard = false,
        )
        assertFalse(disabled.lifted)
        assertEquals(base, disabled.visualPosition)
    }

    @Test
    fun halfHideOffset_movesHalfWindowOutOnAllEdges() {
        assertEquals(Pos(-100, 0), PositionGeometry.halfHideOffset(DockEdge.LEFT, 200, 200))
        assertEquals(Pos(100, 0), PositionGeometry.halfHideOffset(DockEdge.RIGHT, 200, 200))
        assertEquals(Pos(0, -100), PositionGeometry.halfHideOffset(DockEdge.TOP, 200, 200))
        assertEquals(Pos(0, 100), PositionGeometry.halfHideOffset(DockEdge.BOTTOM, 200, 200))
        assertEquals(Pos(0, 0), PositionGeometry.halfHideOffset(DockEdge.FREE, 200, 200))
        assertEquals(Pos(-50, 0), PositionGeometry.halfHideOffset(DockEdge.LEFT, 200, 200, 0.25f))
    }

    @Test
    fun orientation_keepsSeparateAnchorsAndStaysOnScreen() {
        val settings = PositionSettings(
            portrait = DockAnchor(DockEdge.LEFT, 0.25f),
            landscape = DockAnchor(DockEdge.BOTTOM, 0.8f),
        )
        assertEquals(
            Pos(40, 605),
            PositionGeometry.placeForOrientation(
                settings, landscape = false, portrait, windowW, windowH, 0,
            ),
        )
        assertEquals(
            Pos(1696, 850),
            PositionGeometry.placeForOrientation(
                settings, landscape = true, landscape, windowW, windowH, 0,
            ),
        )
        val resized = PositionGeometry.placeForOrientation(
            PositionSettings(portrait = DockAnchor(DockEdge.RIGHT, 0.6f)),
            landscape = true,
            landscape,
            windowW,
            windowH,
            0,
        )
        assertEquals(Pos(2100, 526), resized)
        val bounds = PositionGeometry.safeBounds(landscape, windowW, windowH, 0)
        assertTrue(resized.x in bounds.minX..bounds.maxX)
        assertTrue(resized.y in bounds.minY..bounds.maxY)
    }

    @Test
    fun degenerateSafeArea_staysAtLowerBound() {
        val tiny = PositionViewport(100, 100, Insets4(10, 15, 20, 25))
        assertEquals(
            Pos(10, 15),
            PositionGeometry.clamp(Pos(500, 500), tiny, 200, 200, 0),
        )
        assertEquals(
            Pos(10, 15),
            PositionGeometry.placeAtAnchor(
                DockAnchor(DockEdge.RIGHT, 0.6f),
                tiny, 200, 200, 0,
            ),
        )
    }

    @Test
    fun roundedCornerKeepsWindowInsideCornerCircle() {
        val viewport = PositionViewport(
            width = 1080,
            height = 2400,
            insets = Insets4(0, 0, 0, 0),
            cornerRadiusPx = 120,
        )
        val topLeft = PositionGeometry.placeAtAnchor(
            DockAnchor(DockEdge.LEFT, 0f),
            viewport,
            windowW,
            windowH,
            0,
        )
        assertTrue(topLeft.x > 0 || topLeft.y > 0)
        assertFalse(topLeft == Pos(0, 0))
        val bottomRight = PositionGeometry.placeAtAnchor(
            DockAnchor(DockEdge.RIGHT, 1f),
            viewport,
            windowW,
            windowH,
            0,
        )
        val right = 1080 - windowW
        val bottom = 2400 - windowW
        assertTrue(bottomRight.x < right || bottomRight.y < bottom)
    }

    @Test
    fun freeFractionAndPositionRoundTrip() {
        val free = PositionGeometry.freeFraction(
            Pos(445, 1312),
            portrait,
            windowW,
            windowH,
            0,
        )
        assertEquals(0.5f, free.x, 0.01f)
        assertEquals(0.6f, free.y, 0.01f)
        val pos = PositionGeometry.freePosition(
            free,
            portrait,
            windowW,
            windowH,
            0,
        )
        assertEquals(445, pos.x)
        assertEquals(1312, pos.y)
    }

    @Test
    fun hideTargetIsBottomBandOfSafeArea() {
        assertFalse(
            PositionGeometry.isOverHideTarget(
                Pos(445, 1000), portrait, windowW, windowH, 0,
            ),
        )
        assertTrue(
            PositionGeometry.isOverHideTarget(
                Pos(445, 2100), portrait, windowW, windowH, 0,
            ),
        )
    }
}
