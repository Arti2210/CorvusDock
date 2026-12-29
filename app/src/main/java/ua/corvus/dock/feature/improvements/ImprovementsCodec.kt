package ua.corvus.dock.feature.improvements

object ImprovementsCodec {
    const val KEY_HINTS_ENABLED = "corvus.improvements.hints_enabled"
    const val KEY_TOUCH_ENABLED = "corvus.improvements.touch_enabled"
    const val KEY_TOUCH_EXTRA_DP = "corvus.improvements.touch_extra_dp"
    const val KEY_CRASH_GUARD_ENABLED = "corvus.improvements.crash_guard_enabled"
    const val KEY_TIMERS_ENABLED = "corvus.improvements.timers_enabled"
    const val KEY_TIMER_INTERVAL_SEC = "corvus.improvements.timer_interval_sec"
    const val KEY_NIGHT_ENABLED = "corvus.improvements.night_enabled"
    const val KEY_NIGHT_TRIGGER = "corvus.improvements.night_trigger"
    const val KEY_NIGHT_START_MINUTE = "corvus.improvements.night_start_minute"
    const val KEY_NIGHT_END_MINUTE = "corvus.improvements.night_end_minute"

    fun decode(raw: Map<String, Any?>): ImprovementsSettings {
        val defaults = ImprovementsSettings()
        val touchExtra = (raw[KEY_TOUCH_EXTRA_DP] as? Number)?.toFloat()
            ?.takeIf { it.isFinite() }
            ?: defaults.touchZoneExtraDp
        val interval = (raw[KEY_TIMER_INTERVAL_SEC] as? Number)?.toInt()
            ?: defaults.timerIntervalSec
        val startMinute = (raw[KEY_NIGHT_START_MINUTE] as? Number)?.toInt()
            ?: defaults.nightStartMinute
        val endMinute = (raw[KEY_NIGHT_END_MINUTE] as? Number)?.toInt()
            ?: defaults.nightEndMinute
        return ImprovementsSettings(
            holdHintsEnabled = raw[KEY_HINTS_ENABLED] as? Boolean ?: defaults.holdHintsEnabled,
            touchZoneEnabled = raw[KEY_TOUCH_ENABLED] as? Boolean ?: defaults.touchZoneEnabled,
            touchZoneExtraDp = touchExtra,
            crashGuardEnabled = raw[KEY_CRASH_GUARD_ENABLED] as? Boolean
                ?: defaults.crashGuardEnabled,
            timersEnabled = raw[KEY_TIMERS_ENABLED] as? Boolean ?: defaults.timersEnabled,
            timerIntervalSec = interval,
            nightEnabled = raw[KEY_NIGHT_ENABLED] as? Boolean ?: defaults.nightEnabled,
            nightTrigger = NightTrigger.fromId(raw[KEY_NIGHT_TRIGGER] as? String)
                ?: defaults.nightTrigger,
            nightStartMinute = startMinute,
            nightEndMinute = endMinute,
        ).normalized()
    }

    fun encode(settings: ImprovementsSettings): Map<String, Any?> {
        val normalized = settings.normalized()
        val result = LinkedHashMap<String, Any?>()
        result[KEY_HINTS_ENABLED] = normalized.holdHintsEnabled
        result[KEY_TOUCH_ENABLED] = normalized.touchZoneEnabled
        result[KEY_TOUCH_EXTRA_DP] = normalized.touchZoneExtraDp
        result[KEY_CRASH_GUARD_ENABLED] = normalized.crashGuardEnabled
        result[KEY_TIMERS_ENABLED] = normalized.timersEnabled
        result[KEY_TIMER_INTERVAL_SEC] = normalized.timerIntervalSec
        result[KEY_NIGHT_ENABLED] = normalized.nightEnabled
        result[KEY_NIGHT_TRIGGER] = normalized.nightTrigger.id
        result[KEY_NIGHT_START_MINUTE] = normalized.nightStartMinute
        result[KEY_NIGHT_END_MINUTE] = normalized.nightEndMinute
        return result
    }
}
