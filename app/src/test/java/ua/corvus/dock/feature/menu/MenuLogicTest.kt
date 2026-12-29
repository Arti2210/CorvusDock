package ua.corvus.dock.feature.menu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId

class MenuLogicTest {
    @Test
    fun defaultSlotsFitBoundsAndExcludeForbidden() {
        assertTrue(MenuSlots.DEFAULT.size in MenuSlots.MIN..MenuSlots.MAX)
        assertFalse(ActionId.NOTHING in MenuSlots.DEFAULT)
        assertFalse(ActionId.DOCK_MENU in MenuSlots.DEFAULT)
        assertEquals(MenuSlots.DEFAULT, MenuSlots.normalize(emptyList()))
    }

    @Test
    fun normalizeFiltersForbiddenAndPadsToMinimum() {
        val normalized = MenuSlots.normalize(
            listOf(ActionId.NOTHING, ActionId.DOCK_MENU, ActionId.BACK),
        )
        assertEquals(MenuSlots.MIN, normalized.size)
        assertFalse(ActionId.NOTHING in normalized)
        assertFalse(ActionId.DOCK_MENU in normalized)
        assertTrue(ActionId.BACK in normalized)
    }

    @Test
    fun normalizeTruncatesTooManySlots() {
        val raw = ActionId.entries
            .filter { it != ActionId.NOTHING && it != ActionId.DOCK_MENU }
            .take(12)
        val normalized = MenuSlots.normalize(raw)
        assertEquals(MenuSlots.MAX, normalized.size)
        assertEquals(raw.take(MenuSlots.MAX), normalized)
    }

    @Test
    fun normalizeFallsBackWhenOnlyForbidden() {
        val normalized = MenuSlots.normalize(
            listOf(ActionId.NOTHING, ActionId.DOCK_MENU),
        )
        assertEquals(MenuSlots.DEFAULT, normalized)
    }

    @Test
    fun normalizeDeduplicatesSlots() {
        val normalized = MenuSlots.normalize(
            listOf(
                ActionId.BACK,
                ActionId.BACK,
                ActionId.HOME,
                ActionId.HOME,
                ActionId.HOME,
                ActionId.RECENTS,
            ),
        )
        assertEquals(
            listOf(ActionId.BACK, ActionId.HOME, ActionId.RECENTS),
            normalized.take(3),
        )
        assertEquals(MenuSlots.MIN, normalized.size)
        assertEquals(normalized.size, normalized.distinct().size)
    }

    @Test
    fun moveReordersAndIgnoresInvalidIndices() {
        val slots = listOf(
            ActionId.BACK,
            ActionId.HOME,
            ActionId.RECENTS,
            ActionId.NOTIFICATIONS,
        )
        val moved = MenuSlots.move(slots, 0, 2)
        assertEquals(
            listOf(ActionId.HOME, ActionId.RECENTS, ActionId.BACK, ActionId.NOTIFICATIONS),
            moved,
        )
        assertEquals(slots, MenuSlots.move(slots, -1, 2))
        assertEquals(slots, MenuSlots.move(slots, 0, 9))
        assertEquals(slots, MenuSlots.move(slots, 1, 1))
    }

    @Test
    fun addAndRemoveRespectMinMaxAndForbidden() {
        val full = MenuSlots.DEFAULT + ActionId.TORCH + ActionId.BRIGHTNESS
        assertEquals(MenuSlots.MAX, full.size)
        assertEquals(full, MenuSlots.add(full, ActionId.ROTATION))
        assertFalse(ActionId.DOCK_MENU in MenuSlots.add(MenuSlots.DEFAULT, ActionId.DOCK_MENU))
        assertEquals(MenuSlots.DEFAULT, MenuSlots.add(MenuSlots.DEFAULT, ActionId.BACK))

        val min = MenuSlots.DEFAULT.take(MenuSlots.MIN)
        assertEquals(min, MenuSlots.removeAt(min, 0))
        val removed = MenuSlots.removeAt(MenuSlots.DEFAULT, 0)
        assertEquals(MenuSlots.DEFAULT.size - 1, removed.size)
        assertFalse(ActionId.BACK in removed)
    }

    @Test
    fun replaceRejectsInvalidInput() {
        val slots = MenuSlots.DEFAULT
        val replaced = MenuSlots.replaceAt(slots, 1, ActionId.LAUNCH_APP)
        assertEquals(ActionId.LAUNCH_APP, replaced[1])
        assertEquals(slots, MenuSlots.replaceAt(slots, 1, ActionId.NOTHING))
        assertEquals(slots, MenuSlots.replaceAt(slots, 99, ActionId.LAUNCH_APP))
        assertEquals(slots, MenuSlots.replaceAt(slots, 1, ActionId.BACK))
        assertEquals(slots, MenuSlots.replaceAt(slots, 1, ActionId.HOME))
    }

    @Test
    fun visibleSlotsHideSplitScreenWhenUnavailable() {
        val slots = listOf(
            ActionId.BACK,
            ActionId.SPLIT_SCREEN,
            ActionId.HOME,
            ActionId.BRIGHTNESS,
            ActionId.RECENTS,
        )
        assertEquals(
            listOf(ActionId.BACK, ActionId.HOME, ActionId.BRIGHTNESS, ActionId.RECENTS),
            MenuSlots.visibleSlots(slots, splitScreenAvailable = false),
        )
        assertEquals(slots, MenuSlots.visibleSlots(slots, splitScreenAvailable = true))
    }

