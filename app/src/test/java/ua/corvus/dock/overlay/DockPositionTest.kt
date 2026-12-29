package ua.corvus.dock.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class DockPositionTest {
    private val portraitDisplayW = 1080
    private val portraitDisplayH = 2400
    private val windowW = 200
    private val windowH = 200
    private val portraitInsets = Insets4(left = 40, top = 100, right = 30, bottom = 80)

    @Test
    fun clamp_keepsPositionInsideBoundsWithInsets() {
        val inside = Pos(500, 1200)
        assertEquals(
            inside,
            clamp(inside, portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
        )
        assertEquals(
            Pos(40, 100),
            clamp(Pos(-100, -100), portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
        )
        assertEquals(
            Pos(850, 2120),
            clamp(Pos(5000, 5000), portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
        )
    }

    @Test
    fun clamp_degenerateAreaUsesLowerBound() {
        val insets = Insets4(left = 10, top = 15, right = 20, bottom = 25)

        assertEquals(
            Pos(10, 15),
            clamp(Pos(500, 500), 100, 100, 200, 200, insets),
        )
        assertEquals(
            Pos(10, 15),
            clamp(Pos(-500, -500), 100, 100, 200, 200, insets),
        )
    }

    @Test
    fun clamp_exactDegenerateAreaUsesLowerBound() {
        val insets = Insets4(left = 40, top = 50, right = 10, bottom = 20)

        assertEquals(
            Pos(40, 50),
            clamp(Pos(100, 100), 250, 270, 200, 200, insets),
        )
    }

    @Test
    fun initial_placesAtRightEdgeAndSixtyPercentHeight() {
        assertEquals(
            Pos(850, 1312),
            initial(portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
        )
    }

    @Test
    fun initial_degenerateAreaUsesLowerBound() {
        val insets = Insets4(left = 10, top = 15, right = 20, bottom = 25)

        assertEquals(
            Pos(10, 15),
            initial(100, 100, 200, 200, insets),
        )
    }

    @Test
    fun remap_portraitToLandscapePreservesFractions() {
        val landscapeDisplayW = 2400
        val landscapeDisplayH = 1080
        val landscapeInsets = Insets4(left = 80, top = 40, right = 100, bottom = 30)
        val oldPos = Pos(445, 1312)

        val remapped = remap(
            oldPos,
            portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets,
            landscapeDisplayW, landscapeDisplayH, windowW, windowH, landscapeInsets,
        )

        assertEquals(Pos(1090, 526), remapped)
    }

    @Test
    fun remap_landscapeToPortraitPreservesFractions() {
        val landscapeDisplayW = 2400
        val landscapeDisplayH = 1080
        val landscapeInsets = Insets4(left = 80, top = 40, right = 100, bottom = 30)
        val oldPos = Pos(1090, 526)

        val remapped = remap(
            oldPos,
            landscapeDisplayW, landscapeDisplayH, windowW, windowH, landscapeInsets,
            portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets,
        )

        assertEquals(Pos(445, 1312), remapped)
    }

    @Test
    fun remap_degenerateOldAreaUsesZeroFraction() {
        val oldInsets = Insets4(left = 40, top = 50, right = 10, bottom = 20)
        val newInsets = Insets4(left = 10, top = 20, right = 30, bottom = 40)

        val remapped = remap(
            Pos(999, 999),
            250, 270, 200, 200, oldInsets,
            1080, 2400, 200, 200, newInsets,
        )

        assertEquals(Pos(10, 20), remapped)
    }

    @Test
    fun dockPositionObjectApiMatchesTopLevelFunctions() {
        val pos = Pos(500, 1200)
        assertEquals(
            clamp(pos, portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
            DockPosition.clamp(pos, portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
        )
        assertEquals(
            initial(portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
            DockPosition.initial(portraitDisplayW, portraitDisplayH, windowW, windowH, portraitInsets),
        )
    }
}
