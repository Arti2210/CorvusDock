package ua.corvus.dock.feature.menu

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuTargetDecisionTest {
    @Test
    fun withoutPermissionOpensSettings() {
        assertEquals(
            MenuTargetDecision.OPEN_SETTINGS,
            MenuTargetDecision.forWritePermission(canWriteSettings = false),
        )
    }

    @Test
    fun withPermissionTogglesDirectly() {
        assertEquals(
            MenuTargetDecision.TOGGLE,
            MenuTargetDecision.forWritePermission(canWriteSettings = true),
        )
    }

    @Test
    fun failedWriteOpensSettings() {
        assertEquals(
            MenuTargetDecision.OPEN_SETTINGS,
            MenuTargetDecision.afterWriteResult(succeeded = false),
        )
    }

    @Test
    fun successfulWriteStaysOnTogglePath() {
        assertEquals(
            MenuTargetDecision.TOGGLE,
            MenuTargetDecision.afterWriteResult(succeeded = true),
        )
    }

    @Test
    fun fallbackOpensWriteSettingsBeforeDisplaySettings() {
        assertEquals(
            listOf(MenuSettingsTarget.WRITE_SETTINGS, MenuSettingsTarget.DISPLAY_SETTINGS),
            MenuSettingsFallback.ORDER,
        )
    }
}
