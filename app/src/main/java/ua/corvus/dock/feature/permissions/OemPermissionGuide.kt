package ua.corvus.dock.feature.permissions

import ua.corvus.dock.R

enum class OemManufacturer {
    XIAOMI,
    SAMSUNG,
    PIXEL,
    OPPO,
    VIVO,
    HONOR,
    HUAWEI,
    MOTOROLA,
    GENERIC,
}

enum class OemFallback {
    BATTERY_REQUEST,
    APP_DETAILS,
    DEVELOPER_OPTIONS,
}

data class OemIntentSpec(
    val action: String? = null,
    val packageName: String? = null,
    val className: String? = null,
    val extraPackageNameKey: String? = null,
    val extraPackageLabelKey: String? = null,
    val dataPackageUri: Boolean = false,
)

data class OemFlowGuide(
    val stepsRes: List<Int>,
    val targets: List<OemIntentSpec> = emptyList(),
    val fallback: OemFallback,
)

data class OemGuide(
    val manufacturer: OemManufacturer,
    val nameRes: Int,
    val battery: OemFlowGuide,
    val autostart: OemFlowGuide,
    val background: OemFlowGuide,
    val adbWarningRes: Int? = null,
)

object OemPermissionGuide {
    private val sharedSteps = listOf(
        R.string.permissions_oem_shared_open_settings,
        R.string.permissions_oem_shared_find_app,
        R.string.permissions_oem_shared_toggle,
    )

    private fun step(vararg ids: Int): List<Int> = sharedSteps + ids.toList()

    private fun component(
        packageName: String,
        className: String,
        extraPackageNameKey: String? = null,
        extraPackageLabelKey: String? = null,
    ): OemIntentSpec {
        return OemIntentSpec(
            packageName = packageName,
            className = className,
            extraPackageNameKey = extraPackageNameKey,
            extraPackageLabelKey = extraPackageLabelKey,
        )
    }

    private fun action(
        action: String,
        packageName: String? = null,
        extraPackageNameKey: String? = null,
    ): OemIntentSpec {
        return OemIntentSpec(
            action = action,
            packageName = packageName,
            extraPackageNameKey = extraPackageNameKey,
        )
    }

