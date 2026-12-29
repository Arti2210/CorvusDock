package ua.corvus.dock.feature.gestures

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.GestureMode
import ua.corvus.dock.gesture.GestureTimings

class GestureRecognizerTest {
    private fun recognizer(
        mode: GestureMode = GestureMode.HUAWEI,
        timings: GestureTimings = GestureTimings(),
        doubleTap: ActionId = ActionId.NOTHING,
        tripleTap: ActionId = ActionId.NOTHING,
        density: Float = 1f,
    ): GestureRecognizer {
        val actions = mapOf(
            GestureId.DOUBLE_TAP to doubleTap,
            GestureId.TRIPLE_TAP to tripleTap,
        )
        return GestureRecognizer(
            timings = timings,
            mode = mode,
            density = density,
            actionFor = { gesture -> actions[gesture] ?: ActionId.NOTHING },
        )
    }

    private fun tapped(): GestureSignal.Recognized {
        return GestureSignal.Recognized(GestureId.TAP)
    }

    @Test
    fun tapWithoutMultiTapActionFiresImmediately() {
        val r = recognizer()
        assertTrue(r.onDown(1, 0f, 0f, 0L).isEmpty())
        assertEquals(listOf(tapped()), r.onUp(1, 100L))
    }

    @Test
    fun singleTapWaitsWhenDoubleTapActionAssigned() {
        val r = recognizer(doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.onUp(1, 100L).isEmpty())
        assertTrue(r.advance(349L).isEmpty())
        assertEquals(listOf(tapped()), r.advance(350L))
    }

