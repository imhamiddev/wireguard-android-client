package com.imhamiddev.wgclient.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.imhamiddev.wgclient.MainActivity
import com.imhamiddev.wgclient.R
import com.imhamiddev.wgclient.data.TunnelEntry
import com.imhamiddev.wgclient.util.Fmt

object Alerts {
    private const val CHANNEL = "quota_alerts"

    fun quota(ctx: Context, t: TunnelEntry, level: Int, disconnected: Boolean) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.alerts_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val left = (t.quotaBytes - t.usedBytes).coerceAtLeast(0)
        val title = ctx.getString(if (level >= 100) R.string.alert_100_title else R.string.alert_80_title)
        var text = if (level >= 100) ctx.getString(R.string.alert_100_text, t.name)
        else ctx.getString(R.string.alert_80_text, t.name, Fmt.bytes(ctx, left))
        if (disconnected) text += " " + ctx.getString(R.string.alert_disconnected)
        val open = PendingIntent.getActivity(
            ctx, 2, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_vpn)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        nm.notify(("quota" + t.id).hashCode(), n)
    }
}
