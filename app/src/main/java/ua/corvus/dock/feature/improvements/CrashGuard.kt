package ua.corvus.dock.feature.improvements

import ua.corvus.dock.core.LocalLogEntry

data class CrashGuardState(
    val consecutiveCrashes: Int = 0,
    val serviceRunning: Boolean = false,
    val disabled: Boolean = false,
    val lastCrashAtWallMs: Long = 0L,
)

object CrashGuardPolicy {
    const val MAX_CONSECUTIVE_CRASHES = 3

    fun onServiceStart(state: CrashGuardState, nowWallMs: Long): CrashGuardState {
        val crashedBefore = state.serviceRunning
        val crashes = if (crashedBefore) {
            (state.consecutiveCrashes + 1).coerceAtMost(MAX_CONSECUTIVE_CRASHES)
        } else {
            state.consecutiveCrashes.coerceIn(0, MAX_CONSECUTIVE_CRASHES)
        }
        return state.copy(
            consecutiveCrashes = crashes,
            serviceRunning = true,
            disabled = state.disabled || crashes >= MAX_CONSECUTIVE_CRASHES,
            lastCrashAtWallMs = if (crashedBefore) nowWallMs else state.lastCrashAtWallMs,
        )
    }

    fun onCleanStop(state: CrashGuardState): CrashGuardState {
        return state.copy(consecutiveCrashes = 0, serviceRunning = false)
    }

    fun reset(): CrashGuardState = CrashGuardState()

    fun isDockBlocked(settings: ImprovementsSettings, state: CrashGuardState): Boolean {
        return settings.crashGuardEnabled && state.disabled
    }
}

object CrashGuardFormatter {
    fun reasonLines(entries: List<LocalLogEntry>, limit: Int = 5): List<String> {
        if (limit <= 0) return emptyList()
        return entries.takeLast(limit).map { entry -> "${entry.source}: ${entry.message}" }
    }
}
