package ua.corvus.dock.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.GestureId

class SettingsCodecTest {
    @Test
    fun emptyConfig_returnsDefaults() {
        val settings = SettingsCodec.decode(emptyMap())
        assertEquals(34f, settings.appearance.diameterDp)
        assertEquals(SkinId.CROW_WING.id, settings.appearance.skinId)
        assertEquals(DockEdge.RIGHT, settings.position.portrait.edge)
        assertEquals(0.6f, settings.position.portrait.fraction)
        assertEquals(ActionId.BACK, settings.actions.getValue(GestureId.TAP))
        assertEquals(ActionId.NOTHING, settings.actions.getValue(GestureId.DOUBLE_TAP))
        assertEquals(ActionId.HOME, settings.actions.getValue(GestureId.HOLD_RELEASE))
        assertEquals(ActionId.RECENTS, settings.actions.getValue(GestureId.HOLD_LEFT))
        assertEquals(ActionId.RECENTS, settings.actions.getValue(GestureId.HOLD_RIGHT))
        assertEquals(ActionId.NOTHING, settings.actions.getValue(GestureId.HOLD_UP))
        assertEquals(ActionId.NOTHING, settings.actions.getValue(GestureId.HOLD_DOWN))
    }

    @Test
    fun unknownActionId_fallsBackToDefault() {
        val raw = mapOf(
            SettingsKeys.gesture(GestureId.TAP) to "неіснуюча_дія",
            SettingsKeys.gesture(GestureId.DOUBLE_TAP) to "still_unknown",
            SettingsKeys.gesture(GestureId.HOLD_UP) to "torch",
        )
        val settings = SettingsCodec.decode(raw)
        assertEquals(ActionId.BACK, settings.actions.getValue(GestureId.TAP))
        assertEquals(ActionId.NOTHING, settings.actions.getValue(GestureId.DOUBLE_TAP))
        assertEquals(ActionId.TORCH, settings.actions.getValue(GestureId.HOLD_UP))
        assertEquals(GestureId.entries.size, settings.actions.size)
    }

    @Test
    fun brokenAppearanceFallsBackToDefaults() {
        val raw = mapOf(
            SettingsKeys.APPEARANCE_DIAMETER_DP to -10f,
            SettingsKeys.APPEARANCE_SKIN_ID to "unknown_skin",
        )
        val settings = SettingsCodec.decode(raw)
        assertEquals(34f, settings.appearance.diameterDp)
        assertEquals(SkinId.CROW_WING.id, settings.appearance.skinId)

        val nanSettings = SettingsCodec.decode(
            mapOf(SettingsKeys.APPEARANCE_DIAMETER_DP to Float.NaN),
        )
        assertEquals(34f, nanSettings.appearance.diameterDp)
    }

    @Test
    fun brokenPositionFallsBackToDefaults() {
        val raw = mapOf(
            SettingsKeys.POSITION_PORTRAIT_EDGE to "diagonal",
            SettingsKeys.POSITION_PORTRAIT_FRACTION to 5f,
            SettingsKeys.POSITION_LANDSCAPE_EDGE to "left",
            SettingsKeys.POSITION_LANDSCAPE_FRACTION to "bad",
        )
        val settings = SettingsCodec.decode(raw)
        assertEquals(DockEdge.RIGHT, settings.position.portrait.edge)
        assertEquals(0.6f, settings.position.portrait.fraction)
        assertEquals(DockEdge.LEFT, settings.position.landscape.edge)
        assertEquals(0.6f, settings.position.landscape.fraction)
    }

    @Test
    fun knownValuesDecoded() {
        val raw = mapOf(
            SettingsKeys.SCHEMA_VERSION to 2,
            SettingsKeys.APPEARANCE_DIAMETER_DP to 34f,
            SettingsKeys.APPEARANCE_SKIN_ID to SkinId.RAVEN.id,
            SettingsKeys.POSITION_PORTRAIT_EDGE to DockEdge.LEFT.id,
            SettingsKeys.POSITION_PORTRAIT_FRACTION to 0.25f,
            SettingsKeys.POSITION_LANDSCAPE_EDGE to DockEdge.BOTTOM.id,
            SettingsKeys.POSITION_LANDSCAPE_FRACTION to 0.75f,
            SettingsKeys.gesture(GestureId.SWIPE_UP) to ActionId.NOTIFICATIONS.id,
        )
        val settings = SettingsCodec.decode(raw)
        assertEquals(34f, settings.appearance.diameterDp)
        assertEquals(SkinId.RAVEN.id, settings.appearance.skinId)
        assertEquals(DockAnchor(DockEdge.LEFT, 0.25f), settings.position.portrait)
        assertEquals(DockAnchor(DockEdge.BOTTOM, 0.75f), settings.position.landscape)
        assertEquals(ActionId.NOTIFICATIONS, settings.actions.getValue(GestureId.SWIPE_UP))
        assertEquals(2, settings.schemaVersion)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val original = SettingsCodec.decode(
            mapOf(
                SettingsKeys.APPEARANCE_DIAMETER_DP to 42f,
                SettingsKeys.APPEARANCE_SKIN_ID to SkinId.TITAN.id,
                SettingsKeys.gesture(GestureId.TAP) to ActionId.HOME.id,
            ),
        )
        val encoded = SettingsCodec.encode(original)
        assertEquals(SettingsSchema.CURRENT_VERSION, encoded[SettingsKeys.SCHEMA_VERSION])
        assertTrue(encoded.containsKey(SettingsKeys.gesture(GestureId.TAP)))
        val decoded = SettingsCodec.decode(encoded)
        assertEquals(original.appearance, decoded.appearance)
        assertEquals(original.position, decoded.position)
        assertEquals(original.actions, decoded.actions)
        assertNotEquals(ActionId.BACK, decoded.actions.getValue(GestureId.TAP))
    }
}
