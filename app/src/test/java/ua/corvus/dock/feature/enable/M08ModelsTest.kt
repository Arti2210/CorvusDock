package ua.corvus.dock.feature.enable

import org.junit.Assert.assertEquals
import org.junit.Test

class M08ModelsTest {
    @Test
    fun tileStatusWhenServiceDisabledNeedsSetup() {
        assertEquals(M08TileStatus.NEEDS_SETUP, M08TileStatus.of(false, true))
        assertEquals(M08TileStatus.NEEDS_SETUP, M08TileStatus.of(false, false))
    }

    @Test
    fun tileStatusFollowsToggleWhenServiceEnabled() {
        assertEquals(M08TileStatus.ON, M08TileStatus.of(true, true))
        assertEquals(M08TileStatus.OFF, M08TileStatus.of(true, false))
    }

    @Test
    fun removesOwnServiceAndPreservesOthers() {
        val existing = "com.a/.A:ua.corvus.dock/ua.corvus.dock.service.DockService:com.b/.B"
        val own = "ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals("com.a/.A:com.b/.B", AccessibilityServiceList.removeService(existing, own))
    }

    @Test
    fun removesOwnServiceInShortForm() {
        val existing = "ua.corvus.dock/.service.DockService:com.a/.A"
        val own = "ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals("com.a/.A", AccessibilityServiceList.removeService(existing, own))
    }

    @Test
    fun ownOnlyBecomesEmpty() {
        val own = "ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals("", AccessibilityServiceList.removeService(own, own))
    }

    @Test
    fun emptyOrMissingListStaysEmpty() {
        val own = "ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals("", AccessibilityServiceList.removeService(null, own))
        assertEquals("", AccessibilityServiceList.removeService("   ", own))
    }

    @Test
    fun otherServiceInSamePackageIsPreserved() {
        val existing = "ua.corvus.dock/.OtherService"
        val own = "ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals(existing, AccessibilityServiceList.removeService(existing, own))
    }

    @Test
    fun malformedOwnServiceComponentLeavesListUntouched() {
        val existing = "com.a/.A:com.b/.B"
        assertEquals(existing, AccessibilityServiceList.removeService(existing, "no-slash"))
        assertEquals(existing, AccessibilityServiceList.removeService(existing, "/.Svc"))
        assertEquals(existing, AccessibilityServiceList.removeService(existing, "pkg/"))
        assertEquals(existing, AccessibilityServiceList.removeService(existing, "   "))
    }

    @Test
    fun shortFormOwnServiceIsRemovedAlongsideLongForm() {
        val existing = "com.a/.A:ua.corvus.dock/.service.DockService:com.b/.B"
        val own = "ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals("com.a/.A:com.b/.B", AccessibilityServiceList.removeService(existing, own))

        val duplicated = "ua.corvus.dock/.service.DockService:com.a/.A:ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals("com.a/.A", AccessibilityServiceList.removeService(duplicated, own))
    }

    @Test
    fun trimsEntriesAndDropsEmptySeparators() {
        val existing = " :com.a/.A:: com.b/.B : "
        val own = "ua.corvus.dock/.service.DockService"
        assertEquals("com.a/.A:com.b/.B", AccessibilityServiceList.removeService(existing, own))
    }

    @Test
    fun otherServiceWithDifferentClassInSamePackageIsPreserved() {
        val existing = "ua.corvus.dock/ua.corvus.dock.OtherService"
        val own = "ua.corvus.dock/ua.corvus.dock.service.DockService"
        assertEquals(existing, AccessibilityServiceList.removeService(existing, own))
    }

    @Test
    fun tileStatusWithDisabledServiceNeverShowsOnOrOff() {
        assertEquals(M08TileStatus.NEEDS_SETUP, M08TileStatus.of(false, true))
        assertEquals(M08TileStatus.NEEDS_SETUP, M08TileStatus.of(false, false))
        assertEquals(3, M08TileStatus.entries.size)
    }
}
