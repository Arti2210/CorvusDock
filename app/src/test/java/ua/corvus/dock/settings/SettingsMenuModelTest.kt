package ua.corvus.dock.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.core.SettingsSection

class SettingsMenuModelTest {
    private fun section(id: String): SettingsSection = SettingsSection(id = id, titleRes = 0) {}

    @Test
    fun primarySectionsKeepDefinedOrder() {
        val sections = listOf(
            section("m12_system"),
            section("m02-gestures"),
            section("size"),
            section("m06_theme"),
            section("appearance"),
        )
        val primary = SettingsMenuModel.primarySections(sections)
        assertEquals(
            listOf("size", "appearance", "m06_theme", "m02-gestures"),
            primary.map { it.id },
        )
    }

    @Test
    fun unknownSectionsGoToExtraGroupAutomatically() {
        val meta = SettingsMenuModel.metaFor("new-module")
        assertEquals(SettingsMenuGroup.EXTRA, meta.group)
        assertTrue(!SettingsMenuModel.isPrimary("new-module"))
    }

    @Test
    fun groupsContainKnownSectionsAndPreserveOrder() {
        val sections = listOf(
            section("m12_system"),
            section("size"),
            section("autohide"),
            section("m08_enable"),
            section("new-module"),
        )
        val groups = SettingsMenuModel.orderedGroups(sections)
        assertEquals(
            listOf(
                SettingsMenuGroup.APPEARANCE,
                SettingsMenuGroup.CONTROLS,
                SettingsMenuGroup.SYSTEM,
                SettingsMenuGroup.EXTRA,
            ),
            groups.map { it.first },
        )
        assertEquals(listOf("size"), groups[0].second.map { it.id })
        assertEquals(listOf("autohide"), groups[1].second.map { it.id })
        assertEquals(listOf("m12_system", "m08_enable"), groups[2].second.map { it.id })
        assertEquals(listOf("new-module"), groups[3].second.map { it.id })
    }

    @Test
    fun primaryMarkersCoverMainScreenSections() {
        for (id in SettingsMenuModel.primaryOrder) {
            assertTrue(SettingsMenuModel.isPrimary(id))
            assertTrue(SettingsMenuModel.metaFor(id).onMainScreen)
        }
    }
}
