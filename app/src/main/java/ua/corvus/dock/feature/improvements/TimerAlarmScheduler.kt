package ua.corvus.dock.feature.improvements

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import ua.corvus.dock.core.LocalLog

class TimerAlarmScheduler(private val context: Context) {
    private val appContext = context.applicationContext

    fun schedule(timers: List<DockTimer>, nowWallMs: Long) {
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = pendingIntent()
        alarmManager.cancel(pendingIntent)
        val next = TimerLogic.nextAlarmAt(timers, nowWallMs) ?: return
        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                next,
                pendingIntent,
            )
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "scheduleAlarm", throwable)
        }
    }

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(ACTION_REMINDER).setPackage(appContext.packageName)
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REMINDER = "ua.corvus.dock.action.IMPROVEMENTS_TIMER_REMINDER"
        private const val REQUEST_CODE = 1301
        private const val FEATURE_ID = "m13-improvements"
    }
}
