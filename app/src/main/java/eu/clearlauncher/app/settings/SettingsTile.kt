package eu.clearlauncher.app.settings

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** clearlauncher in Android's quick settings: a tap opens its settings. The user adds the tile. */
class SettingsTile : TileService() {
    override fun onStartListening() {
        // A button, not a switch: never shown as "on".
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        // On the lock screen Android asks for the device lock first.
        if (isLocked) unlockAndRun(::openSettings) else openSettings()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openSettings() {
        // Always on the first page, like the settings' other entries (AppRepository.openSettings).
        val intent = Intent(this, SettingsActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
