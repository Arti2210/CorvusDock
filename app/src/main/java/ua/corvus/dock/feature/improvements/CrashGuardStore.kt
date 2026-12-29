package ua.corvus.dock.feature.improvements

import android.content.Context
import android.os.Process

class CrashGuardStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun load(): CrashGuardState {
        return CrashGuardState(
            consecutiveCrashes = preferences.getInt(KEY_CRASHES, 0),
            serviceRunning = preferences.getBoolean(KEY_RUNNING, false),
            disabled = preferences.getBoolean(KEY_DISABLED, false),
            lastCrashAtWallMs = preferences.getLong(KEY_LAST_CRASH, 0L),
        )
    }

    fun onServiceStart(nowWallMs: Long): CrashGuardState {
        val stored = load()
        val pid = Process.myPid().toLong()
        val base = if (stored.serviceRunning && preferences.getLong(KEY_PID, -1L) != pid) {
            CrashGuardPolicy.onCleanStop(stored)
        } else {
            stored
        }
        val next = CrashGuardPolicy.onServiceStart(base, nowWallMs)
        save(next)
        return next
    }

    fun onCleanStop(): CrashGuardState {
        val next = CrashGuardPolicy.onCleanStop(load())
        save(next)
        return next
    }

    fun reset(): CrashGuardState {
        val next = CrashGuardPolicy.reset()
        save(next)
        return next
    }

    private fun save(state: CrashGuardState) {
        preferences.edit()
            .putInt(KEY_CRASHES, state.consecutiveCrashes)
            .putBoolean(KEY_RUNNING, state.serviceRunning)
            .putBoolean(KEY_DISABLED, state.disabled)
            .putLong(KEY_LAST_CRASH, state.lastCrashAtWallMs)
            .putLong(KEY_PID, Process.myPid().toLong())
            .commit()
    }

    private companion object {
        const val PREFS_NAME = "corvus_crash_guard"
        const val KEY_CRASHES = "consecutive_crashes"
        const val KEY_RUNNING = "service_running"
        const val KEY_DISABLED = "disabled"
        const val KEY_LAST_CRASH = "last_crash_at_wall_ms"
        const val KEY_PID = "pid"
    }
}
