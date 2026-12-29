package ua.corvus.dock.feature.position

import org.junit.Assert.assertEquals
import org.junit.Test

class PositionBehaviorCodecTest {
    @Test
    fun emptyConfig_returnsDefaults() {
        val settings = PositionBehaviorCodec.decode(emptyMap())
        assertEquals(SnapMode.LEFT_RIGHT, settings.snapMode)
        assertEquals(0f, settings.edgeInsetDp, 0f)
        assertEquals(0.55f, settings.idleOpacity, 0f)
        assertEquals(1f, settings.activeOpacity, 0f)
        assertEquals(2_000L, settings.fadeDelayMs)
        assertEquals(false, settings.halfHideEnabled)
        assertEquals(5_000L, settings.halfHideDelayMs)
        assertEquals(true, settings.avoidKeyboard)
        assertEquals(false, settings.positionLocked)
        assertEquals(false, settings.burnInProtection)
        assertEquals(false, settings.dragHideEnabled)
        assertEquals(FreePosition(0.5f, 0.5f), settings.freePortrait)
        assertEquals(FreePosition(0.5f, 0.5f), settings.freeLandscape)
    }

    @Test
    fun encodeDecode_roundTrip() {
        val original = PositionBehaviorSettings(
            snapMode = SnapMode.FOUR_EDGES,
            edgeInsetDp = 12f,
            idleOpacity = 0.4f,
            activeOpacity = 0.9f,
            fadeDelayMs = 3_500L,
            halfHideEnabled = true,
            halfHideDelayMs = 8_000L,
            avoidKeyboard = false,
            positionLocked = true,
            burnInProtection = true,
            dragHideEnabled = true,
            freePortrait = FreePosition(0.2f, 0.8f),
            freeLandscape = FreePosition(0.7f, 0.3f),
        )
        val decoded = PositionBehaviorCodec.decode(PositionBehaviorCodec.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun brokenValues_areClampedOrFallbackToDefaults() {
        val raw = mapOf(
            PositionBehaviorCodec.SNAP_MODE to "diagonal",
            PositionBehaviorCodec.EDGE_INSET_DP to 500f,
            PositionBehaviorCodec.IDLE_OPACITY to Float.NaN,
            PositionBehaviorCodec.ACTIVE_OPACITY to -5f,
            PositionBehaviorCodec.FADE_DELAY_MS to 10L,
            PositionBehaviorCodec.HALF_HIDE_ENABLED to "yes",
            PositionBehaviorCodec.HALF_HIDE_DELAY_MS to 999_999L,
            PositionBehaviorCodec.AVOID_KEYBOARD to 17,
            PositionBehaviorCodec.POSITION_LOCKED to "true",
            PositionBehaviorCodec.BURN_IN_PROTECTION to null,
        )
        val decoded = PositionBehaviorCodec.decode(raw)
        assertEquals(SnapMode.LEFT_RIGHT, decoded.snapMode)
        assertEquals(PositionBehaviorSettings.MAX_EDGE_INSET_DP, decoded.edgeInsetDp, 0f)
        assertEquals(PositionBehaviorSettings.DEFAULT_IDLE_OPACITY, decoded.idleOpacity, 0f)
        assertEquals(PositionBehaviorSettings.MIN_OPACITY, decoded.activeOpacity, 0f)
        assertEquals(PositionBehaviorSettings.MIN_FADE_DELAY_MS, decoded.fadeDelayMs)
        assertEquals(false, decoded.halfHideEnabled)
        assertEquals(PositionBehaviorSettings.MAX_HALF_HIDE_DELAY_MS, decoded.halfHideDelayMs)
        assertEquals(true, decoded.avoidKeyboard)
        assertEquals(false, decoded.positionLocked)
        assertEquals(false, decoded.burnInProtection)
        assertEquals(false, decoded.dragHideEnabled)
        assertEquals(FreePosition(0.5f, 0.5f), decoded.freePortrait)
    }

    @Test
    fun unknownSnapMode_fallsBackButKnownIdsDecoded() {
        for (mode in SnapMode.entries) {
            val decoded = PositionBehaviorCodec.decode(
                mapOf(PositionBehaviorCodec.SNAP_MODE to mode.id),
            )
            assertEquals(mode, decoded.snapMode)
        }
    }

    @Test
    fun encode_normalizesBounds() {
        val encoded = PositionBehaviorCodec.encode(
            PositionBehaviorSettings(
                edgeInsetDp = -4f,
                idleOpacity = 5f,
                activeOpacity = 0f,
                fadeDelayMs = 100_000L,
                halfHideDelayMs = 0L,
            ),
        )
        assertEquals(0f, encoded[PositionBehaviorCodec.EDGE_INSET_DP] as Float, 0f)
        assertEquals(1f, encoded[PositionBehaviorCodec.IDLE_OPACITY] as Float, 0f)
        assertEquals(0.1f, encoded[PositionBehaviorCodec.ACTIVE_OPACITY] as Float, 0f)
        assertEquals(10_000L, encoded[PositionBehaviorCodec.FADE_DELAY_MS] as Long)
        assertEquals(500L, encoded[PositionBehaviorCodec.HALF_HIDE_DELAY_MS] as Long)
    }
}
