package ua.corvus.dock.feature.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionWizardSdkTest {
    @Test
    fun androidTenToTwelveHideNotificationStep() {
        for (sdk in 29..32) {
            val order = PermissionWizardPolicy.wizardOrderForSdk(sdk)
            assertFalse("sdk=$sdk", PermissionKey.POST_NOTIFICATIONS in order)
            assertEquals(PermissionWizardPolicy.wizardOrder.size - 1, order.size)
        }
    }

    @Test
    fun androidThirteenKeepsFullOrder() {
        assertEquals(
            PermissionWizardPolicy.wizardOrder,
            PermissionWizardPolicy.wizardOrderForSdk(33),
        )
        assertTrue(PermissionKey.POST_NOTIFICATIONS in PermissionWizardPolicy.wizardOrderForSdk(33))
    }

    @Test
    fun nextStepSkipsNotificationsWhenUngrantedButNotRequired() {
        val facts = PermissionFacts(
            accessibilityEnabled = true,
            batteryUnrestricted = true,
            vibrateGranted = true,
            postNotificationsGranted = false,
            manualDone = setOf(
                PermissionKey.AUTOSTART,
                PermissionKey.BACKGROUND_WINDOWS,
                PermissionKey.RECENTS_LOCK,
            ),
        )
        assertEquals(PermissionKey.POST_NOTIFICATIONS, PermissionWizardPolicy.nextStep(facts))
        assertEquals(
            PermissionKey.WRITE_SETTINGS,
            PermissionWizardPolicy.nextStep(facts.copy(postNotificationsGranted = true)),
        )
    }
}
