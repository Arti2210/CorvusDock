package ua.corvus.dock.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId

class SkinModelTest {
    @Test
    fun tenBuiltInSkinsWithUniqueStableIds() {
        assertEquals(10, SkinId.entries.size)
        assertEquals(10, SkinId.entries.map { it.id }.toSet().size)
        assertEquals("crow_wing", SkinId.CROW_WING.id)
        assertEquals(SkinId.RAVEN, SkinId.fromId("raven"))
        assertNull(SkinId.fromId("missing"))
    }

    @Test
    fun defaultGestureMapCoversEveryGesture() {
        val map = DefaultGestureActions.map()
        assertEquals(GestureId.entries.toSet(), map.keys)
        assertEquals(ActionId.BACK, map.getValue(GestureId.TAP))
        assertEquals(ActionId.NOTHING, map.getValue(GestureId.DOUBLE_TAP))
        assertEquals(ActionId.HOME, map.getValue(GestureId.HOLD_RELEASE))
        assertEquals(ActionId.RECENTS, map.getValue(GestureId.HOLD_LEFT))
        assertEquals(ActionId.RECENTS, map.getValue(GestureId.HOLD_RIGHT))
        assertEquals(ActionId.NOTHING, map.getValue(GestureId.HOLD_UP))
        assertEquals(ActionId.NOTHING, map.getValue(GestureId.HOLD_DOWN))
    }
}
