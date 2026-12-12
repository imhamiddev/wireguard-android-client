package com.imhamiddev.wgclient.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.imhamiddev.wgclient.MainActivity
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.WgApp
import com.imhamiddev.wgclient.util.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps the process alive while connected and shows live speed in the notification. */
class VpnForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private lateinit var nm: NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as WgApp
        if (intent?.action == ACTION_DISCONNECT) app.vpn.disconnect()
        ServiceCompat.startForeground(
            this, NOTIF_ID, build(app.vpn.state.value, app),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        if (job == null) {
            job = scope.launch {
                app.vpn.state.collect { s ->
                    if (s.status == Status.DISCONNECTED) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        nm.notify(NOTIF_ID, build(s, app))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun build(s: VpnState, app: WgApp): android.app.Notification {
        val name = app.store.tunnels.value.firstOrNull { it.id == s.activeId }?.name ?: getString(R.string.app_name)
        val text = "↓ ${Fmt.speed(this, s.downBps.toDouble())}   ↑ ${Fmt.speed(this, s.upBps.toDouble())}"
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, VpnForegroundService::class.java).setAction(ACTION_DISCONNECT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_vpn)
            .setContentTitle(getString(R.string.notif_connected, name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.notif_disconnect), stop)
            .build()
    }

    companion object {
        const val ACTION_DISCONNECT = "com.imhamiddev.wgclient.DISCONNECT"
        private const val CHANNEL = "vpn_status"
        private const val NOTIF_ID = 1
    }
}
