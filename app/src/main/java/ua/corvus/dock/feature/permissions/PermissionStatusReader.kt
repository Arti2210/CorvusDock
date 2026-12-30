package ua.corvus.dock.feature.permissions

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.edit
import ua.corvus.dock.core.PlatformCompat
import ua.corvus.dock.service.DockService

class PermissionStatusReader(context: Context) {
    private val appContext = context.applicationContext ?: context
    private val manualStore = ManualCheckStore(appContext)

    fun read(): PermissionFacts {
        return PermissionFacts(
            accessibilityEnabled = isAccessibilityServiceEnabled(),
            batteryUnrestricted = isIgnoringBatteryOptimizations(),
            postNotificationsGranted = if (
                PlatformCompat.notificationsGrantedByDefault(Build.VERSION.SDK_INT)
            ) {
                true
            } else {
                hasPermission(Manifest.permission.POST_NOTIFICATIONS)
            },
            vibrateGranted = hasPermission(Manifest.permission.VIBRATE),
            writeSettingsGranted = canWriteSettings(),
            writeSecureSettingsGranted = hasPermission(Manifest.permission.WRITE_SECURE_SETTINGS),
            manualDone = manualStore.load(),
            advancedProtection = AdvancedProtectionEffect.readEnabled(appContext),
        )
    }

    fun setManualDone(key: PermissionKey, done: Boolean) {
        if (!key.isManual) return
        manualStore.set(key, done)
    }

    private fun hasPermission(permission: String): Boolean = runCatching {
        appContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    private fun canWriteSettings(): Boolean = runCatching {
        Settings.System.canWrite(appContext)
    }.getOrDefault(false)

    private fun isIgnoringBatteryOptimizations(): Boolean = runCatching {
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
    }.getOrDefault(false)

    private fun isAccessibilityServiceEnabled(): Boolean = runCatching {
        val manager = appContext.getSystemService(AccessibilityManager::class.java) ?: return false
        manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val serviceInfo = info.resolveInfo?.serviceInfo
                serviceInfo != null &&
                    serviceInfo.packageName == appContext.packageName &&
                    serviceInfo.name == DockService::class.java.name
            }
    }.getOrDefault(false)
}

private class ManualCheckStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): Set<PermissionKey> {
        return PermissionKey.entries
            .filter { it.isManual && prefs.getBoolean(it.name, false) }
            .toSet()
    }

    fun set(key: PermissionKey, done: Boolean) {
        prefs.edit { putBoolean(key.name, done) }
    }

    private companion object {
        const val PREFS_NAME = "corvus_permissions_manual"
    }
}
