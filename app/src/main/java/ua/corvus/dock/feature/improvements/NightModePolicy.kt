package ua.corvus.dock.feature.improvements

data class NightPalette(
    val bodyColor: Int = 0xFF2A0606.toInt(),
    val rimColor: Int = 0xFF7A1616.toInt(),
    val symbolColor: Int = 0xFFD32F2F.toInt(),
    val brightness: Float = 0.35f,
    val highlightEnabled: Boolean = false,
    val soundEnabled: Boolean = false,
)

object NightModePolicy {
    val palette: NightPalette = NightPalette()

    fun isScheduled(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        val minute = ImprovementsSettings.normalizeMinute(minuteOfDay)
        val start = ImprovementsSettings.normalizeMinute(startMinute)
        val end = ImprovementsSettings.normalizeMinute(endMinute)
        if (start == end) return false
        return if (start < end) {
            minute in start until end
        } else {
            minute >= start || minute < end
        }
    }

    fun isActive(
        settings: ImprovementsSettings,
        minuteOfDay: Int,
        gestureActive: Boolean = false,
    ): Boolean {
        if (!settings.nightEnabled) return false
        return when (settings.nightTrigger) {
            NightTrigger.SCHEDULE -> isScheduled(
                minuteOfDay,
                settings.nightStartMinute,
                settings.nightEndMinute,
            )

            NightTrigger.GESTURE -> gestureActive
        }
    }

    fun gestureToggled(current: Boolean): Boolean = !current

    fun paletteFor(active: Boolean): NightPalette? = if (active) palette else null
}
