package ua.corvus.dock.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureClassifierTest {
    private val slop = 20f
    private val hold = 350L

    private fun classifier() = GestureClassifier(slop, hold)

    @Test
    fun holdMsDefaultIs350() {
        assertEquals(350L, GestureClassifier(slop).holdMs)
    }

    @Test
    fun anyOnDown_emitsNothing_andStartsNewGesture() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        assertEquals(
            listOf(GestureEvent.DragStart, GestureEvent.DragBy(30f, 0f)),
            c.onMove(130f, 100f, 100L),
        )

        assertTrue(c.onDown(200f, 200f, 150L).isEmpty())
        assertEquals(listOf(GestureEvent.Tap), c.onUp(200L))
    }

    @Test
    fun pressedOnMoveBeyondSlopBeforeHold_emitsDragStartAndDragBy() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertEquals(
            listOf(GestureEvent.DragStart, GestureEvent.DragBy(21f, 0f)),
            c.onMove(121f, 100f, 100L),
        )
    }

    @Test
    fun pressedOnMoveBeyondSlopAtOrAfterHold_emitsHoldStartedThenHeldMove() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertEquals(
            listOf(GestureEvent.HoldStarted, GestureEvent.HoldSwipe(HoldDirection.RIGHT)),
            c.onMove(130f, 100f, 350L),
        )
        assertTrue(c.onUp(400L).isEmpty())
    }

    @Test
    fun pressedOnMoveBeyondSlopAtOrAfterHold_vertical_emitsHoldStartedAndDone() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertEquals(
            listOf(GestureEvent.HoldStarted, GestureEvent.HoldSwipe(HoldDirection.DOWN)),
            c.onMove(100f, 140f, 400L),
        )
        assertTrue(c.onUp(450L).isEmpty())
    }

    @Test
    fun pressedOnHoldTimeout_emitsHoldStarted() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertEquals(listOf(GestureEvent.HoldStarted), c.onHoldTimeout())
        assertEquals(listOf(GestureEvent.HoldRelease), c.onUp(350L))
    }

    @Test
    fun pressedOnUpBeforeHold_emitsBack() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertEquals(listOf(GestureEvent.Tap), c.onUp(349L))
        assertTrue(c.onUp(350L).isEmpty())
    }

    @Test
    fun pressedOnUpAtOrAfterHold_emitsHome() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertEquals(listOf(GestureEvent.HoldRelease), c.onUp(350L))
    }

    @Test
    fun heldOnMoveHorizontal_emitsRecentsAndDone() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()

        assertEquals(listOf(GestureEvent.HoldSwipe(HoldDirection.LEFT)), c.onMove(40f, 110f, 400L))
        assertTrue(c.onUp(450L).isEmpty())
    }

    @Test
    fun heldOnMoveVertical_emitsHoldSwipeDownAndDone() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()

        assertEquals(
            listOf(GestureEvent.HoldSwipe(HoldDirection.DOWN)),
            c.onMove(110f, 160f, 400L),
        )
        assertTrue(c.onUp(450L).isEmpty())
    }

    @Test
    fun heldOnUp_emitsHome() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()

        assertEquals(listOf(GestureEvent.HoldRelease), c.onUp(400L))
    }

    @Test
    fun draggingOnMove_emitsCumulativeDragBy() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onMove(130f, 100f, 100L)

        assertEquals(
            listOf(GestureEvent.DragBy(50f, 10f)),
            c.onMove(150f, 110f, 150L),
        )
        assertEquals(listOf(GestureEvent.DragEnd), c.onUp(200L))
    }

    @Test
    fun draggingOnUp_emitsDragEnd() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onMove(130f, 100f, 100L)

        assertEquals(listOf(GestureEvent.DragEnd), c.onUp(200L))
    }

    @Test
    fun draggingOnCancel_emitsDragEnd() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onMove(130f, 100f, 100L)

        assertEquals(listOf(GestureEvent.DragEnd), c.onCancel())
    }

    @Test
    fun pressedOnCancel_emitsNothing() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertTrue(c.onCancel().isEmpty())
        assertTrue(c.onUp(100L).isEmpty())
    }

    @Test
    fun heldOnCancel_emitsNothing() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()

        assertTrue(c.onCancel().isEmpty())
        assertTrue(c.onUp(400L).isEmpty())
    }

    @Test
    fun doneOnUp_emitsNothing() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()
        c.onMove(40f, 100f, 400L)

        assertTrue(c.onUp(450L).isEmpty())
    }

    @Test
    fun doneOnCancel_emitsNothing() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()
        c.onMove(40f, 100f, 400L)

        assertTrue(c.onCancel().isEmpty())
    }

    @Test
    fun onHoldTimeout_afterUp_isIgnored() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        assertEquals(listOf(GestureEvent.Tap), c.onUp(100L))

        assertTrue(c.onHoldTimeout().isEmpty())
        assertTrue(c.onUp(200L).isEmpty())
    }

    @Test
    fun onHoldTimeout_inDragging_isIgnored() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onMove(130f, 100f, 100L)

        assertTrue(c.onHoldTimeout().isEmpty())
        assertEquals(
            listOf(GestureEvent.DragBy(40f, 0f)),
            c.onMove(140f, 100f, 150L),
        )
        assertEquals(listOf(GestureEvent.DragEnd), c.onUp(200L))
    }

    @Test
    fun onHoldTimeout_inHeldDoneAndIdle_isIgnored() {
        val idle = classifier()
        assertTrue(idle.onHoldTimeout().isEmpty())

        val held = classifier()
        held.onDown(100f, 100f, 0L)
        held.onHoldTimeout()
        assertTrue(held.onHoldTimeout().isEmpty())

        val done = classifier()
        done.onDown(100f, 100f, 0L)
        done.onHoldTimeout()
        done.onMove(40f, 100f, 400L)
        assertTrue(done.onHoldTimeout().isEmpty())
    }

    @Test
    fun moveExactlyAtSlop_isNotMovement() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertTrue(c.onMove(120f, 100f, 100L).isEmpty())
        assertEquals(listOf(GestureEvent.Tap), c.onUp(100L))
    }

    @Test
    fun heldMoveWithEqualAbsDxAndAbsDy_emitsVerticalSwipeAndFinishes() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()

        assertEquals(
            listOf(GestureEvent.HoldSwipe(HoldDirection.DOWN)),
            c.onMove(150f, 150f, 400L),
        )
        assertTrue(c.onUp(450L).isEmpty())
    }

    @Test
    fun upExactlyAtHoldMs_isHoldNotTap() {
        val c = classifier()
        c.onDown(100f, 100f, 1000L)

        assertEquals(listOf(GestureEvent.HoldRelease), c.onUp(1350L))
    }

    @Test
    fun moveBeyondSlopExactlyAtHoldMs_isHoldNotDrag() {
        val c = classifier()
        c.onDown(100f, 100f, 1000L)

        assertEquals(
            listOf(GestureEvent.HoldStarted, GestureEvent.HoldSwipe(HoldDirection.RIGHT)),
            c.onMove(140f, 100f, 1350L),
        )
    }

    @Test
    fun newGestureAfterDone_works() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()
        assertEquals(listOf(GestureEvent.HoldSwipe(HoldDirection.LEFT)), c.onMove(40f, 100f, 400L))

        assertTrue(c.onDown(300f, 300f, 500L).isEmpty())
        assertEquals(listOf(GestureEvent.Tap), c.onUp(600L))
    }

    @Test
    fun heldOnMoveVerticalUp_emitsHoldSwipeUp() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()

        assertEquals(
            listOf(GestureEvent.HoldSwipe(HoldDirection.UP)),
            c.onMove(110f, 40f, 400L),
        )
        assertTrue(c.onUp(450L).isEmpty())
    }

    @Test
    fun heldOnMoveRight_emitsHoldSwipeRight() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)
        c.onHoldTimeout()

        assertEquals(
            listOf(GestureEvent.HoldSwipe(HoldDirection.RIGHT)),
            c.onMove(180f, 100f, 400L),
        )
        assertTrue(c.onUp(450L).isEmpty())
    }

    @Test
    fun pressedOnMoveAfterHoldVertical_emitsHoldStartedAndHoldSwipeDown() {
        val c = classifier()
        c.onDown(100f, 100f, 0L)

        assertEquals(
            listOf(GestureEvent.HoldStarted, GestureEvent.HoldSwipe(HoldDirection.UP)),
            c.onMove(100f, 40f, 400L),
        )
        assertTrue(c.onUp(450L).isEmpty())
    }
}
