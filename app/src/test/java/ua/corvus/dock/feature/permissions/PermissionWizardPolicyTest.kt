package ua.corvus.dock.feature.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionWizardPolicyTest {

    @Test
    fun nextStepSuggestsRestrictedSettingsWhenAccessibilityDisabled() {
        val next = PermissionWizardPolicy.nextStep(PermissionFacts())
        assertEquals(PermissionKey.RESTRICTED_SETTINGS, next)
    }


    @Test
    fun restrictedSettingsIsDerivedFromAccessibility() {
        val disabled = PermissionFacts(accessibilityEnabled = false)
        val enabled = PermissionFacts(accessibilityEnabled = true)
        assertEquals(
            PermissionStatus.MISSING,
            PermissionWizardPolicy.status(PermissionKey.RESTRICTED_SETTINGS, disabled),
        )
        assertEquals(
            PermissionStatus.GRANTED,
            PermissionWizardPolicy.status(PermissionKey.RESTRICTED_SETTINGS, enabled),
        )
    }

    @Test
    fun optionalStepsAreNotSuggestedBeforeRequiredOnes() {
        val facts = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = false,
            manualDone = emptySet(),
            postNotificationsGranted = false,
            vibrateGranted = true,
        )
        assertEquals(
            PermissionKey.BATTERY_OPTIMIZATION,
            PermissionWizardPolicy.nextStep(facts),
        )
    }

    @Test
    fun afterRequiredStepsOptionalStepIsSuggested() {
        val allManual = setOf(
            PermissionKey.AUTOSTART,
            PermissionKey.BACKGROUND_WINDOWS,
            PermissionKey.RECENTS_LOCK,
        )
        val facts = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = true,
            manualDone = allManual,
            postNotificationsGranted = false,
            vibrateGranted = true,
        )
        assertEquals(
            PermissionKey.POST_NOTIFICATIONS,
            PermissionWizardPolicy.nextStep(facts),
        )
    }

    @Test
    fun allDoneReturnsNullNextStep() {
        val facts = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = true,
            manualDone = setOf(
                PermissionKey.AUTOSTART,
                PermissionKey.BACKGROUND_WINDOWS,
                PermissionKey.RECENTS_LOCK,
            ),
            postNotificationsGranted = true,
            vibrateGranted = true,
            writeSettingsGranted = true,
            writeSecureSettingsGranted = true,
        )
        assertNull(PermissionWizardPolicy.nextStep(facts))
    }

    @Test
    fun statusesForAllowlistPermissions() {
        val facts = PermissionFacts(
            postNotificationsGranted = true,
            vibrateGranted = false,
            writeSettingsGranted = true,
            writeSecureSettingsGranted = false,
        )
        assertTrue(
            PermissionWizardPolicy.isComplete(PermissionKey.POST_NOTIFICATIONS, facts),
        )
        assertFalse(PermissionWizardPolicy.isComplete(PermissionKey.VIBRATE, facts))
        assertTrue(
            PermissionWizardPolicy.isComplete(PermissionKey.WRITE_SETTINGS, facts),
        )
        assertFalse(
            PermissionWizardPolicy.isComplete(PermissionKey.WRITE_SECURE_SETTINGS, facts),
        )
    }

    @Test
    fun manualKeysUseManualMarks() {
        val facts = PermissionFacts(manualDone = setOf(PermissionKey.AUTOSTART))
        assertEquals(
            PermissionStatus.GRANTED,
            PermissionWizardPolicy.status(PermissionKey.AUTOSTART, facts),
        )
        assertEquals(
            PermissionStatus.MISSING,
            PermissionWizardPolicy.status(PermissionKey.BACKGROUND_WINDOWS, facts),
        )
        assertTrue(PermissionKey.AUTOSTART.isManual)
        assertFalse(PermissionKey.BATTERY_OPTIMIZATION.isManual)
    }

    @Test
    fun progressCountsOnlyRequiredSteps() {
        val facts = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = true,
            vibrateGranted = true,
        )
        val progress = PermissionWizardPolicy.requiredProgress(facts)
        val required = PermissionWizardPolicy.wizardOrder.filterNot { it.isOptional }
        assertEquals(required.size, progress.total)
        assertEquals(4, progress.done)
    }

    @Test
    fun adbGrantCommandFormat() {
        assertEquals(
            "adb shell pm grant ua.corvus.dock android.permission.WRITE_SECURE_SETTINGS",
            PermissionWizardPolicy.adbGrantCommand("ua.corvus.dock"),
        )
    }

    @Test
    fun wizardOrderMatchesAllDeclaredKeys() {
        assertEquals(
            listOf(
                PermissionKey.ACCESSIBILITY,
                PermissionKey.RESTRICTED_SETTINGS,
                PermissionKey.BATTERY_OPTIMIZATION,
                PermissionKey.AUTOSTART,
                PermissionKey.BACKGROUND_WINDOWS,
                PermissionKey.RECENTS_LOCK,
                PermissionKey.POST_NOTIFICATIONS,
                PermissionKey.VIBRATE,
                PermissionKey.WRITE_SETTINGS,
                PermissionKey.WRITE_SECURE_SETTINGS,
            ),
            PermissionWizardPolicy.wizardOrder,
        )
    }

    @Test
    fun emptyFactsAreAllMissingAndNotComplete() {
        val facts = PermissionFacts()
        for (key in PermissionKey.entries) {
            assertEquals(PermissionStatus.MISSING, PermissionWizardPolicy.status(key, facts))
            assertFalse(PermissionWizardPolicy.isComplete(key, facts))
        }
        val progress = PermissionWizardPolicy.requiredProgress(facts)
        assertEquals(0, progress.done)
        assertEquals(7, progress.total)
    }

    @Test
    fun completeFactsGrantEveryKeyAndFinishWizard() {
        val facts = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = true,
            postNotificationsGranted = true,
            vibrateGranted = true,
            writeSettingsGranted = true,
            writeSecureSettingsGranted = true,
            manualDone = setOf(
                PermissionKey.AUTOSTART,
                PermissionKey.BACKGROUND_WINDOWS,
                PermissionKey.RECENTS_LOCK,
            ),
        )
        for (key in PermissionKey.entries) {
            assertEquals(PermissionStatus.GRANTED, PermissionWizardPolicy.status(key, facts))
            assertTrue(PermissionWizardPolicy.isComplete(key, facts))
        }
        val progress = PermissionWizardPolicy.requiredProgress(facts)
        assertEquals(progress.total, progress.done)
        assertNull(PermissionWizardPolicy.nextStep(facts))
    }

    @Test
    fun disabledAccessibilityForcesRestrictedSettingsEvenWhenEverythingElseIsGranted() {
        val facts = PermissionFacts(
            accessibilityEnabled = false,
            batteryUnrestricted = true,
            postNotificationsGranted = true,
            vibrateGranted = true,
            writeSettingsGranted = true,
            writeSecureSettingsGranted = true,
            manualDone = setOf(
                PermissionKey.AUTOSTART,
                PermissionKey.BACKGROUND_WINDOWS,
                PermissionKey.RECENTS_LOCK,
            ),
        )
        assertEquals(PermissionKey.RESTRICTED_SETTINGS, PermissionWizardPolicy.nextStep(facts))
        assertEquals(
            PermissionStatus.MISSING,
            PermissionWizardPolicy.status(PermissionKey.ACCESSIBILITY, facts),
        )
    }

    @Test
    fun optionalPermissionsNeverPreemptMissingRequiredStep() {
        val facts = PermissionFacts(accessibilityEnabled = true)
        assertEquals(PermissionKey.BATTERY_OPTIMIZATION, PermissionWizardPolicy.nextStep(facts))

        val withAllOptionalMissing = facts.copy(
            batteryUnrestricted = true,
            vibrateGranted = true,
        )
        assertEquals(
            PermissionKey.AUTOSTART,
            PermissionWizardPolicy.nextStep(withAllOptionalMissing),
        )
    }

    @Test
    fun manualStepsAreSuggestedInDeclaredOrder() {
        val base = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = true,
            vibrateGranted = true,
            postNotificationsGranted = true,
            writeSettingsGranted = true,
            writeSecureSettingsGranted = true,
        )
        assertEquals(PermissionKey.AUTOSTART, PermissionWizardPolicy.nextStep(base))
        assertEquals(
            PermissionKey.BACKGROUND_WINDOWS,
            PermissionWizardPolicy.nextStep(base.copy(manualDone = setOf(PermissionKey.AUTOSTART))),
        )
        assertEquals(
            PermissionKey.RECENTS_LOCK,
            PermissionWizardPolicy.nextStep(
                base.copy(
                    manualDone = setOf(PermissionKey.AUTOSTART, PermissionKey.BACKGROUND_WINDOWS),
                ),
            ),
        )
    }

    @Test
    fun optionalStepsAreSuggestedInDeclaredOrderOnceRequiredDone() {
        val base = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = true,
            vibrateGranted = true,
            manualDone = setOf(
                PermissionKey.AUTOSTART,
                PermissionKey.BACKGROUND_WINDOWS,
                PermissionKey.RECENTS_LOCK,
            ),
        )
        assertEquals(PermissionKey.POST_NOTIFICATIONS, PermissionWizardPolicy.nextStep(base))
        assertEquals(
            PermissionKey.WRITE_SETTINGS,
            PermissionWizardPolicy.nextStep(base.copy(postNotificationsGranted = true)),
        )
        assertEquals(
            PermissionKey.WRITE_SECURE_SETTINGS,
            PermissionWizardPolicy.nextStep(
                base.copy(
                    postNotificationsGranted = true,
                    writeSettingsGranted = true,
                ),
            ),
        )
    }

    @Test
    fun manualMarkForOneKeyDoesNotGrantAnother() {
        val facts = PermissionFacts(
            manualDone = setOf(
                PermissionKey.AUTOSTART,
                PermissionKey.POST_NOTIFICATIONS,
                PermissionKey.WRITE_SETTINGS,
            ),
        )
        assertTrue(PermissionWizardPolicy.isComplete(PermissionKey.AUTOSTART, facts))
        assertFalse(PermissionWizardPolicy.isComplete(PermissionKey.BACKGROUND_WINDOWS, facts))
        assertFalse(PermissionWizardPolicy.isComplete(PermissionKey.RECENTS_LOCK, facts))
        assertFalse(
            PermissionWizardPolicy.isComplete(PermissionKey.POST_NOTIFICATIONS, facts),
        )
        assertFalse(
            PermissionWizardPolicy.isComplete(PermissionKey.WRITE_SETTINGS, facts),
        )
    }

    @Test
    fun adbGrantCommandUsesGivenPackageName() {
        assertEquals(
            "adb shell pm grant com.example.app android.permission.WRITE_SECURE_SETTINGS",
            PermissionWizardPolicy.adbGrantCommand("com.example.app"),
        )
    }

    @Test
    fun advancedProtectionIsNotAWizardKey() {
        assertFalse(PermissionKey.entries.any { it.name.contains("ADVANCED") })
        assertFalse(PermissionWizardPolicy.wizardOrder.any { it.name.contains("ADVANCED") })
    }

    @Test
    fun advancedProtectionFactDoesNotAffectProgressOrNextStep() {
        val base = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = false,
            vibrateGranted = true,
        )
        val unknown = base.copy(advancedProtection = null)
        val disabled = base.copy(advancedProtection = false)
        val enabled = base.copy(advancedProtection = true)
        val expectedOrder = listOf(
            PermissionWizardPolicy.requiredProgress(base),
            PermissionWizardPolicy.requiredProgress(unknown),
            PermissionWizardPolicy.requiredProgress(disabled),
            PermissionWizardPolicy.requiredProgress(enabled),
        )
        assertEquals(1, expectedOrder.toSet().size)
        assertEquals(
            PermissionWizardPolicy.nextStep(base),
            PermissionWizardPolicy.nextStep(unknown),
        )
        assertEquals(
            PermissionWizardPolicy.nextStep(base),
            PermissionWizardPolicy.nextStep(disabled),
        )
        assertEquals(
            PermissionWizardPolicy.nextStep(base),
            PermissionWizardPolicy.nextStep(enabled),
        )
        assertEquals(PermissionKey.BATTERY_OPTIMIZATION, PermissionWizardPolicy.nextStep(enabled))
    }

    @Test
    fun advancedProtectionDefaultsToUnknown() {
        assertNull(PermissionFacts().advancedProtection)
    }
}
