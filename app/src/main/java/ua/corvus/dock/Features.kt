package ua.corvus.dock

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.feature.actions.GestureActionsFeature
import ua.corvus.dock.feature.appearance.AppearanceFeature
import ua.corvus.dock.feature.autohide.AutoHideFeature
import ua.corvus.dock.feature.autohide.AutoHideSettingsRepository
import ua.corvus.dock.feature.autohide.FullscreenPolicy
import ua.corvus.dock.feature.clearbg.ClearBackgroundFeature
import ua.corvus.dock.feature.clearbg.ClearCalibrationStore
import ua.corvus.dock.feature.enable.M08Controller
import ua.corvus.dock.feature.enable.M08Feature
import ua.corvus.dock.feature.advanced.AdvancedFeature
import ua.corvus.dock.feature.feedback.FeedbackSystemFeature
import ua.corvus.dock.feature.gestures.GesturesFeature
import ua.corvus.dock.feature.improvements.ImprovementsFeature
import ua.corvus.dock.feature.menu.DockMenuFeature
import ua.corvus.dock.feature.menu.MenuSettingsRepository
import ua.corvus.dock.feature.onboarding.OemQuickStartPanel
import ua.corvus.dock.feature.permissions.PermissionActions
import ua.corvus.dock.feature.permissions.PermissionWizardFeature
import ua.corvus.dock.feature.position.PositionBehaviorRepository
import ua.corvus.dock.feature.position.PositionFeature
import ua.corvus.dock.feature.position.SnapMode
import ua.corvus.dock.feature.size.SizeFeature
import ua.corvus.dock.feature.theme.AppThemeFeature
import ua.corvus.dock.feature.advanced.AdvancedSettingsRepository
import ua.corvus.dock.feature.improvements.CrashGuardStore
import ua.corvus.dock.feature.improvements.ImprovementsRepository
import ua.corvus.dock.feature.improvements.TimerRepository
import ua.corvus.dock.settings.DockSettingsRepository
import ua.corvus.dock.settings.SettingsMenuStatus

object Features {
    val all: List<DockFeature> = listOf(
        ImprovementsFeature(),
        SizeFeature(),
        AdvancedFeature(),
        AppearanceFeature(),
        AutoHideFeature(),
        GestureActionsFeature(),
        GesturesFeature(),
        AppThemeFeature(),
        PermissionWizardFeature(
            quickStart = {
                OemQuickStartPanel { context, intents ->
                    PermissionActions.openFirstWorking(context, intents)
                }
            },
        ),
        M08Feature(),
        ClearBackgroundFeature(),
        FeedbackSystemFeature(),
        PositionFeature(),
        DockMenuFeature(),
    )

    fun autoHideMenuStatus(context: Context): Flow<SettingsMenuStatus> {
        val appContext = context.applicationContext
        return AutoHideSettingsRepository.get(appContext).settings.map { settings ->
            if (settings.profiles.isNotEmpty()) {
                SettingsMenuStatus(R.string.n02_status_autohide_profiles, listOf(settings.profiles.size))
            } else {
                val policy = appContext.getString(
                    when (settings.fullscreenPolicy) {
                        FullscreenPolicy.SHOW -> R.string.autohide_fullscreen_show
                        FullscreenPolicy.HALF_HIDE -> R.string.autohide_fullscreen_half_hide
                        FullscreenPolicy.HIDE -> R.string.autohide_fullscreen_hide
                    },
                )
                SettingsMenuStatus(R.string.n02_status_fullscreen, listOf(policy))
            }
        }
    }

    fun menuSettingsStatus(context: Context): Flow<SettingsMenuStatus> {
        val appContext = context.applicationContext
        return MenuSettingsRepository.get(appContext).config.map { config ->
            SettingsMenuStatus(R.string.n02_status_menu_slots, listOf(config.slots.size))
        }
    }

    fun positionMenuStatus(context: Context): Flow<SettingsMenuStatus> {
        val appContext = context.applicationContext
        return PositionBehaviorRepository.get(appContext).settings.map { behavior ->
            val snap = appContext.getString(
                when (behavior.snapMode) {
                    SnapMode.LEFT_RIGHT -> R.string.position_snap_left_right
                    SnapMode.FOUR_EDGES -> R.string.position_snap_four_edges
                    SnapMode.FREE -> R.string.position_snap_free
                },
            )
            SettingsMenuStatus(R.string.n02_status_snap, listOf(snap))
        }
    }

    fun clearBackgroundMenuStatus(context: Context): SettingsMenuStatus {
        val calibration = ClearCalibrationStore(context.applicationContext).load()
        return when {
            calibration.portrait != null && calibration.landscape != null ->
                SettingsMenuStatus(R.string.n02_status_calibration_full)

            calibration.portrait != null || calibration.landscape != null ->
                SettingsMenuStatus(R.string.n02_status_calibration_partial)

            else -> SettingsMenuStatus(R.string.n02_status_calibration_none)
        }
    }

    fun isDockEnabled(context: Context): Boolean = M08Controller.isEnabled(context)

    suspend fun resetAll(context: Context) {
        DockSettingsRepository.get(context).resetToDefaults()
        AdvancedSettingsRepository.get(context).reset()
        AutoHideSettingsRepository.get(context).reset()
        MenuSettingsRepository.get(context).reset()
        PositionBehaviorRepository.get(context).reset()
        ImprovementsRepository.get(context).reset()
        TimerRepository.get(context).reset()
        CrashGuardStore(context).reset()
        ClearCalibrationStore(context).clear()
    }

    const val M08_PREFS_NAME = M08Controller.PREFS_NAME
    const val M08_KEY_ENABLED = M08Controller.KEY_ENABLED
}
