package ua.corvus.dock.feature.onboarding

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import java.util.Locale
import ua.corvus.dock.R

enum class OemSystemScreen {
    BATTERY_OPTIMIZATION_REQUEST,
    BATTERY_OPTIMIZATION_SETTINGS,
    APP_DETAILS,
}

data class OemQuickStartIntentSpec(
    val action: String? = null,
    val packageName: String? = null,
    val className: String? = null,
    val dataPackageUri: Boolean = false,
    val packageNameExtras: Set<String> = emptySet(),
    val packageLabelExtras: Set<String> = emptySet(),
    val extras: Map<String, String> = emptyMap(),
    val systemScreen: OemSystemScreen? = null,
) {
    val isValid: Boolean
        get() {
            if (systemScreen != null) {
                return action.isNullOrBlank() &&
                    packageName.isNullOrBlank() &&
                    className.isNullOrBlank() &&
                    !dataPackageUri &&
                    packageNameExtras.isEmpty() &&
                    packageLabelExtras.isEmpty() &&
                    extras.isEmpty()
            }
            val hasAction = !action.isNullOrBlank()
            val hasComponent = !packageName.isNullOrBlank() && !className.isNullOrBlank()
            if (!hasAction && !hasComponent) return false
            if (!className.isNullOrBlank() && packageName.isNullOrBlank()) return false
            if (dataPackageUri && !hasAction) return false
            if (extras.isEmpty() && packageNameExtras.isEmpty() && packageLabelExtras.isEmpty()) {
                return true
            }
            return packageNameExtras.all { it.isNotBlank() } &&
                packageLabelExtras.all { it.isNotBlank() } &&
                extras.keys.all { it.isNotBlank() }
        }

    val targetPackage: String?
        get() = packageName?.takeIf { it.isNotBlank() }
}

enum class OemQuickStartActionKind(@StringRes val labelRes: Int) {
    BATTERY(R.string.oem_action_battery),
    AUTOSTART(R.string.oem_action_autostart),
    BACKGROUND_WINDOWS(R.string.oem_action_background),
    APP_DETAILS(R.string.oem_action_app_details),
}

data class OemQuickStartAction(
    val kind: OemQuickStartActionKind,
    val intents: List<OemQuickStartIntentSpec>,
)

data class OemQuickStartCard(
    val id: String,
    @StringRes val titleRes: Int,
    val steps: List<Int>,
    val actions: List<OemQuickStartAction>,
)

object OemQuickStart {
    private const val MIUI_POWERKEEPER = "com.miui.powerkeeper"
    private const val MIUI_SECURITY = "com.miui.securitycenter"
    private const val SAMSUNG_LOOL = "com.samsung.android.lool"
    private const val SAMSUNG_SM = "com.samsung.android.sm"
    private const val COLOROS_SAFECENTER = "com.coloros.safecenter"
    private const val OPLUS_SAFECENTER = "com.oplus.safecenter"
    private const val IQOO_SECURE = "com.iqoo.secure"
    private const val VIVO_PERMISSION = "com.vivo.permissionmanager"
    private const val HONOR_SYSTEM = "com.hihonor.systemmanager"
    private const val HUAWEI_SYSTEM = "com.huawei.systemmanager"

    private val appDetails = OemQuickStartIntentSpec(systemScreen = OemSystemScreen.APP_DETAILS)

    private val standardBatteryFallback = listOf(
        OemQuickStartIntentSpec(systemScreen = OemSystemScreen.BATTERY_OPTIMIZATION_REQUEST),
        OemQuickStartIntentSpec(systemScreen = OemSystemScreen.BATTERY_OPTIMIZATION_SETTINGS),
        appDetails,
    )

    private fun component(
        packageName: String,
        className: String,
        packageNameExtras: Set<String> = emptySet(),
        packageLabelExtras: Set<String> = emptySet(),
        extras: Map<String, String> = emptyMap(),
    ): OemQuickStartIntentSpec {
        return OemQuickStartIntentSpec(
            packageName = packageName,
            className = className,
            packageNameExtras = packageNameExtras,
            packageLabelExtras = packageLabelExtras,
            extras = extras,
        )
    }

