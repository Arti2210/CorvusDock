package ua.corvus.dock.feature.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.actions.ActionGroup
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.gesture.HoldDirection

class DoubleTapPlannerTest {
    @Test
    fun windowDefaultIs250ms() {
        assertEquals(250L, DoubleTapPlanner().windowMs)
    }

    @Test
    fun disabledDoubleTap_emitsSingleImmediately() {
        val planner = DoubleTapPlanner()
        val decision = planner.onTap(1000L, doubleTapEnabled = false)
        assertEquals(GestureId.TAP, decision.emit)
        assertFalse(decision.schedulePending)
        assertTrue(decision.cancelPending)
        assertFalse(planner.hasPending())
        assertNull(planner.onTimeout())
    }

    @Test
    fun enabledFirstTap_schedulesPendingAndTimeoutEmitsSingle() {
        val planner = DoubleTapPlanner()
        val decision = planner.onTap(1000L, doubleTapEnabled = true)
        assertNull(decision.emit)
        assertTrue(decision.schedulePending)
        assertTrue(planner.hasPending())
        assertEquals(GestureId.TAP, planner.onTimeout())
        assertNull(planner.onTimeout())
    }

    @Test
    fun secondTapWithinWindow_emitsDoubleTapAndCancelsPending() {
        val planner = DoubleTapPlanner()
        planner.onTap(1000L, doubleTapEnabled = true)
        val second = planner.onTap(1249L, doubleTapEnabled = true)
        assertEquals(GestureId.DOUBLE_TAP, second.emit)
        assertTrue(second.cancelPending)
        assertFalse(second.schedulePending)
        assertFalse(planner.hasPending())
        assertNull(planner.onTimeout())
    }

    @Test
    fun secondTapExactlyAtWindow_emitsDoubleTap() {
        val planner = DoubleTapPlanner()
        planner.onTap(1000L, doubleTapEnabled = true)
        val second = planner.onTap(1250L, doubleTapEnabled = true)
        assertEquals(GestureId.DOUBLE_TAP, second.emit)
    }

    @Test
    fun secondTapAfterWindow_emitsPreviousSingleAndSchedulesNewPending() {
        val planner = DoubleTapPlanner()
        planner.onTap(1000L, doubleTapEnabled = true)
        val second = planner.onTap(1251L, doubleTapEnabled = true)
        assertEquals(GestureId.TAP, second.emit)
        assertTrue(second.schedulePending)
        assertTrue(second.cancelPending)
        assertTrue(planner.hasPending())
        assertEquals(GestureId.TAP, planner.onTimeout())
    }

    @Test
    fun otherGestureFlushesPendingSingleOnce() {
        val planner = DoubleTapPlanner()
        planner.onTap(1000L, doubleTapEnabled = true)
        assertEquals(GestureId.TAP, planner.onOtherGesture())
        assertNull(planner.onOtherGesture())
        assertNull(planner.onTimeout())
    }

    @Test
    fun cancelDropsPendingWithoutEmitting() {
        val planner = DoubleTapPlanner()
        planner.onTap(1000L, doubleTapEnabled = true)
        planner.cancel()
        assertFalse(planner.hasPending())
        assertNull(planner.onTimeout())
        assertNull(planner.onOtherGesture())
    }

    @Test
    fun mappingHoldDirectionsToGestureIds() {
        assertEquals(GestureId.HOLD_LEFT, GestureMappings.gestureFor(HoldDirection.LEFT))
        assertEquals(GestureId.HOLD_RIGHT, GestureMappings.gestureFor(HoldDirection.RIGHT))
        assertEquals(GestureId.HOLD_UP, GestureMappings.gestureFor(HoldDirection.UP))
        assertEquals(GestureId.HOLD_DOWN, GestureMappings.gestureFor(HoldDirection.DOWN))
    }

    @Test
    fun catalogHidesSplitScreenWhenUnavailable() {
        val visible = ActionCatalog.visibleActions(splitScreenAvailable = false)
        assertFalse(visible.contains(ActionId.SPLIT_SCREEN))
        assertTrue(visible.contains(ActionId.SCREENSHOT))
        assertTrue(visible.contains(ActionId.TORCH))
        assertTrue(visible.contains(ActionId.HIDE_10S))
        assertTrue(visible.contains(ActionId.OPEN_SETTINGS))
    }

    @Test
    fun catalogShowsSplitScreenWhenAvailable() {
        val visible = ActionCatalog.visibleActions(splitScreenAvailable = true)
        assertTrue(visible.contains(ActionId.SPLIT_SCREEN))
        val grouped = ActionCatalog.groupedVisible(splitScreenAvailable = true)
        assertTrue(grouped.getValue(ActionGroup.NAVIGATION).contains(ActionId.SPLIT_SCREEN))
        assertTrue(grouped.containsKey(ActionGroup.SYSTEM))
        assertTrue(grouped.containsKey(ActionGroup.MEDIA))
        assertTrue(grouped.containsKey(ActionGroup.OTHER))
    }

    @Test
    fun catalogDoesNotExposePermissionRequiringActions() {
        val moduleActions = ActionCatalog.moduleActions
        assertFalse(moduleActions.contains(ActionId.CLEAR_BACKGROUND))
        assertFalse(moduleActions.contains(ActionId.BRIGHTNESS))
        assertFalse(moduleActions.contains(ActionId.ROTATION))
        assertFalse(moduleActions.contains(ActionId.LAUNCH_APP))
        assertFalse(moduleActions.contains(ActionId.DISABLE_SELF))
    }
}