    @Test
    fun visibleSlotsPadsToMinimumWhenSplitScreenRemoved() {
        val slots = listOf(
            ActionId.SPLIT_SCREEN,
            ActionId.BACK,
            ActionId.HOME,
            ActionId.RECENTS,
        )
        val visible = MenuSlots.visibleSlots(slots, splitScreenAvailable = false)
        assertEquals(MenuSlots.MIN, visible.size)
        assertFalse(ActionId.SPLIT_SCREEN in visible)
        assertEquals(listOf(ActionId.BACK, ActionId.HOME, ActionId.RECENTS), visible.take(3))
        assertEquals(visible.size, visible.distinct().size)
    }

    @Test
    fun gestureTargetsCoverCurrentAssignableGestures() {
        assertEquals(7, MenuGestureTargets.ASSIGNABLE.size)
        assertTrue(ua.corvus.dock.gesture.GestureId.TAP in MenuGestureTargets.ASSIGNABLE)
        assertTrue(ua.corvus.dock.gesture.GestureId.HOLD_DOWN in MenuGestureTargets.ASSIGNABLE)
        assertFalse(ua.corvus.dock.gesture.GestureId.SWIPE_UP in MenuGestureTargets.ASSIGNABLE)
    }

    @Test
    fun actionPolicyFiltersSplitScreen() {
        val withoutSplit = MenuActionPolicy.availableActions(splitScreenAvailable = false)
        val withSplit = MenuActionPolicy.availableActions(splitScreenAvailable = true)
        assertFalse(ActionId.SPLIT_SCREEN in withoutSplit)
        assertTrue(ActionId.SPLIT_SCREEN in withSplit)
        assertTrue(ActionId.DOCK_MENU in withoutSplit)
        assertFalse(ActionId.BACK in withoutSplit)
        assertFalse(
            MenuActionPolicy.assignableActions(splitScreenAvailable = false)
                .contains(ActionId.SPLIT_SCREEN),
        )
        assertFalse(
            MenuActionPolicy.assignableActions(splitScreenAvailable = true)
                .contains(ActionId.DOCK_MENU),
        )
    }

    @Test
    fun gestureActionsCoverAllOtherModulesAndFilterSplitScreen() {
        val available = MenuActionPolicy.gestureActions(splitScreenAvailable = false)
        val withSplit = MenuActionPolicy.gestureActions(splitScreenAvailable = true)
        assertTrue(ActionId.NOTHING in available)
        assertTrue(ActionId.CLEAR_BACKGROUND in available)
        assertTrue(ActionId.DISABLE_SELF in available)
        assertTrue(ActionId.DOCK_MENU in available)
        assertFalse(ActionId.SPLIT_SCREEN in available)
        assertTrue(ActionId.SPLIT_SCREEN in withSplit)
    }

    @Test
    fun brightnessCycleWrapsAcrossLevels() {
        assertEquals(64, BrightnessCycle.next(-5))
        assertEquals(150, BrightnessCycle.next(64))
        assertEquals(235, BrightnessCycle.next(150))
        assertEquals(64, BrightnessCycle.next(235))
        assertEquals(64, BrightnessCycle.next(255))
    }

    @Test
    fun codecRoundTripPreservesConfig() {
        val config = MenuConfig(
            slots = listOf(
                ActionId.BACK,
                ActionId.BRIGHTNESS,
                ActionId.LAUNCH_APP,
                ActionId.ROTATION,
                ActionId.SHORTCUT,
            ),
            launchPackage = "ua.example.app",
            shortcutPackage = "ua.example.app",
            shortcutActivity = "ua.example.app.MainActivity",
        )
        val decoded = MenuConfigCodec.decode(MenuConfigCodec.encode(config))
        assertEquals(config, decoded)
    }

    @Test
    fun codecFallsBackForBrokenValues() {
        val decoded = MenuConfigCodec.decode(
            mapOf(
                MenuConfigCodec.SLOTS to "unknown,nothing,dock_menu",
                MenuConfigCodec.LAUNCH_PACKAGE to "  ua.example  ",
            ),
        )
        assertEquals(MenuSlots.DEFAULT, decoded.slots)
        assertEquals("ua.example", decoded.launchPackage)
        assertEquals("", decoded.shortcutPackage)
    }

    @Test
    fun codecPadsShortSlotList() {
        val decoded = MenuConfigCodec.decode(
            mapOf(MenuConfigCodec.SLOTS to "back,home"),
        )
        assertEquals(MenuSlots.MIN, decoded.slots.size)
        assertEquals(ActionId.BACK, decoded.slots[0])
        assertEquals(ActionId.HOME, decoded.slots[1])
    }

    @Test
    fun sessionClosesByTimeout() {
        val session = MenuSession(timeoutMs = 1_000L)
        assertTrue(session.open(nowMs = 100L))
        assertFalse(session.open(nowMs = 200L))
        assertNull(session.onTimeout(nowMs = 1_099L))
        assertEquals(1L, session.remainingMs(nowMs = 1_099L))
        assertEquals(MenuCloseReason.TIMEOUT, session.onTimeout(nowMs = 1_100L))
        assertFalse(session.isOpen)
        assertEquals(MenuCloseReason.TIMEOUT, session.lastCloseReason)
        assertNull(session.onTimeout(nowMs = 5_000L))
    }

    @Test
    fun sessionClosesByTapBackAndSlot() {
        val session = MenuSession()
        assertTrue(session.open(nowMs = 0L))
        assertEquals(MenuCloseReason.OUTSIDE_TAP, session.onOutsideTap())
        assertNull(session.onBack())

        assertTrue(session.open(nowMs = 10L))
        assertEquals(MenuCloseReason.BACK, session.onBack())
        assertNull(session.onSlot())

        assertTrue(session.open(nowMs = 20L))
        assertEquals(MenuCloseReason.SLOT_INVOKED, session.onSlot())
        assertNotNull(session.lastCloseReason)
    }
}