    @Test
    fun doubleTapFiresInsideWindow() {
        val r = recognizer(doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.onUp(1, 100L).isEmpty())
        assertTrue(r.onDown(1, 0f, 0f, 200L).isEmpty())
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.DOUBLE_TAP)),
            r.onUp(1, 300L),
        )
    }

    @Test
    fun doubleTapWindowExpiresAndSingleTapFires() {
        val r = recognizer(doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        assertTrue(r.advance(349L).isEmpty())
        assertEquals(listOf(tapped()), r.advance(400L))
        assertTrue(r.advance(1000L).isEmpty())
    }

    @Test
    fun secondTapThatBecomesHoldRunsPendingSingleFirst() {
        val r = recognizer(doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        r.onDown(1, 0f, 0f, 200L)

        assertEquals(
            listOf(tapped(), GestureSignal.HoldStarted),
            r.advance(550L),
        )
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.HOLD_RELEASE)),
            r.onUp(1, 600L),
        )
    }

    @Test
    fun secondTapThatBecomesDragRunsPendingSingleFirst() {
        val r = recognizer(mode = GestureMode.HUAWEI, doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        r.onDown(1, 0f, 0f, 200L)

        assertEquals(
            listOf(
                tapped(),
                GestureSignal.DragStart,
                GestureSignal.DragBy(20f, 0f),
            ),
            r.onMove(1, 20f, 0f, 250L),
        )
    }

    @Test
    fun secondTapThatBecomesSwipeRunsPendingSingleFirst() {
        val r = recognizer(mode = GestureMode.GESTURES, doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        r.onDown(1, 0f, 0f, 200L)
        assertTrue(r.onMove(1, 20f, 0f, 250L).isEmpty())

        assertEquals(
            listOf(tapped(), GestureSignal.Recognized(GestureId.SWIPE_RIGHT)),
            r.onUp(1, 300L),
        )
    }

    @Test
    fun secondTapThatBecomesLongSwipeRunsPendingSingleFirst() {
        val r = recognizer(mode = GestureMode.GESTURES, doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        r.onDown(1, 0f, 0f, 200L)

        assertEquals(
            listOf(tapped(), GestureSignal.Recognized(GestureId.LONG_SWIPE_RIGHT)),
            r.onMove(1, 40f, 0f, 250L),
        )
    }

    @Test
    fun secondTapThatBecomesSlowDragRunsPendingSingleFirst() {
        val r = recognizer(mode = GestureMode.GESTURES, doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        r.onDown(1, 0f, 0f, 200L)
        assertTrue(r.onMove(1, 20f, 0f, 250L).isEmpty())

        assertEquals(
            listOf(tapped(), GestureSignal.DragStart, GestureSignal.DragBy(20f, 0f)),
            r.advance(420L),
        )
    }

    @Test
    fun tripleTapFiresWhenTripleActionAssigned() {
        val r = recognizer(doubleTap = ActionId.BACK, tripleTap = ActionId.HOME)
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.onUp(1, 100L).isEmpty())
        r.onDown(1, 0f, 0f, 200L)
        assertTrue(r.onUp(1, 300L).isEmpty())
        r.onDown(1, 0f, 0f, 400L)
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.TRIPLE_TAP)),
            r.onUp(1, 500L),
        )
    }

    @Test
    fun doubleTapWaitsForPossibleTripleWhenTripleEnabled() {
        val r = recognizer(doubleTap = ActionId.BACK, tripleTap = ActionId.HOME)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        r.onDown(1, 0f, 0f, 200L)
        assertTrue(r.onUp(1, 300L).isEmpty())
        assertTrue(r.advance(549L).isEmpty())
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.DOUBLE_TAP)),
            r.advance(550L),
        )
    }

    @Test
    fun tripleOnlyTimeoutAfterTwoTapsEmitsSingleTap() {
        val r = recognizer(tripleTap = ActionId.HOME)
        r.onDown(1, 0f, 0f, 0L)
        r.onUp(1, 100L)
        r.onDown(1, 0f, 0f, 200L)
        assertTrue(r.onUp(1, 300L).isEmpty())
        assertEquals(listOf(tapped()), r.advance(550L))
    }

    @Test
    fun swipeRightInGesturesMode() {
        val r = recognizer(mode = GestureMode.GESTURES)
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.onMove(1, 20f, 0f, 50L).isEmpty())
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.SWIPE_RIGHT)),
            r.onUp(1, 100L),
        )
    }

    @Test
    fun swipeInAllFourDirections() {
        val cases = listOf(
            Triple(0f, -20f, GestureId.SWIPE_UP),
            Triple(0f, 20f, GestureId.SWIPE_DOWN),
            Triple(-20f, 0f, GestureId.SWIPE_LEFT),
            Triple(20f, 0f, GestureId.SWIPE_RIGHT),
        )
        for ((dx, dy, expected) in cases) {
            val r = recognizer(mode = GestureMode.GESTURES)
            r.onDown(1, 0f, 0f, 0L)
            assertTrue(r.onMove(1, dx, dy, 50L).isEmpty())
            assertEquals(
                listOf(GestureSignal.Recognized(expected)),
                r.onUp(1, 100L),
            )
        }
    }

    @Test
    fun longSwipeInAllFourDirectionsFiresOnMove() {
        val cases = listOf(
            Triple(0f, -40f, GestureId.LONG_SWIPE_UP),
            Triple(0f, 40f, GestureId.LONG_SWIPE_DOWN),
            Triple(-40f, 0f, GestureId.LONG_SWIPE_LEFT),
            Triple(40f, 0f, GestureId.LONG_SWIPE_RIGHT),
        )
        for ((dx, dy, expected) in cases) {
            val r = recognizer(mode = GestureMode.GESTURES)
            r.onDown(1, 0f, 0f, 0L)
            assertEquals(
                listOf(GestureSignal.Recognized(expected)),
                r.onMove(1, dx, dy, 50L),
            )
            assertTrue(r.onUp(1, 100L).isEmpty())
        }
    }

    @Test
    fun huaweiModeMovementAlwaysDrags() {
        val r = recognizer(mode = GestureMode.HUAWEI)
        r.onDown(1, 0f, 0f, 0L)
        assertEquals(
            listOf(GestureSignal.DragStart, GestureSignal.DragBy(20f, 0f)),
            r.onMove(1, 20f, 0f, 50L),
        )
        assertEquals(
            listOf(GestureSignal.DragBy(35f, 5f)),
            r.onMove(1, 35f, 5f, 80L),
        )
        assertEquals(listOf(GestureSignal.DragEnd), r.onUp(1, 120L))
    }

    @Test
    fun slowMovementInGesturesModeBecomesDrag() {
        val r = recognizer(mode = GestureMode.GESTURES)
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.onMove(1, 20f, 0f, 50L).isEmpty())
        assertEquals(
            listOf(GestureSignal.DragStart, GestureSignal.DragBy(20f, 0f)),
            r.advance(220L),
        )
        assertEquals(
            listOf(GestureSignal.DragBy(30f, 0f)),
            r.onMove(1, 30f, 0f, 250L),
        )
        assertEquals(listOf(GestureSignal.DragEnd), r.onUp(1, 300L))
    }

    @Test
    fun flickSensitivityControlsSwipeThreshold() {
        val sensitive = recognizer(
            mode = GestureMode.GESTURES,
            timings = GestureTimings(flickSensitivity = 2f),
        )
        sensitive.onDown(1, 0f, 0f, 0L)
        assertTrue(sensitive.onMove(1, 10f, 0f, 50L).isEmpty())
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.SWIPE_RIGHT)),
            sensitive.onUp(1, 100L),
        )

        val strict = recognizer(
            mode = GestureMode.GESTURES,
            timings = GestureTimings(flickSensitivity = 0.5f),
        )
        strict.onDown(1, 0f, 0f, 0L)
        assertTrue(strict.onMove(1, 10f, 0f, 50L).isEmpty())
        assertEquals(
            listOf(
                GestureSignal.DragStart,
                GestureSignal.DragBy(10f, 0f),
                GestureSignal.DragEnd,
            ),
            strict.onUp(1, 100L),
        )
    }

    @Test
    fun movementExactlyAtSlopIsNotDrag() {
        val r = recognizer(mode = GestureMode.HUAWEI)
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.onMove(1, 8f, 0f, 50L).isEmpty())
        assertEquals(listOf(tapped()), r.onUp(1, 100L))
    }

    @Test
    fun holdTimeoutThenRelease() {
        val r = recognizer()
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.advance(349L).isEmpty())
        assertEquals(listOf(GestureSignal.HoldStarted), r.advance(350L))
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.HOLD_RELEASE)),
            r.onUp(1, 400L),
        )
    }

    @Test
    fun holdUpBeforeTimeoutOnReleaseIsHoldNotTap() {
        val r = recognizer()
        r.onDown(1, 0f, 0f, 1000L)
        assertEquals(
            listOf(GestureSignal.Recognized(GestureId.HOLD_RELEASE)),
            r.onUp(1, 1350L),
        )
    }

    @Test
    fun holdSwipeInAllFourDirections() {
        val cases = listOf(
            Triple(-60f, 0f, GestureId.HOLD_LEFT),
            Triple(60f, 0f, GestureId.HOLD_RIGHT),
            Triple(0f, -60f, GestureId.HOLD_UP),
            Triple(0f, 60f, GestureId.HOLD_DOWN),
        )
        for ((dx, dy, expected) in cases) {
            val r = recognizer()
            r.onDown(1, 100f, 100f, 0L)
            assertEquals(listOf(GestureSignal.HoldStarted), r.advance(350L))
            assertEquals(
                listOf(GestureSignal.Recognized(expected)),
                r.onMove(1, 100f + dx, 100f + dy, 400L),
            )
            assertTrue(r.onUp(1, 450L).isEmpty())
        }
    }

    @Test
    fun moveBeyondSlopAtHoldTimeIsHoldSwipeNotDrag() {
        val r = recognizer(mode = GestureMode.HUAWEI)
        r.onDown(1, 0f, 0f, 0L)
        assertEquals(
            listOf(
                GestureSignal.HoldStarted,
                GestureSignal.Recognized(GestureId.HOLD_RIGHT),
            ),
            r.onMove(1, 40f, 0f, 350L),
        )
    }

    @Test
    fun cancelWhilePressedEmitsNothing() {
        val r = recognizer()
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.cancel().isEmpty())
        assertTrue(r.advance(1000L).isEmpty())
        assertTrue(r.onUp(1, 1000L).isEmpty())
    }

    @Test
    fun cancelWhileDraggingEmitsDragEnd() {
        val r = recognizer(mode = GestureMode.HUAWEI)
        r.onDown(1, 0f, 0f, 0L)
        r.onMove(1, 20f, 0f, 50L)
        assertEquals(listOf(GestureSignal.DragEnd), r.cancel())
    }

    @Test
    fun cancelClearsDeferredTap() {
        val r = recognizer(doubleTap = ActionId.BACK)
        r.onDown(1, 0f, 0f, 0L)
        assertTrue(r.onUp(1, 100L).isEmpty())
        assertTrue(r.cancel().isEmpty())
        assertTrue(r.advance(1000L).isEmpty())
    }

    @Test
    fun multiTouchIsIgnoredUntilAllPointersLift() {
        val r = recognizer()
        assertTrue(r.onDown(1, 0f, 0f, 0L).isEmpty())
        assertTrue(r.onDown(2, 20f, 0f, 10L).isEmpty())
        assertTrue(r.onMove(1, 40f, 0f, 30L).isEmpty())
        assertTrue(r.onUp(1, 50L).isEmpty())
        assertTrue(r.onMove(2, 50f, 0f, 60L).isEmpty())
        assertTrue(r.onUp(2, 70L).isEmpty())
        assertTrue(r.advance(500L).isEmpty())

        assertTrue(r.onDown(3, 0f, 0f, 600L).isEmpty())
        assertEquals(listOf(tapped()), r.onUp(3, 700L))
    }

    @Test
    fun nextDeadlineReportsActiveAndPendingTimers() {
        val r = recognizer(doubleTap = ActionId.BACK)
        assertTrue(r.nextDeadlineMs() == null)
        r.onDown(1, 0f, 0f, 100L)
        assertEquals(450L, r.nextDeadlineMs())
        r.cancel()
        assertTrue(r.nextDeadlineMs() == null)

        r.onDown(1, 0f, 0f, 100L)
        assertTrue(r.onUp(1, 200L).isEmpty())
        assertEquals(450L, r.nextDeadlineMs())
        r.advance(450L)
        assertTrue(r.nextDeadlineMs() == null)
    }
}
