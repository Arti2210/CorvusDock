package ua.corvus.dock.feature.enable

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.onboarding.MainActivity
import ua.corvus.dock.settings.SettingsNavigation

class DockTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
        M08Controller.syncAlert(this)
    }

    override fun onClick() {
        super.onClick()
        if (!M08Controller.isAccessibilityEnabled(this)) {
            openWizard()
            return
        }
        val nextEnabled = !M08Controller.isEnabled(this)
        M08Controller.setEnabled(this, nextEnabled)
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val status = M08TileStatus.of(
            accessibilityEnabled = M08Controller.isAccessibilityEnabled(this),
            toggleEnabled = M08Controller.isEnabled(this),
        )
        tile.label = getString(R.string.m08_tile_label)
        tile.subtitle = getString(status.subtitleRes)
        tile.state = when (status) {
            M08TileStatus.ON -> Tile.STATE_ACTIVE
            M08TileStatus.OFF, M08TileStatus.NEEDS_SETUP -> Tile.STATE_INACTIVE
        }
        tile.contentDescription = getString(R.string.m08_tile_content_description)
        tile.updateTile()
    }

    private fun openWizard() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(SettingsNavigation.EXTRA_INITIAL_SECTION, "permissions_wizard")
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                startActivityAndCollapseLegacy(intent)
            }
        } catch (throwable: Throwable) {
            LocalLog.error("m08", "startActivityAndCollapse", throwable)
            try {
                startActivity(intent)
            } catch (fallbackError: Throwable) {
                LocalLog.error("m08", "startActivity", fallbackError)
            }
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startActivityAndCollapseLegacy(intent: Intent) {
        startActivityAndCollapse(intent)
    }
}
