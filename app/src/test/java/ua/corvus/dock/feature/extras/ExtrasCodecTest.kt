package ua.corvus.dock.feature.extras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId
import ua.corvus.dock.settings.DockAnchor
import ua.corvus.dock.settings.DockEdge
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind

class ExtrasCodecTest {
    @Test
    fun emptyMap_returnsDisabledDefaults() {
        val settings = ExtrasCodec.decode(emptyMap())
        assertFalse(settings.toggles.gloveMode)
        assertFalse(settings.toggles.chargeRing)
        assertFalse(settings.toggles.macros)
        assertFalse(settings.toggles.customSkins)
        assertFalse(settings.toggles.smartPosition)
        assertTrue(settings.macros.isEmpty())
        assertTrue(settings.customSkins.isEmpty())
        assertTrue(settings.smartPosition.selectedPackages.isEmpty())
        assertTrue(settings.smartPosition.positions.isEmpty())
    }

    @Test
    fun encodeDecode_roundTripsFullSettings() {
        val skin = CustomSkinModel.normalize(
            CustomSkin(
                id = "custom_1",
                name = "Мій скін",
                shape = DockShape.HEXAGON,
                emblem = EmblemKind.CROW,
                layers = CustomSkinModel.defaultLayers(),
            ),
        )
        val smartBase = SmartPositionModel.selectPackage(
            SmartPositionSettings(),
            "com.example.app",
        )
        val smartPortrait = SmartPositionModel.remember(
            settings = smartBase,
            packageName = "com.example.app",
            anchor = DockAnchor(DockEdge.LEFT, 0.25f),
            landscape = false,
        )
        val smartBoth = SmartPositionModel.remember(
            settings = smartPortrait,
            packageName = "com.example.app",
            anchor = DockAnchor(DockEdge.BOTTOM, 0.7f),
            landscape = true,
        )
        val settings = ExtrasSettings(
            toggles = ExtrasToggles(
                gloveMode = true,
                chargeRing = true,
                macros = true,
                customSkins = true,
                smartPosition = true,
            ),
            macros = mapOf(
                GestureId.TAP to listOf(
                    MacroStep(ActionId.BACK, 120L),
                    MacroStep(ActionId.HOME, 0L),
                ),
                GestureId.HOLD_LEFT to listOf(
                    MacroStep(ActionId.RECENTS, 200L),
                    MacroStep(ActionId.SCREENSHOT, 0L),
                    MacroStep(ActionId.LOCK_SCREEN, 0L),
                ),
            ),
            customSkins = listOf(skin),
            smartPosition = smartBoth,
        )

        val encoded = ExtrasCodec.encode(settings)
        assertEquals(true, encoded[ExtrasKeys.GLOVE_MODE])
        assertEquals("back:120,home:0", encoded[ExtrasKeys.macro(GestureId.TAP)])
        assertTrue(encoded.containsKey(ExtrasKeys.CUSTOM_SKINS))
        assertEquals(
            "com.example.app",
            encoded[ExtrasKeys.SMART_PACKAGES],
        )
        assertTrue(encoded.containsKey(ExtrasKeys.smartPosition("com.example.app")))

        assertEquals(settings.normalized(), ExtrasCodec.decode(encoded))
    }

    @Test
    fun encode_emptySettingsStillWritesTogglesOnly() {
        val encoded = ExtrasCodec.encode(ExtrasSettings())
        assertEquals(5, encoded.size)
        assertFalse(encoded.containsKey(ExtrasKeys.CUSTOM_SKINS))
        assertFalse(encoded.containsKey(ExtrasKeys.SMART_PACKAGES))
        assertTrue(encoded.keys.none { it.startsWith(ExtrasKeys.MACRO_PREFIX) })
    }

    @Test
    fun decode_ignoresWrongTypesAndMalformedContent() {
        val raw = mapOf(
            ExtrasKeys.GLOVE_MODE to "true",
            ExtrasKeys.CHARGE_RING to true,
            ExtrasKeys.macro(GestureId.TAP) to "back:100,broken,extra",
            ExtrasKeys.macro(GestureId.DOUBLE_TAP) to "only_one:10",
            ExtrasKeys.CUSTOM_SKINS to "bad|line",
            ExtrasKeys.SMART_PACKAGES to "com.example.app, bad package, ",
            ExtrasKeys.smartPosition("com.example.app") to "left:not_a_number|right:0.2",
            ExtrasKeys.smartPosition("com.example.other") to "left:0.4|right:0.2",
            "unknown.key" to "ignored",
        )
        val decoded = ExtrasCodec.decode(raw)
        assertFalse(decoded.toggles.gloveMode)
        assertTrue(decoded.toggles.chargeRing)
        assertTrue(decoded.toggles.macros.not())
        assertTrue(decoded.macros.isEmpty())
        assertTrue(decoded.customSkins.isEmpty())
        assertEquals(setOf("com.example.app"), decoded.smartPosition.selectedPackages)
        assertTrue(decoded.smartPosition.positions.isEmpty())
    }

    @Test
    fun decode_normalizesMacrosSkinsAndSmartPositions() {
        val raw = mapOf(
            ExtrasKeys.MACROS_ENABLED to true,
            ExtrasKeys.macro(GestureId.TAP) to "back:99999,home:0,nothing:10",
            ExtrasKeys.CUSTOM_SKINS to CustomSkinCodec.encode(
                listOf(CustomSkin(id = "a", name = "A"), CustomSkin(id = "a", name = "B")),
            ),
            ExtrasKeys.SMART_PACKAGES to "com.example.app",
            ExtrasKeys.smartPosition("com.example.app") to "left:5|right:-5",
        )
        val decoded = ExtrasCodec.decode(raw)
        assertTrue(decoded.toggles.macros)
        assertEquals(
            listOf(
                MacroStep(ActionId.BACK, MacroModel.MAX_PAUSE_MS),
                MacroStep(ActionId.HOME, 0L),
            ),
            decoded.macros[GestureId.TAP],
        )
        assertEquals(1, decoded.customSkins.size)
        assertEquals("A", decoded.customSkins[0].name)
        val position = decoded.smartPosition.positions.getValue("com.example.app")
        assertEquals(1f, position.portrait.fraction, 0f)
        assertEquals(0f, position.landscape.fraction, 0f)
    }

    @Test
    fun normalized_dropsInvalidMacrosAndDeduplicatesSkins() {
        val settings = ExtrasSettings(
            macros = mapOf(
                GestureId.TAP to listOf(MacroStep(ActionId.BACK)),
                GestureId.HOLD_UP to listOf(MacroStep(ActionId.BACK, 1L), MacroStep(ActionId.NOTHING)),
            ),
            customSkins = listOf(
                CustomSkin(id = "a", name = "A"),
                CustomSkin(id = "a", name = "B"),
            ),
        )
        val normalized = settings.normalized()
        assertNull(normalized.macros[GestureId.TAP])
        assertNull(normalized.macros[GestureId.HOLD_UP])
        assertEquals(1, normalized.customSkins.size)
        assertEquals("A", normalized.customSkins[0].name)
    }
}
