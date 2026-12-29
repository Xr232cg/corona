package com.xr232cg.corona.services

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xr232cg.corona.R
import com.xr232cg.corona.core.bus.CoronaEventBus

class PiePauseTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val nextPaused = !CoronaEventBus.piePaused.value
        CoronaEventBus.setPiePaused(nextPaused)
        syncTileState()
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val paused = CoronaEventBus.piePaused.value
        tile.state = if (paused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = getString(
            if (paused) R.string.pie_tile_paused else R.string.pie_tile_active
        )
        tile.updateTile()
    }
}
