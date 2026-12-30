package ua.corvus.dock.feature.improvements

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.VibrationEffect
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.VibratorCompat
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.settings.DockSettings

class ImprovementsServiceHook : ServiceHook {
    private var host: DockServiceHost? = null
    private var scope: CoroutineScope? = null
    private var crashStore: CrashGuardStore? = null
    private var crashState: CrashGuardState = CrashGuardState()
    private var receiverRegistered = false
    private var lastVisibility: VisibilityState = VisibilityState.VISIBLE
    private var lastReasons: Set<VisibilityReason> = emptySet()

    private val reminderReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (context == null || intent?.action != TimerAlarmScheduler.ACTION_REMINDER) return
            handleReminder(context)
        }
    }

    override fun onServiceConnected(host: DockServiceHost) {
        this.host = host
        val context = host.service.applicationContext
        val store = CrashGuardStore(context)
        crashStore = store
        crashState = store.onServiceStart(System.currentTimeMillis())
        registerReminderReceiver(context)
        applyCrashGuard(host)

        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = newScope
        newScope.launch {
            ImprovementsRepository.get(context).settings.collect { settings ->
                ImprovementsRuntime.settings = settings
                if (ImprovementsRuntime.crashGuardResetRequested) {
                    ImprovementsRuntime.crashGuardResetRequested = false
                    crashState = crashStore?.onServiceStart(System.currentTimeMillis())
                        ?: CrashGuardPolicy.reset()
                }
                applyCrashGuard(host)
                TimerAlarmScheduler(context).schedule(
                    ImprovementsRuntime.timers,
                    System.currentTimeMillis(),
                )
                host.invalidateDock()
                refreshUiTicker(host)
            }
        }
        newScope.launch {
            TimerRepository.get(context).timers.collect { timers ->
                val restored = TimerLogic.restoreAfterReboot(timers, System.currentTimeMillis())
                ImprovementsRuntime.timers = restored
                TimerAlarmScheduler(context).schedule(restored, System.currentTimeMillis())
                host.invalidateDock()
                refreshUiTicker(host)
            }
        }
    }

    override fun onServiceDestroyed(host: DockServiceHost) {
        val context = host.service.applicationContext
        host.cancelScheduled(TAG_UI_TICK)
        unregisterReminderReceiver(context)
        crashStore?.onCleanStop()
        crashStore = null
        scope?.cancel()
        scope = null
        ImprovementsRuntime.holdHintsActive = false
        this.host = null
        TimerAlarmScheduler(context).schedule(emptyList(), System.currentTimeMillis())
    }

    override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
        val settings = ImprovementsRuntime.settings
        var changed = false
        when (event) {
            GestureEvent.HoldStarted -> {
                if (settings.holdHintsEnabled && !ImprovementsRuntime.holdHintsActive) {
                    ImprovementsRuntime.holdHintsActive = true
                    changed = true
                }
                if (settings.nightEnabled && settings.nightTrigger == NightTrigger.GESTURE) {
                    ImprovementsRuntime.nightGestureActive =
                        NightModePolicy.gestureToggled(ImprovementsRuntime.nightGestureActive)
                    changed = true
                }
            }

            GestureEvent.HoldRelease,
            GestureEvent.DragStart,
            GestureEvent.DragEnd,
            is GestureEvent.DragBy,
            GestureEvent.Tap,
            is GestureEvent.HoldSwipe,
            is GestureEvent.Recognized,
            -> {
                if (ImprovementsRuntime.holdHintsActive) {
                    ImprovementsRuntime.holdHintsActive = false
                    changed = true
                }
            }
        }
        if (changed) host.invalidateDock()
        return false
    }

    override fun onVisibilityChanged(
        host: DockServiceHost,
        state: VisibilityState,
        reasons: Set<VisibilityReason>,
    ) {
        lastVisibility = state
        lastReasons = reasons
        if (state != VisibilityState.VISIBLE) {
            ImprovementsRuntime.holdHintsActive = false
        }
        refreshUiTicker(host)
    }

    override fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) {
        host.invalidateDock()
        refreshUiTicker(host)
    }

    private fun applyCrashGuard(host: DockServiceHost) {
        val blocked = CrashGuardPolicy.isDockBlocked(ImprovementsRuntime.settings, crashState)
        host.setVisibilityReason(VisibilityReason.CORRUPTION, blocked)
    }

    private fun refreshUiTicker(host: DockServiceHost) {
        host.cancelScheduled(TAG_UI_TICK)
        val screenOn = VisibilityReason.SCREEN_OFF !in lastReasons &&
            VisibilityReason.ALWAYS_ON_DISPLAY !in lastReasons
        val settings = ImprovementsRuntime.settings
        val allowed = ImprovementsUiPolicy.needsPeriodicRefresh(
            settings = settings,
            visibility = lastVisibility,
            screenOn = screenOn,
            reasons = lastReasons,
        )
        if (!allowed) return
        host.schedule(
            TAG_UI_TICK,
            ImprovementsUiPolicy.tickIntervalMs(settings),
            Runnable {
                val currentHost = this.host
                if (currentHost != null) {
                    currentHost.invalidateDock()
                    refreshUiTicker(currentHost)
                }
            },
        )
    }

    private fun registerReminderReceiver(context: Context) {
        if (receiverRegistered) return
        val filter = IntentFilter(TimerAlarmScheduler.ACTION_REMINDER)
        try {
            ContextCompat.registerReceiver(
                context,
                reminderReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "registerReceiver", throwable)
        }
    }

    private fun unregisterReminderReceiver(context: Context) {
        if (!receiverRegistered) return
        try {
            context.unregisterReceiver(reminderReceiver)
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "unregisterReceiver", throwable)
        } finally {
            receiverRegistered = false
        }
    }

    private fun handleReminder(context: Context) {
        val nowWallMs = System.currentTimeMillis()
        val timers = ImprovementsRuntime.timers
        val due = TimerLogic.dueReminders(timers, nowWallMs)
        if (due.isEmpty()) {
            TimerAlarmScheduler(context).schedule(timers, nowWallMs)
            return
        }
        vibrate(context)
        val updated = TimerLogic.advanceDueReminders(timers, nowWallMs)
        ImprovementsRuntime.timers = updated
        TimerAlarmScheduler(context).schedule(updated, nowWallMs)
        host?.invalidateDock()
        val currentScope = scope ?: return
        currentScope.launch {
            try {
                TimerRepository.get(context).save(updated)
            } catch (throwable: Throwable) {
                LocalLog.error(FEATURE_ID, "reminderSave", throwable)
            }
        }
    }

    private fun vibrate(context: Context) {
        val vibrator = VibratorCompat.systemVibrator(context) ?: return
        val effect = VibrationEffect.createOneShot(
            REMINDER_VIBRATION_MS,
            VibrationEffect.DEFAULT_AMPLITUDE,
        )
        try {
            vibrator.vibrate(effect)
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "vibrate", throwable)
        }
    }

    private companion object {
        const val FEATURE_ID = "m13-improvements"
        const val TAG_UI_TICK = "improvements.ui_tick"
        const val REMINDER_VIBRATION_MS = 450L
    }
}
