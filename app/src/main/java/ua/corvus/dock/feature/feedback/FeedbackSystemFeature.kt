package ua.corvus.dock.feature.feedback

import android.content.Context
import ua.corvus.dock.R
import ua.corvus.dock.core.DockFeature
import ua.corvus.dock.core.DockServiceHost
import ua.corvus.dock.core.FeedbackCue
import ua.corvus.dock.core.FeedbackHook
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.core.ServiceHook
import ua.corvus.dock.core.SettingsHook
import ua.corvus.dock.core.SettingsSection
import ua.corvus.dock.core.VisibilityState
import ua.corvus.dock.gesture.GestureEvent
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.FeedbackSettings

class FeedbackSystemFeature : DockFeature {
    override val id: String = "M12"

    private val feedbackHook = object : FeedbackHook {
        override fun config(settings: DockSettings): FeedbackSettings = settings.feedback

        override fun cue(context: Context, feedback: FeedbackSettings, cue: FeedbackCue) {
            FeedbackCuePlayer.play(context, feedback, cue)
        }
    }

    override val feedback: FeedbackHook = feedbackHook

    override val settings: SettingsHook = object : SettingsHook {
        override fun sections(): List<SettingsSection> = listOf(
            SettingsSection(
                id = "m12_feedback",
                titleRes = R.string.m12_section_feedback,
                keywordsRes = listOf(
                    R.string.m12_keyword_feedback,
                    R.string.m12_keyword_haptics,
                    R.string.m12_keyword_sound,
                    R.string.m12_keyword_animations,
                ),
                content = { FeedbackSettingsContent() },
            ),
            SettingsSection(
                id = "m12_system",
                titleRes = R.string.m12_section_system,
                keywordsRes = listOf(
                    R.string.m12_keyword_system,
                    R.string.m12_keyword_storage,
                    R.string.m12_keyword_log,
                    R.string.m12_keyword_version,
                ),
                content = { SystemSettingsContent() },
            ),
        )
    }

    override val service: ServiceHook = object : ServiceHook {
        override fun onServiceConnected(host: DockServiceHost) {
            LocalLog.record(id, "Служба запущена")
        }

        override fun onServiceDestroyed(host: DockServiceHost) {
            LocalLog.record(id, "Служба зупинена")
        }

        override fun onVisibilityChanged(
            host: DockServiceHost,
            state: VisibilityState,
            reasons: Set<ua.corvus.dock.core.VisibilityReason>,
        ) {
            val suffix = if (reasons.isEmpty()) {
                ""
            } else {
                ": " + reasons.joinToString(",") { it.name }
            }
            LocalLog.record(id, "Видимість ${state.name}$suffix")
        }

        override fun onGesture(host: DockServiceHost, event: GestureEvent): Boolean {
            when (event) {
                GestureEvent.Tap -> {
                    feedbackHook.cue(host.service, host.settings.feedback, FeedbackCue.TAP)
                    LocalLog.record(id, "Жест: тап")
                }

                GestureEvent.HoldStarted -> {
                    feedbackHook.cue(host.service, host.settings.feedback, FeedbackCue.HOLD)
                    LocalLog.record(id, "Жест: утримання")
                }

                GestureEvent.DragStart -> LocalLog.record(id, "Жест: перетягування")

                is GestureEvent.Recognized -> {
                    if (
                        event.gesture == ua.corvus.dock.gesture.GestureId.TAP ||
                        event.gesture == ua.corvus.dock.gesture.GestureId.DOUBLE_TAP ||
                        event.gesture == ua.corvus.dock.gesture.GestureId.TRIPLE_TAP
                    ) {
                        feedbackHook.cue(host.service, host.settings.feedback, FeedbackCue.TAP)
                    }
                    LocalLog.record(id, "Жест: ${event.gesture.id}")
                }

                GestureEvent.HoldRelease, is GestureEvent.HoldSwipe,
                GestureEvent.DragEnd, is GestureEvent.DragBy -> Unit
            }
            return false
        }
    }
}
