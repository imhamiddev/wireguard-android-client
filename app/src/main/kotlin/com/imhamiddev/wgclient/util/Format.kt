package com.imhamiddev.wgclient.util

import android.content.Context
import android.icu.text.DateFormat
import android.icu.util.ULocale
import com.imhamiddev.wgclient.R
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

object Fmt {
    fun locale(ctx: Context): Locale = ctx.resources.configuration.locales[0]

    private val units = intArrayOf(R.string.unit_b, R.string.unit_kb, R.string.unit_mb, R.string.unit_gb, R.string.unit_tb)

    fun bytes(ctx: Context, value: Long): String = scaled(ctx, value.toDouble())

    fun speed(ctx: Context, bytesPerSecond: Double): String =
        ctx.getString(R.string.per_second, scaled(ctx, bytesPerSecond))

    private fun scaled(ctx: Context, v: Double): String {
        var x = v.coerceAtLeast(0.0)
        var i = 0
        while (x >= 1024 && i < units.lastIndex) { x /= 1024; i++ }
        val nf = NumberFormat.getNumberInstance(locale(ctx)).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = if (i == 0 || x >= 100) 0 else 1
        }
        return nf.format(x) + " " + ctx.getString(units[i])
    }

    fun number(ctx: Context, v: Number): String = NumberFormat.getIntegerInstance(locale(ctx)).format(v)

    fun percent(ctx: Context, fraction: Float): String =
        NumberFormat.getPercentInstance(locale(ctx)).format(fraction.toDouble())

    fun duration(ctx: Context, totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return String.format(locale(ctx), "%02d:%02d:%02d", h, m, s)
    }

    /** "Sat 12 Dec" style labels; Jalali calendar when the UI language is Persian. */
    fun day(ctx: Context, isoDate: String, skeleton: String = "EEEMMMd"): String {
        val loc = locale(ctx)
        val ul = if (loc.language == "fa") ULocale("fa_IR@calendar=persian") else ULocale.forLocale(loc)
        val millis = LocalDate.parse(isoDate).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return DateFormat.getInstanceForSkeleton(skeleton, ul).format(Date(millis))
    }
}
