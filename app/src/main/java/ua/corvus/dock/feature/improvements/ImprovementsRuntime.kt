package ua.corvus.dock.feature.improvements

import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger

object ImprovementsRuntime {
    @Volatile
    var settings: ImprovementsSettings = ImprovementsSettings()

    @Volatile
    var timers: List<DockTimer> = emptyList()

    @Volatile
    var nightGestureActive: Boolean = false

    @Volatile
    var holdHintsActive: Boolean = false

    @Volatile
    var crashGuardResetRequested: Boolean = false

    private val delegationDepth = AtomicInteger(0)

    val delegating: Boolean
        get() = delegationDepth.get() > 0

    fun <T> whileDelegating(block: () -> T): T {
        delegationDepth.incrementAndGet()
        try {
            return block()
        } finally {
            delegationDepth.decrementAndGet()
        }
    }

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
