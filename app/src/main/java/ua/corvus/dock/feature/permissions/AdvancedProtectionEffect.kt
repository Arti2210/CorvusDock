package ua.corvus.dock.feature.permissions

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.security.advancedprotection.AdvancedProtectionManager
import androidx.core.net.toUri
import ua.corvus.dock.core.LocalLog

object AdvancedProtectionEffect {
    private const val MIN_SDK = 36

    fun readEnabled(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < MIN_SDK) return null
        return runCatching {
            val manager = context.applicationContext
                .getSystemService(AdvancedProtectionManager::class.java)
            manager?.isAdvancedProtectionEnabled()
        }.onFailure { throwable ->
            LocalLog.error("permissions", "advancedProtection", throwable)
        }.getOrNull()
    }

    fun openSettings(context: Context): Boolean {
        val security = Intent(Settings.ACTION_SECURITY_SETTINGS)
        val appDetails = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
        for (rawIntent in listOf(security, appDetails)) {
            val intent = Intent(rawIntent)
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                if (intent.resolveActivity(context.packageManager) == null) continue
                context.startActivity(intent)
                return true
            } catch (throwable: Throwable) {
                LocalLog.error("permissions", "openAdvancedProtection", throwable)
            }
        }
        return false
    }
}
