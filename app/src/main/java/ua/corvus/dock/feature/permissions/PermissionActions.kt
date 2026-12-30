package ua.corvus.dock.feature.permissions

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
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
        val guide = deviceGuide(context)
        return launchFlow(context, guide.battery)
    }

    fun openAutostart(context: Context): Boolean {
        val guide = deviceGuide(context)
        return launchFlow(context, guide.autostart)
    }

    fun openBackgroundWindows(context: Context): Boolean {
        val guide = deviceGuide(context)
        return launchFlow(context, guide.background)
    }

    fun openDeveloperOptions(context: Context): Boolean {
        val developer = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        return launchFirst(context, developer, appDetailsIntent(context))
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

    fun openFirstWorking(context: Context, intents: List<Intent>): Boolean {
        return launchFirst(context, *(intents + appDetailsIntent(context)).toTypedArray())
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

    private fun deviceGuide(context: Context): OemGuide {
        return OemPermissionGuide.guideForDevice(Build.MANUFACTURER, Build.BRAND)
    }

    private fun launchFlow(context: Context, flow: OemFlowGuide): Boolean {
        val intents = ArrayList<Intent>()
        for (target in flow.targets) {
            intentFrom(context, target)?.let { intents += it }
        }
        intents += fallbackIntents(context, flow.fallback)
        return launchFirst(context, *intents.toTypedArray())
    }

    private fun intentFrom(context: Context, target: OemIntentSpec): Intent? {
        val intent = when {
            target.packageName != null && target.className != null -> {
                Intent().setComponent(ComponentName(target.packageName, target.className))
            }

            target.action != null && target.packageName != null -> {
                Intent(target.action).setPackage(target.packageName)
            }

            target.action != null -> Intent(target.action)
            else -> return null
        }
        if (target.dataPackageUri) {
            intent.data = "package:${context.packageName}".toUri()
        }
        target.extraPackageNameKey?.let { key ->
            intent.putExtra(key, context.packageName)
        }
        target.extraPackageLabelKey?.let { key ->
            intent.putExtra(key, appLabel(context))
        }
        return intent
    }

    @SuppressLint("BatteryLife")
    private fun fallbackIntents(context: Context, fallback: OemFallback): List<Intent> {
        return when (fallback) {
            OemFallback.BATTERY_REQUEST -> listOf(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    "package:${context.packageName}".toUri(),
                ),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                appDetailsIntent(context),
            )

            OemFallback.APP_DETAILS -> listOf(appDetailsIntent(context))
            OemFallback.DEVELOPER_OPTIONS -> listOf(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                appDetailsIntent(context),
            )
        }
    }

    private fun appLabel(context: Context): String {
        return runCatching {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        }.getOrDefault(context.packageName)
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
