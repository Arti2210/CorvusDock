package ua.corvus.dock.feature.improvements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId

class HoldHintsTest {
    @Test
    fun defaultActions_showOnlyAssignedDirections() {
        val hints = HoldHints.hints(DefaultGestureActions.map())
        assertEquals(
            listOf(HintDirection.LEFT, HintDirection.RIGHT, HintDirection.CENTER),
            hints.map { it.direction },
        )
        assertEquals(ActionId.RECENTS, hints.first { it.direction == HintDirection.LEFT }.action)
        assertEquals(ActionId.RECENTS, hints.first { it.direction == HintDirection.RIGHT }.action)
        assertEquals(ActionId.HOME, hints.first { it.direction == HintDirection.CENTER }.action)
    }

    @Test
    fun includeNothing_showsAllFiveDirections() {
        val hints = HoldHints.hints(DefaultGestureActions.map(), includeNothing = true)
        assertEquals(5, hints.size)
        assertEquals(
            ActionId.NOTHING,
            hints.first { it.direction == HintDirection.UP }.action,
        )
        assertEquals(
            GestureId.HOLD_DOWN,
            hints.first { it.direction == HintDirection.DOWN }.gesture,
        )
    }

    @Test
    fun customActions_reflectedInHints() {
        val actions = DefaultGestureActions.map() + mapOf(
            GestureId.HOLD_UP to ActionId.TORCH,
            GestureId.HOLD_DOWN to ActionId.SCREENSHOT,
        )
        val hints = HoldHints.hints(actions)
        assertEquals(5, hints.size)
        assertEquals(
            ActionId.TORCH,
            hints.first { it.direction == HintDirection.UP }.action,
        )
        assertEquals(
            ActionId.SCREENSHOT,
            hints.first { it.direction == HintDirection.DOWN }.action,
        )
    }

    @Test
    fun hintFor_returnsDirectionEvenWhenNothing() {
        val up = HoldHints.hintFor(DefaultGestureActions.map(), HintDirection.UP)
        assertNotNull(up)
        assertEquals(GestureId.HOLD_UP, up?.gesture)
        assertEquals(ActionId.NOTHING, up?.action)
    }

    @Test
    fun geometry_placesHintsAroundCircle() {
        val radius = 50f
        val factor = HoldHintGeometry.DISTANCE_FACTOR
        val up = HoldHintGeometry.point(100f, 200f, radius, HintDirection.UP)
        assertEquals(100f, up.x, 0.001f)
        assertEquals(200f - radius * factor, up.y, 0.001f)
        val down = HoldHintGeometry.point(100f, 200f, radius, HintDirection.DOWN)
        assertEquals(100f, down.x, 0.001f)
        assertEquals(200f + radius * factor, down.y, 0.001f)
        val left = HoldHintGeometry.point(100f, 200f, radius, HintDirection.LEFT)
        assertEquals(100f - radius * factor, left.x, 0.001f)
        assertEquals(200f, left.y, 0.001f)
        val right = HoldHintGeometry.point(100f, 200f, radius, HintDirection.RIGHT)
        assertEquals(100f + radius * factor, right.x, 0.001f)
        assertEquals(200f, right.y, 0.001f)
        val center = HoldHintGeometry.point(100f, 200f, radius, HintDirection.CENTER)
        assertEquals(100f, center.x, 0.001f)
        assertEquals(200f, center.y, 0.001f)
    }

    @Test
    fun geometry_negativeRadiusStaysAtCenter() {
        val point = HoldHintGeometry.point(10f, 20f, -5f, HintDirection.LEFT)
        assertEquals(10f, point.x, 0.001f)
        assertEquals(20f, point.y, 0.001f)
        assertTrue(point.x.isFinite())
    }
}
