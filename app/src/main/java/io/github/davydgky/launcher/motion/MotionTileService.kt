package io.github.davydgky.launcher.motion

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.davydgky.launcher.gestures.LockService
import io.github.davydgky.launcher.launcherApp
import io.github.davydgky.launcher.settings.SettingsActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The motion dots, on and off from the Quick Settings. */
class MotionTileService : TileService() {

    private var job: Job? = null

    override fun onStartListening() {
        val app = launcherApp
        job?.cancel()
        job = app.appScope.launch {
            app.motion.showing.collect { on ->
                val tile = qsTile ?: return@collect
                tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.updateTile()
            }
        }
    }

    override fun onStopListening() {
        job?.cancel()
        job = null
    }

    override fun onClick() {
        if (LockService.isEnabled(this)) {
            launcherApp.motion.toggle()
        } else {
            // Only the accessibility service may draw over other apps: the settings lead to it.
            val intent = Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivityAndCollapse(PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
    }
}
