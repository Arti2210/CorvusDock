package ua.corvus.dock.feature.extras

import java.util.Calendar

object ExtrasRuntime {
    @Volatile
    var settings: ExtrasSettings = ExtrasSettings()

    @Volatile
    var timers: List<DockTimer> = emptyList()

    @Volatile
    var nightGestureActive: Boolean = false

    @Volatile
    var crashGuardResetRequested: Boolean = false

    fun minuteOfDay(nowWallMs: Long): Int {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = nowWallMs
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    fun isNightActive(
        nowWallMs: Long = System.currentTimeMillis(),
        minuteOfDay: Int = minuteOfDay(nowWallMs),
    ): Boolean {
        return NightModePolicy.isActive(settings, minuteOfDay, nightGestureActive)
    }

    fun circleTimerText(nowWallMs: Long): String? {
        if (!settings.timersEnabled) return null
        return TimerDisplay.circleText(timers, nowWallMs)
    }
}
