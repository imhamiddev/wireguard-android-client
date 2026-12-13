package com.imhamiddev.wgclient.vpn

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.imhamiddev.wgclient.MainActivity
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.WgApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Quick Settings tile: tap to connect/disconnect the selected config. */
class VpnTileService : TileService() {
    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        val app = application as WgApp
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { s ->
            s.launch { app.vpn.state.collect { render(it) } }
        }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
    }

    override fun onClick() {
        val app = application as WgApp
        val st = app.vpn.state.value
        if (st.status == Status.CONNECTED || st.status == Status.CONNECTING) {
            app.vpn.disconnect()
            return
        }
        // No config yet, or the one-time system VPN consent is missing: let the user finish in the app.
        if (app.store.tunnels.value.isEmpty() || VpnService.prepare(this) != null) {
            openApp()
            return
        }
        app.connectSelected()
    }

    private fun render(s: VpnState) {
        val tile = qsTile ?: return
        tile.state = if (s.status == Status.CONNECTED) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = getString(
                when (s.status) {
                    Status.CONNECTED -> R.string.status_connected
                    Status.CONNECTING -> R.string.status_connecting
                    Status.DISCONNECTING -> R.string.status_disconnecting
                    Status.DISCONNECTED -> R.string.status_disconnected
                }
            )
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 3, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
