package ua.corvus.dock.feature.feedback

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.VibratorManager
import ua.corvus.dock.core.FeedbackCue
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.settings.FeedbackSettings

object FeedbackCuePlayer {
    fun play(context: Context, feedback: FeedbackSettings, cue: FeedbackCue) {
        if (feedback.hapticsEnabled) vibrate(context, feedback, cue)
        if (feedback.soundEnabled) playSound(context, feedback, cue)
    }

    private fun vibrate(context: Context, feedback: FeedbackSettings, cue: FeedbackCue) {
        val strength = if (cue == FeedbackCue.TAP) feedback.tapStrength else feedback.holdStrength
        val duration = if (cue == FeedbackCue.TAP) {
            feedback.tapDurationMs
        } else {
            feedback.holdDurationMs
        }
        try {
            val vibrator = context.getSystemService(VibratorManager::class.java)
                ?.defaultVibrator
                ?: return
            if (!vibrator.hasVibrator()) return
            val effect = VibrationEffect.createOneShot(
                duration.toLong().coerceAtLeast(1L),
                FeedbackTuning.amplitudeForStrength(strength),
            )
            vibrator.vibrate(effect)
        } catch (throwable: Throwable) {
            LocalLog.error("M12", "vibrate", throwable)
        }
    }

    private fun playSound(context: Context, feedback: FeedbackSettings, cue: FeedbackCue) {
        val duration = if (cue == FeedbackCue.TAP) {
            feedback.tapDurationMs
        } else {
            feedback.holdDurationMs
        }
        try {
            val tone = ToneGenerator(AudioManager.STREAM_SYSTEM, 35)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, duration.coerceIn(10, 200))
            Handler(Looper.getMainLooper()).postDelayed(
                { runCatching { tone.release() } },
                duration + 150L,
            )
        } catch (throwable: Throwable) {
            LocalLog.error("M12", "sound", throwable)
        }
    }
}
