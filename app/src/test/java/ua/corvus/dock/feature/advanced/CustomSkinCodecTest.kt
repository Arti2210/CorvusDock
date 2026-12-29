package ua.corvus.dock.feature.advanced

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind

class CustomSkinCodecTest {
    @Test
    fun encodeDecode_roundTripsSkinsWithSpecialText() {
        val skins = listOf(
            CustomSkinModel.normalize(
                CustomSkin(
                    id = "custom_1",
                    name = "Мій скін | з; роздільниками, і пробілами",
                    shape = DockShape.SQUIRCLE,
                    emblem = EmblemKind.RING,
                    layers = listOf(
                        SkinLayer(
                            role = LayerRole.SHADOW,
                            color = 0xFF000000.toInt(),
                            alpha = 0.35f,
                            scale = 1.04f,
                            enabled = true,
                        ),
                        SkinLayer(
                            role = LayerRole.EMBLEM,
                            color = 0xFFE0A030.toInt(),
                            alpha = 0.8f,
                            scale = 0.22f,
                            enabled = false,
                        ),
                    ),
                ),
            ),
        )
        val encoded = CustomSkinCodec.encode(skins)
        assertTrue(encoded.contains("\n").not())
        assertEquals(skins, CustomSkinCodec.decode(encoded))
    }

    @Test
    fun encodeDecode_multipleSkinsPreserveOrder() {
        val skins = listOf(
            CustomSkinModel.normalize(CustomSkin(id = "one", name = "Перший")),
            CustomSkinModel.normalize(
                CustomSkin(id = "two", name = "Другий", shape = DockShape.CAPSULE),
            ),
        )
        val decoded = CustomSkinCodec.decode(CustomSkinCodec.encode(skins))
        assertEquals(listOf("one", "two"), decoded.map { it.id })
        assertEquals(DockShape.CAPSULE, decoded[1].shape)
    }

    @Test
    fun decode_handlesEmptyAndMalformedInput() {
        assertTrue(CustomSkinCodec.decode(null).isEmpty())
        assertTrue(CustomSkinCodec.decode("   ").isEmpty())
        assertTrue(CustomSkinCodec.decode("broken|line").isEmpty())

        val decoded = CustomSkinCodec.decode("not|enough|fields")
        assertTrue(decoded.isEmpty())

        val withUnknownEnums = CustomSkinCodec.decode(
            "id|name|unknown_shape|unknown_emblem|badrole,#123456,abc,NaN,0",
        )
        assertEquals(1, withUnknownEnums.size)
        assertEquals(DockShape.CIRCLE, withUnknownEnums[0].shape)
        assertEquals(EmblemKind.DOT, withUnknownEnums[0].emblem)
        assertEquals(1, withUnknownEnums[0].layers.size)
        val layer = withUnknownEnums[0].layers[0]
        assertEquals(LayerRole.BODY, layer.role)
        assertEquals(0xFF123456.toInt(), layer.color)
        assertEquals(1f, layer.alpha, 0f)
        assertEquals(1f, layer.scale, 0f)
        assertFalse(layer.enabled)
    }

    @Test
    fun encode_clampsInvalidValuesBeforeWriting() {
        val skin = CustomSkin(
            id = "custom",
            name = "  Name  ",
            layers = listOf(SkinLayer(role = LayerRole.BODY, alpha = 2f, scale = 99f)),
        )
        val encoded = CustomSkinCodec.encode(listOf(skin))
        val decoded = CustomSkinCodec.decode(encoded)
        assertEquals("Name", decoded[0].name)
        assertEquals(1f, decoded[0].layers[0].alpha, 0f)
        assertEquals(CustomSkinModel.MAX_LAYER_SCALE, decoded[0].layers[0].scale, 0f)
    }
}
