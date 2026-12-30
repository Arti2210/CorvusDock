package ua.corvus.dock.feature.permissions

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OemPermissionGuideTest {
    private val expectedManufacturers = mapOf(
        "Xiaomi" to OemManufacturer.XIAOMI,
        "Redmi" to OemManufacturer.XIAOMI,
        "POCO" to OemManufacturer.XIAOMI,
        "Samsung" to OemManufacturer.SAMSUNG,
        "Google" to OemManufacturer.PIXEL,
        "Pixel" to OemManufacturer.PIXEL,
        "OPPO" to OemManufacturer.OPPO,
        "realme" to OemManufacturer.OPPO,
        "OnePlus" to OemManufacturer.OPPO,
        "vivo" to OemManufacturer.VIVO,
        "iQOO" to OemManufacturer.VIVO,
        "HONOR" to OemManufacturer.HONOR,
        "HUAWEI" to OemManufacturer.HUAWEI,
        "Motorola" to OemManufacturer.MOTOROLA,
    )

    @Test
    fun detectsKnownManufacturersAndBrands() {
        for ((raw, expected) in expectedManufacturers) {
            assertEquals("$raw -> $expected", expected, OemPermissionGuide.manufacturerOf(raw))
        }
        assertEquals(
            OemManufacturer.XIAOMI,
            OemPermissionGuide.manufacturerOf("unknown", "Xiaomi"),
        )
    }

    @Test
    fun unknownManufacturerFallsBackToGeneric() {
        val guide = OemPermissionGuide.guideForDevice("Acme", "AcmePhone")
        assertEquals(OemManufacturer.GENERIC, guide.manufacturer)
        assertEquals(OemPermissionGuide.guideFor(OemManufacturer.GENERIC), guide)
        assertTrue(guide.battery.stepsRes.isNotEmpty())
        assertTrue(guide.autostart.stepsRes.isNotEmpty())
        assertTrue(guide.background.stepsRes.isNotEmpty())
        assertTrue(guide.battery.targets.isEmpty())
        assertEquals(OemFallback.BATTERY_REQUEST, guide.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, guide.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, guide.background.fallback)
        assertNull(guide.adbWarningRes)
    }

    @Test
    fun everyExpectedManufacturerHasStepsAndFallback() {
        val expected = listOf(
            OemManufacturer.XIAOMI,
            OemManufacturer.SAMSUNG,
            OemManufacturer.PIXEL,
            OemManufacturer.OPPO,
            OemManufacturer.VIVO,
            OemManufacturer.HONOR,
            OemManufacturer.HUAWEI,
            OemManufacturer.MOTOROLA,
        )
        for (manufacturer in expected) {
            val guide = OemPermissionGuide.guideFor(manufacturer)
            assertEquals(manufacturer, guide.manufacturer)
            assertTrue("${manufacturer.name}: name", guide.nameRes != 0)
            for (flow in listOf(guide.battery, guide.autostart, guide.background)) {
                assertTrue("${manufacturer.name}: steps", flow.stepsRes.isNotEmpty())
                assertTrue("${manufacturer.name}: steps ids", flow.stepsRes.all { it != 0 })
            }
            assertNotNull(guide.battery.fallback)
            assertNotNull(guide.autostart.fallback)
            assertNotNull(guide.background.fallback)
        }
    }

    @Test
    fun expectedFallbacksAreStable() {
        val xiaomi = OemPermissionGuide.guideFor(OemManufacturer.XIAOMI)
        assertEquals(OemFallback.BATTERY_REQUEST, xiaomi.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, xiaomi.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, xiaomi.background.fallback)

        val samsung = OemPermissionGuide.guideFor(OemManufacturer.SAMSUNG)
        assertEquals(OemFallback.BATTERY_REQUEST, samsung.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, samsung.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, samsung.background.fallback)

        val pixel = OemPermissionGuide.guideFor(OemManufacturer.PIXEL)
        assertEquals(OemFallback.BATTERY_REQUEST, pixel.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, pixel.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, pixel.background.fallback)

        val oppo = OemPermissionGuide.guideFor(OemManufacturer.OPPO)
        assertEquals(OemFallback.BATTERY_REQUEST, oppo.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, oppo.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, oppo.background.fallback)

        val vivo = OemPermissionGuide.guideFor(OemManufacturer.VIVO)
        assertEquals(OemFallback.BATTERY_REQUEST, vivo.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, vivo.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, vivo.background.fallback)

        val honor = OemPermissionGuide.guideFor(OemManufacturer.HONOR)
        assertEquals(OemFallback.BATTERY_REQUEST, honor.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, honor.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, honor.background.fallback)

        val huawei = OemPermissionGuide.guideFor(OemManufacturer.HUAWEI)
        assertEquals(OemFallback.BATTERY_REQUEST, huawei.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, huawei.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, huawei.background.fallback)

        val motorola = OemPermissionGuide.guideFor(OemManufacturer.MOTOROLA)
        assertEquals(OemFallback.BATTERY_REQUEST, motorola.battery.fallback)
        assertEquals(OemFallback.APP_DETAILS, motorola.autostart.fallback)
        assertEquals(OemFallback.APP_DETAILS, motorola.background.fallback)
    }

    @Test
    fun xiaomiTargetsKeepExistingMiuiScreens() {
        val xiaomi = OemPermissionGuide.guideFor(OemManufacturer.XIAOMI)
        val battery = xiaomi.battery.targets.single()
        assertEquals("com.miui.powerkeeper", battery.packageName)
        assertEquals("com.miui.powerkeeper.ui.HiddenAppsConfigActivity", battery.className)
        assertEquals("package_name", battery.extraPackageNameKey)
        assertEquals("package_label", battery.extraPackageLabelKey)

        val autostart = xiaomi.autostart.targets.single()
        assertEquals("com.miui.securitycenter", autostart.packageName)
        assertEquals(
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
            autostart.className,
        )

        val background = xiaomi.background.targets.single()
        assertEquals("miui.intent.action.APP_PERM_EDITOR", background.action)
        assertEquals("com.miui.securitycenter", background.packageName)
        assertEquals("extra_pkgname", background.extraPackageNameKey)
    }

    @Test
    fun oppoBatteryTargetUsesPowerConsumptionNotAutostart() {
        val oppo = OemPermissionGuide.guideFor(OemManufacturer.OPPO)
        val battery = oppo.battery.targets.first()
        assertEquals("com.coloros.safecenter", battery.packageName)
        assertEquals(
            "com.coloros.safecenter.powercomsuption.PowerConsumptionActivity",
            battery.className,
        )
        val autostart = oppo.autostart.targets.first()
        assertEquals(
            "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            autostart.className,
        )
    }

    @Test
    fun adbWarningsExistForXiaomiAndOppoOnly() {
        assertNotNull(OemPermissionGuide.guideFor(OemManufacturer.XIAOMI).adbWarningRes)
        assertNotNull(OemPermissionGuide.guideFor(OemManufacturer.OPPO).adbWarningRes)
        assertEquals(4, OemPermissionGuide.adbSteps(OemPermissionGuide.guideFor(OemManufacturer.XIAOMI)).size)
        for (manufacturer in OemManufacturer.entries) {
            if (manufacturer == OemManufacturer.XIAOMI || manufacturer == OemManufacturer.OPPO) {
                continue
            }
            val guide = OemPermissionGuide.guideFor(manufacturer)
            assertNull(manufacturer.name, guide.adbWarningRes)
            assertTrue(OemPermissionGuide.adbSteps(guide).isEmpty())
        }
    }

    @Test
    fun everyIntentSpecIsWellFormedAndPointsToFallback() {
        for (guide in OemPermissionGuide.all) {
            val flows = listOf(guide.battery, guide.autostart, guide.background)
            for (flow in flows) {
                for (target in flow.targets) {
                    val hasComponent =
                        !target.packageName.isNullOrBlank() && !target.className.isNullOrBlank()
                    val hasAction = !target.action.isNullOrBlank()
                    assertTrue(
                        "${guide.manufacturer.name}: target must have action or component",
                        hasAction || hasComponent,
                    )
                    if (!target.className.isNullOrBlank()) {
                        assertFalse(
                            "${guide.manufacturer.name}: component needs package",
                            target.packageName.isNullOrBlank(),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun manifestDeclaresGuidePackagesOnceAndWithoutDuplicates() {
        val manifest = findManifest()
        val text = manifest.readText()
        val packages = Regex(
            """<package\s+android:name="([^"]+)"\s*/>""",
        ).findAll(text).map { it.groupValues[1] }.toList()
        assertEquals("Дублікати в <queries>: $packages", packages.size, packages.toSet().size)

        val referenced = OemPermissionGuide.all
            .flatMap { listOf(it.battery, it.autostart, it.background) }
            .flatMap { it.targets }
            .mapNotNull { it.packageName }
            .toSet()
        val missing = referenced - packages.toSet()
        assertTrue("Немає <queries> для пакетів: $missing", missing.isEmpty())
    }

    private fun findManifest(): File {
        val sourceRoot = sequenceOf(
            File("src/main/java"),
            File("app/src/main/java"),
        ).firstOrNull { it.isDirectory } ?: error("Не знайдено каталог вихідників")
        val manifest = File(sourceRoot.parentFile, "AndroidManifest.xml")
        assertTrue("Немає AndroidManifest.xml: ${manifest.absolutePath}", manifest.isFile)
        return manifest
    }
}
