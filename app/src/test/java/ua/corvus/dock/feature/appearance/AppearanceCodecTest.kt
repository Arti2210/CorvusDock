package ua.corvus.dock.feature.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.settings.AppearanceSettings
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind
import ua.corvus.dock.settings.SettingsCodec
import ua.corvus.dock.settings.SettingsKeys
import ua.corvus.dock.settings.SkinId

class AppearanceCodecTest {
    @Test
    fun appearanceRoundTripsThroughSettingsCodec() {
        val appearance = AppearanceSettings(
            diameterDp = 34f,
            skinId = SkinId.RAVEN.id,
            primaryColor = 0xFF203040.toInt(),
            accentColor = 0xFFA060D0.toInt(),
            opacity = 0.65f,
            shape = DockShape.SQUIRCLE,
            bevel = 0.3f,
            depth = 0.7f,
            shadowRadius = 0.8f,
            shadowOffset = 0.2f,
            shadowStrength = 0.6f,
            highlight = 0.4f,
            emblem = EmblemKind.CUSTOM_IMAGE,
            emblemSize = 0.9f,
            emblemColor = 0xFF112233.toInt(),
            customEmblemUri = "content://media/picker/0/photo/1",
            useMaterialYou = true,
            recentColors = listOf(0xFF112233.toInt(), 0xFF445566.toInt()),
        )
        val encoded = SettingsCodec.encode(DockSettings(appearance = appearance))
        val decoded = SettingsCodec.decode(encoded).appearance
        assertEquals(appearance, decoded)
    }

    @Test
    fun invalidAppearanceValuesFallbackWithoutCrash() {
        val raw = mapOf(
            SettingsKeys.APPEARANCE_SKIN_ID to "unknown",
            SettingsKeys.APPEARANCE_PRIMARY_COLOR to 0,
            SettingsKeys.APPEARANCE_ACCENT_COLOR to 0x00123456,
            SettingsKeys.APPEARANCE_OPACITY to -3f,
            SettingsKeys.APPEARANCE_SHAPE to "oval",
            SettingsKeys.APPEARANCE_BEVEL to Float.NaN,
            SettingsKeys.APPEARANCE_DEPTH to 5f,
            SettingsKeys.APPEARANCE_EMBLEM to "star",
            SettingsKeys.APPEARANCE_EMBLEM_COLOR to "bad",
            SettingsKeys.APPEARANCE_CUSTOM_EMBLEM_URI to "   ",
            SettingsKeys.APPEARANCE_USE_MATERIAL_YOU to "yes",
            SettingsKeys.APPEARANCE_RECENT_COLORS to "ZZZZ,FF112233,ff112233,FF445566,FF778899",
        )
        val appearance = SettingsCodec.decode(raw).appearance
        assertEquals(SkinId.CROW_WING.id, appearance.skinId)
        assertEquals(AppearanceSettings.DEFAULT_PRIMARY_COLOR, appearance.primaryColor)
        assertEquals(AppearanceSettings.DEFAULT_ACCENT_COLOR, appearance.accentColor)
        assertEquals(0.2f, appearance.opacity)
        assertEquals(DockShape.CIRCLE, appearance.shape)
        assertEquals(0.5f, appearance.bevel)
        assertEquals(1f, appearance.depth)
        assertEquals(EmblemKind.DOT, appearance.emblem)
        assertEquals(AppearanceSettings.DEFAULT_EMBLEM_COLOR, appearance.emblemColor)
        assertNull(appearance.customEmblemUri)
        assertFalse(appearance.useMaterialYou)
        assertEquals(
            listOf(0xFF112233.toInt(), 0xFF445566.toInt(), 0xFF778899.toInt()),
            appearance.recentColors,
        )
        assertTrue(appearance.recentColors.size <= 8)
    }

    @Test
    fun emptyConfigKeepsCrowWingDefault() {
        val appearance = SettingsCodec.decode(emptyMap()).appearance
        assertEquals(SkinId.CROW_WING.id, appearance.skinId)
        assertEquals(EmblemKind.DOT, appearance.emblem)
        assertEquals(DockShape.CIRCLE, appearance.shape)
        assertEquals(1f, appearance.opacity)
    }
}
