package ua.corvus.dock.feature.improvements

enum class NightTrigger(val id: String) {
    SCHEDULE("schedule"),
    GESTURE("gesture"),
    ;

    companion object {
        fun fromId(rawId: String?): NightTrigger? = entries.firstOrNull { it.id == rawId }
    }
}

data class ImprovementsSettings(
    val holdHintsEnabled: Boolean = true,
    val touchZoneEnabled: Boolean = false,
    val touchZoneExtraDp: Float = DEFAULT_TOUCH_EXTRA_DP,
    val crashGuardEnabled: Boolean = true,
    val timersEnabled: Boolean = false,
    val timerIntervalSec: Int = DEFAULT_TIMER_INTERVAL_SEC,
    val nightEnabled: Boolean = false,
    val nightTrigger: NightTrigger = NightTrigger.SCHEDULE,
    val nightStartMinute: Int = DEFAULT_NIGHT_START_MINUTE,
    val nightEndMinute: Int = DEFAULT_NIGHT_END_MINUTE,
) {
    fun normalized(): ImprovementsSettings {
        return copy(
            touchZoneExtraDp = TouchZoneModel.clampExtraDp(touchZoneExtraDp),
            timerIntervalSec = TimerLogic.normalizeInterval(timerIntervalSec),
            nightStartMinute = normalizeMinute(nightStartMinute),
            nightEndMinute = normalizeMinute(nightEndMinute),
        )
    }

    companion object {
        const val DEFAULT_TOUCH_EXTRA_DP = 8f
        const val DEFAULT_TIMER_INTERVAL_SEC = 60
        const val DEFAULT_NIGHT_START_MINUTE = 22 * 60
        const val DEFAULT_NIGHT_END_MINUTE = 7 * 60
        const val MINUTES_PER_DAY = 24 * 60

        fun normalizeMinute(raw: Int): Int {
            val wrapped = raw % MINUTES_PER_DAY
            return if (wrapped < 0) wrapped + MINUTES_PER_DAY else wrapped
        }
    }
}
