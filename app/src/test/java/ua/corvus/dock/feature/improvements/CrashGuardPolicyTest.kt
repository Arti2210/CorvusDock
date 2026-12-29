package ua.corvus.dock.feature.improvements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.corvus.dock.core.LocalLogEntry

class CrashGuardPolicyTest {
    @Test
    fun cleanStart_doesNotCountCrash() {
        val state = CrashGuardPolicy.onServiceStart(CrashGuardState(), 1000L)
        assertEquals(0, state.consecutiveCrashes)
        assertTrue(state.serviceRunning)
        assertFalse(state.disabled)
        assertEquals(0L, state.lastCrashAtWallMs)
    }

    @Test
    fun threeConsecutiveAbortedRuns_disableDock() {
        var state = CrashGuardPolicy.onServiceStart(CrashGuardState(), 100L)
        state = CrashGuardPolicy.onServiceStart(state, 200L)
        assertEquals(1, state.consecutiveCrashes)
        assertFalse(state.disabled)
        assertEquals(200L, state.lastCrashAtWallMs)

        state = CrashGuardPolicy.onServiceStart(state, 300L)
        assertEquals(2, state.consecutiveCrashes)
        assertFalse(state.disabled)

        state = CrashGuardPolicy.onServiceStart(state, 400L)
        assertEquals(3, state.consecutiveCrashes)
        assertTrue(state.disabled)
        assertEquals(400L, state.lastCrashAtWallMs)
        assertTrue(state.serviceRunning)
    }

    @Test
    fun cleanStop_resetsConsecutiveCounter() {
        var state = CrashGuardPolicy.onServiceStart(CrashGuardState(), 100L)
        state = CrashGuardPolicy.onServiceStart(state, 200L)
        state = CrashGuardPolicy.onServiceStart(state, 300L)
        assertEquals(2, state.consecutiveCrashes)

        state = CrashGuardPolicy.onCleanStop(state)
        assertEquals(0, state.consecutiveCrashes)
        assertFalse(state.serviceRunning)
        assertFalse(state.disabled)

        state = CrashGuardPolicy.onServiceStart(state, 400L)
        assertEquals(0, state.consecutiveCrashes)
        assertFalse(state.disabled)
    }

    @Test
    fun disabledStateSurvivesCleanStopUntilReset() {
        var state = CrashGuardState(consecutiveCrashes = 2, serviceRunning = true)
        state = CrashGuardPolicy.onServiceStart(state, 500L)
        assertTrue(state.disabled)
        val stopped = CrashGuardPolicy.onCleanStop(state)
        assertTrue(stopped.disabled)
        assertEquals(0, stopped.consecutiveCrashes)
        val reset = CrashGuardPolicy.reset()
        assertFalse(reset.disabled)
        assertFalse(reset.serviceRunning)
        assertEquals(0, reset.consecutiveCrashes)
    }

    @Test
    fun isDockBlocked_respectsSwitch() {
        val blocked = CrashGuardState(disabled = true)
        assertTrue(CrashGuardPolicy.isDockBlocked(ImprovementsSettings(), blocked))
        assertFalse(
            CrashGuardPolicy.isDockBlocked(
                ImprovementsSettings(crashGuardEnabled = false),
                blocked,
            ),
        )
        assertFalse(
            CrashGuardPolicy.isDockBlocked(ImprovementsSettings(), CrashGuardState()),
        )
    }

    @Test
    fun formatter_returnsLastLinesWithinLimit() {
        val log = listOf(
            LocalLogEntry(1L, "service", "addView"),
            LocalLogEntry(2L, "gestures", "onGesture"),
            LocalLogEntry(3L, "extras", "save"),
        )
        assertEquals(
            listOf("service: addView", "gestures: onGesture", "extras: save"),
            CrashGuardFormatter.reasonLines(log),
        )
        assertEquals(
            listOf("gestures: onGesture", "extras: save"),
            CrashGuardFormatter.reasonLines(log, limit = 2),
        )
        assertTrue(CrashGuardFormatter.reasonLines(log, limit = 0).isEmpty())
    }
}
