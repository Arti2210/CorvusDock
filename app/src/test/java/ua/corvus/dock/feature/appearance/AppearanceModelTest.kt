package ua.corvus.dock.feature.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.settings.AppearanceSettings
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind
import ua.corvus.dock.settings.SkinId

class AppearanceModelTest {
    @Test
    fun catalogContainsAllTenSkinsWithStableIds() {
        assertEquals(10, SkinCatalog.all.size)
        assertEquals(
            SkinId.entries.map { it.id }.toSet(),
            SkinCatalog.all.map { it.id }.toSet(),
        )
        assertEquals(SkinId.CROW_WING.id, SkinCatalog.defaultSkinId)
        assertEquals("crow_wing", SkinCatalog.defaultSkinId)
        assertTrue(SkinCatalog.contains(SkinId.RAVEN.id))
        assertTrue(!SkinCatalog.contains("missing"))
    }

    @Test
    fun defaultLookIsPeroCrowWing() {
        val defaults = AppearanceModel.defaults()
        assertEquals(SkinId.CROW_WING.id, defaults.skinId)
        assertEquals(EmblemKind.DOT, defaults.emblem)
        assertEquals(DockShape.CIRCLE, defaults.shape)
        assertEquals(1f, defaults.opacity)
        assertEquals(defaults, AppearanceModel.normalize(defaults))
        assertEquals(
            SkinId.CROW_WING.id,
            SkinCatalog.forId("unknown_skin").id,
        )
    }

    @Test
    fun normalizeClampsBrokenAppearance() {
        val broken = AppearanceSettings(
            skinId = "bad_skin",
            primaryColor = 0,
            accentColor = 0x00123456,
            opacity = Float.NaN,
            bevel = -2f,
            depth = 3f,
            shadowRadius = Float.POSITIVE_INFINITY,
            shadowOffset = -0.5f,
            shadowStrength = 2f,
            highlight = 0.25f,
            emblemSize = 9f,
            emblemColor = 0,
            customEmblemUri = "   ",
            recentColors = listOf(0xFF112233.toInt(), 0x00112233, 0xFF112233.toInt()),
        )
        val normalized = AppearanceModel.normalize(broken)
        assertEquals(SkinId.CROW_WING.id, normalized.skinId)
        assertEquals(AppearanceSettings.DEFAULT_PRIMARY_COLOR, normalized.primaryColor)
        assertEquals(AppearanceSettings.DEFAULT_ACCENT_COLOR, normalized.accentColor)
        assertEquals(1f, normalized.opacity)
        assertEquals(0f, normalized.bevel)
        assertEquals(1f, normalized.depth)
        assertEquals(0.5f, normalized.shadowRadius)
        assertEquals(0f, normalized.shadowOffset)
        assertEquals(1f, normalized.shadowStrength)
        assertEquals(0.25f, normalized.highlight)
        assertEquals(1f, normalized.emblemSize)
        assertEquals(AppearanceSettings.DEFAULT_EMBLEM_COLOR, normalized.emblemColor)
        assertEquals(null, normalized.customEmblemUri)
        assertEquals(listOf(0xFF112233.toInt()), normalized.recentColors)
    }

    @Test
    fun opacityNeverDropsBelowMinimum() {
        val normalized = AppearanceModel.normalize(
            AppearanceSettings(opacity = 0.01f),
        )
        assertEquals(AppearanceModel.MIN_OPACITY, normalized.opacity)
        assertEquals(1f, AppearanceModel.normalize(AppearanceSettings(opacity = 7f)).opacity)
    }

    @Test
    fun selectingSkinAppliesPaletteAndEmblemKeepsDiameter() {
        val current = AppearanceSettings(
            diameterDp = 42f,
            shape = DockShape.CAPSULE,
            bevel = 0.9f,
        )
        val raven = AppearanceModel.forSkin(current, SkinId.RAVEN.id)
        val ravenSkin = SkinCatalog.forId(SkinId.RAVEN.id)
        assertEquals(SkinId.RAVEN.id, raven.skinId)
        assertEquals(ravenSkin.primaryColor, raven.primaryColor)
        assertEquals(ravenSkin.accentColor, raven.accentColor)
        assertEquals(EmblemKind.CROW, raven.emblem)
        assertEquals(42f, raven.diameterDp)
        assertEquals(0.9f, raven.bevel)
        assertEquals(DockShape.CAPSULE, raven.shape)

        val fallback = AppearanceModel.forSkin(current, "missing")
        assertEquals(SkinId.CROW_WING.id, fallback.skinId)
        assertEquals(EmblemKind.DOT, fallback.emblem)
    }

    @Test
    fun recentColorsAreUniqueAndLimited() {
        var appearance = AppearanceModel.defaults()
        for (index in 0 until 12) {
            appearance = AppearanceModel.withRecentColor(
                appearance,
                0xFF100000.toInt() + index * 0x010101,
            )
        }
        assertEquals(ColorMath.MAX_RECENT_COLORS, appearance.recentColors.size)
        assertEquals(appearance.recentColors.size, appearance.recentColors.toSet().size)
        val repeated = AppearanceModel.withRecentColor(appearance, 0xFF100000.toInt() + 11 * 0x010101)
        assertEquals(ColorMath.MAX_RECENT_COLORS, repeated.recentColors.size)
        assertEquals(repeated.recentColors.first(), 0xFF100000.toInt() + 11 * 0x010101)
        assertEquals(repeated.recentColors.size, repeated.recentColors.toSet().size)
    }

    @Test
    fun requiredMarginCoversMaxShadowAndDragScale() {
        assertEquals(
            0f,
            AppearanceModel.requiredMarginDp(
                AppearanceSettings(shadowStrength = 0f, shadowRadius = 1f, shadowOffset = 1f),
                88f,
            ),
            0.0001f,
        )
        val maxShadow = AppearanceSettings(shadowRadius = 1f, shadowOffset = 1f)
        val expected34 = 17f * (2.14f * AppearanceModel.MAX_DRAW_SCALE - 1f) + 0.05f
        assertEquals(21.6128f, expected34, 0.01f)
        assertEquals(
            expected34,
            AppearanceModel.requiredMarginDp(maxShadow, 34f),
            0.01f,
        )
        val expected88 = 44f * (2.14f * AppearanceModel.MAX_DRAW_SCALE - 1f) + 0.05f
        assertEquals(
            expected88,
            AppearanceModel.requiredMarginDp(maxShadow, 88f),
            0.01f,
        )
        val defaultRequired = AppearanceModel.requiredMarginDp(AppearanceSettings(), 34f)
        assertEquals(8.278f, defaultRequired, 0.01f)
        assertTrue(defaultRequired < 17f)
    }
}
