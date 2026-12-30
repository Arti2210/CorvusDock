package ua.corvus.dock.feature.enable

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceAlertPolicyTest {
    @Test
    fun unknownToOffStaysSilent() {
        assertEquals(
            ServiceAlertAction.NONE,
            ServiceAlertPolicy.decide(ServiceAlertState.UNKNOWN, currentEnabled = false),
        )
        assertEquals(
            ServiceAlertState.DISABLED,
            ServiceAlertPolicy.stateFor(false),
        )
    }

    @Test
    fun unknownToOnStaysSilent() {
        assertEquals(
            ServiceAlertAction.NONE,
            ServiceAlertPolicy.decide(ServiceAlertState.UNKNOWN, currentEnabled = true),
        )
        assertEquals(
            ServiceAlertState.ENABLED,
            ServiceAlertPolicy.stateFor(true),
        )
    }

    @Test
    fun onToOffShowsOnce() {
        assertEquals(
            ServiceAlertAction.SHOW,
            ServiceAlertPolicy.decide(ServiceAlertState.ENABLED, currentEnabled = false),
        )

        var state = ServiceAlertState.UNKNOWN
        val actions = mutableListOf<ServiceAlertAction>()
        listOf(true, true, false, false, false).forEach { enabled ->
            actions += ServiceAlertPolicy.decide(state, enabled)
            state = ServiceAlertPolicy.stateFor(enabled)
        }
        assertEquals(
            listOf(
                ServiceAlertAction.NONE,
                ServiceAlertAction.NONE,
                ServiceAlertAction.SHOW,
                ServiceAlertAction.NONE,
                ServiceAlertAction.NONE,
            ),
            actions,
        )
    }

    @Test
    fun offToOnCancelsAlert() {
        assertEquals(
            ServiceAlertAction.CANCEL,
            ServiceAlertPolicy.decide(ServiceAlertState.DISABLED, currentEnabled = true),
        )
    }

    @Test
    fun unchangedStatesDoNothing() {
        assertEquals(
            ServiceAlertAction.NONE,
            ServiceAlertPolicy.decide(ServiceAlertState.ENABLED, currentEnabled = true),
        )
        assertEquals(
            ServiceAlertAction.NONE,
            ServiceAlertPolicy.decide(ServiceAlertState.DISABLED, currentEnabled = false),
        )
    }

    @Test
    fun missingNotificationPermissionDoesNotShow() {
        assertEquals(
            ServiceAlertAction.NONE,
            ServiceAlertPolicy.decide(
                ServiceAlertState.ENABLED,
                currentEnabled = false,
                notificationsAllowed = false,
            ),
        )
        assertEquals(
            ServiceAlertAction.CANCEL,
            ServiceAlertPolicy.decide(
                ServiceAlertState.DISABLED,
                currentEnabled = true,
                notificationsAllowed = false,
            ),
        )
    }

    @Test
    fun persistedStateRoundTripAndGarbageIsUnknown() {
        ServiceAlertState.entries.forEach { state ->
            assertEquals(
                state,
                ServiceAlertPolicy.parsePersisted(ServiceAlertPolicy.serialize(state)),
            )
        }
        assertEquals(ServiceAlertState.UNKNOWN, ServiceAlertPolicy.parsePersisted(null))
        assertEquals(ServiceAlertState.UNKNOWN, ServiceAlertPolicy.parsePersisted(""))
        assertEquals(ServiceAlertState.UNKNOWN, ServiceAlertPolicy.parsePersisted("enabled"))
        assertEquals(ServiceAlertState.UNKNOWN, ServiceAlertPolicy.parsePersisted("disabled"))
    }
}
