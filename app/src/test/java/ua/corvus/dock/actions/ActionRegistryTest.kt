package ua.corvus.dock.actions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ActionRegistryTest {
    @Test
    fun idsAreUniqueAndStable() {
        val ids = ActionId.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals("nothing", ActionId.NOTHING.id)
        assertEquals("back", ActionId.BACK.id)
        assertEquals("clear_background", ActionId.CLEAR_BACKGROUND.id)
        assertEquals("open_settings", ActionId.OPEN_SETTINGS.id)
    }

    @Test
    fun byIdFindsKnownAndRejectsUnknown() {
        assertEquals(ActionId.BACK, ActionRegistry.byId("back"))
        assertEquals(ActionId.SCREENSHOT, ActionRegistry.byId("screenshot"))
        assertNull(ActionRegistry.byId("unknown_action"))
        assertNull(ActionRegistry.byId(null))
    }

    @Test
    fun groupedCoversAllActions() {
        val grouped = ActionRegistry.grouped()
        assertEquals(ActionGroup.entries.toSet(), grouped.keys)
        val flat = grouped.values.flatten().toSet()
        assertEquals(ActionId.entries.toSet(), flat)
        assertNotNull(grouped[ActionGroup.NAVIGATION]?.firstOrNull { it == ActionId.BACK })
        assertNotNull(grouped[ActionGroup.MEDIA]?.firstOrNull { it == ActionId.PLAY_PAUSE })
    }
}
