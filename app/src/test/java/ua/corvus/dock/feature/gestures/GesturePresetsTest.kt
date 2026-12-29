package ua.corvus.dock.feature.gestures

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.corvus.dock.actions.ActionId
import ua.corvus.dock.gesture.DefaultGestureActions
import ua.corvus.dock.gesture.GestureId

class GesturePresetsTest {
    private val ownerTable: Map<GestureId, ActionId> = mapOf(
        GestureId.TAP to ActionId.BACK,
        GestureId.DOUBLE_TAP to ActionId.NOTHING,
        GestureId.TRIPLE_TAP to ActionId.NOTHING,
        GestureId.HOLD_RELEASE to ActionId.HOME,
        GestureId.HOLD_LEFT to ActionId.RECENTS,
        GestureId.HOLD_RIGHT to ActionId.RECENTS,
        GestureId.HOLD_UP to ActionId.NOTHING,
        GestureId.HOLD_DOWN to ActionId.NOTHING,
        GestureId.SWIPE_UP to ActionId.NOTHING,
        GestureId.SWIPE_DOWN to ActionId.NOTHING,
        GestureId.SWIPE_LEFT to ActionId.NOTHING,
        GestureId.SWIPE_RIGHT to ActionId.NOTHING,
        GestureId.LONG_SWIPE_UP to ActionId.NOTHING,
        GestureId.LONG_SWIPE_DOWN to ActionId.NOTHING,
        GestureId.LONG_SWIPE_LEFT to ActionId.NOTHING,
        GestureId.LONG_SWIPE_RIGHT to ActionId.NOTHING,
    )

    @Test
    fun huaweiPresetMatchesOwnerTableFromBrief() {
        assertEquals(ownerTable, GesturePresets.huawei())
        assertEquals(ActionId.NOTHING, GesturePresets.huawei()[GestureId.DOUBLE_TAP])
    }

    @Test
    fun standardResetMatchesOwnerTableFromBrief() {
        assertEquals(ownerTable, GesturePresets.standard())
        assertEquals(ownerTable, GesturePresets.huawei())
    }

    @Test
    fun presetsMatchCoreDefaultGestureActions() {
        assertEquals(DefaultGestureActions.map(), GesturePresets.huawei())
        assertEquals(DefaultGestureActions.map(), GesturePresets.standard())
    }

    @Test
    fun presetsCoverEveryGestureIdExactlyOnce() {
        assertEquals(GestureId.entries.size, ownerTable.size)
        assertEquals(GesturePresets.huawei().keys, GestureId.entries.toSet())
        assertEquals(GesturePresets.standard().keys, GestureId.entries.toSet())
        for (gesture in GestureId.entries) {
            assertEquals(ownerTable[gesture], GesturePresets.huawei()[gesture])
        }
    }

    @Test
    fun returnedPresetCanBeMutatedWithoutAffectingOthers() {
        val custom = GesturePresets.huawei().toMutableMap()
        custom[GestureId.TAP] = ActionId.HOME
        assertEquals(ActionId.BACK, GesturePresets.huawei()[GestureId.TAP])
        assertEquals(ActionId.BACK, GesturePresets.standard()[GestureId.TAP])
    }

    @Test
    fun actionRouterUsesAssignedActionOrFallsBackToOwnerTable() {
        val actions = mapOf(GestureId.TAP to ActionId.RECENTS)
        assertEquals(ActionId.RECENTS, GestureActionRouter.actionFor(GestureId.TAP, actions))
        assertEquals(
            ActionId.HOME,
            GestureActionRouter.actionFor(GestureId.HOLD_RELEASE, actions),
        )
        assertEquals(
            ActionId.NOTHING,
            GestureActionRouter.actionFor(GestureId.DOUBLE_TAP, actions),
        )
    }
}
