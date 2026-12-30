package ua.corvus.dock.feature.enable

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.settings.SettingsNavigation

object ServiceNotification {
    const val CHANNEL_ID = "accessibility_alert"
    const val NOTIFICATION_ID = 8008
    private const val TAG = "m08"

    fun areNotificationsEnabled(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        val manager = app.getSystemService(NotificationManager::class.java) ?: return false
        manager.areNotificationsEnabled()
    }.getOrDefault(false)

    fun show(context: Context): Boolean {
        val app = context.applicationContext
        return try {
            val manager = app.getSystemService(NotificationManager::class.java) ?: return false
            if (!manager.areNotificationsEnabled()) return false
            ensureChannel(app, manager)
            val intent = SettingsNavigation.accessibilitySettingsIntent().apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pendingIntent = PendingIntent.getActivity(
                app,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = Notification.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_m08_tile)
                .setContentTitle(app.getString(R.string.m08_alert_title))
                .setContentText(app.getString(R.string.m08_alert_text))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
            true
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "showServiceAlert", throwable)
            false
        }
    }

    fun cancel(context: Context): Boolean {
        val app = context.applicationContext
        return try {
            val manager = app.getSystemService(NotificationManager::class.java) ?: return false
            manager.cancel(NOTIFICATION_ID)
            true
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "cancelServiceAlert", throwable)
            false
        }
    }

    private fun ensureChannel(context: Context, manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.m08_alert_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.m08_alert_channel_description)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
