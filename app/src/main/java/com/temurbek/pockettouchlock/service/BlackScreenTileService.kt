package com.temurbek.pockettouchlock.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.temurbek.pockettouchlock.R
import com.temurbek.pockettouchlock.data.OverlayStateHolder
import com.temurbek.pockettouchlock.ui.MainActivity

/**
 * Bildirishnoma paneli (Quick Settings) yonida turadigan tezkor tugma.
 * YouTube ichida pardani tushirib ushbu tugmani bosganda qora ekran yoqiladi.
 */
class BlackScreenTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()

        if (!Settings.canDrawOverlays(this)) {
            openMainAppForPermission()
            return
        }

        val action = if (OverlayStateHolder.isOverlayVisible.value) {
            BlackScreenService.ACTION_HIDE_OVERLAY
        } else {
            BlackScreenService.ACTION_SHOW_OVERLAY
        }

        BlackScreenService.startWithAction(this, action)
        refreshTileState(forceActive = action == BlackScreenService.ACTION_SHOW_OVERLAY)
    }

    private fun refreshTileState(forceActive: Boolean? = null) {
        val tile = qsTile ?: return
        val hasPermission = Settings.canDrawOverlays(this)
        val isActive = forceActive ?: OverlayStateHolder.isOverlayVisible.value

        tile.state = when {
            !hasPermission -> Tile.STATE_INACTIVE
            isActive -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !hasPermission -> getString(R.string.tile_subtitle_permission)
                isActive -> getString(R.string.tile_subtitle_on)
                else -> getString(R.string.tile_subtitle_off)
            }
        }

        tile.updateTile()
    }

    private fun openMainAppForPermission() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
