package ua.corvus.dock.feature.advanced

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind

class CustomSkinModelTest {
    @Test
    fun defaultLayers_haveExpectedRolesAndAreNormalized() {
        val layers = CustomSkinModel.defaultLayers()
        assertEquals(5, layers.size)
        assertTrue(layers.any { it.role == LayerRole.BODY })
        assertTrue(layers.any { it.role == LayerRole.EMBLEM })
        for (layer in layers) {
            assertEquals(layer, CustomSkinModel.normalizeLayer(layer))
        }
    }

    @Test
    fun parseColorHex_acceptsSixAndEightDigits() {
        assertEquals(0xFFFFFFFF.toInt(), CustomSkinModel.parseColorHex("#FFFFFF"))
        assertEquals(0xFFFFFFFF.toInt(), CustomSkinModel.parseColorHex("ffffff"))
        assertEquals(0xFF3B4A8C.toInt(), CustomSkinModel.parseColorHex("  #3b4a8c  "))
        assertEquals(0x803B4A8C.toInt(), CustomSkinModel.parseColorHex("#803B4A8C"))
    }

    @Test
    fun parseColorHex_rejectsMalformedValues() {
        assertNull(CustomSkinModel.parseColorHex(null))
        assertNull(CustomSkinModel.parseColorHex(""))
        assertNull(CustomSkinModel.parseColorHex("#FFF"))
        assertNull(CustomSkinModel.parseColorHex("#GGGGGG"))
        assertNull(CustomSkinModel.parseColorHex("0x112233"))
    }

    @Test
    fun colorHex_omitsAlphaAndUppercases() {
        assertEquals("#0E1016", CustomSkinModel.colorHex(0xFF0E1016.toInt()))
        assertEquals("#FFFFFF", CustomSkinModel.colorHex(0x80FFFFFF.toInt()))
    }

    @Test
    fun normalizeId_sanitizesAndFallsBack() {
        assertEquals("custom_1", CustomSkinModel.normalizeId("  Custom-1!  "))
        assertEquals("custom", CustomSkinModel.normalizeId("   "))
        assertEquals("custom", CustomSkinModel.normalizeId(null))
        assertEquals(CustomSkinModel.MAX_NAME_LENGTH, CustomSkinModel.normalizeId("a".repeat(100)).length)
    }

    @Test
    fun uniqueId_avoidsCollisions() {
        assertEquals("custom", CustomSkinModel.uniqueId(emptyList(), "custom"))
        assertEquals("custom_2", CustomSkinModel.uniqueId(listOf("custom"), "custom"))
        assertEquals(
            "custom_3",
            CustomSkinModel.uniqueId(listOf("custom", "custom_2"), "custom"),
        )
    }

    @Test
    fun normalize_clampsLayersAndFillsDefaults() {
        val layer = SkinLayer(
            role = LayerRole.BODY,
            color = CustomSkinModel.DEFAULT_LAYER_COLOR,
            alpha = 5f,
            scale = 99f,
        )
        val normalizedLayer = CustomSkinModel.normalizeLayer(layer)
        assertEquals(1f, normalizedLayer.alpha, 0f)
        assertEquals(CustomSkinModel.MAX_LAYER_SCALE, normalizedLayer.scale, 0f)
        assertEquals(
            0f,
            CustomSkinModel.normalizeLayer(layer.copy(alpha = -1f)).alpha,
            0f,
        )
        assertEquals(
            CustomSkinModel.MIN_LAYER_SCALE,
            CustomSkinModel.normalizeLayer(layer.copy(scale = 0f)).scale,
            0f,
        )
        assertEquals(1f, CustomSkinModel.normalizeLayer(layer.copy(alpha = Float.NaN)).alpha, 0f)
        assertEquals(1f, CustomSkinModel.normalizeLayer(layer.copy(scale = Float.NaN)).scale, 0f)

        val emptySkin = CustomSkin(id = "Bad ID!", name = "   ", layers = emptyList())
        val normalized = CustomSkinModel.normalize(emptySkin)
        assertEquals("bad_id", normalized.id)
        assertEquals("bad_id", normalized.name)
        assertEquals(5, normalized.layers.size)

        val tooMany = CustomSkin(
            id = "many",
            name = "x".repeat(100),
            layers = List(20) { SkinLayer(role = LayerRole.BODY) },
        )
        assertEquals(CustomSkinModel.MAX_LAYERS, CustomSkinModel.normalize(tooMany).layers.size)
        assertEquals(CustomSkinModel.MAX_NAME_LENGTH, CustomSkinModel.normalize(tooMany).name.length)
    }

    @Test
    fun normalizeList_deduplicatesFirstWins() {
        val first = CustomSkin(id = "one", name = "Перший")
        val second = CustomSkin(id = "one", name = "Другий")
        val third = CustomSkin(id = "two", name = "Третій")
        val normalized = CustomSkinModel.normalizeList(listOf(first, second, third))
        assertEquals(2, normalized.size)
        assertEquals("Перший", normalized[0].name)
        assertEquals("two", normalized[1].id)
    }

