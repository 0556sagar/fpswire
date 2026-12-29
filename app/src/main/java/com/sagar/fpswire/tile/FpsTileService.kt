package com.sagar.fpswire.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.sagar.fpswire.overlay.FpsOverlayService
import com.sagar.fpswire.overlay.LiveStats

class FpsTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        val serviceIntent = Intent(this, FpsOverlayService::class.java)

        if (LiveStats.running.value) {
            stopService(serviceIntent)
            tile.state = Tile.STATE_INACTIVE
        } else {
            if (!Settings.canDrawOverlays(this)) {
                val permissionIntent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pendingIntent = PendingIntent.getActivity(
                        this,
                        0,
                        permissionIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pendingIntent)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(permissionIntent)
                }
                tile.state = Tile.STATE_INACTIVE
                tile.updateTile()
                return
            }

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                LiveStats.startupError.value = null
                tile.state = Tile.STATE_ACTIVE
            } catch (error: Exception) {
                LiveStats.startupError.value = error.message ?: error.javaClass.simpleName
                tile.state = Tile.STATE_INACTIVE
            }
        }
        tile.updateTile()
    }

    private fun syncTile() {
        qsTile?.let { tile ->
            tile.state = if (LiveStats.running.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }
}
