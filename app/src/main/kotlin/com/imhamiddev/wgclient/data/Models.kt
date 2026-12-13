package com.imhamiddev.wgclient.data

import com.imhamiddev.wgclient.R
import org.json.JSONArray
import org.json.JSONObject

enum class SplitMode { OFF, INCLUDE, EXCLUDE }
enum class RouteMode { OFF, INCLUDE, EXCLUDE }
enum class ResetPeriod { NONE, MONTHLY, DAYS }

data class TunnelEntry(
    val id: String,
    val name: String,
    val config: String,
    val quotaBytes: Long = 0L, // 0 = unlimited / unknown
    val usedBytes: Long = 0L,
    val quotaAuto: Boolean = false,
    val splitMode: SplitMode = SplitMode.OFF,
    val splitApps: Set<String> = emptySet(),
    val createdAt: Long = System.currentTimeMillis(),
    val routeMode: RouteMode = RouteMode.OFF,
    val routeRules: List<String> = emptyList(),
    val resetPeriod: ResetPeriod = ResetPeriod.NONE,
    val resetValue: Int = 1,          // day of month (1..31) or number of days
    val lastReset: String? = null,    // ISO date of the latest reset boundary
    val alertLevel: Int = 0,          // highest threshold (80/100) already notified this period
    val autoDisconnect: Boolean = false,
) {
    /** Kernel/Go interface name: max 15 chars, [a-zA-Z0-9_=+.-] */
    val ifaceName: String get() = "wg" + id.take(8)

    val endpoint: String?
        get() = Regex("(?im)^\\s*Endpoint\\s*=\\s*(.+?)\\s*$").find(config)?.groupValues?.get(1)

    /** Host part of the endpoint (IPv6 brackets removed), without the port. */
    val endpointHost: String?
        get() = endpoint?.let { e ->
            if (e.startsWith("[")) e.substringAfter('[').substringBefore(']') else e.substringBeforeLast(':')
        }?.takeIf { it.isNotBlank() }

    /** 0, 80 or 100 depending on how much of the volume is used. */
    fun quotaLevel(): Int {
        if (quotaBytes <= 0) return 0
        val f = usedBytes.toDouble() / quotaBytes
        return when {
            f >= 1.0 -> 100
            f >= 0.8 -> 80
            else -> 0
        }
    }
}

data class Usage(val rx: Long = 0L, val tx: Long = 0L) {
    val total: Long get() = rx + tx
}

enum class DataUnit(val bytes: Long, val labelRes: Int) {
    MB(1L shl 20, R.string.unit_mb),
    GB(1L shl 30, R.string.unit_gb),
    TB(1L shl 40, R.string.unit_tb);

    companion object {
        fun best(bytes: Long): DataUnit = when {
            bytes >= TB.bytes -> TB
            bytes >= GB.bytes -> GB
            else -> MB
        }
    }
}

/** Sum of a day's usage, optionally for a single tunnel. Keys look like "2026-12-12|<tunnelId>". */
fun Map<String, Usage>.forDay(day: String, tunnelId: String? = null): Usage {
    var rx = 0L
    var tx = 0L
    for ((k, v) in this) {
        if (!k.startsWith("$day|")) continue
        if (tunnelId != null && !k.endsWith("|$tunnelId")) continue
        rx += v.rx
        tx += v.tx
    }
    return Usage(rx, tx)
}

fun TunnelEntry.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("config", config)
    put("quota", quotaBytes)
    put("used", usedBytes)
    put("auto", quotaAuto)
    put("split", splitMode.name)
    put("apps", JSONArray(splitApps.toList()))
    put("created", createdAt)
    put("routeMode", routeMode.name)
    put("routeRules", JSONArray(routeRules))
    put("resetPeriod", resetPeriod.name)
    put("resetValue", resetValue)
    if (lastReset != null) put("lastReset", lastReset)
    put("alertLevel", alertLevel)
    put("autoDisconnect", autoDisconnect)
}

fun JSONObject.toTunnel(): TunnelEntry = TunnelEntry(
    id = getString("id"),
    name = getString("name"),
    config = getString("config"),
    quotaBytes = optLong("quota"),
    usedBytes = optLong("used"),
    quotaAuto = optBoolean("auto"),
    splitMode = runCatching { SplitMode.valueOf(optString("split", "OFF")) }.getOrDefault(SplitMode.OFF),
    splitApps = optJSONArray("apps")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
        ?: emptySet(),
    createdAt = optLong("created"),
    routeMode = runCatching { RouteMode.valueOf(optString("routeMode", "OFF")) }.getOrDefault(RouteMode.OFF),
    routeRules = optJSONArray("routeRules")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
    resetPeriod = runCatching { ResetPeriod.valueOf(optString("resetPeriod", "NONE")) }.getOrDefault(ResetPeriod.NONE),
    resetValue = optInt("resetValue", 1),
    lastReset = if (has("lastReset")) optString("lastReset") else null,
    alertLevel = optInt("alertLevel", 0),
    autoDisconnect = optBoolean("autoDisconnect"),
)
