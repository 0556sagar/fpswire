package com.sagar.fpswire.tile

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.sagar.fpswire.overlay.FpsOverlayService

class FpsTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val tile = qsTile ?: return
        val intent = Intent(this, FpsOverlayService::class.java)
        if (tile.state == Tile.STATE_ACTIVE) {
            stopService(intent)
            tile.state = Tile.STATE_INACTIVE
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            tile.state = Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }
}
