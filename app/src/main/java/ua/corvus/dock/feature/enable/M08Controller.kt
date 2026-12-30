package ua.corvus.dock.feature.enable

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.StatusBarManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.TileService
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import ua.corvus.dock.R
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.VisibilityReason
import ua.corvus.dock.service.DockService
import ua.corvus.dock.settings.SettingsNavigation

enum class M08FullDisableResult {
    VIA_SERVICE,
    VIA_SECURE_SETTINGS,
    OPENED_ACCESSIBILITY_SETTINGS,
    FAILED,
}

object M08Controller {
    const val PREFS_NAME = "corvus_m08_enable"
    const val KEY_ENABLED = "corvus.m08.enabled"
    const val ACTION_SET_ENABLED = "ua.corvus.dock.action.M08_SET_ENABLED"
    const val ACTION_FULL_DISABLE = "ua.corvus.dock.action.M08_FULL_DISABLE"
    const val EXTRA_ENABLED = "enabled"

    private const val TAG = "m08"

    @Volatile
    private var serviceConnected = false
    private var commandReceiver: BroadcastReceiver? = null
    private var receiverHost: DockServiceHost? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        sendCommand(
            context,
            Intent(ACTION_SET_ENABLED).putExtra(EXTRA_ENABLED, enabled),
        )
        requestTileUpdate(context)
    }

    fun isAccessibilityEnabled(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        val manager = app.getSystemService(AccessibilityManager::class.java) ?: return false
        manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val serviceInfo = info.resolveInfo?.serviceInfo
                serviceInfo != null &&
                    serviceInfo.packageName == app.packageName &&
                    serviceInfo.name == DockService::class.java.name
            }
    }.getOrDefault(false)

    fun onServiceConnected(host: DockServiceHost) {
        val context = host.service.applicationContext
        serviceConnected = false
        unregisterCommandReceiver()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    ACTION_SET_ENABLED -> {
                        val enabled = intent.getBooleanExtra(EXTRA_ENABLED, true)
                        host.setVisibilityReason(VisibilityReason.M08_DISABLED, !enabled)
                    }

                    ACTION_FULL_DISABLE -> {
                        try {
                            host.service.disableSelf()
                        } catch (throwable: Throwable) {
                            LocalLog.error(TAG, "disableSelf", throwable)
                        }
                    }
                }
            }
        }
        try {
            val filter = IntentFilter().apply {
                addAction(ACTION_SET_ENABLED)
                addAction(ACTION_FULL_DISABLE)
            }
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            commandReceiver = receiver
            receiverHost = host
            serviceConnected = true
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "registerReceiver", throwable)
        }
        host.setVisibilityReason(VisibilityReason.M08_DISABLED, !isEnabled(context))
        syncAlert(context)
        requestTileUpdate(context)
    }

    fun onServiceDestroyed(host: DockServiceHost) {
        serviceConnected = false
        unregisterCommandReceiver()
        val context = host.service.applicationContext
        syncAlert(context)
        requestTileUpdate(context)
    }

    fun syncAlert(context: Context) {
        try {
            val app = context.applicationContext
            val prefs = prefs(app)
            val previous = ServiceAlertPolicy.parsePersisted(
                prefs.getString(ServiceAlertPolicy.KEY_LAST_ACCESSIBILITY_ENABLED, null),
            )
            val currentEnabled = isAccessibilityEnabled(app)
            val notificationsAllowed = ServiceNotification.areNotificationsEnabled(app)
            when (ServiceAlertPolicy.decide(previous, currentEnabled, notificationsAllowed)) {
                ServiceAlertAction.SHOW -> ServiceNotification.show(app)
                ServiceAlertAction.CANCEL -> ServiceNotification.cancel(app)
                ServiceAlertAction.NONE -> Unit
            }
            val next = ServiceAlertPolicy.stateFor(currentEnabled)
            if (next != previous) {
                prefs.edit()
                    .putString(
                        ServiceAlertPolicy.KEY_LAST_ACCESSIBILITY_ENABLED,
                        ServiceAlertPolicy.serialize(next),
                    )
                    .apply()
            }
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "syncAlert", throwable)
        }
    }

    fun fullDisable(context: Context): M08FullDisableResult {
        val app = context.applicationContext
        if (serviceConnected) {
            sendCommand(app, Intent(ACTION_FULL_DISABLE))
            return M08FullDisableResult.VIA_SERVICE
        }

        val canWriteSecure = app.checkSelfPermission(
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED
        if (canWriteSecure) {
            val own = app.packageName + "/" + DockService::class.java.name
            val current = try {
                Settings.Secure.getString(
                    app.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                )
            } catch (throwable: Throwable) {
                LocalLog.error(TAG, "readAccessibilityServices", throwable)
                null
            }
            val remaining = AccessibilityServiceList.removeService(current, own)
            val written = try {
                Settings.Secure.putString(
                    app.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    remaining,
                )
                true
            } catch (throwable: Throwable) {
                LocalLog.error(TAG, "writeAccessibilityServices", throwable)
                false
            }
            if (written) {
                if (remaining.isEmpty()) {
                    runCatching {
                        Settings.Secure.putInt(
                            app.contentResolver,
                            Settings.Secure.ACCESSIBILITY_ENABLED,
                            0,
                        )
                    }.onFailure { LocalLog.error(TAG, "disableAccessibilityFlag", it) }
                }
                return M08FullDisableResult.VIA_SECURE_SETTINGS
            }
        }

        val opened = try {
            val intent = SettingsNavigation.accessibilitySettingsIntent()
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(intent)
            true
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "openAccessibilitySettings", throwable)
            false
        }
        return if (opened) {
            M08FullDisableResult.OPENED_ACCESSIBILITY_SETTINGS
        } else {
            M08FullDisableResult.FAILED
        }
    }

    fun requestAddTile(context: Context, onResult: (Int) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResult(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED)
            return
        }
        val app = context.applicationContext
        try {
            val statusBar = app.getSystemService(StatusBarManager::class.java)
            if (statusBar == null) {
                onResult(StatusBarManager.TILE_ADD_REQUEST_ERROR_NO_STATUS_BAR_SERVICE)
                return
            }
            val component = ComponentName(app, DockTileService::class.java)
            val icon = Icon.createWithResource(app, R.drawable.ic_m08_tile)
            statusBar.requestAddTileService(
                component,
                app.getString(R.string.m08_tile_label),
                icon,
                app.mainExecutor,
            ) { result ->
                onResult(result)
            }
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "requestAddTileService", throwable)
            onResult(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED)
        }
    }

    fun requestTileUpdate(context: Context) {
        try {
            val app = context.applicationContext
            TileService.requestListeningState(
                app,
                ComponentName(app, DockTileService::class.java),
            )
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "requestListeningState", throwable)
        }
    }

    private fun sendCommand(context: Context, intent: Intent) {
        try {
            intent.setPackage(context.packageName)
            context.applicationContext.sendBroadcast(intent)
        } catch (throwable: Throwable) {
            LocalLog.error(TAG, "sendCommand", throwable)
        }
    }

    private fun unregisterCommandReceiver() {
        val receiver = commandReceiver
        val context = receiverHost?.service?.applicationContext
        commandReceiver = null
        receiverHost = null
        if (receiver != null && context != null) {
            try {
                context.unregisterReceiver(receiver)
            } catch (throwable: Throwable) {
                LocalLog.error(TAG, "unregisterReceiver", throwable)
            }
        }
    }
}
