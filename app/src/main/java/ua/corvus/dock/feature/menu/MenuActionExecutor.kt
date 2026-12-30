package ua.corvus.dock.feature.menu

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import ua.corvus.dock.R
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.LocalLog

data class LaunchTarget(
    val label: String,
    val packageName: String,
    val activityName: String,
)

object MenuTargets {
    @Suppress("DEPRECATION")
    fun launchableActivities(context: Context): List<LaunchTarget> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = try {
            pm.queryIntentActivities(intent, 0)
        } catch (throwable: Throwable) {
            LocalLog.error("m10-menu", "queryIntentActivities", throwable)
            emptyList()
        }
        return resolved.mapNotNull { info ->
            val activity = info.activityInfo ?: return@mapNotNull null
            val label = try {
                info.loadLabel(pm).toString()
            } catch (_: Throwable) {
                activity.packageName
            }
            LaunchTarget(
                label = label,
                packageName = activity.packageName,
                activityName = activity.name,
            )
        }.distinctBy { it.packageName to it.activityName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchIntentForPackage(context: Context, packageName: String): Intent? {
        if (packageName.isBlank()) return null
        val pm = context.packageManager
        val intent = try {
            pm.getLaunchIntentForPackage(packageName)
                ?: Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(packageName)
        } catch (throwable: Throwable) {
            LocalLog.error("m10-menu", "launchIntentForPackage", throwable)
            return null
        }
        return try {
            if (pm.resolveActivity(intent, 0) == null) return null
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent
        } catch (throwable: Throwable) {
            LocalLog.error("m10-menu", "resolveLaunchIntent", throwable)
            null
        }
    }

    fun componentIntent(
        context: Context,
        packageName: String,
        activityName: String,
    ): Intent? {
        if (packageName.isBlank() || activityName.isBlank()) return null
        val pm = context.packageManager
        val component = ComponentName(packageName, activityName)
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            if (pm.resolveActivity(intent, 0) == null) null else intent
        } catch (throwable: Throwable) {
            LocalLog.error("m10-menu", "resolveComponentIntent", throwable)
            null
        }
    }

    fun canWriteSettings(context: Context): Boolean {
        return try {
            Settings.System.canWrite(context)
        } catch (throwable: Throwable) {
            LocalLog.error("m10-menu", "canWriteSettings", throwable)
            false
        }
    }

    fun writeSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
    }

    fun openWriteSettings(context: Context): Boolean {
        for (target in MenuSettingsFallback.ORDER) {
            val intent = when (target) {
                MenuSettingsTarget.WRITE_SETTINGS -> writeSettingsIntent(context)
                MenuSettingsTarget.DISPLAY_SETTINGS -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                if (intent.resolveActivity(context.packageManager) == null) continue
                context.startActivity(intent)
                return true
            } catch (throwable: Throwable) {
                LocalLog.error("m10-menu", "openWriteSettings:${target.name}", throwable)
            }
        }
        return false
    }
}

class MenuActionExecutor {
    fun hasSplitScreen(service: AccessibilityService): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return try {
            service.getSystemActions().any { action ->
                action.id == AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
            }
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "getSystemActions", throwable)
            false
        }
    }

    fun launchApp(host: DockServiceHost, config: MenuConfig): Boolean {
        val packageName = config.launchPackage
        if (packageName.isBlank()) {
            host.showToast(R.string.menu_toast_app_missing)
            return false
        }
        val intent = MenuTargets.launchIntentForPackage(host.service, packageName)
        if (intent == null) {
            host.showToast(R.string.menu_toast_launch_failed, packageName)
            return false
        }
        return startIntent(host, intent, packageName)
    }

    fun launchShortcut(host: DockServiceHost, config: MenuConfig): Boolean {
        val packageName = config.shortcutPackage
        val activityName = config.shortcutActivity
        if (packageName.isBlank() || activityName.isBlank()) {
            host.showToast(R.string.menu_toast_shortcut_missing)
            return false
        }
        val intent = MenuTargets.componentIntent(host.service, packageName, activityName)
        if (intent == null) {
            host.showToast(R.string.menu_toast_launch_failed, activityName)
            return false
        }
        return startIntent(host, intent, activityName)
    }

    fun cycleBrightness(host: DockServiceHost): Boolean {
        val decision = MenuTargetDecision.forWritePermission(
            MenuTargets.canWriteSettings(host.service),
        )
        if (decision == MenuTargetDecision.OPEN_SETTINGS) {
            openWriteSettings(host)
            return false
        }
        return try {
            val resolver = host.service.contentResolver
            val current = Settings.System.getInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS,
                DEFAULT_BRIGHTNESS,
            )
            val next = BrightnessCycle.next(current)
            val modeSet = Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            val valueSet = Settings.System.putInt(
                resolver,
                Settings.System.SCREEN_BRIGHTNESS,
                next,
            )
            val decision = MenuTargetDecision.afterWriteResult(modeSet && valueSet)
            if (decision == MenuTargetDecision.TOGGLE) {
                true
            } else {
                openWriteSettings(host)
                false
            }
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "cycleBrightness", throwable)
            openWriteSettings(host)
            false
        }
    }

    fun toggleRotation(host: DockServiceHost): Boolean {
        val decision = MenuTargetDecision.forWritePermission(
            MenuTargets.canWriteSettings(host.service),
        )
        if (decision == MenuTargetDecision.OPEN_SETTINGS) {
            openWriteSettings(host)
            return false
        }
        return try {
            val resolver = host.service.contentResolver
            val current = Settings.System.getInt(
                resolver,
                Settings.System.ACCELEROMETER_ROTATION,
                0,
            )
            val next = if (current == 1) 0 else 1
            val ok = Settings.System.putInt(
                resolver,
                Settings.System.ACCELEROMETER_ROTATION,
                next,
            )
            val decision = MenuTargetDecision.afterWriteResult(ok)
            if (decision == MenuTargetDecision.TOGGLE) {
                host.showToast(
                    if (next == 1) {
                        R.string.menu_toast_rotation_on
                    } else {
                        R.string.menu_toast_rotation_off
                    },
                )
            } else {
                openWriteSettings(host)
            }
            ok
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "toggleRotation", throwable)
            openWriteSettings(host)
            false
        }
    }

    fun toggleSplitScreen(host: DockServiceHost, available: Boolean): Boolean {
        if (!available) {
            host.showToast(R.string.menu_toast_split_unavailable)
            return false
        }
        val performed = try {
            host.service.performGlobalAction(
                AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN,
            )
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "toggleSplitScreen", throwable)
            false
        }
        if (!performed) reject(host, ActionId.SPLIT_SCREEN)
        return performed
    }

    private fun startIntent(
        host: DockServiceHost,
        intent: Intent,
        label: String,
    ): Boolean {
        return try {
            host.service.startActivity(intent)
            true
        } catch (throwable: Throwable) {
            LocalLog.error(FEATURE_ID, "startActivity", throwable)
            host.showToast(R.string.menu_toast_launch_failed, label)
            false
        }
    }

    private fun openWriteSettings(host: DockServiceHost) {
        if (MenuTargets.openWriteSettings(host.service)) return
        host.showToast(R.string.menu_toast_write_settings_needed)
    }

    private fun reject(host: DockServiceHost, action: ActionId) {
        val label = try {
            host.service.getString(action.labelRes)
        } catch (_: Throwable) {
            action.id
        }
        host.showToast(R.string.action_rejected, label)
    }

    private companion object {
        const val FEATURE_ID = "m10-menu"
        const val DEFAULT_BRIGHTNESS = 128
    }
}
