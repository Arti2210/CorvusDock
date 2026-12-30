package ua.corvus.dock.feature.advanced

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.HoldDirection

class MacroModelTest {
    @Test
    fun normalizeStep_dropsNothingAndClampsPause() {
        assertNull(MacroModel.normalizeStep(MacroStep(ActionId.NOTHING, 100L)))
        assertEquals(
            0L,
            MacroModel.normalizeStep(MacroStep(ActionId.BACK, -50L))?.pauseAfterMs ?: -1L,
        )
        assertEquals(
            MacroModel.MAX_PAUSE_MS,
            MacroModel.normalizeStep(MacroStep(ActionId.BACK, 99999L))?.pauseAfterMs ?: -1L,
        )
        assertEquals(
            150L,
            MacroModel.normalizeStep(MacroStep(ActionId.BACK, 150L))?.pauseAfterMs ?: -1L,
        )
    }

    @Test
    fun normalizeSteps_filtersAndLimitsToMax() {
        val steps = listOf(
            MacroStep(ActionId.BACK, 1L),
            MacroStep(ActionId.NOTHING, 2L),
            MacroStep(ActionId.HOME, 3L),
            MacroStep(ActionId.RECENTS, 4L),
            MacroStep(ActionId.BACK, 5L),
            MacroStep(ActionId.HOME, 6L),
            MacroStep(ActionId.RECENTS, 7L),
            MacroStep(ActionId.BACK, 8L),
        )
        val normalized = MacroModel.normalizeSteps(steps)
        assertEquals(MacroModel.MAX_STEPS, normalized.size)
        assertTrue(normalized.none { it.action == ActionId.NOTHING })
    }

    @Test
    fun isValid_requiresTwoToFiveRealSteps() {
        assertFalse(MacroModel.isValid(emptyList()))
        assertFalse(MacroModel.isValid(listOf(MacroStep(ActionId.BACK))))
        assertTrue(
            MacroModel.isValid(
                listOf(MacroStep(ActionId.BACK), MacroStep(ActionId.HOME)),
            ),
        )
        assertFalse(
            MacroModel.isValid(
                listOf(
                    MacroStep(ActionId.BACK),
                    MacroStep(ActionId.NOTHING),
                    MacroStep(ActionId.HOME),
                ),
            ),
        )
        val six = List(6) { MacroStep(ActionId.BACK) }
        assertFalse(MacroModel.isValid(six))
    }

    @Test
    fun pickerActionsHideSplitScreenWhenUnavailable() {
        val withoutSplit = MacroModel.pickerActions(splitScreenAvailable = false)
        assertFalse(withoutSplit.contains(ActionId.SPLIT_SCREEN))
        assertFalse(withoutSplit.contains(ActionId.NOTHING))
        assertTrue(withoutSplit.contains(ActionId.BACK))

        val withSplit = MacroModel.pickerActions(splitScreenAvailable = true)
        assertTrue(withSplit.contains(ActionId.SPLIT_SCREEN))
    }

    @Test
    fun defaultSteps_areValid() {
        assertTrue(MacroModel.isValid(MacroModel.defaultSteps()))
        assertEquals(2, MacroModel.defaultSteps().size)
    }

    @Test
    fun compile_buildsCumulativeDelays() {
        val plan = MacroModel.compile(
            listOf(
                MacroStep(ActionId.BACK, 100L),
                MacroStep(ActionId.HOME, 250L),
                MacroStep(ActionId.RECENTS, 50L),
            ),
        )
        assertEquals(3, plan.size)
        assertEquals(ActionId.BACK, plan[0].action)
        assertEquals(0L, plan[0].delayMs)
        assertEquals(ActionId.HOME, plan[1].action)
        assertEquals(100L, plan[1].delayMs)
        assertEquals(ActionId.RECENTS, plan[2].action)
        assertEquals(350L, plan[2].delayMs)
    }

    @Test
    fun compile_invalidStepsReturnsEmpty() {
        assertTrue(MacroModel.compile(emptyList()).isEmpty())
        assertTrue(MacroModel.compile(listOf(MacroStep(ActionId.BACK))).isEmpty())
        assertTrue(
            MacroModel.compile(
                listOf(
                    MacroStep(ActionId.NOTHING, 10L),
                    MacroStep(ActionId.BACK, 10L),
                ),
            ).isEmpty(),
        )
    }

    @Test
    fun encodeDecode_roundTripsValidSteps() {
        val steps = listOf(
            MacroStep(ActionId.BACK, 0L),
            MacroStep(ActionId.HOME, 150L),
            MacroStep(ActionId.TORCH, 5000L),
        )
        val encoded = MacroModel.encodeSteps(steps)
        assertEquals(steps, MacroModel.decodeSteps(encoded))
        assertEquals("back:0,home:150,torch:5000", encoded)
    }

    @Test
    fun decodeSteps_skipsBadEntriesAndDefaultsPause() {
        val decoded = MacroModel.decodeSteps("bad,back,home:not_a_number,nothing:10,torch:-5,play_pause:99999")
        assertEquals(4, decoded.size)
        assertEquals(ActionId.BACK, decoded[0].action)
        assertEquals(MacroModel.DEFAULT_PAUSE_MS, decoded[0].pauseAfterMs)
        assertEquals(ActionId.HOME, decoded[1].action)
        assertEquals(MacroModel.DEFAULT_PAUSE_MS, decoded[1].pauseAfterMs)
        assertEquals(0L, decoded[2].pauseAfterMs)
        assertEquals(MacroModel.MAX_PAUSE_MS, decoded[3].pauseAfterMs)
    }

    @Test
    fun decodeSteps_emptyAndTooMany() {
        assertTrue(MacroModel.decodeSteps(null).isEmpty())
        assertTrue(MacroModel.decodeSteps("  ").isEmpty())
        val many = (0 until 10).joinToString(",") { "back:$it" }
        assertEquals(MacroModel.MAX_STEPS, MacroModel.decodeSteps(many).size)
    }

    @Test
    fun gestureIdFor_mapsActionGesturesAndIgnoresOthers() {
        assertEquals(GestureId.TAP, MacroModel.gestureIdFor(GestureEvent.Tap))
        assertEquals(GestureId.HOLD_RELEASE, MacroModel.gestureIdFor(GestureEvent.HoldRelease))
        assertEquals(
            GestureId.HOLD_LEFT,
            MacroModel.gestureIdFor(GestureEvent.HoldSwipe(HoldDirection.LEFT)),
        )
        assertEquals(
            GestureId.HOLD_RIGHT,
            MacroModel.gestureIdFor(GestureEvent.HoldSwipe(HoldDirection.RIGHT)),
        )
        assertEquals(
            GestureId.HOLD_UP,
            MacroModel.gestureIdFor(GestureEvent.HoldSwipe(HoldDirection.UP)),
        )
        assertEquals(
            GestureId.HOLD_DOWN,
            MacroModel.gestureIdFor(GestureEvent.HoldSwipe(HoldDirection.DOWN)),
        )
        assertNull(MacroModel.gestureIdFor(GestureEvent.HoldStarted))
        assertNull(MacroModel.gestureIdFor(GestureEvent.DragStart))
        assertNull(MacroModel.gestureIdFor(GestureEvent.DragBy(1f, 2f)))
        assertNull(MacroModel.gestureIdFor(GestureEvent.DragEnd))
    }
}
