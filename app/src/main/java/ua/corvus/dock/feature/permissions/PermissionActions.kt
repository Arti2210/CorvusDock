package ua.corvus.dock.feature.permissions

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.core.net.toUri
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.service.DockService

object PermissionActions {
    fun openAccessibilitySettings(context: Context): Boolean {
        val key = ComponentName(context, DockService::class.java).flattenToString()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            putExtra(":settings:fragment_args_key", key)
            putExtra(
                ":settings:show_fragment_args",
                Bundle().apply { putString(":settings:fragment_args_key", key) },
            )
        }
        return launchFirst(context, intent, appDetailsIntent(context))
    }

    fun openAppDetails(context: Context): Boolean {
        return launchFirst(context, appDetailsIntent(context))
    }

    @SuppressLint("BatteryLife")
    fun openBatteryOptimization(context: Context): Boolean {
        val label = runCatching {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        }.getOrDefault(context.packageName)
        val miui = Intent().setComponent(
            ComponentName(
                "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
            ),
        ).apply {
            putExtra("package_name", context.packageName)
            putExtra("package_label", label)
        }
        val systemDialog = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            "package:${context.packageName}".toUri(),
        )
        val settingsList = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        return launchFirst(
            context,
            miui,
            systemDialog,
            settingsList,
            appDetailsIntent(context),
        )
    }

    fun openAutostart(context: Context): Boolean {
        val miui = Intent().setComponent(
            ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            ),
        )
        return launchFirst(context, miui, appDetailsIntent(context))
    }

    fun openBackgroundWindows(context: Context): Boolean {
        val miui = Intent("miui.intent.action.APP_PERM_EDITOR")
            .setPackage("com.miui.securitycenter")
            .putExtra("extra_pkgname", context.packageName)
        return launchFirst(context, miui, appDetailsIntent(context))
    }

    fun openWriteSettings(context: Context): Boolean {
        val manage = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
        val settingsList = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
        return launchFirst(context, manage, settingsList, appDetailsIntent(context))
    }

    fun openNotificationSettings(context: Context): Boolean {
        val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        return launchFirst(context, settingsIntent, appDetailsIntent(context))
    }

    fun copyWriteSecureSettingsCommand(context: Context): Boolean {
        val command = PermissionWizardPolicy.adbGrantCommand(context.packageName)
        return runCatching {
            val manager = context.getSystemService(ClipboardManager::class.java)
                ?: return false
            manager.setPrimaryClip(ClipData.newPlainText("ADB", command))
            Toast.makeText(context, R.string.permissions_adb_copied, Toast.LENGTH_SHORT).show()
            true
        }.getOrElse { throwable ->
            LocalLog.error("permissions", "copyAdbCommand", throwable)
            Toast.makeText(context, R.string.permissions_adb_copy_failed, Toast.LENGTH_SHORT).show()
            false
        }
    }

    private fun appDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
    }

    private fun launchFirst(context: Context, vararg intents: Intent): Boolean {
        for (rawIntent in intents) {
            val intent = Intent(rawIntent)
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                if (intent.resolveActivity(context.packageManager) == null) continue
                context.startActivity(intent)
                return true
            } catch (throwable: Throwable) {
                LocalLog.error("permissions", "startActivity", throwable)
            }
        }
        Toast.makeText(context, R.string.permissions_intent_failed, Toast.LENGTH_SHORT).show()
        return false
    }
}