    private val xiaomi = OemGuide(
        manufacturer = OemManufacturer.XIAOMI,
        nameRes = R.string.permissions_oem_name_xiaomi,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_xiaomi_battery),
            targets = listOf(
                component(
                    packageName = "com.miui.powerkeeper",
                    className = "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                    extraPackageNameKey = "package_name",
                    extraPackageLabelKey = "package_label",
                ),
            ),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_xiaomi_autostart),
            targets = listOf(
                component(
                    packageName = "com.miui.securitycenter",
                    className = "com.miui.permcenter.autostart.AutoStartManagementActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_xiaomi_background),
            targets = listOf(
                action(
                    action = "miui.intent.action.APP_PERM_EDITOR",
                    packageName = "com.miui.securitycenter",
                    extraPackageNameKey = "extra_pkgname",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        adbWarningRes = R.string.permissions_oem_xiaomi_adb_warning,
    )

    private val samsung = OemGuide(
        manufacturer = OemManufacturer.SAMSUNG,
        nameRes = R.string.permissions_oem_name_samsung,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_samsung_battery),
            targets = listOf(
                component(
                    packageName = "com.samsung.android.lool",
                    className = "com.samsung.android.sm.ui.battery.BatteryActivity",
                ),
            ),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_samsung_autostart),
            targets = listOf(
                component(
                    packageName = "com.samsung.android.lool",
                    className = "com.samsung.android.sm.ui.ram.AutoRunActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_samsung_background),
            fallback = OemFallback.APP_DETAILS,
        ),
    )

    private val pixel = OemGuide(
        manufacturer = OemManufacturer.PIXEL,
        nameRes = R.string.permissions_oem_name_pixel,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_pixel_battery),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_pixel_autostart),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_pixel_background),
            fallback = OemFallback.APP_DETAILS,
        ),
    )

    private val oppo = OemGuide(
        manufacturer = OemManufacturer.OPPO,
        nameRes = R.string.permissions_oem_name_oppo,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_oppo_battery),
            targets = listOf(
                component(
                    packageName = "com.coloros.safecenter",
                    className = "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                ),
            ),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_oppo_autostart),
            targets = listOf(
                component(
                    packageName = "com.coloros.safecenter",
                    className = "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_oppo_background),
            targets = listOf(
                component(
                    packageName = "com.coloros.safecenter",
                    className = "com.coloros.safecenter.permission.PermissionManagerActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        adbWarningRes = R.string.permissions_oem_oppo_adb_warning,
    )

    private val vivo = OemGuide(
        manufacturer = OemManufacturer.VIVO,
        nameRes = R.string.permissions_oem_name_vivo,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_vivo_battery),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_vivo_autostart),
            targets = listOf(
                component(
                    packageName = "com.iqoo.secure",
                    className = "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_vivo_background),
            targets = listOf(
                component(
                    packageName = "com.iqoo.secure",
                    className = "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
    )

    private val honor = OemGuide(
        manufacturer = OemManufacturer.HONOR,
        nameRes = R.string.permissions_oem_name_honor,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_honor_battery),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_honor_autostart),
            targets = listOf(
                component(
                    packageName = "com.hihonor.systemmanager",
                    className = "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_honor_background),
            targets = listOf(
                component(
                    packageName = "com.hihonor.systemmanager",
                    className = "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
    )

    private val huawei = OemGuide(
        manufacturer = OemManufacturer.HUAWEI,
        nameRes = R.string.permissions_oem_name_huawei,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_huawei_battery),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_huawei_autostart),
            targets = listOf(
                component(
                    packageName = "com.huawei.systemmanager",
                    className = "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_huawei_background),
            targets = listOf(
                component(
                    packageName = "com.huawei.systemmanager",
                    className = "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
                ),
            ),
            fallback = OemFallback.APP_DETAILS,
        ),
    )

    private val motorola = OemGuide(
        manufacturer = OemManufacturer.MOTOROLA,
        nameRes = R.string.permissions_oem_name_motorola,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_motorola_battery),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_motorola_autostart),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_motorola_background),
            fallback = OemFallback.APP_DETAILS,
        ),
    )

    private val generic = OemGuide(
        manufacturer = OemManufacturer.GENERIC,
        nameRes = R.string.permissions_oem_name_generic,
        battery = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_generic_battery),
            fallback = OemFallback.BATTERY_REQUEST,
        ),
        autostart = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_generic_autostart),
            fallback = OemFallback.APP_DETAILS,
        ),
        background = OemFlowGuide(
            stepsRes = step(R.string.permissions_oem_generic_background),
            fallback = OemFallback.APP_DETAILS,
        ),
    )

    val all: List<OemGuide> = listOf(
        xiaomi,
        samsung,
        pixel,
        oppo,
        vivo,
        honor,
        huawei,
        motorola,
        generic,
    )

    private val byManufacturer: Map<OemManufacturer, OemGuide> = all.associateBy {
        it.manufacturer
    }

    fun manufacturerOf(vararg rawNames: String?): OemManufacturer {
        val text = rawNames.filterNotNull().joinToString(" ").lowercase()
        return when {
            listOf("xiaomi", "redmi", "poco", "hyperos", "miui").any { it in text } ->
                OemManufacturer.XIAOMI

            "samsung" in text -> OemManufacturer.SAMSUNG
            listOf("google", "pixel").any { it in text } -> OemManufacturer.PIXEL
            listOf("oppo", "realme", "oneplus", "coloros").any { it in text } ->
                OemManufacturer.OPPO

            listOf("vivo", "iqoo").any { it in text } -> OemManufacturer.VIVO
            "honor" in text -> OemManufacturer.HONOR
            "huawei" in text -> OemManufacturer.HUAWEI
            listOf("motorola", "moto").any { it in text } -> OemManufacturer.MOTOROLA
            else -> OemManufacturer.GENERIC
        }
    }

    fun guideFor(rawName: String?): OemGuide {
        return guideFor(manufacturerOf(rawName))
    }

    fun guideFor(manufacturer: OemManufacturer): OemGuide {
        return byManufacturer.getValue(manufacturer)
    }

    fun guideForDevice(manufacturer: String?, brand: String?): OemGuide {
        return guideFor(manufacturerOf(manufacturer, brand))
    }

    fun adbSteps(guide: OemGuide): List<Int> {
        if (guide.adbWarningRes == null) return emptyList()
        return listOf(
            guide.adbWarningRes,
            R.string.permissions_oem_adb_step_enable,
            R.string.permissions_oem_adb_step_connect,
            R.string.permissions_oem_adb_step_grant,
        )
    }
}
