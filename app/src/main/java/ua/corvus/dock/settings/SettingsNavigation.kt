package ua.corvus.dock.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import ua.corvus.dock.R

object SettingsNavigation {
    const val EXTRA_INITIAL_SECTION = "ua.corvus.dock.initial_section"

    fun accessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    fun appDetailsIntent(packageName: String): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
    }

    fun launch(context: Context, intent: Intent, screenNameRes: Int): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(
                context,
                context.getString(
                    R.string.toast_intent_failed,
                    context.getString(screenNameRes),
                ),
                Toast.LENGTH_SHORT,
            ).show()
            false
        }
    }
}
