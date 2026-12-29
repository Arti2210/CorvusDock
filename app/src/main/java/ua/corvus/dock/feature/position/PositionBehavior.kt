package ua.corvus.dock.feature.position

enum class SnapMode(val id: String) {
    LEFT_RIGHT("left_right"),
    FOUR_EDGES("four_edges"),
    FREE("free"),
    ;

    companion object {
        fun fromId(raw: String?): SnapMode? = entries.firstOrNull { it.id == raw }
    }
}

data class FreePosition(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
) {
    fun normalized(): FreePosition {
        return FreePosition(
            x = x.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
            y = y.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f,
        )
    }
}

data class PositionBehaviorSettings(
    val snapMode: SnapMode = SnapMode.LEFT_RIGHT,
    val edgeInsetDp: Float = DEFAULT_EDGE_INSET_DP,
    val idleOpacity: Float = DEFAULT_IDLE_OPACITY,
    val activeOpacity: Float = DEFAULT_ACTIVE_OPACITY,
    val fadeDelayMs: Long = DEFAULT_FADE_DELAY_MS,
    val halfHideEnabled: Boolean = false,
    val halfHideDelayMs: Long = DEFAULT_HALF_HIDE_DELAY_MS,
    val avoidKeyboard: Boolean = true,
    val positionLocked: Boolean = false,
    val burnInProtection: Boolean = false,
    val dragHideEnabled: Boolean = false,
    val freePortrait: FreePosition = FreePosition(),
    val freeLandscape: FreePosition = FreePosition(),
) {
    fun normalized(): PositionBehaviorSettings {
        val safeInset = edgeInsetDp.takeIf { it.isFinite() } ?: DEFAULT_EDGE_INSET_DP
        val safeIdle = idleOpacity.takeIf { it.isFinite() } ?: DEFAULT_IDLE_OPACITY
        val safeActive = activeOpacity.takeIf { it.isFinite() } ?: DEFAULT_ACTIVE_OPACITY
        return copy(
            edgeInsetDp = safeInset.coerceIn(MIN_EDGE_INSET_DP, MAX_EDGE_INSET_DP),
            idleOpacity = safeIdle.coerceIn(MIN_OPACITY, MAX_OPACITY),
            activeOpacity = safeActive.coerceIn(MIN_OPACITY, MAX_OPACITY),
            fadeDelayMs = fadeDelayMs.coerceIn(MIN_FADE_DELAY_MS, MAX_FADE_DELAY_MS),
            halfHideDelayMs = halfHideDelayMs.coerceIn(
                MIN_HALF_HIDE_DELAY_MS,
                MAX_HALF_HIDE_DELAY_MS,
            ),
            freePortrait = freePortrait.normalized(),
            freeLandscape = freeLandscape.normalized(),
        )
    }

    fun freeFor(landscape: Boolean): FreePosition {
        return (if (landscape) freeLandscape else freePortrait).normalized()
    }

    fun withFreeFor(landscape: Boolean, position: FreePosition): PositionBehaviorSettings {
        val safe = position.normalized()
        return if (landscape) {
            copy(freeLandscape = safe)
        } else {
            copy(freePortrait = safe)
        }
    }

    companion object {
        const val MIN_EDGE_INSET_DP = 0f
        const val MAX_EDGE_INSET_DP = 24f
        const val DEFAULT_EDGE_INSET_DP = 0f
        const val MIN_OPACITY = 0.1f
        const val MAX_OPACITY = 1f
        const val DEFAULT_IDLE_OPACITY = 0.2f
        const val DEFAULT_ACTIVE_OPACITY = 1f
        const val MIN_FADE_DELAY_MS = 500L
        const val MAX_FADE_DELAY_MS = 60_000L
        const val DEFAULT_FADE_DELAY_MS = 15_000L
        const val MIN_HALF_HIDE_DELAY_MS = 500L
        const val MAX_HALF_HIDE_DELAY_MS = 60_000L
        const val DEFAULT_HALF_HIDE_DELAY_MS = 5_000L
    }
}

object PositionBehaviorCodec {
    const val PREFIX = "corvus.position."
    const val SNAP_MODE = PREFIX + "snap_mode"
    const val EDGE_INSET_DP = PREFIX + "edge_inset_dp"
    const val IDLE_OPACITY = PREFIX + "idle_opacity"
    const val ACTIVE_OPACITY = PREFIX + "active_opacity"
    const val FADE_DELAY_MS = PREFIX + "fade_delay_ms"
    const val HALF_HIDE_ENABLED = PREFIX + "half_hide_enabled"
    const val HALF_HIDE_DELAY_MS = PREFIX + "half_hide_delay_ms"
    const val AVOID_KEYBOARD = PREFIX + "avoid_keyboard"
    const val POSITION_LOCKED = PREFIX + "position_locked"
    const val BURN_IN_PROTECTION = PREFIX + "burn_in_protection"
    const val DRAG_HIDE_ENABLED = PREFIX + "drag_hide_enabled"
    const val FREE_PORTRAIT_X = PREFIX + "free_portrait_x"
    const val FREE_PORTRAIT_Y = PREFIX + "free_portrait_y"
    const val FREE_LANDSCAPE_X = PREFIX + "free_landscape_x"
    const val FREE_LANDSCAPE_Y = PREFIX + "free_landscape_y"