    @Test
    fun layerOperations_respectBounds() {
        val skin = CustomSkin(
            id = "s",
            name = "S",
            layers = listOf(
                SkinLayer(role = LayerRole.SHADOW),
                SkinLayer(role = LayerRole.BODY),
                SkinLayer(role = LayerRole.BEVEL),
            ),
        )
        val added = CustomSkinModel.addLayer(skin, LayerRole.INNER)
        assertEquals(4, added.layers.size)
        assertEquals(LayerRole.INNER, added.layers.last().role)

        val removed = CustomSkinModel.removeLayer(skin, 1)
        assertEquals(2, removed.layers.size)
        assertEquals(LayerRole.BEVEL, removed.layers[1].role)
        assertEquals(1, CustomSkinModel.removeLayer(
            CustomSkin(id = "one", name = "one", layers = listOf(SkinLayer())),
            0,
        ).layers.size)

        val moved = CustomSkinModel.moveLayer(skin, 0, 2)
        assertEquals(listOf(LayerRole.BODY, LayerRole.BEVEL, LayerRole.SHADOW), moved.layers.map { it.role })
        assertEquals(skin, CustomSkinModel.moveLayer(skin, 5, 0))
        assertEquals(skin, CustomSkinModel.moveLayer(skin, 0, 5))

        val updated = CustomSkinModel.updateLayer(skin, 1, SkinLayer(role = LayerRole.EMBLEM, alpha = 0.4f))
        assertEquals(LayerRole.EMBLEM, updated.layers[1].role)
        assertEquals(0.4f, updated.layers[1].alpha, 0f)
        assertEquals(skin, CustomSkinModel.updateLayer(skin, 10, SkinLayer(role = LayerRole.EMBLEM)))

        val full = CustomSkin(
            id = "full",
            name = "full",
            layers = List(CustomSkinModel.MAX_LAYERS) { SkinLayer(role = LayerRole.BODY) },
        )
        assertEquals(CustomSkinModel.MAX_LAYERS, CustomSkinModel.addLayer(full).layers.size)
    }

    @Test
    fun skinSpec_roundTripPreservesLayers() {
        val skin = CustomSkinModel.normalize(
            CustomSkin(
                id = "custom_1",
                name = "Мій скін",
                shape = DockShape.HEXAGON,
                emblem = EmblemKind.CROW,
                layers = listOf(
                    SkinLayer(role = LayerRole.BODY, color = 0xFF112233.toInt(), alpha = 0.8f, scale = 1f),
                    SkinLayer(role = LayerRole.EMBLEM, color = 0xFFE0A030.toInt(), enabled = false),
                ),
            ),
        )
        val spec = CustomSkinModel.toSkinSpec(skin)
        assertEquals("custom_1", spec.id)
        assertEquals("Мій скін", spec.name)
        assertEquals(DockShape.HEXAGON, spec.shape)
        assertEquals(EmblemKind.CROW, spec.emblem)
        assertEquals(2, spec.colors.size)
        val restored = CustomSkinModel.fromSkinSpec(spec)
        assertEquals(skin, restored)
    }

    @Test
    fun exportImport_roundTripsNormalizedSkins() {
        val skins = listOf(
            CustomSkin(id = "a", name = "Alpha", shape = DockShape.CAPSULE),
            CustomSkin(id = "b", name = "Beta", emblem = EmblemKind.NONE),
        )
        val export = CustomSkinModel.export(skins)
        assertEquals(2, export.skins.size)
        assertEquals(5, export.skins[0].colors.size)
        val imported = CustomSkinModel.import(export)
        assertEquals(CustomSkinModel.normalizeList(skins), imported)
    }

    @Test
    fun fromSkinSpec_handlesEmptyAndUnknownData() {
        val empty = CustomSkinModel.fromSkinSpec(
            ua.corvus.dock.settings.SkinSpec(id = "empty", name = "Empty"),
        )
        assertEquals("empty", empty.id)
        assertEquals(5, empty.layers.size)

        val withBadParams = ua.corvus.dock.settings.SkinSpec(
            id = "x",
            name = "X",
            colors = listOf(0xFF000000.toInt()),
            params = mapOf(
                "l0.role" to 999f,
                "l0.alpha" to Float.NaN,
                "l0.scale" to 10f,
                "l0.enabled" to 0f,
                "unrelated" to 1f,
            ),
        )
        val restored = CustomSkinModel.fromSkinSpec(withBadParams)
        assertNotNull(restored)
        assertEquals(1, restored.layers.size)
        assertEquals(LayerRole.BODY, restored.layers[0].role)
        assertFalse(restored.layers[0].enabled)
        assertEquals(1f, restored.layers[0].alpha, 0f)
        assertEquals(CustomSkinModel.MAX_LAYER_SCALE, restored.layers[0].scale, 0f)
    }
}
