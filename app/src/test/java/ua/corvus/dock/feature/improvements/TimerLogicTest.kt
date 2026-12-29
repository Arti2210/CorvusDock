package ua.corvus.dock.feature.improvements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerLogicTest {
    @Test
    fun start_assignsDefaultUkrainianLabelsAndUniqueIds() {
        var timers = TimerLogic.start(emptyList(), 1000L, 60)
        assertEquals(1, timers.size)
        assertEquals("Турнікет 1", timers[0].label)
        assertEquals(1000L, timers[0].startedAtWallMs)
        assertEquals(61000L, timers[0].nextReminderAtWallMs)
        assertTrue(timers[0].running)

        timers = TimerLogic.start(timers, 1000L, 60)
        assertEquals(2, timers.size)
        assertEquals("Турнікет 2", timers[1].label)
        assertFalse(timers[0].id == timers[1].id)

        timers = TimerLogic.start(timers, 5000L, 60, "  Своя назва  ")
        assertEquals("Своя назва", timers[2].label)
    }

    @Test
    fun start_normalizesIntervalAndTruncatesLongLabel() {
        val timer = TimerLogic.start(emptyList(), 0L, 1, "x".repeat(100)).single()
        assertEquals(TimerLogic.MIN_INTERVAL_SEC, timer.reminderIntervalSec)
        assertEquals(TimerLogic.MAX_LABEL_LEN, timer.label.length)
        val high = TimerLogic.start(emptyList(), 0L, 99999).single()
        assertEquals(TimerLogic.MAX_INTERVAL_SEC, high.reminderIntervalSec)
        val blank = TimerLogic.start(emptyList(), 0L, 60, "   ").single()
        assertEquals("Турнікет 1", blank.label)
    }

    @Test
    fun nextLabel_skipsExistingNumbers() {
        val timers = listOf(
            TimerLogic.start(emptyList(), 0L, 60).single(),
            TimerLogic.start(emptyList(), 1L, 60, "Турнікет 3").single(),
        )
        assertEquals("Турнікет 2", TimerLogic.nextLabel(timers))
        val withTwo = timers + TimerLogic.start(emptyList(), 2L, 60, "Турнікет 2").single()
        assertEquals("Турнікет 4", TimerLogic.nextLabel(withTwo))
    }

    @Test
    fun elapsed_clampsNegativeAndFormatsHours() {
        val timer = DockTimer("id", "Турнікет 1", 1000L, 60, 61000L)
        assertEquals(500L, TimerLogic.elapsedMs(timer, 1500L))
        assertEquals(0L, TimerLogic.elapsedMs(timer, 500L))
        assertEquals("00:00", TimerLogic.formatElapsed(0L))
        assertEquals("00:00", TimerLogic.formatElapsed(-5000L))
        assertEquals("00:59", TimerLogic.formatElapsed(59_000L))
        assertEquals("01:00", TimerLogic.formatElapsed(60_000L))
        assertEquals("1:00:00", TimerLogic.formatElapsed(3_600_000L))
        assertEquals("1:01:01", TimerLogic.formatElapsed(3_661_000L))
    }

    @Test
    fun reminders_alignToStartAndSkipMissedIntervals() {
        val timer = DockTimer("id", "Турнікет 1", 1000L, 60, 61_000L)
        assertEquals(61_000L, TimerLogic.nextReminderAfter(timer, 1000L))
        assertEquals(121_000L, TimerLogic.nextReminderAfter(timer, 61_000L))
        assertEquals(121_000L, TimerLogic.nextReminderAfter(timer, 62_000L))
        assertEquals(61_000L, TimerLogic.nextReminderAtOrAfter(timer, 10_000L))
        assertEquals(121_000L, TimerLogic.nextReminderAtOrAfter(timer, 62_000L))

        val stopped = timer.copy(running = false)
        assertNull(TimerLogic.nextReminderAtOrAfter(stopped, 10_000L))
    }

    @Test
    fun dueReminders_onlyRunningAndDue() {
        val first = DockTimer("a", "Турнікет 1", 0L, 60, 60_000L)
        val second = DockTimer("b", "Турнікет 2", 0L, 60, 120_000L)
        val stopped = DockTimer("c", "Турнікет 3", 0L, 60, 10_000L, running = false)
        val timers = listOf(first, second, stopped)
        assertEquals(listOf(first), TimerLogic.dueReminders(timers, 60_000L))
        assertEquals(emptyList<DockTimer>(), TimerLogic.dueReminders(timers, 59_999L))

        val advanced = TimerLogic.advanceDueReminders(timers, 130_000L)
        assertEquals(180_000L, advanced[0].nextReminderAtWallMs)
        assertEquals(180_000L, advanced[1].nextReminderAtWallMs)
        assertEquals(10_000L, advanced[2].nextReminderAtWallMs)
    }

    @Test
    fun restoreAfterReboot_keepsWallStartAndMovesNextReminderForward() {
        val running = DockTimer("a", "Турнікет 1", 0L, 60, 60_000L)
        val stopped = DockTimer("b", "Турнікет 2", 0L, 60, 60_000L, running = false, stoppedAtWallMs = 30_000L)
        val restored = TimerLogic.restoreAfterReboot(listOf(running, stopped), 1_000_000L)
        assertEquals(0L, restored[0].startedAtWallMs)
        assertEquals(1_020_000L, restored[0].nextReminderAtWallMs)
        assertTrue(restored[0].running)
        assertEquals(stopped, restored[1])
    }

    @Test
    fun nextAlarmAt_picksEarliestFutureReminder() {
        assertNull(TimerLogic.nextAlarmAt(emptyList(), 0L))
        val stopped = DockTimer("a", "Турнікет 1", 0L, 60, 60_000L, running = false)
        assertNull(TimerLogic.nextAlarmAt(listOf(stopped), 0L))

        val first = DockTimer("a", "Турнікет 1", 0L, 60, 60_000L)
        val second = DockTimer("b", "Турнікет 2", 0L, 30, 30_000L)
        assertEquals(30_000L, TimerLogic.nextAlarmAt(listOf(first, second), 0L))
        assertEquals(60_000L, TimerLogic.nextAlarmAt(listOf(first, second), 31_000L))
    }

    @Test
    fun stop_requiresConfirmationAndMarksStoppedTime() {
        val timers = listOf(DockTimer("a", "Турнікет 1", 0L, 60, 60_000L))
        assertEquals(timers, TimerLogic.stop(timers, "a", confirmed = false, nowWallMs = 5000L))
        val stopped = TimerLogic.stop(timers, "a", confirmed = true, nowWallMs = 5000L)
        assertFalse(stopped[0].running)
        assertEquals(5000L, stopped[0].stoppedAtWallMs)
        val again = TimerLogic.stop(stopped, "a", confirmed = true, nowWallMs = 9000L)
        assertEquals(5000L, again[0].stoppedAtWallMs)
        assertEquals(0, TimerLogic.activeCount(stopped))
        assertTrue(TimerLogic.removeStopped(stopped, "a").isEmpty())
    }

    @Test
    fun circleDisplay_showsClockAndExtraCount() {
        val one = listOf(DockTimer("a", "Турнікет 1", 0L, 60, 60_000L))
        assertNull(TimerDisplay.circleText(emptyList(), 61_000L))
        assertEquals("01:01", TimerDisplay.circleText(one, 61_000L))

        val two = one + DockTimer("b", "Турнікет 2", 0L, 60, 60_000L)
        assertEquals("01:01 +1", TimerDisplay.circleText(two, 61_000L))
        val stopped = listOf(one[0].copy(running = false))
        assertNull(TimerDisplay.circleText(stopped, 61_000L))
    }

    @Test
    fun codec_roundTripAndMalformedLines() {
        val timers = listOf(
            DockTimer("a", "Турнікет 1", 100L, 60, 60_100L),
            DockTimer(
                "b|2",
                "Турнікет «2»",
                200L,
                30,
                30_200L,
                running = false,
                stoppedAtWallMs = 500L,
            ),
        )
        val encoded = TimerCodec.encode(timers)
        assertEquals(timers, TimerCodec.decode(encoded))
        assertEquals(emptyList<DockTimer>(), TimerCodec.decode(null))
        assertEquals(emptyList<DockTimer>(), TimerCodec.decode(""))
        assertEquals(emptyList<DockTimer>(), TimerCodec.decode("broken"))
        val mixed = encoded + "\nbroken\n" + TimerCodec.encode(listOf(timers[0]))
        val decoded = TimerCodec.decode(mixed)
        assertEquals(3, decoded.size)
        assertNotNull(TimerCodec.decode(encoded).firstOrNull())
    }
}