    fun decode(raw: Map<String, Any?>): PositionBehaviorSettings {
        val defaults = PositionBehaviorSettings()
        val snapMode = SnapMode.fromId(raw[SNAP_MODE] as? String) ?: defaults.snapMode
        val edgeInset = raw.number(EDGE_INSET_DP) ?: defaults.edgeInsetDp
        val idleOpacity = raw.number(IDLE_OPACITY) ?: defaults.idleOpacity
        val activeOpacity = raw.number(ACTIVE_OPACITY) ?: defaults.activeOpacity
        val fadeDelay = raw.long(FADE_DELAY_MS) ?: defaults.fadeDelayMs
        val halfHideEnabled = raw[HALF_HIDE_ENABLED] as? Boolean ?: defaults.halfHideEnabled
        val halfHideDelay = raw.long(HALF_HIDE_DELAY_MS) ?: defaults.halfHideDelayMs
        val avoidKeyboard = raw[AVOID_KEYBOARD] as? Boolean ?: defaults.avoidKeyboard
        val positionLocked = raw[POSITION_LOCKED] as? Boolean ?: defaults.positionLocked
        val burnIn = raw[BURN_IN_PROTECTION] as? Boolean ?: defaults.burnInProtection
        val dragHide = raw[DRAG_HIDE_ENABLED] as? Boolean ?: defaults.dragHideEnabled
        val portrait = FreePosition(
            x = raw.number(FREE_PORTRAIT_X) ?: 0.5f,
            y = raw.number(FREE_PORTRAIT_Y) ?: 0.5f,
        )
        val landscape = FreePosition(
            x = raw.number(FREE_LANDSCAPE_X) ?: 0.5f,
            y = raw.number(FREE_LANDSCAPE_Y) ?: 0.5f,
        )
        return PositionBehaviorSettings(
            snapMode = snapMode,
            edgeInsetDp = edgeInset,
            idleOpacity = idleOpacity,
            activeOpacity = activeOpacity,
            fadeDelayMs = fadeDelay,
            halfHideEnabled = halfHideEnabled,
            halfHideDelayMs = halfHideDelay,
            avoidKeyboard = avoidKeyboard,
            positionLocked = positionLocked,
            burnInProtection = burnIn,
            dragHideEnabled = dragHide,
            freePortrait = portrait,
            freeLandscape = landscape,
        ).normalized()
    }

    fun encode(settings: PositionBehaviorSettings): Map<String, Any?> {
        val normalized = settings.normalized()
        val result = LinkedHashMap<String, Any?>()
        result[SNAP_MODE] = normalized.snapMode.id
        result[EDGE_INSET_DP] = normalized.edgeInsetDp
        result[IDLE_OPACITY] = normalized.idleOpacity
        result[ACTIVE_OPACITY] = normalized.activeOpacity
        result[FADE_DELAY_MS] = normalized.fadeDelayMs
        result[HALF_HIDE_ENABLED] = normalized.halfHideEnabled
        result[HALF_HIDE_DELAY_MS] = normalized.halfHideDelayMs
        result[AVOID_KEYBOARD] = normalized.avoidKeyboard
        result[POSITION_LOCKED] = normalized.positionLocked
        result[BURN_IN_PROTECTION] = normalized.burnInProtection
        result[DRAG_HIDE_ENABLED] = normalized.dragHideEnabled
        result[FREE_PORTRAIT_X] = normalized.freePortrait.x
        result[FREE_PORTRAIT_Y] = normalized.freePortrait.y
        result[FREE_LANDSCAPE_X] = normalized.freeLandscape.x
        result[FREE_LANDSCAPE_Y] = normalized.freeLandscape.y
        return result
    }

    private fun Map<String, Any?>.number(key: String): Float? {
        return (this[key] as? Number)?.toFloat()?.takeIf { it.isFinite() }
    }

    private fun Map<String, Any?>.long(key: String): Long? {
        return when (val value = this[key]) {
            is Number -> value.toLong()
            is String -> value.toLongOrNull()
            else -> null
        }
    }
}
