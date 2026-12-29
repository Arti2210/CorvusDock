package ua.corvus.dock.feature.improvements

import java.util.Base64
import java.util.Locale

data class DockTimer(
    val id: String,
    val label: String,
    val startedAtWallMs: Long,
    val reminderIntervalSec: Int,
    val nextReminderAtWallMs: Long,
    val running: Boolean = true,
    val stoppedAtWallMs: Long? = null,
)

object TimerLogic {
    const val MIN_INTERVAL_SEC = 15
    const val MAX_INTERVAL_SEC = 3600
    const val DEFAULT_INTERVAL_SEC = 60
    const val MAX_LABEL_LEN = 40

    fun normalizeInterval(raw: Int): Int = raw.coerceIn(MIN_INTERVAL_SEC, MAX_INTERVAL_SEC)

    fun start(
        timers: List<DockTimer>,
        nowWallMs: Long,
        intervalSec: Int,
        label: String? = null,
    ): List<DockTimer> {
        val interval = normalizeInterval(intervalSec)
        val cleanLabel = label?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_LABEL_LEN)
            ?: nextLabel(timers)
        val timer = DockTimer(
            id = nextId(timers, nowWallMs),
            label = cleanLabel,
            startedAtWallMs = nowWallMs,
            reminderIntervalSec = interval,
            nextReminderAtWallMs = nowWallMs + interval * 1000L,
        )
        return timers + timer
    }

    fun nextLabel(timers: List<DockTimer>): String {
        val used = timers.mapTo(HashSet()) { it.label }
        var number = 1
        while ("Турнікет $number" in used) number++
        return "Турнікет $number"
    }

    fun nextId(timers: List<DockTimer>, nowWallMs: Long): String {
        val used = timers.mapTo(HashSet()) { it.id }
        var candidate = "timer-$nowWallMs"
        var suffix = 1
        while (candidate in used) {
            candidate = "timer-$nowWallMs-$suffix"
            suffix++
        }
        return candidate
    }

    fun elapsedMs(timer: DockTimer, nowWallMs: Long): Long {
        return (nowWallMs - timer.startedAtWallMs).coerceAtLeast(0L)
    }

    fun formatElapsed(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun nextReminderAfter(timer: DockTimer, nowWallMs: Long): Long {
        val intervalMs = normalizeInterval(timer.reminderIntervalSec) * 1000L
        val elapsed = (nowWallMs - timer.startedAtWallMs).coerceAtLeast(0L)
        val steps = elapsed / intervalMs + 1L
        return timer.startedAtWallMs + steps * intervalMs
    }

    fun nextReminderAtOrAfter(timer: DockTimer, nowWallMs: Long): Long? {
        if (!timer.running) return null
        val planned = timer.nextReminderAtWallMs
        return if (planned > nowWallMs) planned else nextReminderAfter(timer, nowWallMs)
    }

    fun dueReminders(timers: List<DockTimer>, nowWallMs: Long): List<DockTimer> {
        return timers.filter { it.running && it.nextReminderAtWallMs <= nowWallMs }
    }

    fun advanceDueReminders(timers: List<DockTimer>, nowWallMs: Long): List<DockTimer> {
        return timers.map { timer ->
            if (timer.running && timer.nextReminderAtWallMs <= nowWallMs) {
                timer.copy(nextReminderAtWallMs = nextReminderAfter(timer, nowWallMs))
            } else {
                timer
            }
        }
    }

    fun restoreAfterReboot(timers: List<DockTimer>, nowWallMs: Long): List<DockTimer> {
        return timers.map { timer ->
            if (timer.running) {
                timer.copy(
                    reminderIntervalSec = normalizeInterval(timer.reminderIntervalSec),
                    nextReminderAtWallMs = nextReminderAfter(timer, nowWallMs),
                )
            } else {
                timer
            }
        }
    }

    fun nextAlarmAt(timers: List<DockTimer>, nowWallMs: Long): Long? {
        return timers.mapNotNull { nextReminderAtOrAfter(it, nowWallMs) }.minOrNull()
    }

    fun stop(
        timers: List<DockTimer>,
        id: String,
        confirmed: Boolean,
        nowWallMs: Long,
    ): List<DockTimer> {
        if (!confirmed) return timers
        return timers.map { timer ->
            if (timer.id == id && timer.running) {
                timer.copy(running = false, stoppedAtWallMs = nowWallMs)
            } else {
                timer
            }
        }
    }

    fun removeStopped(timers: List<DockTimer>, id: String): List<DockTimer> {
        return timers.filterNot { it.id == id && !it.running }
    }

    fun activeCount(timers: List<DockTimer>): Int = timers.count { it.running }
}

object TimerDisplay {
    fun circleText(timers: List<DockTimer>, nowWallMs: Long): String? {
        val running = timers.filter { it.running }
        if (running.isEmpty()) return null
        val primary = running.minByOrNull { it.startedAtWallMs } ?: return null
        val clock = TimerLogic.formatElapsed(TimerLogic.elapsedMs(primary, nowWallMs))
        return if (running.size == 1) clock else "$clock +${running.size - 1}"
    }
}

object TimerCodec {
    private const val FIELD_SEPARATOR = "|"
    private const val LINE_SEPARATOR = "\n"

    fun encode(timers: List<DockTimer>): String {
        return timers.joinToString(LINE_SEPARATOR) { timer ->
            listOf(
                encodeText(timer.id),
                encodeText(timer.label),
                timer.startedAtWallMs.toString(),
                timer.reminderIntervalSec.toString(),
                timer.nextReminderAtWallMs.toString(),
                if (timer.running) "1" else "0",
                timer.stoppedAtWallMs?.toString() ?: "",
            ).joinToString(FIELD_SEPARATOR)
        }
    }

    fun decode(raw: String?): List<DockTimer> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = ArrayList<DockTimer>()
        for (line in raw.split(LINE_SEPARATOR)) {
            val parts = line.split(FIELD_SEPARATOR)
            if (parts.size != 7) continue
            val id = decodeText(parts[0]) ?: continue
            val label = decodeText(parts[1]) ?: continue
            val startedAt = parts[2].toLongOrNull() ?: continue
            val interval = parts[3].toIntOrNull() ?: continue
            val nextReminder = parts[4].toLongOrNull() ?: continue
            val running = parts[5] == "1"
            val stoppedAt = parts[6].takeIf { it.isNotEmpty() }?.toLongOrNull()
            result += DockTimer(
                id = id,
                label = label,
                startedAtWallMs = startedAt,
                reminderIntervalSec = TimerLogic.normalizeInterval(interval),
                nextReminderAtWallMs = nextReminder,
                running = running,
                stoppedAtWallMs = stoppedAt,
            )
        }
        return result
    }

    private fun encodeText(text: String): String {
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(text.toByteArray(Charsets.UTF_8))
    }

    private fun decodeText(raw: String): String? {
        return runCatching {
            String(Base64.getUrlDecoder().decode(raw), Charsets.UTF_8)
        }.getOrNull()
    }
}
