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
}