    private fun action(
        action: String,
        packageName: String? = null,
        dataPackageUri: Boolean = false,
        packageNameExtras: Set<String> = emptySet(),
        extras: Map<String, String> = emptyMap(),
    ): OemQuickStartIntentSpec {
        return OemQuickStartIntentSpec(
            action = action,
            packageName = packageName,
            dataPackageUri = dataPackageUri,
            packageNameExtras = packageNameExtras,
            extras = extras,
        )
    }

    private val xiaomiBackground = component(
        packageName = MIUI_POWERKEEPER,
        className = "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
        packageNameExtras = setOf("package_name"),
        packageLabelExtras = setOf("package_label"),
    )

    private val xiaomiPermissionEditor = action(
        action = "miui.intent.action.APP_PERM_EDITOR",
        packageName = MIUI_SECURITY,
        packageNameExtras = setOf("extra_pkgname"),
    )

    private val xiaomiAutostart = component(
        packageName = MIUI_SECURITY,
        className = "com.miui.permcenter.autostart.AutoStartManagementActivity",
    )

    private val xiaomi = OemQuickStartCard(
        id = "xiaomi",
        titleRes = R.string.oem_xiaomi_title,
        steps = listOf(
            R.string.oem_xiaomi_step_battery,
            R.string.oem_xiaomi_step_autostart,
            R.string.oem_xiaomi_step_background,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = listOf(xiaomiBackground, xiaomiPermissionEditor) + standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.AUTOSTART,
                intents = listOf(xiaomiAutostart, xiaomiPermissionEditor, appDetails),
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BACKGROUND_WINDOWS,
                intents = listOf(xiaomiPermissionEditor, appDetails),
            ),
        ),
    )

    private val samsungBattery = component(
        packageName = SAMSUNG_LOOL,
        className = "com.samsung.android.sm.ui.battery.BatteryActivity",
    )

    private val samsungLegacyBattery = component(
        packageName = SAMSUNG_SM,
        className = "com.samsung.android.sm.ui.battery.BatteryActivity",
    )

    private val samsung = OemQuickStartCard(
        id = "samsung",
        titleRes = R.string.oem_samsung_title,
        steps = listOf(
            R.string.oem_samsung_step_battery,
            R.string.oem_samsung_step_autostart,
            R.string.oem_samsung_step_fallback,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = listOf(samsungBattery, samsungLegacyBattery) + standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.AUTOSTART,
                intents = listOf(samsungBattery, samsungLegacyBattery, appDetails),
            ),
        ),
    )

    private val google = OemQuickStartCard(
        id = "google",
        titleRes = R.string.oem_google_title,
        steps = listOf(
            R.string.oem_google_step_battery,
            R.string.oem_google_step_autostart,
            R.string.oem_google_step_fallback,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.APP_DETAILS,
                intents = listOf(appDetails),
            ),
        ),
    )

    private val oppoBattery = component(
        packageName = COLOROS_SAFECENTER,
        className = "com.coloros.safecenter.powercomsuption.PowerConsumptionActivity",
    )

    private val oplusBattery = component(
        packageName = OPLUS_SAFECENTER,
        className = "com.oplus.safecenter.powercomsuption.PowerConsumptionActivity",
    )

    private val oppoAutostart = listOf(
        component(
            packageName = COLOROS_SAFECENTER,
            className = "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        ),
        component(
            packageName = OPLUS_SAFECENTER,
            className = "com.oplus.safecenter.permission.startup.StartupAppListActivity",
        ),
        component(
            packageName = COLOROS_SAFECENTER,
            className = "com.coloros.safecenter.privacypermissionsentry.PermissionTopActivity",
        ),
        component(
            packageName = OPLUS_SAFECENTER,
            className = "com.oplus.safecenter.privacypermissionsentry.PermissionTopActivity",
        ),
    )

    private val oppo = OemQuickStartCard(
        id = "oppo",
        titleRes = R.string.oem_oppo_title,
        steps = listOf(
            R.string.oem_oppo_step_battery,
            R.string.oem_oppo_step_autostart,
            R.string.oem_oppo_step_background,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = listOf(oppoBattery, oplusBattery) + standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.AUTOSTART,
                intents = oppoAutostart + appDetails,
            ),
        ),
    )

    private val vivoAutostart = listOf(
        component(
            packageName = IQOO_SECURE,
            className = "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        ),
        component(
            packageName = VIVO_PERMISSION,
            className = "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        ),
    )

    private val vivo = OemQuickStartCard(
        id = "vivo",
        titleRes = R.string.oem_vivo_title,
        steps = listOf(
            R.string.oem_vivo_step_battery,
            R.string.oem_vivo_step_autostart,
            R.string.oem_vivo_step_background,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.AUTOSTART,
                intents = vivoAutostart + appDetails,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BACKGROUND_WINDOWS,
                intents = listOf(
                    component(
                        packageName = IQOO_SECURE,
                        className = "com.iqoo.secure.safeguard.PurviewTabActivity",
                    ),
                    component(
                        packageName = VIVO_PERMISSION,
                        className = "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                    ),
                    appDetails,
                ),
            ),
        ),
    )

    private val honorBattery = listOf(
        component(
            packageName = HONOR_SYSTEM,
            className = "com.hihonor.systemmanager.optimize.process.ProtectActivity",
        ),
        component(
            packageName = HUAWEI_SYSTEM,
            className = "com.huawei.systemmanager.optimize.process.ProtectActivity",
        ),
    )

    private val honorAutostart = listOf(
        component(
            packageName = HONOR_SYSTEM,
            className = "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        ),
        component(
            packageName = HONOR_SYSTEM,
            className = "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity",
        ),
        component(
            packageName = HUAWEI_SYSTEM,
            className = "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        ),
        component(
            packageName = HUAWEI_SYSTEM,
            className = "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
        ),
    )

    private val honor = OemQuickStartCard(
        id = "honor",
        titleRes = R.string.oem_honor_title,
        steps = listOf(
            R.string.oem_honor_step_battery,
            R.string.oem_honor_step_autostart,
            R.string.oem_honor_step_fallback,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = honorBattery + standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.AUTOSTART,
                intents = honorAutostart + appDetails,
            ),
        ),
    )

    private val huawei = OemQuickStartCard(
        id = "huawei",
        titleRes = R.string.oem_huawei_title,
        steps = listOf(
            R.string.oem_huawei_step_battery,
            R.string.oem_huawei_step_autostart,
            R.string.oem_huawei_step_background,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = honorBattery.reversed() + standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.AUTOSTART,
                intents = honorAutostart.reversed() + appDetails,
            ),
        ),
    )

    private val motorola = OemQuickStartCard(
        id = "motorola",
        titleRes = R.string.oem_motorola_title,
        steps = listOf(
            R.string.oem_motorola_step_battery,
            R.string.oem_motorola_step_autostart,
            R.string.oem_motorola_step_background,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.APP_DETAILS,
                intents = listOf(appDetails),
            ),
        ),
    )

    val generic = OemQuickStartCard(
        id = "generic",
        titleRes = R.string.oem_generic_title,
        steps = listOf(
            R.string.oem_generic_step_battery,
            R.string.oem_generic_step_autostart,
            R.string.oem_generic_step_background,
        ),
        actions = listOf(
            OemQuickStartAction(
                kind = OemQuickStartActionKind.BATTERY,
                intents = standardBatteryFallback,
            ),
            OemQuickStartAction(
                kind = OemQuickStartActionKind.APP_DETAILS,
                intents = listOf(appDetails),
            ),
        ),
    )

    val topEight: List<OemQuickStartCard> = listOf(
        xiaomi,
        samsung,
        google,
        oppo,
        vivo,
        honor,
        huawei,
        motorola,
    )

    private val aliases: Map<String, OemQuickStartCard> = mapOf(
        "xiaomi" to xiaomi,
        "redmi" to xiaomi,
        "poco" to xiaomi,
        "hyperos" to xiaomi,
        "miui" to xiaomi,
        "samsung" to samsung,
        "google" to google,
        "pixel" to google,
        "oppo" to oppo,
        "realme" to oppo,
        "oneplus" to oppo,
        "coloros" to oppo,
        "vivo" to vivo,
        "iqoo" to vivo,
        "honor" to honor,
        "huawei" to huawei,
        "motorola" to motorola,
        "moto" to motorola,
    )

    fun detect(manufacturer: String?, brand: String? = null): OemQuickStartCard {
        return match(manufacturer) ?: match(brand) ?: generic
    }

    fun match(raw: String?): OemQuickStartCard? {
        val key = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (key.isEmpty()) return null
        aliases[key]?.let { return it }
        return aliases.entries.firstOrNull { (alias, _) -> key.contains(alias) }?.value
    }

    val referencedPackages: List<String>
        get() = topEight
            .flatMap { card ->
                card.actions.flatMap { action ->
                    action.intents.mapNotNull { it.targetPackage }
                }
            }
            .distinct()
}

