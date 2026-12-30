package ua.corvus.dock.feature.onboarding

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OemQuickStartTest {

    @Test
    fun topEightCoversExpectedManufacturersWithUniqueIds() {
        val ids = OemQuickStart.topEight.map { it.id }
        assertEquals(
            listOf(
                "xiaomi",
                "samsung",
                "google",
                "oppo",
                "vivo",
                "honor",
                "huawei",
                "motorola",
            ),
            ids,
        )
        assertEquals(ids.size, ids.distinct().size)
        assertEquals("generic", OemQuickStart.generic.id)
    }

    @Test
    fun everyGuideHasStepsActionsAndValidFirstIntent() {
        for (card in OemQuickStart.topEight + OemQuickStart.generic) {
            assertTrue("${card.id}: empty steps", card.steps.isNotEmpty())
            assertTrue("${card.id}: empty actions", card.actions.isNotEmpty())
            assertEquals(
                "${card.id}: duplicate action kinds",
                card.actions.size,
                card.actions.map { it.kind }.distinct().size,
            )
            for (action in card.actions) {
                assertTrue("${card.id}/${action.kind}: empty intents", action.intents.isNotEmpty())
                assertTrue(
                    "${card.id}/${action.kind}: invalid first intent",
                    action.intents.first().isValid,
                )
                assertTrue(
                    "${card.id}/${action.kind}: invalid intent",
                    action.intents.all { it.isValid },
                )
                assertTrue(
                    "${card.id}/${action.kind}: no standard fallback",
                    action.intents.any { it.systemScreen != null },
                )
                assertEquals(
                    "${card.id}/${action.kind}: fallback should be last",
                    OemSystemScreen.APP_DETAILS,
                    action.intents.last().systemScreen,
                )
            }
        }
    }

    @Test
    fun topEightAllHaveBatteryAction() {
        for (card in OemQuickStart.topEight) {
            assertTrue(
                "${card.id}: no battery action",
                card.actions.any { it.kind == OemQuickStartActionKind.BATTERY },
            )
        }
    }

    @Test
    fun manufacturerAndBrandAliasesResolveToExpectedCard() {
        assertEquals("xiaomi", OemQuickStart.detect("Xiaomi").id)
        assertEquals("xiaomi", OemQuickStart.detect("Xiaomi Communications").id)
        assertEquals("xiaomi", OemQuickStart.detect("Redmi").id)
        assertEquals("xiaomi", OemQuickStart.detect("POCO").id)
        assertEquals("samsung", OemQuickStart.detect("Samsung Electronics").id)
        assertEquals("google", OemQuickStart.detect("Google").id)
        assertEquals("google", OemQuickStart.detect("pixel").id)
        assertEquals("oppo", OemQuickStart.detect("OPPO").id)
        assertEquals("oppo", OemQuickStart.detect("realme").id)
        assertEquals("oppo", OemQuickStart.detect("OnePlus").id)
        assertEquals("vivo", OemQuickStart.detect("vivo Mobile Communication").id)
        assertEquals("vivo", OemQuickStart.detect("iQOO").id)
        assertEquals("honor", OemQuickStart.detect("HONOR").id)
        assertEquals("huawei", OemQuickStart.detect("HUAWEI TECHNOLOGIES").id)
        assertEquals("motorola", OemQuickStart.detect("motorola mobility").id)
    }

    @Test
    fun brandIsUsedWhenManufacturerIsUnknownOrBlank() {
        assertEquals("samsung", OemQuickStart.detect("Unknown", "samsung").id)
        assertEquals("xiaomi", OemQuickStart.detect("  ", "Redmi").id)
        assertEquals("generic", OemQuickStart.detect("Unknown", "Unknown").id)
        assertEquals("generic", OemQuickStart.detect(null, null).id)
        assertNull(OemQuickStart.match("   "))
    }

    @Test
    fun unknownManufacturerFallsBackToGenericCard() {
        val card = OemQuickStart.detect("SomeOtherOem")
        assertEquals(OemQuickStart.generic, card)
        assertTrue(card.steps.isNotEmpty())
        assertTrue(card.actions.isNotEmpty())
        assertTrue(card.actions.all { action -> action.intents.all { it.isValid } })
    }

    @Test
    fun invalidIntentSpecsAreRejected() {
        assertFalse(OemQuickStartIntentSpec().isValid)
        assertFalse(OemQuickStartIntentSpec(className = "com.example.Activity").isValid)
        assertTrue(OemQuickStartIntentSpec(action = "com.example.ACTION").isValid)
        assertFalse(
            OemQuickStartIntentSpec(
                dataPackageUri = true,
                systemScreen = OemSystemScreen.APP_DETAILS,
            ).isValid,
        )
        assertFalse(
            OemQuickStartIntentSpec(packageName = "com.example").isValid,
        )
        assertTrue(
            OemQuickStartIntentSpec(
                action = "com.example.ACTION",
                packageName = "com.example",
            ).isValid,
        )
        assertTrue(
            OemQuickStartIntentSpec(
                packageName = "com.example",
                className = "com.example.Activity",
            ).isValid,
        )
    }

    @Test
    fun allOemPackagesAreDeclaredOnceInManifestQueries() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        ).firstOrNull { it.isFile }
        assertNotNull("AndroidManifest.xml not found", manifestFile)
        val manifest = manifestFile!!.readText()
        val queries = Regex("<queries>(.*?)</queries>", RegexOption.DOT_MATCHES_ALL)
            .find(manifest)
            ?.groupValues
            ?.get(1)
        assertNotNull("queries block not found", queries)
        val packages = Regex("<package\\s+android:name=\"([^\"]+)\"")
            .findAll(queries!!)
            .map { it.groupValues[1] }
            .toList()
        assertEquals("duplicate packages in queries", packages.size, packages.distinct().size)
        val referenced = OemQuickStart.referencedPackages
        assertTrue("no OEM packages referenced", referenced.isNotEmpty())
        assertTrue(
            "missing in manifest queries: ${referenced - packages.toSet()}",
            packages.containsAll(referenced),
        )
        assertFalse("INTERNET permission must not be added", manifest.contains("android.permission.INTERNET"))
    }
}
