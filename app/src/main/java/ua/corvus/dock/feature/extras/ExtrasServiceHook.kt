package ua.corvus.dock.feature.extras

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.VibrationEffect
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.settings.DockSettings

class ExtrasServiceHook : ServiceHook {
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
            ExtrasRepository.get(context).settings.collect { settings ->
                ExtrasRuntime.settings = settings
                if (ExtrasRuntime.crashGuardResetRequested) {
                    ExtrasRuntime.crashGuardResetRequested = false
                    crashState = crashStore?.onServiceStart(System.currentTimeMillis())
                        ?: CrashGuardPolicy.reset()
                }
                applyCrashGuard(host)
                TimerAlarmScheduler(context).schedule(
                    ExtrasRuntime.timers,
                    System.currentTimeMillis(),
                )
                refreshUiTicker(host)
            }
        }
        newScope.launch {
            TimerRepository.get(context).timers.collect { timers ->
                val restored = TimerLogic.restoreAfterReboot(timers, System.currentTimeMillis())
                ExtrasRuntime.timers = restored
                TimerAlarmScheduler(context).schedule(restored, System.currentTimeMillis())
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
        this.host = null
        TimerAlarmScheduler(context).schedule(emptyList(), System.currentTimeMillis())
    }

    override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
        val settings = ExtrasRuntime.settings
        if (
            event == GestureEvent.HoldStarted &&
            settings.nightEnabled &&
            settings.nightTrigger == NightTrigger.GESTURE
        ) {
            ExtrasRuntime.nightGestureActive =
                NightModePolicy.gestureToggled(ExtrasRuntime.nightGestureActive)
        }
        return false
    }

    override fun onVisibilityChanged(
        host: DockServiceHost,
        state: VisibilityState,
        reasons: Set<VisibilityReason>,
    ) {
        lastVisibility = state
        lastReasons = reasons
        refreshUiTicker(host)
    }

    override fun onSettingsChanged(host: DockServiceHost, settings: DockSettings) {
        refreshUiTicker(host)
    }

    private fun applyCrashGuard(host: DockServiceHost) {
        val blocked = CrashGuardPolicy.isDockBlocked(ExtrasRuntime.settings, crashState)
        host.setVisibilityReason(VisibilityReason.USER_DISABLED, blocked)
    }

    private fun refreshUiTicker(host: DockServiceHost) {
        host.cancelScheduled(TAG_UI_TICK)
        val screenOn = VisibilityReason.SCREEN_OFF !in lastReasons &&
            VisibilityReason.ALWAYS_ON_DISPLAY !in lastReasons
        val allowed = ExtrasUiPolicy.shouldShowTimers(
            settings = ExtrasRuntime.settings,
            visibility = lastVisibility,
            screenOn = screenOn,
            reasons = lastReasons,
        )
        if (!allowed) return
        host.schedule(
            TAG_UI_TICK,
            UI_TICK_MS,
            Runnable {
                val currentHost = this.host
                if (currentHost != null) {
                    refreshUiTicker(currentHost)
                }
            },
        )
    }

    private fun registerReminderReceiver(context: Context) {
        if (receiverRegistered) return
        val filter = IntentFilter(TimerAlarmScheduler.ACTION_REMINDER)
        try {
            context.registerReceiver(
                reminderReceiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED,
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
        val timers = ExtrasRuntime.timers
        val due = TimerLogic.dueReminders(timers, nowWallMs)
        if (due.isEmpty()) {
            TimerAlarmScheduler(context).schedule(timers, nowWallMs)
            return
        }
        vibrate(context)
        val updated = TimerLogic.advanceDueReminders(timers, nowWallMs)
        ExtrasRuntime.timers = updated
        TimerAlarmScheduler(context).schedule(updated, nowWallMs)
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
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            ?: return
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
        const val FEATURE_ID = "extras"
        const val TAG_UI_TICK = "extras.ui_tick"
        const val UI_TICK_MS = 60_000L
        const val REMINDER_VIBRATION_MS = 450L
    }
}