@SuppressLint("BatteryLife")
fun buildQuickStartIntents(context: Context, action: OemQuickStartAction): List<Intent> {
    return action.intents.mapNotNull { spec -> quickStartIntent(context, spec) }
}

@SuppressLint("BatteryLife")
private fun quickStartIntent(context: Context, spec: OemQuickStartIntentSpec): Intent? {
    if (!spec.isValid) return null
    val screen = spec.systemScreen
    if (screen != null) {
        return when (screen) {
            OemSystemScreen.BATTERY_OPTIMIZATION_REQUEST -> Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                "package:${context.packageName}".toUri(),
            )

            OemSystemScreen.BATTERY_OPTIMIZATION_SETTINGS ->
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

            OemSystemScreen.APP_DETAILS -> appDetailsIntent(context)
        }
    }
    val packageName = spec.packageName
    val className = spec.className
    val intent = if (!packageName.isNullOrBlank() && !className.isNullOrBlank()) {
        Intent().setComponent(ComponentName(packageName, className))
    } else {
        Intent().apply {
            spec.action?.takeIf { it.isNotBlank() }?.let { setAction(it) }
            packageName?.takeIf { it.isNotBlank() }?.let { setPackage(it) }
        }
    }
    if (spec.dataPackageUri) {
        intent.data = "package:${context.packageName}".toUri()
    }
    val label = if (spec.packageLabelExtras.isNotEmpty()) appLabel(context) else context.packageName
    for (key in spec.packageNameExtras) {
        intent.putExtra(key, context.packageName)
    }
    for (key in spec.packageLabelExtras) {
        intent.putExtra(key, label)
    }
    for ((key, value) in spec.extras) {
        intent.putExtra(key, value)
    }
    return intent
}

private fun appDetailsIntent(context: Context): Intent {
    return Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        "package:${context.packageName}".toUri(),
    )
}

private fun appLabel(context: Context): String {
    return runCatching {
        context.applicationInfo.loadLabel(context.packageManager).toString()
    }.getOrDefault(context.packageName)
}

@Composable
fun OemQuickStartPanel(onOpenIntents: (Context, List<Intent>) -> Unit) {
    val context = LocalContext.current
    val card = remember {
        OemQuickStart.detect(Build.MANUFACTURER, Build.BRAND)
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.oem_quick_start_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(card.titleRes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.oem_quick_start_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            for (step in card.steps) {
                Text(
                    text = "• " + stringResource(step),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            for (action in card.actions) {
                OutlinedButton(
                    onClick = {
                        onOpenIntents(context, buildQuickStartIntents(context, action))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(action.kind.labelRes))
                }
            }
        }
    }
}
